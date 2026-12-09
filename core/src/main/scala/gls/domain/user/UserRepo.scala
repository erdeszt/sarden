package gls.domain.user

import gls.HashedPassword

import scala.collection.concurrent.TrieMap

private[user] trait UserRepo {
  def create(user: User): Unit
  def getByEmail(email: Email): Option[User]
  def getById(id: UserId): Option[User]
  def isInvitationValid(invitation: Invitation): Boolean
  def useInvitation(invitation: Invitation): Unit
  def setAddress(userId: UserId, newAddress: Address): Unit
  def setPassword(userId: UserId, newPassword: HashedPassword): Unit
}

private[user] class InMemoryUserRepo extends UserRepo {

  private val repo = GenericInMemoryRepo[User, UserId](_.id)
  private val invitationRepo = scala.collection.mutable.HashSet(Invitation("1234"), Invitation("12345"))

  override def create(user: User): Unit = {
    repo.store(user)
  }

  override def getByEmail(email: Email): Option[User] = {
    repo.query(_.email == email).headOption
  }

  override def getById(id: UserId): Option[User] = {
    repo.getById(id)
  }

  override def isInvitationValid(invitation: Invitation): Boolean = {
    invitationRepo.contains(invitation)
  }

  override def useInvitation(invitation: Invitation): Unit = {
    val _ = invitationRepo.remove(invitation)
    ()
  }

  override def setAddress(userId: UserId, newAddress: Address): Unit = {
    repo.updateById(userId)(_.copy(address = Some(newAddress)))
  }

  override def setPassword(userId: UserId, newPassword: HashedPassword): Unit = {
    repo.updateById(userId)(_.copy(password = newPassword))
  }

}

// TODO: Move
class GenericInMemoryRepo[Entity, Id](getId: Entity => Id) {
  private val store = TrieMap.empty[Id, Entity]

  def store(entity: Entity): Unit = {
    val _ = store.put(getId(entity), entity)
    ()
  }

  def getById(id: Id): Option[Entity] = {
    store.get(id)
  }

  def query(matcher: Entity => Boolean): Vector[Entity] = {
    store.filter { (_, entity) => matcher(entity) }.values.toVector
  }
  
  def updateById(id: Id)(update: Entity => Entity): Unit = {
    val _ = store.updateWith(id) {
      case None => throw new RuntimeException(s"Entity is missing for update: ${id}")
      case Some(entity) => Some(update(entity))
    }
    ()
  }

}
