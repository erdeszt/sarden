package gls

import io.vertx.core.Vertx
import io.vertx.ext.web.Router
import io.vertx.ext.web.handler.{LoggerHandler, SessionHandler, StaticHandler}
import io.vertx.ext.web.sstore.LocalSessionStore

import gls.controllers.*

class AppRouter(
    vertx: Vertx,
    services: Services,
    config: AppConfig,
) {

  private val userRoutesPrefix = "/user"
  private val shopRoutesPrefix = "/shop"

  def createRouter(): Router = {
    val router = Router.router(vertx)
    val templates = HandlebarsTemplates.create()

    val authManager = SessionAuthManager(
      config,
      services.user,
      services.shop,
      s"${userRoutesPrefix}/login",
      s"${userRoutesPrefix}/me",
    )

    router
      .route()
      .handler(SessionHandler.create(LocalSessionStore.create(vertx)))

    val landingRoutes = LandingController.createRoutes(vertx, templates, authManager)
    val userRoutes =
      UserController(userRoutesPrefix).createRoutes(
        vertx,
        templates,
        services.user,
        services.shop,
        authManager,
      )
    val shopRoutes = ShopController(shopRoutesPrefix).createRoutes(
      vertx,
      templates,
      services.user,
      services.shop,
      authManager,
    )

    router.route("/assets/*").handler(StaticHandler.create("assets"))
    router.route().handler(LoggerHandler.create())
    router.route("/*").subRouter(landingRoutes)
    router.route(s"${userRoutesPrefix}/*").subRouter(userRoutes)
    router.route(s"${shopRoutesPrefix}/*").subRouter(shopRoutes)

    router
  }
}
