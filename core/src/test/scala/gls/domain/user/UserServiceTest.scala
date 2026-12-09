package gls.domain.user

import org.scalatest.funspec.AnyFunSpec

import gls.*
import gls.Util.{expect, yolo}
import gls.domain.user.*

class UserServiceTest extends AnyFunSpec {

  def createUserService(): UserService = {
    UserService.live(
      UlidWrapperIdGenerator(UserId(_)),
      JavaTimeClock(),
      IdentityPasswordHasher(),
    )
  }

  describe("UserService") {

    val invitation = Invitation("1234")

    it("should login after creating a user") {
      val service = createUserService()
      val email = Email("ok@ok").get
      val password = PlainPassword("validpassword")
      val user = yolo(service.createUser(email, invitation, password))

      val loggedInUser = service.getByCredentials(email, password)

      val _ = assert(loggedInUser.isDefined)
      val _ = assert(loggedInUser.exists(_.email == user.email))
      assert(loggedInUser.exists(_.password == user.password))
    }

    describe("Login") {

      it("should prevent login for non existing accounts") {
        val service = createUserService()
        val user = service.getByCredentials(
          Email("non@existing.email").get,
          PlainPassword("irrelevant"),
        )

        assert(user.isEmpty)
      }

      it("should prevent login with invalid password") {
        val service = createUserService()
        val user = yolo(
          service.createUser(
            Email("test@test.test").get,
            invitation,
            PlainPassword("validpassword"),
          ),
        )

        val loggedInUser =
          service.getByCredentials(user.email, PlainPassword("invalidpassword"))

        assert(loggedInUser.isEmpty)
      }

    }

    describe("Signup") {
      it("should validate password") {
        val service = createUserService()

        expect[WeakPasswordError] {
          service.createUser(Email("test@test.test").get, invitation, PlainPassword("short"))
        }
      }

      it("should validate invitation") {
        val service = createUserService()

        expect[InvalidInvitationError] {
          service.createUser(Email("test@test.test").get, Invitation(""), PlainPassword("12345678"))
        }
      }

      it("should validate that email is unique") {
        val service = createUserService()
        val email = Email("test@test.test").get
        val password = PlainPassword("12345678")

        val _ = yolo(service.createUser(email, invitation, password))

        expect[EmailIsAlreadyInUseError] {
          service.createUser(email, invitation, password)
        }
      }

    }

    describe("Set address") {
      it("should set the address if it's not already set and updated it when it's set") {
        val service = createUserService()
        val city1 = City("CITY1")
        val streetAddress1 = StreetAddress("STREET/1")
        val city2 = City("CITY2")
        val streetAddress2 = StreetAddress("STREET/2")

        val user = yolo(service.createUser(Email("test@test.com").get, invitation, PlainPassword("12345678")))

        assert(user.address.isEmpty)

        given UserCtx[UserRole.Basic] = UserCtx(user.id)

        service.setOwnAddress(Address(city1, streetAddress1))

        val updatedUser = service.getSelf

        assert(updatedUser.address == Some(Address(city1, streetAddress1)))

        service.setOwnAddress(Address(city2, streetAddress2))

        val updatedUser2 = service.getSelf

        assert(updatedUser2.address == Some(Address(city2, streetAddress2)))
      }
    }

    describe("Change password") {
      it("should check the current password") {
        val service = createUserService()

        val user = yolo(service.createUser(Email("test@test.test").get, invitation, PlainPassword("valid12345")))

        given UserCtx[UserRole.Basic] = UserCtx(user.id)

        expect[InvalidPasswordError] {
          service.setOwnPassword(PlainPassword("invalid12345"), PlainPassword("newvalid12345"))
        }
      }

      it("should check the strength of the password") {
        val service = createUserService()
        val oldPassword = PlainPassword("valid12345")

        val user = yolo(service.createUser(Email("test@test.test").get, invitation, oldPassword))

        given UserCtx[UserRole.Basic] = UserCtx(user.id)

        expect[WeakPasswordError] {
          service.setOwnPassword(oldPassword, PlainPassword("weak"))
        }
      }

      it("should prevent login with old password and allow it with the new one") {
        val service = createUserService()
        val email = Email("test@test.test").get
        val oldPassword = PlainPassword("oldpassword123")
        val newPassword = PlainPassword("newpassword123")

        val user = yolo(service.createUser(email, invitation, oldPassword))

        given UserCtx[UserRole.Basic] = UserCtx(user.id)

        yolo(service.setOwnPassword(oldPassword, newPassword))

        assert(service.getByCredentials(email, oldPassword).isEmpty)
        assert(service.getByCredentials(email, newPassword).isDefined)
      }
    }

  }

}
