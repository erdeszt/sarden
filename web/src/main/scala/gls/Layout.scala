package gls

import io.vertx.ext.web.RoutingContext

case class LayoutVM[ViewData](layoutData: LayoutDataVM, data: ViewData)

object LayoutVM {

  def create()(using ctx: RoutingContext, webCtx: Option[UserWebCtx[?]]): LayoutVM[EmptyViewData] = {
    create(EmptyViewData())
  }

  def create[ViewData](
      viewData: ViewData,
  )(using ctx: RoutingContext, webCtx: Option[UserWebCtx[?]]): LayoutVM[ViewData] = {
    val flash = Option(ctx.session().get[(FlashType, String)]("flash"))
    val (flashType, flashMessage) = flash match {
      case None                 => ("", "")
      case Some((tpe, message)) =>
        ctx.session().remove("flash")
        (tpe.slug, message)
    }
    val cartItemCount = webCtx match {
      case None      => 0
      case Some(ctx) => ctx.cartItemCount
    }
    LayoutVM(LayoutDataVM(flashType, flashMessage, cartItemCount), viewData)
  }

}

case class LayoutDataVM(flashType: String, flashMessage: String, cartItemCount: Int)

case class EmptyViewData()
