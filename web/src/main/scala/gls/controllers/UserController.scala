package gls.controllers

import java.text.SimpleDateFormat
import java.time.format.DateTimeFormatter
import java.time.{ZoneId, ZonedDateTime}
import scala.language.experimental.saferExceptions
import io.vertx.core.Vertx
import io.vertx.ext.web.handler.BodyHandler
import io.vertx.ext.web.{Router, RoutingContext}
import gls.*
import gls.controllers.FlashType.Success
import gls.domain.shop.{Order, ShopService}
import gls.domain.user.*

// TODO: Localization
class UserController(private val routePrefix: String) extends BaseController(routePrefix) {

  def createRoutes(
      vertx: Vertx,
      templates: Templates,
      userService: UserService,
      shopService: ShopService,
      auth: SessionAuthManager,
  ): Router = {
    given router: Router = Router.router(vertx)

    auth
      .routePublic(_.get("/login").handler(auth.loggedInRedirectHandler)) { (context, _) ?=>
        respond(templates.render("user/login", LayoutVM.createPublic()))
      }
      .build()

    auth
      .routePublic(
        _.post("/login")
          .handler(BodyHandler.create())
          .handler(auth.loggedInRedirectHandler),
      ) { (context, _) ?=>
        given RoutingContext = context
        val rawEmail = context.request().getFormAttribute("email")
        val rawPassword = context.request().getFormAttribute("password")
        val errorResponse = (message: String) => {
          respond(
            templates.render(
              "user/login",
              LayoutVM.createPublic(LoginVM(Array(message))),
            ),
            statusCode = 400,
          )
        }

        Email(rawEmail) match {
          case None =>
            errorResponse("Invalid email")
          case Some(email) =>
            val user = userService.getByCredentials(
              email,
              PlainPassword(rawPassword),
            )

            user match {
              case None =>
                errorResponse("Invalid credentials")
              case Some(loggedInUser) =>
                auth.login(loggedInUser.id)
                redirect(subRoute("me"))
            }
        }
      }
      .build()

    auth
      .route(_.get("/logout")) { (_, _) ?=>
        auth.logout()
        redirect(subRoute("login"))
      }
      .build()

    auth
      .routePublic(_.get("/signup").handler(auth.loggedInRedirectHandler)) { (context, _) ?=>
        respond(templates.render("user/signup", LayoutVM.createPublic()))
      }
      .build()

    auth
      .routePublic(
        _.post("/signup")
          .handler(BodyHandler.create())
          .handler(auth.loggedInRedirectHandler),
      ) { (context, _) ?=>
        given RoutingContext = context
        // TODO: Null safety
        val rawEmail = context.request().getFormAttribute("email")
        val invitation = context.request().getFormAttribute("invitation")
        val rawPassword = context.request().getFormAttribute("password")
        val rawRepeatPassword =
          context.request().getFormAttribute("repeat_password")
        val errorResponse = (message: String) => {
          respond(
            templates.render(
              "user/signup",
              LayoutVM.createPublic(SignupVM(Array(message))),
            ),
            statusCode = 400,
          )
        }

        if (rawPassword != rawRepeatPassword) {
          errorResponse("Passwords don't match")
        } else {
          Email(rawEmail) match {
            case None =>
              errorResponse("Invalid email")
            case Some(email) =>
              try {
                val user = userService.createUser(
                  email,
                  Invitation(invitation),
                  PlainPassword(rawPassword),
                )

                auth.login(user.id)

                redirect(subRoute("me"))
              } catch {
                case _: EmailFormatError =>
                  errorResponse("Email format invalid")
                case _: WeakPasswordError =>
                  errorResponse("Password is too weak")
                case _: InvalidInvitationError =>
                  errorResponse("Invalid invitation")
                case _: EmailIsAlreadyInUseError =>
                  errorResponse("Email is already in use")
              }
          }
        }
      }
      .build()

    auth
      .route[UserRole.Basic](_.get("/me")) { (_, userCtx) ?=>
        val me = userService.getSelf

        respond(
          templates.render(
            "user/me",
            LayoutVM.create(MeVM.fromUser(me)),
          ),
        )
      }
      .build()

    auth
      .route[UserRole.Basic](_.get("/set-address")) { (_, userCtx) ?=>
        val me = userService.getSelf

        respond(
          templates.render(
            "user/set-address",
            LayoutVM.create(
              SetAddressVM(
                Array.empty,
                AddressVM.fromAddress(me.address),
              ),
            ),
          ),
        )
      }
      .build()

    auth
      .route[UserRole.Basic](_.post("/set-address").handler(BodyHandler.create())) { (context, userCtx) ?=>
        val me = userService.getSelf
        val rawCity = context.request().getFormAttribute("city")
        val rawStreetAddress = context.request().getFormAttribute("street_address")
        val errorResponse = (message: String) => {
          respond(
            templates.render(
              "user/set-address",
              LayoutVM.create(
                SetAddressVM(
                  Array(message),
                  AddressVM.fromAddress(me.address),
                ),
              ),
            ),
          )
        }

        if (rawCity == null || rawCity.trim.isEmpty) {
          errorResponse("City is empty")
        } else if (rawStreetAddress == null || rawStreetAddress.trim.isEmpty) {
          errorResponse("Street and address is empty")
        } else {
          userService.setOwnAddress(Address(City(rawCity.trim), StreetAddress(rawStreetAddress.trim)))
          
          putFlash(FlashType.Success(), "Address updated")

          redirect(subRoute("me"))
        }
      }
      .build()

    auth
      .route[UserRole.Basic](_.get("/change-password")) { (_, userCtx) ?=>
        respond(
          templates.render(
            "user/change-password",
            LayoutVM.create(ChangePasswordVM(Array.empty)),
          ),
        )
      }
      .build()

    auth
      .route[UserRole.Basic](_.post("/change-password").handler(BodyHandler.create())) { (context, userCtx) ?=>
        val currentPassword = context.request().getFormAttribute("current_password")
        val rawPassword = context.request().getFormAttribute("password")
        val rawRepeatPassword = context.request().getFormAttribute("repeat_password")
        val errorResponse = (message: String) => {
          respond(
            templates.render(
              "user/change-password",
              LayoutVM.create(ChangePasswordVM(Array(message))),
            ),
            statusCode = 400,
          )
        }

        if (rawPassword == null || rawPassword.trim.isEmpty) {
          errorResponse("New password is empty")
        } else if (rawPassword != rawRepeatPassword) {
          errorResponse("Passwords don't match")
        } else if (currentPassword == null || currentPassword.trim.isEmpty) {
          errorResponse("Current password is empty")
        } else {
          try {
            userService.setOwnPassword(PlainPassword(currentPassword), PlainPassword(rawPassword))
            
            putFlash(FlashType.Success(), "Password updated")

            redirect(subRoute("me"))
          } catch {
            case _: WeakPasswordError =>
              errorResponse("Password is weak")
            case _: InvalidPasswordError =>
              errorResponse("Current password is invalid")
          }
        }
      }
      .build()

    auth
      .route[UserRole.Basic](_.get("/my-orders")) { (_, userCtx) ?=>
        val me = userService.getSelf
        val orders = shopService.getMyOrders()

        respond(
          templates.render(
            "user/my-orders",
            LayoutVM.create(MyOrdersVM.fromOrders(orders)),
          ),
        )

      }
      .build()

    auth
      .route[UserRole.Admin](_.get("/admin")) { (_, userCtx) ?=>
        respond(
          "Admin page",
        )
      }
      .build()

    router
  }

}

case class SignupVM(formErrors: Array[String])
case class LoginVM(formErrors: Array[String])
case class MeVM(userId: String, email: String, address: AddressVM)
case class AddressVM(city: String, streetAddress: String)
case class SetAddressVM(formErrors: Array[String], address: AddressVM)
case class ChangePasswordVM(formErrors: Array[String])
case class MyOrdersVM(orders: Array[OrderVM])
case class OrderVM(id: String, createdAt: String, status: String, itemCount: Int, totalPrice: Int)

object MyOrdersVM {
  def fromOrders(orders: Vector[Order]): MyOrdersVM = {
    // TODO: Move this to config
    val format = DateTimeFormatter.ofPattern("yyyy MM dd HH:mm")
    val zoneId = ZoneId.of("UTC")
    MyOrdersVM(orders.map { order =>
      OrderVM(
        order.id.unwrap.toString,
        order.createdAt.atZone(zoneId).format(format),
        order.status.toString,
        order.items.length,
        order.items.map { item =>
          item.price.unwrap * item.quantity.unwrap
        }.sum,
      )
    }.toArray)
  }
}

object MeVM {
  def fromUser(user: User): MeVM = {
    MeVM(user.id.unwrap.toString, user.email.unwrap, AddressVM.fromAddress(user.address))
  }
}

object AddressVM {
  def fromAddress(address: Option[Address]): AddressVM = {
    AddressVM(
      address.map(_.city.unwrap).getOrElse(""),
      address.map(_.streetAddress.unwrap).getOrElse(""),
    )
  }
}
