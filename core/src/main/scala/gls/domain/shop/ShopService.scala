package gls.domain.shop

import scala.language.experimental.saferExceptions

import com.github.f4b6a3.ulid.Ulid

import gls.*
import gls.domain.user.*

case class ProductList(items: Vector[Product], statistics: ProductStatistics)

// TODO: Split into shop/cart/order services
trait ShopService {
  def listProducts(query: ProductQuery): ProductList
  def getProductById(productId: ProductId): Option[Product]
  def addToCart(productId: ProductId, quantity: Quantity)(using
      UserCtx[UserRole.Basic],
  ): Unit
  def getCart()(using UserCtx[UserRole.Basic]): Cart
  def removeFromCart(productId: ProductId)(using UserCtx[UserRole.Basic]): Unit
  def checkout(deliveryAddress: Address)(using UserCtx[UserRole.Basic]): Order throws EmptyCartError
  def getMyOrders()(using UserCtx[UserRole.Basic]): Vector[Order]
}

object ShopService {
  def live(
      idGenerator: IdGenerator[Ulid],
      clock: Clock,
  ): ShopService = {
    LiveShopService(
      InMemoryShopRepo(),
      idGenerator,
      clock,
    )
  }
}

class LiveShopService(
    repo: ShopRepo,
    idGenerator: IdGenerator[Ulid],
    clock: Clock,
) extends ShopService {

  override def listProducts(query: ProductQuery): ProductList = {
    val products = repo.listProducts(query)
    val totalByCategory =
      ProductCategory.all.foldLeft(Map.empty[ProductCategory, Int]) { (stats, category) =>
        stats + (category -> products.count(_.category == category))
      }

    ProductList(
      products,
      ProductStatistics(
        totalByCategory,
      ),
    )
  }

  override def getProductById(productId: ProductId): Option[Product] = {
    repo.getProductById(productId)
  }

  override def addToCart(productId: ProductId, quantity: Quantity)(using
      ctx: UserCtx[UserRole.Basic],
  ): Unit = {
    // TODO: Checked exception for bad product id
    val product = getProductById(productId).getOrElse(throw NoProductForCartItemError(ctx.userId, productId))
    val cart = repo.getCart(ctx.userId)

    cart match {
      case None =>
        repo.createCart(ctx.userId, Vector((productId, quantity)))
      case Some(currentCart) =>
        val newQuantity = currentCart.items.find(_.product.id == productId) match {
          case None       => quantity
          case Some(item) => item.quantity + quantity
        }

        repo.setCartItemQuantity(ctx.userId, productId, newQuantity)
    }
  }

  override def getCart()(using ctx: UserCtx[UserRole.Basic]): Cart = {
    repo.getCart(ctx.userId).getOrElse(Cart(Vector.empty))
  }

  override def removeFromCart(productId: ProductId)(using ctx: UserCtx[UserRole.Basic]): Unit = {
    repo.removeFromCart(ctx.userId, productId)
  }

  override def checkout(deliveryAddress: Address)(using ctx: UserCtx[UserRole.Basic]): Order throws EmptyCartError = {
    val orderItems = repo.getCart(ctx.userId) match {
      case None       => Vector.empty
      case Some(cart) =>
        cart.items.map { item =>
          // TODO: No N+1 queries
          val product =
            getProductById(item.product.id).getOrElse(throw NoProductForCartItemError(ctx.userId, item.product.id))
          OrderItem(item.product.id, product.price, item.quantity)
        }
    }

    check(orderItems.nonEmpty, EmptyCartError(ctx.userId))

    val orderId = OrderId(idGenerator.generate())
    val order = Order(
      orderId,
      ctx.userId,
      orderItems,
      deliveryAddress,
      OrderStatus.Pending(),
      clock.now(),
    )

    repo.createOrder(order)
    repo.deleteCart(ctx.userId)

    order
  }

  override def getMyOrders()(using ctx: UserCtx[UserRole.Basic]): Vector[Order] = {
    repo.getOrders(ctx.userId)
  }

}
