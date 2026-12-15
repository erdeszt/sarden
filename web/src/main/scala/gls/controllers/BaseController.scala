package gls.controllers

import io.vertx.ext.web.{Route, RoutingContext}
import gls.{FlashType, UserWebCtx}
import gls.domain.user.{UserCtx, UserRole}

trait BaseController(private val routePrefix: String) {

  /** Avoid spurious warnings about unused data */
  extension (route: Route) def build(): Unit = {}

  given webToUser[Role <: UserRole](using webCtx: UserWebCtx[Role]): UserCtx[Role] = UserCtx[Role](webCtx.userId)
  given contextToOptional[Role <: UserRole](using webCtx: UserWebCtx[Role]): Option[UserWebCtx[Role]] = Some(webCtx)

  def subRoute(path: String): String = {
    s"${routePrefix}/${path}"
  }

  def respond(body: String, statusCode: Int = 200)(using
      context: RoutingContext,
  ): Unit = {
    context.response().setStatusCode(statusCode)
    context.end(body)
    ()
  }

  def redirect(target: String, statusCode: Int = 302)(using
      context: RoutingContext,
  ): Unit = {
    context.response().setStatusCode(statusCode)
    context.redirect(target)
    ()
  }

  def putFlash(tpe: FlashType, message: String)(using context: RoutingContext): Unit = {
    context.session().put("flash", (tpe, message))
    ()
  }

  def takeFlash()(using context: RoutingContext): Option[(FlashType, String)] = {
    Option(context.session().get[(FlashType, String)]("flash"))
  }

}
