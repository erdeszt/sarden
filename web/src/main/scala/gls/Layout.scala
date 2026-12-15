package gls

case class LayoutVM[ViewData](layoutData: LayoutDataVM, data: ViewData)

object LayoutVM {
  def create()(using webCtx: UserWebCtx[?]): LayoutVM[EmptyViewData] = {
    create(EmptyViewData())
  }
  def createPublic()(using webCtx: Option[UserWebCtx[?]]): LayoutVM[EmptyViewData] = {
    createPublic(EmptyViewData())
  }
  def create[ViewData](viewData: ViewData)(using webCtx: UserWebCtx[?]): LayoutVM[ViewData] = {
    LayoutVM(LayoutDataVM(webCtx.cartItemCount), viewData)
  }
  def createPublic[ViewData](viewData: ViewData)(using webCtx: Option[UserWebCtx[?]]): LayoutVM[ViewData] = {
    val cartItemCount = webCtx match {
      case None      => 0
      case Some(ctx) => ctx.cartItemCount
    }
    LayoutVM(LayoutDataVM(cartItemCount), viewData)
  }
}

case class LayoutDataVM(cartItemCount: Int)

case class EmptyViewData()
