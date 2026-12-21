package de.chrgroth.james.platform.adapter.out.mongodb

import de.chrgroth.james.platform.domain.model.notification.NotificationType
import de.chrgroth.james.platform.domain.model.notification.PushSubscription
import de.chrgroth.james.platform.domain.model.notification.UserNotification
import de.chrgroth.james.platform.domain.model.notification.UserNotificationId
import de.chrgroth.james.platform.domain.model.user.UserId
import de.chrgroth.james.platform.domain.port.out.notification.NotificationSettingsRepositoryPort
import de.chrgroth.james.platform.domain.port.out.notification.PushSubscriptionRepositoryPort
import de.chrgroth.james.platform.domain.port.out.notification.UserNotificationRepositoryPort
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

@QuarkusTest
class UserNotificationRepositoryTests {

  @Inject
  lateinit var notificationRepository: UserNotificationRepositoryPort

  @Inject
  lateinit var subscriptionRepository: PushSubscriptionRepositoryPort

  @Inject
  lateinit var settingsRepository: NotificationSettingsRepositoryPort

  private fun notification(userId: UserId, age: Duration = Duration.ZERO, read: Boolean = false) = UserNotification(
    id = UserNotificationId(UUID.randomUUID().toString()),
    userId = userId,
    type = NotificationType.TEST,
    params = mapOf("name" to "Alice", "count" to "3"),
    link = "/ui/notifications",
    createdAt = Instant.now().minus(age).truncatedTo(ChronoUnit.MILLIS),
    read = read,
  )

  @Test
  fun `notifications are scoped to their user`() {
    val alice = UserId(UUID.randomUUID().toString())
    val bob = UserId(UUID.randomUUID().toString())
    val forAlice = notification(alice)
    notificationRepository.insert(forAlice)

    assertThat(notificationRepository.findRecent(alice, 10)).containsExactly(forAlice)
    assertThat(notificationRepository.findRecent(bob, 10)).isEmpty()
    assertThat(notificationRepository.markRead(bob, forAlice.id)).isFalse()
    assertThat(notificationRepository.markRead(alice, forAlice.id)).isTrue()
    assertThat(notificationRepository.countUnread(alice)).isZero()
  }

  @Test
  fun `cleanup deletes only read notifications when asked to`() {
    val userId = UserId(UUID.randomUUID().toString())
    val oldRead = notification(userId, Duration.ofDays(10), read = true)
    val oldUnread = notification(userId, Duration.ofDays(10))
    val recentRead = notification(userId, read = true)
    listOf(oldRead, oldUnread, recentRead).forEach { notificationRepository.insert(it) }

    notificationRepository.deleteCreatedBefore(Instant.now().minus(Duration.ofDays(7)), readOnly = true)

    assertThat(notificationRepository.findRecent(userId, 10).map { it.id }).containsExactlyInAnyOrder(oldUnread.id, recentRead.id)
  }

  @Test
  fun `a subscription keeps the language of its device`() {
    val userId = UserId(UUID.randomUUID().toString())
    val subscription = PushSubscription("https://push.example.org/${UUID.randomUUID()}", userId, "p", "a", "iPhone", "de", Instant.now().truncatedTo(ChronoUnit.MILLIS))
    subscriptionRepository.upsert(subscription)

    assertThat(subscriptionRepository.findByUser(userId)).containsExactly(subscription)
  }

  @Test
  fun `deleting a user removes notifications, subscriptions and settings`() {
    val userId = UserId(UUID.randomUUID().toString())
    notificationRepository.insert(notification(userId))
    subscriptionRepository.upsert(PushSubscription("https://push.example.org/${UUID.randomUUID()}", userId, "p", "a", "iPhone", "de", Instant.now()))
    settingsRepository.setPushEnabled(userId, NotificationType.PASSWORD_CHANGED_BY_ADMIN, false)
    assertThat(settingsRepository.load(userId).isPushEnabled(NotificationType.PASSWORD_CHANGED_BY_ADMIN)).isFalse()

    notificationRepository.deleteAllOfUser(userId)
    subscriptionRepository.deleteAllOfUser(userId)
    settingsRepository.deleteAllOfUser(userId)

    assertThat(notificationRepository.findRecent(userId, 10)).isEmpty()
    assertThat(subscriptionRepository.findByUser(userId)).isEmpty()
    assertThat(settingsRepository.load(userId).isPushEnabled(NotificationType.PASSWORD_CHANGED_BY_ADMIN)).isTrue()
  }
}
