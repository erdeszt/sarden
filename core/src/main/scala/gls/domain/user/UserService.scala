package gls.domain.user

import scala.language.experimental.saferExceptions

import gls.*

trait UserService {

  def createUser(
      email: Email,
      invitation: Invitation,
      password: PlainPassword,
  ): User throws WeakPasswordError | InvalidInvitationError | EmailIsAlreadyInUseError

  def getByCredentials(email: Email, password: PlainPassword): Option[User]

  def getById(id: UserId)(using userCtx: UserCtx[UserRole.Admin]): Option[User]

  def getSelf[Role <: UserRole.Basic](using userCtx: UserCtx[Role]): User

  def setOwnAddress(newAddress: Address)(using ctx: UserCtx[UserRole.Basic]): Unit

  def setOwnPassword(currentPassword: PlainPassword, newPassword: PlainPassword)(using
      ctx: UserCtx[UserRole.Basic],
  ): Unit throws WeakPasswordError | InvalidPasswordError

}

object UserService {
  def live(
      idGenerator: IdGenerator[UserId],
      clock: Clock,
      passwordHasher: PasswordHasher,
  ): UserService = {
    LiveUserService(
      InMemoryUserRepo(),
      idGenerator,
      clock,
      passwordHasher,
    )
  }
}

private[user] class LiveUserService(
    repo: UserRepo,
    idGenerator: IdGenerator[UserId],
    clock: Clock,
    passwordHasher: PasswordHasher,
) extends UserService {

  override def createUser(
      email: Email,
      invitation: Invitation,
      password: PlainPassword,
  ): User throws WeakPasswordError | InvalidInvitationError | EmailIsAlreadyInUseError = {
    check(password.unwrap.length >= 8, WeakPasswordError())

    val id = idGenerator.generate()
    val _ = clock.now()
    val hashedPassword = passwordHasher.hashPassword(password)
    val user = User(id, email, hashedPassword, None, UserRole.Basic())

    check(repo.getByEmail(email).isEmpty, EmailIsAlreadyInUseError(email))
    check(repo.isInvitationValid(invitation), InvalidInvitationError(invitation))

    repo.create(user)
    repo.useInvitation(invitation)

    user
  }

  override def getByCredentials(
      email: Email,
      password: PlainPassword,
  ): Option[User] = {
    repo
      .getByEmail(email)
      .filter(user => passwordHasher.isPasswordHashMatching(user.password, password))
  }

  override def getById(
      id: UserId,
  )(using UserCtx[UserRole.Admin]): Option[User] = {
    repo.getById(id)
  }

  override def getSelf[Role <: UserRole.Basic](using
      ctx: UserCtx[Role],
  ): User = {
    repo.getById(ctx.userId) match {
      case None =>
        throw SelfNotFoundError(ctx.userId)
      case Some(user) =>
        user
    }
  }

  override def setOwnAddress(newAddress: Address)(using ctx: UserCtx[UserRole.Basic]): Unit = {
    repo.setAddress(ctx.userId, newAddress)
  }

  override def setOwnPassword(currentPassword: PlainPassword, newPassword: PlainPassword)(using
      ctx: UserCtx[UserRole.Basic],
  ): Unit throws WeakPasswordError | InvalidPasswordError = {
    check(newPassword.unwrap.length >= 8, WeakPasswordError())

    val self = getSelf

    check(passwordHasher.isPasswordHashMatching(self.password, currentPassword), InvalidPasswordError(ctx.userId))

    repo.setPassword(ctx.userId, passwordHasher.hashPassword(newPassword))
  }

}
