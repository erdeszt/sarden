package gls.domain.shop

import scala.collection.concurrent.TrieMap

import gls.UlidIdGenerator
import gls.domain.user.UserId

private[shop] trait ShopRepo {
  def listProducts(query: ProductQuery): Vector[Product]
  def getProductById(productId: ProductId): Option[Product]
  def getCart(userId: UserId): Option[Cart]
  def createCart(userId: UserId, items: Vector[(ProductId, Quantity)]): Unit
  def setCartItemQuantity(userId: UserId, productId: ProductId, quantity: Quantity): Unit
  def removeFromCart(userId: UserId, productId: ProductId): Unit
  def deleteCart(userId: UserId): Unit
  def getOrders(userId: UserId): Vector[Order]
  def createOrder(order: Order): Unit
}

// Try magnum: https://github.com/AugustNagro/magnum
private[shop] class InMemoryShopRepo extends ShopRepo {

  private val carts = TrieMap.empty[UserId, TrieMap[ProductId, Quantity]]
  private val orders = TrieMap.empty[UserId, TrieMap[OrderId, Order]]

  override def listProducts(query: ProductQuery): Vector[Product] = {
    products
  }

  override def getProductById(productId: ProductId): Option[Product] = {
    products.find(_.id == productId)
  }

  override def getCart(userId: UserId): Option[Cart] = {
    carts.get(userId).map { products =>
      Cart(
        products.map { (productId, quantity) =>
          // TODO: No N+1 queries
          val product = getProductById(productId).getOrElse(throw NoProductForCartItemError(userId, productId))

          CartItem(product, quantity)
        }.toVector,
      )
    }
  }

  override def createCart(userId: UserId, items: Vector[(ProductId, Quantity)]): Unit = {
    assert(!carts.contains(userId))
    carts += (userId -> TrieMap.from(items))
  }

  override def setCartItemQuantity(userId: UserId, productId: ProductId, quantity: Quantity): Unit = {
    assert(carts.contains(userId))

    carts(userId).update(productId, quantity)
  }

  override def removeFromCart(userId: UserId, productId: ProductId): Unit = {
    assert(carts.contains(userId))
    assert(carts(userId).contains(productId))

    val _ = carts(userId).remove(productId)

    ()
  }

  override def deleteCart(userId: UserId): Unit = {
    assert(carts.contains(userId))

    val _ = carts.remove(userId)

    ()
  }

  override def getOrders(userId: UserId): Vector[Order] = {
    orders.get(userId).map(_.values.toVector).getOrElse(Vector.empty)
  }

  override def createOrder(order: Order): Unit = {
    orders.get(order.userId) match {
      case None                 => orders(order.userId) = TrieMap(order.id -> order)
      case Some(existingOrders) => existingOrders(order.id) = order
    }
  }

  private val products = Vector(
    Product(
      ProductId(UlidIdGenerator.generate()),
      ProductName("Tomato"),
      ProductDescription("Juicy tomatoes, yum"),
      ScientificName("Solanum Lycopersicum"),
      Price(1200),
      SaleUnit.Kg,
      ProductCategory.Vegetable,
    ),
    Product(
      ProductId(UlidIdGenerator.generate()),
      ProductName("Carrot"),
      ProductDescription("Crispy carrots"),
      ScientificName("Daucus Carota"),
      Price(300),
      SaleUnit.Kg,
      ProductCategory.Vegetable,
    ),
    Product(
      ProductId(UlidIdGenerator.generate()),
      ProductName("Spinach"),
      ProductDescription("Healthy spinach"),
      ScientificName("Spinacia Oleracea"),
      Price(1200),
      SaleUnit.Kg,
      ProductCategory.Vegetable,
    ),
    Product(
      ProductId(UlidIdGenerator.generate()),
      ProductName("Lettuce"),
      ProductDescription("Crunchy lettuce"),
      ScientificName("Lactuca Sativa"),
      Price(600),
      SaleUnit.Bag250,
      ProductCategory.Vegetable,
    ),
  )
}
