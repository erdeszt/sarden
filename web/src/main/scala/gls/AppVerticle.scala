package gls

import scala.language.experimental.saferExceptions

import io.vertx.core.*
import io.vertx.core.http.HttpServer
import io.vertx.ext.web.Router
import io.vertx.ext.web.handler.{LoggerHandler, SessionHandler, StaticHandler}
import io.vertx.ext.web.sstore.LocalSessionStore
import org.slf4j.LoggerFactory

import gls.controllers.*
import gls.domain.shop.{ProductQuery, Quantity}
import gls.domain.user.*

class AppVerticle(config: AppConfig) extends VerticleBase {

  private val logger = LoggerFactory.getLogger(classOf[AppVerticle])

  override def start(): Future[HttpServer] = {
    val services = Services.create()
    val appRouter = AppRouter(vertx, services, config)

    // TODO: Make this nicer/safer
    if (config.env == "dev") {
      try {
        val _ = {
          val user = services.user.createUser(
            Email("dev@dev").getOrElse(throw RuntimeException("Invalid email")),
            Invitation("1234"),
            PlainPassword("devdevdev"),
          )
          val userCtx = UserCtx[UserRole.Basic](user.id)
          services.user.setOwnAddress(Address(City("BigCity"), StreetAddress("Street #1")))(using userCtx)
          services.shop.addToCart(
            services.shop.listProducts(ProductQuery.empty()).items.head.id,
            Quantity(2),
          )(using userCtx)
        }
      } catch {
        case error: Exception =>
          logger.error("Failed to create demo user", error)
      }
    }

    vertx
      .createHttpServer()
      .requestHandler(appRouter.createRouter())
      .listen(config.web.port.unwrap)
      .onSuccess { server =>
        logger.info(s"HTTP server started at port: ${server.actualPort()}")
      }
      .onFailure { error =>
        logger.error(s"Server failure: ${error.getMessage}", error)
      }
  }

}
