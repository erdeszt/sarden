package gls.domain.user

import gls.domain.CodingError

sealed trait UserError

case class EmailFormatError() extends Exception("invalid email format") with UserError
case class WeakPasswordError() extends Exception("weak password") with UserError
case class InvalidInvitationError() extends Exception("invalid invitation") with UserError
case class EmailIsAlreadyInUseError() extends Exception("email is already in use") with UserError

case class SelfNotFoundError(userId: UserId)
    extends RuntimeException(s"self not found(userId=${userId})")
    with UserError
    with CodingError

case class BasicUserCantSetAddressOfOthersError(attemptingUser: UserId, targetUser: UserId)
  extends RuntimeException(s"basic users can't set the address of other users, attempted by: ${attemptingUser}, target: ${targetUser}")
  with UserError
  with CodingError