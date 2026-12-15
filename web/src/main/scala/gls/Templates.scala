package gls

import com.github.jknack.handlebars.Handlebars
import com.github.jknack.handlebars.io.ClassPathTemplateLoader
import io.vertx.ext.web.RoutingContext

enum FlashType {
  case Error()
  case Warning()
  case Info()
  case Success()

  def slug: String = {
    this match {
      case Error()   => "flash-error"
      case Warning() => "flash-warning"
      case Info()    => "flash-info"
      case Success() => "flash-success"
    }
  }
}

private val flashKey = "flash"

extension (context: RoutingContext)

  def putFlash(tpe: FlashType, message: String): Unit = {
    context.session().put(flashKey, (tpe, message))
    ()
  }

  def takeFlash(): Option[(FlashType, String)] = {
    Option(context.session().remove(flashKey))
  }

trait Templates {
  def render(template: String)(using context: RoutingContext, webCtx: Option[UserWebCtx[?]]): String
  def render[T](template: String, payload: T)(using context: RoutingContext, webCtx: Option[UserWebCtx[?]]): String
}

// TODO: Caching option
class HandlebarsTemplates private (handlebars: Handlebars) extends Templates {

  override def render(template: String)(using context: RoutingContext, webCtx: Option[UserWebCtx[?]]): String = {
    render(template, EmptyViewData())
  }

  override def render[T](template: String, payload: T)(using context: RoutingContext, webCtx: Option[UserWebCtx[?]]): String = {
    val compiledTemplate = handlebars.compile(template)

    compiledTemplate.apply(LayoutVM.create(payload))
  }

}

object HandlebarsTemplates {

  def create(): HandlebarsTemplates = {
    val loader = ClassPathTemplateLoader()

    loader.setPrefix("/templates")
    loader.setSuffix(".hbs")

    val handlebars = Handlebars(loader)

    HandlebarsTemplates(handlebars)
  }

}
