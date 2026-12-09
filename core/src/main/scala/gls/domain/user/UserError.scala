package gls.domain.user

import gls.domain.CodingError

sealed trait UserError

case class EmailFormatError(email: String) extends Exception("invalid email format") with UserError
case class WeakPasswordError() extends Exception("weak password") with UserError
case class InvalidInvitationError(invitation: Invitation) extends Exception("invalid invitation") with UserError
case class EmailIsAlreadyInUseError(email: Email) extends Exception("email is already in use") with UserError
case class InvalidPasswordError(userId: UserId) extends Exception("invalid password") with UserError

case class SelfNotFoundError(userId: UserId)
    extends RuntimeException(s"self not found(userId=${userId})")
    with UserError
    with CodingError
