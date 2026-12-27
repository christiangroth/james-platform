package de.chrgroth.james.platform.adapter.`in`.web

import de.chrgroth.james.platform.domain.model.notification.NotificationContent
import de.chrgroth.james.platform.domain.model.notification.NotificationType
import de.chrgroth.james.platform.domain.model.user.User
import de.chrgroth.james.platform.domain.model.user.UserId
import de.chrgroth.james.platform.domain.model.user.UserRole
import de.chrgroth.james.platform.domain.model.user.Username
import de.chrgroth.james.platform.domain.notification.UserNotificationService
import de.chrgroth.james.platform.domain.port.`in`.notification.UserNotificationPort
import de.chrgroth.james.platform.domain.port.out.user.UserRepositoryPort
import io.quarkus.test.junit.QuarkusTest
import io.quarkus.test.security.TestSecurity
import io.restassured.RestAssured.given
import jakarta.inject.Inject
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.CoreMatchers.containsString
import org.hamcrest.CoreMatchers.equalTo
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.Base64
import java.util.UUID

@QuarkusTest
@TestSecurity(user = NotificationsPageTests.USERNAME)
class NotificationsPageTests {

  @Inject
  lateinit var userRepository: UserRepositoryPort

  @Inject
  lateinit var notificationService: UserNotificationService

  @Inject
  lateinit var notifications: UserNotificationPort

  private val username = Username(USERNAME)

  @BeforeEach
  fun ensureUser() {
    if (userRepository.findByUsername(username) == null) {
      userRepository.save(User(UserId(UUID.randomUUID().toString()), username, "hash", setOf(UserRole.USER), Instant.now()))
    }
  }

  /** Publishes a notification whose link is unique, so the test can find it again; returns its id. */
  private fun publish(): String {
    val userId = userRepository.findByUsername(username)!!.id
    val link = "/ui/profile?n=${UUID.randomUUID()}"
    notificationService.publish(userId, NotificationContent(NotificationType.PASSWORD_CHANGED_BY_ADMIN, link))
    return notifications.listRecent(username).first { it.link == link }.id.value
  }

  @Test
  fun `published notification is listed with its localized text and counted as unread`() {
    publish()

    given().`when`().get("/ui/notifications")
      .then().statusCode(200)
      .body(containsString("""data-testid="notifications-tabs""""))
      .body(containsString("""data-testid="notifications-push-tab""""))
      .body(containsString("""data-testid="notifications-list""""))
      .body(containsString("Ein Administrator hat ein neues Passwort für Ihr Konto gesetzt."))
      .body(containsString("""data-testid="push-types""""))

    val count: Int = given().`when`().get("/ui/notifications/unread-count").then().statusCode(200).extract().path("count")
    assertThat(count).isPositive()
  }

  @Test
  fun `opening a notification marks it read and redirects to its link`() {
    val id = publish()

    given().redirects().follow(false)
      .`when`().get("/ui/notifications/$id/open")
      .then().statusCode(303)
      .header("Location", containsString("/ui/profile?n="))

    assertThat(notifications.listRecent(username).first { it.id.value == id }.read).isTrue()
  }

  @Test
  fun `mark all read clears the unread count`() {
    publish()

    given().`when`().post("/ui/notifications/read-all").then().statusCode(200)

    given().`when`().get("/ui/notifications/unread-count").then().statusCode(200).body("count", equalTo(0))
  }

  @Test
  fun `public key is a raw P-256 point`() {
    val publicKey: String = given().`when`().get("/ui/notifications/push/public-key").then().statusCode(200).extract().path("publicKey")

    assertThat(Base64.getUrlDecoder().decode(publicKey)).hasSize(65)
  }

  @Test
  fun `subscription is validated, stored and removed`() {
    given().contentType("application/json").body("""{"endpoint":"http://insecure","p256dh":"x","auth":"y"}""")
      .`when`().post("/ui/notifications/push/subscriptions")
      .then().statusCode(400)

    val endpoint = "https://push.example.org/${UUID.randomUUID()}"
    given().cookie("lang", "xx").contentType("application/json").body("""{"endpoint":"$endpoint","p256dh":"x","auth":"y","deviceLabel":"Test Device"}""")
      .`when`().post("/ui/notifications/push/subscriptions")
      .then().statusCode(200)
    given().`when`().get("/ui/notifications").then().statusCode(200).body(containsString("""data-endpoint="$endpoint" data-language="xx""""))

    given().contentType("application/json").body("""{"endpoint":"$endpoint"}""")
      .`when`().post("/ui/notifications/push/subscriptions/remove")
      .then().statusCode(200)
  }

  @Test
  fun `push type can be toggled but the test type cannot`() {
    given().contentType("application/json").body("""{"enabled":false}""")
      .`when`().put("/ui/notifications/push/types/PASSWORD_CHANGED_BY_ADMIN")
      .then().statusCode(200)

    given().contentType("application/json").body("""{"enabled":false}""")
      .`when`().put("/ui/notifications/push/types/TEST")
      .then().statusCode(400)
  }

  @Test
  fun `test notification is created`() {
    given().`when`().post("/ui/notifications/push/test").then().statusCode(200).body("status", equalTo("ok"))

    assertThat(notifications.listRecent(username).first().type).isEqualTo(NotificationType.TEST)
  }

  @Test
  fun `navigation shows the unread badge and the more page links to the notifications`() {
    given().`when`().get("/ui/profile").then().statusCode(200).body(containsString("""data-testid="notifications-badge""""))
    given().`when`().get("/ui/user/more").then().statusCode(200).body(containsString("""data-testid="notifications-link""""))
  }

  companion object {
    const val USERNAME = "test-user-notifications"
  }
}
