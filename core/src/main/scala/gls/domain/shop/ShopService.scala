package gls.domain.shop

import scala.collection.concurrent.TrieMap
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
    shopRepo: ShopRepo,
    idGenerator: IdGenerator[Ulid],
    clock: Clock,
) extends ShopService {

  private val carts = TrieMap.empty[UserId, TrieMap[ProductId, Quantity]]
  private val orders = TrieMap.empty[UserId, TrieMap[OrderId, Order]]

  override def listProducts(query: ProductQuery): ProductList = {
    val totalByCategory =
      ProductCategory.all.foldLeft(Map.empty[ProductCategory, Int]) { (stats, category) =>
        stats + (category -> products.filter(_.category == category).size)
      }

    ProductList(
      products,
      ProductStatistics(
        totalByCategory,
      ),
    )
  }

  override def getProductById(productId: ProductId): Option[Product] = {
    products.find(_.id == productId)
  }

  override def addToCart(productId: ProductId, quantity: Quantity)(using
      ctx: UserCtx[UserRole.Basic],
  ): Unit = {
    val product = getProductById(productId).getOrElse(throw NoProductForCartItemError(ctx.userId, productId))

    // TODO: Check if product exists
    carts.get(ctx.userId) match {
      case None       => carts += (ctx.userId -> TrieMap(productId -> quantity))
      case Some(cart) =>
        cart.get(productId) match {
          case None                  => cart += (productId -> quantity)
          case Some(currentQuantity) => cart.update(productId, currentQuantity + quantity)
        }
    }
  }

  override def getCart()(using ctx: UserCtx[UserRole.Basic]): Cart = {
    carts.get(ctx.userId) match {
      case None       => Cart(Vector.empty)
      case Some(cart) =>
        Cart(cart.map { (productId, quantity) =>
          CartItem(getProductById(productId).get, quantity)
        }.toVector)
    }
  }

  override def removeFromCart(productId: ProductId)(using ctx: UserCtx[UserRole.Basic]): Unit = {
    carts.get(ctx.userId).foreach { cart =>
      cart.remove(productId)
    }
  }

  override def checkout(deliveryAddress: Address)(using ctx: UserCtx[UserRole.Basic]): Order throws EmptyCartError = {
    val orderItems = carts.get(ctx.userId) match {
      case None       => Vector.empty
      case Some(cart) =>
        cart.map { (productId, quantity) =>
          val product = getProductById(productId).getOrElse(throw NoProductForCartItemError(ctx.userId, productId))
          OrderItem(productId, product.price, quantity)
        }.toVector
    }

    check(orderItems.nonEmpty, EmptyCartError(ctx.userId))

    val orderId = OrderId(idGenerator.generate())
    val order = Order(
      orderId,
      orderItems,
      deliveryAddress,
      OrderStatus.Pending(),
      clock.now(),
    )

    val _ = orders.get(ctx.userId) match {
      case None =>
        orders += (ctx.userId -> TrieMap(orderId -> order))
      case Some(userOrders) =>
        userOrders += (orderId -> order)
    }

    val _ = carts.remove(ctx.userId)

    order
  }

  override def getMyOrders()(using userCtx: UserCtx[UserRole.Basic]): Vector[Order] = {
    orders.get(userCtx.userId).map(_.values.toVector).getOrElse(Vector.empty)
  }

  private val products = Vector(
    Product(
      ProductId(idGenerator.generate()),
      ProductName("Tomato"),
      ProductDescription("Juicy tomatoes, yum"),
      ScientificName("Solanum Lycopersicum"),
      Price(1200),
      SaleUnit.Kg,
      ProductCategory.Vegetable,
    ),
    Product(
      ProductId(idGenerator.generate()),
      ProductName("Carrot"),
      ProductDescription("Crispy carrots"),
      ScientificName("Daucus Carota"),
      Price(300),
      SaleUnit.Kg,
      ProductCategory.Vegetable,
    ),
    Product(
      ProductId(idGenerator.generate()),
      ProductName("Spinach"),
      ProductDescription("Healthy spinach"),
      ScientificName("Spinacia Oleracea"),
      Price(1200),
      SaleUnit.Kg,
      ProductCategory.Vegetable,
    ),
    Product(
      ProductId(idGenerator.generate()),
      ProductName("Lettuce"),
      ProductDescription("Crunchy lettuce"),
      ScientificName("Lactuca Sativa"),
      Price(600),
      SaleUnit.Bag250,
      ProductCategory.Vegetable,
    ),
  )

}
