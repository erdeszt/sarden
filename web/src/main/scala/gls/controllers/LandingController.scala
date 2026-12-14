package gls.controllers

import io.vertx.core.Vertx
import io.vertx.ext.web.Router

import gls.Templates

object LandingController extends BaseController("/") {

  def createRoutes(vertx: Vertx, templates: Templates, auth: SessionAuthManager): Router = {
    given router: Router = Router.router(vertx)

    auth
      .routePublic(_.get("/")) { (routingCtx, webCtx) ?=>
        respond(templates.render("index", LayoutVM.createPublic()))
      }
      .build()

    router
  }

}
