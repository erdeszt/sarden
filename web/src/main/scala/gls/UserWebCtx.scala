package gls

import gls.domain.user.{UserId, UserRole}

case class UserWebCtx[Role <: UserRole](userId: UserId, cartItemCount: Int)
