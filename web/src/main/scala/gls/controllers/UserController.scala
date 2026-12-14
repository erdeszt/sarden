package gls.controllers

import scala.language.experimental.saferExceptions

import io.vertx.core.Vertx
import io.vertx.ext.web.handler.BodyHandler
import io.vertx.ext.web.{Router, RoutingContext}

import gls.*
import gls.domain.user.*

// TODO: Localization
class UserController(private val routePrefix: String) extends BaseController(routePrefix) {

  def createRoutes(
      vertx: Vertx,
      templates: Templates,
      userService: UserService,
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

        Email(rawEmail) match {
          case None =>
            respond(
              templates.render("user/login", LayoutVM.createPublic(LoginVM(Array("Invalid email")))),
              statusCode = 400,
            )
          case Some(email) =>
            val user = userService.getByCredentials(
              email,
              PlainPassword(rawPassword),
            )

            user match {
              case None =>
                respond(
                  templates
                    .render("user/login", LayoutVM.createPublic(LoginVM(Array("Invalid credentials")))),
                  statusCode = 400,
                )
              case Some(loggedInUser) =>
                auth.login(loggedInUser.id)
                redirect(route("me"))
            }
        }
      }
      .build()

    auth
      .route(_.get("/logout")) { (_, _) ?=>
        auth.logout()
        redirect(route("login"))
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

        if (rawPassword != rawRepeatPassword) {
          respond(
            templates.render(
              "user/signup",
              LayoutVM.createPublic(SignupVM(Array("Passwords don't match"))),
            ),
            statusCode = 400,
          )
        } else {
          Email(rawEmail) match {
            case None =>
              respond(
                templates.render(
                  "user/signup",
                  LayoutVM.createPublic(SignupVM(Array("Invalid email"))),
                ),
              )
            case Some(email) =>
              try {
                val user = userService.createUser(
                  email,
                  Invitation(invitation),
                  PlainPassword(rawPassword),
                )

                auth.login(user.id)

                redirect(route("me"))
              } catch {
                case _: EmailFormatError =>
                  respond(
                    templates.render(
                      "user/signup",
                      LayoutVM.createPublic(SignupVM(Array("Email format invalid"))),
                    ),
                    statusCode = 400,
                  )
                case _: WeakPasswordError =>
                  respond(
                    templates.render(
                      "user/signup",
                      LayoutVM.createPublic(SignupVM(Array("Password is too weak"))),
                    ),
                    statusCode = 400,
                  )
                case _: InvalidInvitationError =>
                  respond(
                    templates.render(
                      "user/signup",
                      LayoutVM.createPublic(SignupVM(Array("Invalid invitation"))),
                    ),
                    statusCode = 400,
                  )
                case _: EmailIsAlreadyInUseError =>
                  respond(
                    templates.render(
                      "user/signup",
                      LayoutVM.createPublic(SignupVM(Array("Email is already in use"))),
                    ),
                    statusCode = 400,
                  )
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

        if (rawCity == null || rawCity.trim.isEmpty) {
          respond(
            templates.render(
              "user/set-address",
              LayoutVM.create(
                SetAddressVM(
                  Array("City is empty"),
                  AddressVM.fromAddress(me.address),
                ),
              ),
            ),
          )
        } else if (rawStreetAddress == null || rawStreetAddress.trim.isEmpty) {
          respond(
            templates.render(
              "user/set-address",
              LayoutVM.create(
                SetAddressVM(
                  Array("Street and address is empty"),
                  AddressVM.fromAddress(me.address),
                ),
              ),
            ),
          )
        } else {
          userService.setOwnAddress(Address(City(rawCity.trim), StreetAddress(rawStreetAddress.trim)))

          redirect(route("me"))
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

        if (rawPassword == null || rawPassword.trim.isEmpty) {
          respond(
            templates.render(
              "user/change-password",
              LayoutVM.create(ChangePasswordVM(Array("New password is empty"))),
            ),
            statusCode = 400,
          )
        } else if (rawPassword != rawRepeatPassword) {
          respond(
            templates.render(
              "user/change-password",
              LayoutVM.create(ChangePasswordVM(Array("Passwords don't match"))),
            ),
            statusCode = 400,
          )
        } else if (currentPassword == null || currentPassword.trim.isEmpty) {
          respond(
            templates.render(
              "user/change-password",
              LayoutVM.create(ChangePasswordVM(Array("Current password is empty"))),
            ),
            statusCode = 400,
          )
        } else {
          try {
            userService.setOwnPassword(PlainPassword(currentPassword), PlainPassword(rawPassword))

            redirect(route("me"))
          } catch {
            case _: WeakPasswordError =>
              respond(
                templates.render(
                  "user/change-password",
                  LayoutVM.create(ChangePasswordVM(Array("Password is weak"))),
                ),
              )
            case _: InvalidPasswordError =>
              respond(
                templates.render(
                  "user/change-password",
                  LayoutVM.create(ChangePasswordVM(Array("Current password is invalid"))),
                ),
              )
          }

          redirect(route("me"))
        }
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
