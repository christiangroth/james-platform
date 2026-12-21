package de.chrgroth.james.platform.domain.notification

import de.chrgroth.james.platform.domain.error.NotificationError
import de.chrgroth.james.platform.domain.model.notification.NotificationContent
import de.chrgroth.james.platform.domain.model.notification.NotificationSettings
import de.chrgroth.james.platform.domain.model.notification.NotificationText
import de.chrgroth.james.platform.domain.model.notification.NotificationType
import de.chrgroth.james.platform.domain.model.notification.PushDeliveryResult
import de.chrgroth.james.platform.domain.model.notification.PushMessage
import de.chrgroth.james.platform.domain.model.notification.PushResult
import de.chrgroth.james.platform.domain.model.notification.PushSubscription
import de.chrgroth.james.platform.domain.model.notification.StoredVapidKeys
import de.chrgroth.james.platform.domain.model.notification.UserNotification
import de.chrgroth.james.platform.domain.model.notification.UserNotificationId
import de.chrgroth.james.platform.domain.model.notification.VapidKeys
import de.chrgroth.james.platform.domain.model.user.User
import de.chrgroth.james.platform.domain.model.user.UserId
import de.chrgroth.james.platform.domain.model.user.UserRole
import de.chrgroth.james.platform.domain.model.user.Username
import de.chrgroth.james.platform.domain.port.out.notification.NotificationSettingsRepositoryPort
import de.chrgroth.james.platform.domain.port.out.notification.NotificationTextPort
import de.chrgroth.james.platform.domain.port.out.notification.PushSubscriptionRepositoryPort
import de.chrgroth.james.platform.domain.port.out.notification.UserNotificationRepositoryPort
import de.chrgroth.james.platform.domain.port.out.notification.WebPushPort
import de.chrgroth.james.platform.domain.port.out.user.TokenEncryptionPort
import de.chrgroth.james.platform.domain.port.out.user.UserRepositoryPort
import arrow.core.right
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class UserNotificationServiceTests {

  private val user = User(UserId("user-1"), Username("alice"), "hash", setOf(UserRole.USER), Instant.now())

  private val userRepository: UserRepositoryPort = mockk {
    every { findByUsername(Username("alice")) } returns user
    every { findByUsername(Username("unknown")) } returns null
  }
  private val notificationRepository: UserNotificationRepositoryPort = mockk(relaxUnitFun = true) {
    every { countUnread(user.id) } returns 2
  }
  private val subscriptionRepository: PushSubscriptionRepositoryPort = mockk(relaxUnitFun = true)
  private val settingsRepository: NotificationSettingsRepositoryPort = mockk(relaxUnitFun = true) {
    every { load(user.id) } returns NotificationSettings(emptyMap())
    every { loadVapidKeys() } returns StoredVapidKeys("public", "encrypted-private")
  }
  private val webPush: WebPushPort = mockk()
  private val texts: NotificationTextPort = mockk {
    every { render(any(), any(), any()) } answers { NotificationText("title-${thirdArg<String>()}", "body-${secondArg<Map<String, String>>()["name"]}") }
  }
  private val tokenEncryption: TokenEncryptionPort = mockk {
    every { decrypt("encrypted-private") } returns "private".right()
  }

  private val service = UserNotificationService(userRepository, notificationRepository, subscriptionRepository, settingsRepository, webPush, texts, tokenEncryption)

  private val content = NotificationContent(NotificationType.PASSWORD_CHANGED_BY_ADMIN, "/ui/profile", mapOf("name" to "alice"))

  private fun subscription(endpoint: String, language: String = "en") = PushSubscription(endpoint, user.id, "p256dh", "auth", "iPhone", language, Instant.now())

  @Test
  fun `publish stores the notification for the user and pushes to the user's devices`() {
    val stored = slot<UserNotification>()
    every { notificationRepository.insert(capture(stored)) } just runs
    every { subscriptionRepository.findByUser(user.id) } returns listOf(subscription("https://push/1"), subscription("https://push/2"))
    val message = slot<PushMessage>()
    every { webPush.send(any(), capture(message), VapidKeys("public", "private")) } returns PushDeliveryResult.DELIVERED

    val result = service.publish(user.id, content)

    assertThat(stored.captured.userId).isEqualTo(user.id)
    assertThat(stored.captured.read).isFalse()
    assertThat(message.captured.notificationId).isEqualTo(stored.captured.id.value)
    assertThat(message.captured.unreadCount).isEqualTo(2)
    assertThat(result.delivered).isEqualTo(2)
  }

  @Test
  fun `publish stores the params instead of texts and renders the push in the language of each device`() {
    val stored = slot<UserNotification>()
    every { notificationRepository.insert(capture(stored)) } just runs
    every { subscriptionRepository.findByUser(user.id) } returns listOf(subscription("https://push/en", "en"), subscription("https://push/de", "de"))
    val titles = mutableMapOf<String, String>()
    every { webPush.send(any(), any(), any()) } answers {
      titles[firstArg<PushSubscription>().endpoint] = secondArg<PushMessage>().title
      PushDeliveryResult.DELIVERED
    }

    service.publish(user.id, content)

    assertThat(stored.captured.params).isEqualTo(mapOf("name" to "alice"))
    assertThat(titles).isEqualTo(mapOf("https://push/en" to "title-en", "https://push/de" to "title-de"))
  }

  @Test
  fun `publish never propagates a failure to the caller`() {
    every { notificationRepository.insert(any()) } throws IllegalStateException("database down")

    val result = service.publish(user.id, content)

    assertThat(result).isEqualTo(PushResult(devices = 0, delivered = 0))
  }

  @Test
  fun `publish does not push when push is disabled for the type`() {
    every { settingsRepository.load(user.id) } returns NotificationSettings(mapOf(NotificationType.PASSWORD_CHANGED_BY_ADMIN to false))

    service.publish(user.id, content)

    verify { notificationRepository.insert(any()) }
    verify(exactly = 0) { webPush.send(any(), any(), any()) }
  }

  @Test
  fun `test notification is pushed even if every type is disabled`() {
    every { settingsRepository.load(user.id) } returns NotificationSettings(NotificationType.entries.associateWith { false })
    every { subscriptionRepository.findByUser(user.id) } returns listOf(subscription("https://push/1"))
    every { webPush.send(any(), any(), any()) } returns PushDeliveryResult.DELIVERED

    val result = service.sendTest(Username("alice"))

    assertThat(result.getOrNull()?.delivered).isEqualTo(1)
  }

  @Test
  fun `expired subscriptions are removed`() {
    every { subscriptionRepository.findByUser(user.id) } returns listOf(subscription("https://push/gone"))
    every { webPush.send(any(), any(), any()) } returns PushDeliveryResult.SUBSCRIPTION_GONE

    assertThat(service.publish(user.id, content).delivered).isZero()

    verify { subscriptionRepository.delete(user.id, "https://push/gone") }
  }

  @Test
  fun `vapid keys are generated and stored encrypted on first use`() {
    every { settingsRepository.loadVapidKeys() } returns null
    every { webPush.generateVapidKeys() } returns VapidKeys("new-public", "new-private")
    every { tokenEncryption.encrypt("new-private") } returns "new-encrypted".right()

    assertThat(service.getPublicKey().getOrNull()).isEqualTo("new-public")
    service.getPublicKey()

    verify { settingsRepository.saveVapidKeys(StoredVapidKeys("new-public", "new-encrypted")) }
    verify(exactly = 1) { webPush.generateVapidKeys() }
  }

  @Test
  fun `subscribe validates the subscription and the user`() {
    assertThat(service.subscribe(Username("alice"), "http://push/1", "p", "a", "iPhone", "de").leftOrNull()).isEqualTo(NotificationError.INVALID_SUBSCRIPTION)
    assertThat(service.subscribe(Username("unknown"), "https://push/1", "p", "a", "iPhone", "de").leftOrNull()).isEqualTo(NotificationError.USER_NOT_FOUND)
    verify(exactly = 0) { subscriptionRepository.upsert(any()) }

    val stored = slot<PushSubscription>()
    every { subscriptionRepository.upsert(capture(stored)) } just runs
    assertThat(service.subscribe(Username("alice"), "https://push/1", "p", "a", " ", "de").isRight()).isTrue()
    assertThat(stored.captured.userId).isEqualTo(user.id)
    assertThat(stored.captured.deviceLabel).isEqualTo("Unbekanntes Gerät")
    assertThat(stored.captured.language).isEqualTo("de")
  }

  @Test
  fun `test type cannot be configured`() {
    assertThat(service.setPushEnabled(Username("alice"), NotificationType.TEST, false).leftOrNull()).isEqualTo(NotificationError.NOT_CONFIGURABLE)
  }

  @Test
  fun `markRead only affects notifications of the user`() {
    every { notificationRepository.markRead(user.id, UserNotificationId("other")) } returns false

    assertThat(service.markRead(Username("alice"), UserNotificationId("other")).leftOrNull()).isEqualTo(NotificationError.NOTIFICATION_NOT_FOUND)
  }

  @Test
  fun `cleanup deletes read notifications after 7 days and unread ones after 90 days`() {
    val readThreshold = slot<Instant>()
    val unreadThreshold = slot<Instant>()
    every { notificationRepository.deleteCreatedBefore(capture(readThreshold), true) } returns 3
    every { notificationRepository.deleteCreatedBefore(capture(unreadThreshold), false) } returns 1

    service.deleteExpired()

    assertThat(Duration.between(readThreshold.captured, Instant.now()).toDays()).isEqualTo(7)
    assertThat(Duration.between(unreadThreshold.captured, Instant.now()).toDays()).isEqualTo(90)
  }

  @Test
  fun `deleting a user removes inbox, devices and settings`() {
    service.deleteAllOfUser(user.id)

    verify { notificationRepository.deleteAllOfUser(user.id) }
    verify { subscriptionRepository.deleteAllOfUser(user.id) }
    verify { settingsRepository.deleteAllOfUser(user.id) }
  }
}
