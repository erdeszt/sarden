package gls.domain.shop

import org.scalatest.funspec.AnyFunSpec

import gls.*
import gls.Util.{expect, yolo}
import gls.domain.shop.*
import gls.domain.user.*

class ShopServiceTest extends AnyFunSpec {

  def createServices(): (UserService, ShopService, UserId) = {
    val userService =
      UserService.live(
        UlidWrapperIdGenerator(UserId(_)),
        JavaTimeClock(),
        IdentityPasswordHasher(),
      )

    val user = yolo(userService.createUser(Email("test@test").get, Invitation("1234"), PlainPassword("12345678")))

    val shopService = ShopService.live(UlidIdGenerator, JavaTimeClock())

    (userService, shopService, user.id)
  }

  describe("ShopService") {

    describe("Products") {

      it("should be able to query all available products") {
        val (userService, service, userId) = createServices()

        val productList = service.listProducts(ProductQuery.empty())

        assert(productList.items.nonEmpty)

        productList.items.foreach { item =>
          assert(service.getProductById(item.id).nonEmpty)
        }
      }

      it("should not return undefined products") {
        val (_, service, _) = createServices()

        val product = service.getProductById(ProductId(UlidIdGenerator.generate()))

        assert(product.isEmpty)
      }

      it("statistics should add up to item count") {
        val (userService, service, userId) = createServices()

        val productList = service.listProducts(ProductQuery.empty())

        assert(productList.items.length == productList.statistics.totalByCategory.values.sum)
      }

    }

    describe("Cart") {

      it("can't add undefined product to cart") {
        val (_, service, userId) = createServices()
        given UserCtx[UserRole.Basic] = UserCtx(userId)

        expect[NoProductForCartItemError] {
          service.addToCart(ProductId(UlidIdGenerator.generate()), Quantity(1))
        }
      }

      it("products added to the cart should show up in the cart") {
        val (_, service, userId) = createServices()
        given UserCtx[UserRole.Basic] = UserCtx(userId)
        val product = service.listProducts(ProductQuery.empty()).items.head
        val quantity = Quantity(5)

        yolo(service.addToCart(product.id, quantity))

        val cart = service.getCart()
        assert(cart.items.length == 1)
        assert(cart.items.head.quantity == quantity)
        assert(cart.items.head.product.id == product.id)
      }

      it("adding product that's already in the cart should increase quantity") {
        val (_, service, userId) = createServices()
        given UserCtx[UserRole.Basic] = UserCtx(userId)
        val product = service.listProducts(ProductQuery.empty()).items.head
        val quantity = Quantity(5)

        yolo(service.addToCart(product.id, quantity))
        yolo(service.addToCart(product.id, quantity))

        val cart = service.getCart()
        assert(cart.items.length == 1)
        assert(cart.items.head.quantity == Quantity(quantity.unwrap * 2))
        assert(cart.items.head.product.id == product.id)
      }

      it("adding multiple products should work") {
        val (_, service, userId) = createServices()
        given UserCtx[UserRole.Basic] = UserCtx(userId)
        val products = service.listProducts(ProductQuery.empty()).items
        val product1 = products.head
        val product2 = products(1)
        val quantity1 = Quantity(5)
        val quantity2 = Quantity(2)

        yolo(service.addToCart(product1.id, quantity1))
        yolo(service.addToCart(product2.id, quantity2))

        val cart = service.getCart()
        assert(cart.items.length == 2)
        assert(cart.items.exists(item => item.product.id == product1.id && item.quantity == quantity1))
        assert(cart.items.exists(item => item.product.id == product2.id && item.quantity == quantity2))
      }

      it("removing products should work") {
        val (_, service, userId) = createServices()
        given UserCtx[UserRole.Basic] = UserCtx(userId)
        val products = service.listProducts(ProductQuery.empty()).items
        val product1 = products.head
        val product2 = products(1)
        val quantity1 = Quantity(5)
        val quantity2 = Quantity(2)
        yolo(service.addToCart(product1.id, quantity1))
        yolo(service.addToCart(product2.id, quantity2))

        yolo(service.removeFromCart(product1.id))
        val cartAfterFirstDelete = service.getCart()
        yolo(service.removeFromCart(product2.id))
        val cartAfterSecondDelete = service.getCart()

        assert(cartAfterFirstDelete.items.length == 1)
        assert(cartAfterFirstDelete.items.exists(item => item.product.id == product2.id && item.quantity == quantity2))
        assert(cartAfterSecondDelete.items.isEmpty)
      }

    }

    describe("Checkout") {

      it("should throw an error if the cart is empty") {
        val (_, service, userId) = createServices()
        given UserCtx[UserRole.Basic] = UserCtx(userId)

        expect[EmptyCartError] {
          service.checkout(Address(City("TestCity"), StreetAddress("TestStreet1")))
        }
      }

      it("should create an order") {
        val (_, service, userId) = createServices()
        given UserCtx[UserRole.Basic] = UserCtx(userId)
        val address = Address(City("TestCity"), StreetAddress("TestStreet1"))
        val products = service.listProducts(ProductQuery.empty()).items
        val product1 = products.head
        val product2 = products(1)
        val quantity1 = Quantity(5)
        val quantity2 = Quantity(2)
        yolo(service.addToCart(product1.id, quantity1))
        yolo(service.addToCart(product2.id, quantity2))

        yolo(service.checkout(address))

        val orders = service.getMyOrders()
        assert(orders.length == 1)
        assert(orders.head.deliveryAddress == address)
        assert(orders.head.status == OrderStatus.Pending())
        assert(orders.head.items.length == 2)
        assert(
          orders.head.items.exists(item =>
            item.price == product1.price && item.quantity == quantity1 && item.productId == product1.id,
          ),
        )
        assert(
          orders.head.items.exists(item =>
            item.price == product2.price && item.quantity == quantity2 && item.productId == product2.id,
          ),
        )
      }

    }

  }

}
