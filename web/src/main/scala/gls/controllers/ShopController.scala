package gls.controllers

import scala.language.experimental.saferExceptions

import com.github.f4b6a3.ulid.Ulid
import io.vertx.core.Vertx
import io.vertx.ext.web.Router
import io.vertx.ext.web.handler.BodyHandler

import gls.*
import gls.controllers.FlashType.Error
import gls.domain.shop.*
import gls.domain.user.{UserRole, UserService}

class ShopController(private val routePrefix: String) extends BaseController(routePrefix) {

  def createRoutes(
      vertx: Vertx,
      templates: Templates,
      userService: UserService,
      shopService: ShopService,
      auth: SessionAuthManager,
  ): Router = {
    given router: Router = Router.router(vertx)

    auth
      .routePublic(_.get("/products")) { (context, _) ?=>
        val products = shopService.listProducts(ProductQuery.empty())

        respond(
          templates.render(
            "shop/products",
            LayoutVM.createPublic(
              ProductsVM(
                products.items.map(_.toVM()).toArray,
                products.statistics.totalByCategory.map { (category, total) =>
                  CategoryVM(category.toString, total)
                }.toArray,
              ),
            ),
          ),
        )
      }
      .build()

    auth
      .routePublic(_.get("/product/:productId")) { (context, _) ?=>
        val rawProductId = context.pathParam("productId")

        try {
          val productId = ProductId(Ulid.from(rawProductId))

          shopService.getProductById(productId) match {
            case None =>
              putFlash(FlashType.Error(), "Product not found")
              redirect(subRoute("products"))
            case Some(product) =>
              respond(
                templates.render(
                  "shop/product",
                  LayoutVM.createPublic(product.toVM()),
                ),
              )
          }
        } catch {
          case _: Exception =>
            putFlash(FlashType.Error(), "Invalid product id")
            redirect(subRoute("products"))
        }
      }
      .build()

    auth
      .route[UserRole.Basic](_.post("/cart").handler(BodyHandler.create())) { (routingCtx, _) ?=>
        val rawProductId = routingCtx.request().getFormAttribute("productId")
        val rawQuantity = routingCtx.request().getFormAttribute("quantity")

        // TODO: Nicer error handling
        try {
          val productId = ProductId(Ulid.from(rawProductId))
          val quantity = Quantity(rawQuantity.toInt)

          shopService.addToCart(productId, quantity)

          putFlash(FlashType.Success(), "Product added to cart")

          redirect(subRoute(s"product/${productId.unwrap.toString}"))
        } catch {
          case _: Exception =>
            putFlash(FlashType.Error(), "Invalid product id")
            redirect(subRoute("products"))
        }
      }
      .build()

    auth
      .route[UserRole.Basic](_.get("/cart")) { (_, _) ?=>
        val cart = shopService.getCart()

        respond(
          templates.render(
            "shop/cart",
            LayoutVM.create(CartVM.fromCart(cart)),
          ),
        )
      }
      .build()

    auth
      .route[UserRole.Basic](_.post("/cart/remove/:productId")) { (context, _) ?=>
        val rawProductId = context.pathParam("productId")

        try {
          val productId = ProductId(Ulid.from(rawProductId))

          shopService.removeFromCart(productId)

          putFlash(FlashType.Success(), "Product removed from cart")

          redirect(subRoute("cart"))
        } catch {
          case _: Exception =>
            putFlash(FlashType.Error(), "Invalid product id")
            redirect(subRoute("cart"))
        }
      }
      .build()

    auth
      .route[UserRole.Basic](_.get("/checkout")) { (context, _) ?=>
        val me = userService.getSelf
        val cart = shopService.getCart()

        if (cart.items.isEmpty) {
          putFlash(FlashType.Error(), "Empty cart")
          redirect(subRoute("products"))
        } else {
          respond(
            templates.render(
              "shop/checkout",
              LayoutVM.create(CheckoutVM(CartVM.fromCart(cart), AddressVM.fromAddress(me.address), me.address.nonEmpty)),
            ),
          )
        }
      }
      .build()

    auth
      .route[UserRole.Basic](_.post("/checkout")) { (context, _) ?=>
        val me = userService.getSelf
        val cart = shopService.getCart()

        if (cart.items.isEmpty) {
          putFlash(FlashType.Error(), "Empty cart")
          redirect(subRoute("products"))
        } else {
          me.address match {
            case None =>
              putFlash(FlashType.Error(), "No address")
              redirect(subRoute("products"))
            case Some(address) =>
              try {
                shopService.checkout(address)

                putFlash(FlashType.Success(), "Order confirmed")
                redirect(subRoute("products"))
              } catch {
                case _: EmptyCartError =>
                  putFlash(FlashType.Error(), "Empty cart")
                  redirect(subRoute("products"))
              }
          }
        }
      }
      .build()

    router
  }

}

extension (product: Product)

  private inline def currency = "HUF"

  private def formatSaleUnit(saleUnit: SaleUnit): String = {
    saleUnit match {
      case SaleUnit.Kg     => "Kg"
      case SaleUnit.Bag500 => "500g bag"
      case SaleUnit.Bag250 => "250g bag"
      case SaleUnit.Bunch  => "Bunch"
    }
  }

  private def formatPrice(price: Price, saleUnit: SaleUnit): String = {
    s"${price.unwrap} ${currency} / ${formatSaleUnit(saleUnit)}"
  }

  inline def toVM(): ProductVM = {
    ProductVM(
      product.id.unwrap.toString,
      product.name.unwrap,
      product.description.unwrap,
      product.scientificName.unwrap,
      formatPrice(product.price, product.saleUnit),
      product.price.unwrap.toString,
      formatSaleUnit(product.saleUnit),
    )
  }

case class ProductVM(
    id: String,
    name: String,
    description: String,
    scientificName: String,
    formattedPrice: String,
    price: String,
    saleUnit: String,
)
case class CategoryVM(name: String, total: Int)
case class ProductsVM(products: Array[ProductVM], categories: Array[CategoryVM])
case class CartItemVM(product: ProductVM, quantity: Int, itemPrice: Int)
case class CheckoutVM(cart: CartVM, address: AddressVM, addressFilled: Boolean)
case class CartVM(items: Array[CartItemVM], totalPrice: Int)

object CartVM {
  def fromCart(cart: Cart): CartVM = {
    val items = cart.items.map { item =>
      CartItemVM(item.product.toVM(), item.quantity.unwrap, item.product.price.unwrap * item.quantity.unwrap)
    }.toArray

    CartVM(items, items.map(_.itemPrice).sum)
  }
}
