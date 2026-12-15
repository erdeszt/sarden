package gls

import com.github.f4b6a3.ulid.Ulid
import gls.domain.shop.ShopService
import gls.domain.user.{UserCtx, UserId, UserRole, UserService}
import io.vertx.core.Handler
import io.vertx.ext.web.{Route, Router, RoutingContext}
import org.slf4j.LoggerFactory

import scala.reflect.ClassTag

class SessionAuthManager(
    userService: UserService,
    shopService: ShopService,
    loginRoute: String,
    loggedInHomeRoute: String,
) {

  private val logger = LoggerFactory.getLogger(getClass)

  private val userIdSessionTag = "user_id"

  val loggedInRedirectHandler: Handler[RoutingContext] = { (context: RoutingContext) =>
    if (context.session().get(userIdSessionTag) != null) {
      context.redirect(loggedInHomeRoute)
      ()
    } else {
      context.next()
    }
  }

  def route[Role <: UserRole: ClassTag](routeBuilder: Router => Route)(
      routeHandler: (RoutingContext, UserWebCtx[Role]) ?=> Unit,
  )(using router: Router): Route = {
    routeBuilder(router).handler { context =>
      val sessionUserId = Option(context.session().get[Ulid](userIdSessionTag))

      sessionUserId match {
        case None =>
          context.redirect(loginRoute)
          ()
        case Some(userId) =>
          val userCtx = UserCtx[UserRole.Basic](UserId(userId))
          val user = userService.getSelf(using userCtx)
          val cart = shopService.getCart()(using userCtx)

          if (
            summon[ClassTag[Role]].runtimeClass.isAssignableFrom(
              user.role.getClass,
            )
          ) {
            logger.info(
              s"Unauthorized access attempt for: ${context.request().path()} by User(${userId})",
            )
            routeHandler(using context, UserWebCtx[Role](UserId(userId), cart.items.length))
          } else {
            context.redirect(loggedInHomeRoute)
            ()
          }
      }
    }
  }

  def routePublic(routeBuilder: Router => Route)(
      routeHandler: (RoutingContext, Option[UserWebCtx[UserRole.Basic]]) ?=> Unit,
  )(using router: Router): Route = {
    routeBuilder(router).handler { context =>
      val sessionUserId = Option(context.session().get[Ulid](userIdSessionTag))

      val webCtx = sessionUserId match {
        case None         => None
        case Some(userId) =>
          val userCtx = UserCtx[UserRole.Basic](UserId(userId))
          val user = userService.getSelf(using userCtx)
          val cart = shopService.getCart()(using userCtx)

          Some(UserWebCtx[UserRole.Basic](user.id, cart.items.length))
      }

      routeHandler(using context, webCtx)
    }
  }

  def login(userId: UserId)(using context: RoutingContext): Unit = {
    context.session().put(userIdSessionTag, userId.unwrap)
    ()
  }

  def logout()(using context: RoutingContext): Unit = {
    context.session().remove(userIdSessionTag)
  }

}
