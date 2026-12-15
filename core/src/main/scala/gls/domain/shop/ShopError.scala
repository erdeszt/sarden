package gls.domain.shop

import gls.domain.CodingError
import gls.domain.user.UserId

sealed trait ShopError

case class EmptyCartError(userId: UserId) extends Exception(s"cart is empty(userId=${userId})") with ShopError

case class NoProductForCartItemError(userId: UserId, productId: ProductId)
    extends RuntimeException(s"cart item `${productId}` not found(userId=${userId})")
    with ShopError
    with CodingError
