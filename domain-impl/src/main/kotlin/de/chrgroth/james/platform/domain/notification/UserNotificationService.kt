package de.chrgroth.james.platform.domain.notification

import de.chrgroth.james.platform.domain.error.DomainError
import de.chrgroth.james.platform.domain.error.NotificationError
import de.chrgroth.james.platform.domain.model.notification.NotificationContent
import de.chrgroth.james.platform.domain.model.notification.NotificationSettings
import de.chrgroth.james.platform.domain.model.notification.NotificationType
import de.chrgroth.james.platform.domain.model.notification.PushDeliveryResult
import de.chrgroth.james.platform.domain.model.notification.PushMessage
import de.chrgroth.james.platform.domain.model.notification.PushResult
import de.chrgroth.james.platform.domain.model.notification.PushSubscription
import de.chrgroth.james.platform.domain.model.notification.StoredVapidKeys
import de.chrgroth.james.platform.domain.model.notification.UserNotification
import de.chrgroth.james.platform.domain.model.notification.UserNotificationId
import de.chrgroth.james.platform.domain.model.notification.VapidKeys
import de.chrgroth.james.platform.domain.model.user.UserId
import de.chrgroth.james.platform.domain.model.user.Username
import de.chrgroth.james.platform.domain.port.`in`.notification.NotificationCleanupPort
import de.chrgroth.james.platform.domain.port.`in`.notification.PushSettingsPort
import de.chrgroth.james.platform.domain.port.`in`.notification.UserNotificationPort
import de.chrgroth.james.platform.domain.port.out.notification.NotificationSettingsRepositoryPort
import de.chrgroth.james.platform.domain.port.out.notification.NotificationTextPort
import de.chrgroth.james.platform.domain.port.out.notification.PushSubscriptionRepositoryPort
import de.chrgroth.james.platform.domain.port.out.notification.UserNotificationRepositoryPort
import de.chrgroth.james.platform.domain.port.out.notification.WebPushPort
import de.chrgroth.james.platform.domain.port.out.user.TokenEncryptionPort
import de.chrgroth.james.platform.domain.port.out.user.UserRepositoryPort
import arrow.core.Either
import arrow.core.left
import arrow.core.right
import jakarta.enterprise.context.ApplicationScoped
import mu.KLogging
import java.time.Duration
import java.time.Instant
import java.util.UUID

/**
 * Central place for user-facing notifications: every notification is stored in the user's inbox and, if enabled for
 * its type, pushed to all devices of the user via Web Push. Domain services publish notifications via [publish].
 */
@ApplicationScoped
@Suppress("TooManyFunctions")
class UserNotificationService(
  private val userRepository: UserRepositoryPort,
  private val notificationRepository: UserNotificationRepositoryPort,
  private val subscriptionRepository: PushSubscriptionRepositoryPort,
  private val settingsRepository: NotificationSettingsRepositoryPort,
  private val webPush: WebPushPort,
  private val texts: NotificationTextPort,
  private val tokenEncryption: TokenEncryptionPort,
) : UserNotificationPort, PushSettingsPort, NotificationCleanupPort {

  @Volatile
  private var cachedVapidKeys: VapidKeys? = null

  /**
   * Stores [content] in the inbox of [userId] and pushes it to the user's devices if enabled for its type. Best effort:
   * a failing inbox write or push is logged and never propagates, so publishing cannot break the calling use case.
   */
  @Suppress("TooGenericExceptionCaught")
  fun publish(userId: UserId, content: NotificationContent, tag: String = content.type.name.lowercase()): PushResult =
    try {
      val id = UserNotificationId(UUID.randomUUID().toString())
      notificationRepository.insert(UserNotification(id, userId, content.type, content.params, content.link, Instant.now(), read = false))
      if (settingsRepository.load(userId).isPushEnabled(content.type)) push(userId, id, content, tag) else PushResult(devices = 0, delivered = 0)
    } catch (e: Exception) {
      logger.error(e) { "Publishing ${content.type} notification failed" }
      PushResult(devices = 0, delivered = 0)
    }

  override fun deleteExpired() {
    val now = Instant.now()
    val read = notificationRepository.deleteCreatedBefore(now.minus(READ_RETENTION), readOnly = true)
    val unread = notificationRepository.deleteCreatedBefore(now.minus(UNREAD_RETENTION), readOnly = false)
    if (read + unread > 0) logger.info { "Deleted $read read and $unread unread expired notification(s)" }
  }

  /** Removes all notification data of a deleted user. */
  fun deleteAllOfUser(userId: UserId) {
    notificationRepository.deleteAllOfUser(userId)
    subscriptionRepository.deleteAllOfUser(userId)
    settingsRepository.deleteAllOfUser(userId)
  }

  /** Pushes to every device of [userId], with title and body rendered in the language of each device. */
  private fun push(userId: UserId, id: UserNotificationId, content: NotificationContent, tag: String): PushResult {
    val subscriptions = subscriptionRepository.findByUser(userId)
    if (subscriptions.isEmpty()) return PushResult(devices = 0, delivered = 0)
    val keys = vapidKeys().getOrNull() ?: return PushResult(devices = subscriptions.size, delivered = 0)
    val unreadCount = notificationRepository.countUnread(userId)
    val textByLanguage = subscriptions.map { it.language }.distinct().associateWith { texts.render(content.type, content.params, it) }
    val delivered = subscriptions.count { subscription ->
      val text = textByLanguage.getValue(subscription.language)
      val message = PushMessage(id.value, text.title, text.body, content.link, tag, unreadCount)
      when (webPush.send(subscription, message, keys)) {
        PushDeliveryResult.DELIVERED -> true
        PushDeliveryResult.SUBSCRIPTION_GONE -> {
          logger.info { "Removing expired push subscription of device '${subscription.deviceLabel}'" }
          subscriptionRepository.delete(userId, subscription.endpoint)
          false
        }
        PushDeliveryResult.FAILED -> false
      }
    }
    return PushResult(devices = subscriptions.size, delivered = delivered)
  }

  override fun listRecent(username: Username): List<UserNotification> =
    userId(username)?.let { notificationRepository.findRecent(it, LIST_LIMIT) } ?: emptyList()

  override fun countUnread(username: Username): Long = userId(username)?.let { notificationRepository.countUnread(it) } ?: 0

  override fun markRead(username: Username, id: UserNotificationId): Either<DomainError, Unit> {
    val userId = userId(username) ?: return NotificationError.USER_NOT_FOUND.left()
    return if (notificationRepository.markRead(userId, id)) Unit.right() else NotificationError.NOTIFICATION_NOT_FOUND.left()
  }

  override fun markAllRead(username: Username) {
    userId(username)?.let { notificationRepository.markAllRead(it) }
  }

  override fun getPublicKey(): Either<DomainError, String> = vapidKeys().map { it.publicKey }

  override fun getSettings(username: Username): NotificationSettings =
    userId(username)?.let { settingsRepository.load(it) } ?: NotificationSettings(emptyMap())

  override fun setPushEnabled(username: Username, type: NotificationType, enabled: Boolean): Either<DomainError, Unit> {
    if (!type.configurable) return NotificationError.NOT_CONFIGURABLE.left()
    val userId = userId(username) ?: return NotificationError.USER_NOT_FOUND.left()
    settingsRepository.setPushEnabled(userId, type, enabled)
    logger.info { "Push notifications for $type ${if (enabled) "enabled" else "disabled"} by ${username.value}" }
    return Unit.right()
  }

  override fun listSubscriptions(username: Username): List<PushSubscription> =
    userId(username)?.let { subscriptionRepository.findByUser(it) } ?: emptyList()

  override fun subscribe(username: Username, endpoint: String, p256dh: String, auth: String, deviceLabel: String, language: String): Either<DomainError, Unit> {
    if (!endpoint.startsWith("https://") || p256dh.isBlank() || auth.isBlank()) return NotificationError.INVALID_SUBSCRIPTION.left()
    val userId = userId(username) ?: return NotificationError.USER_NOT_FOUND.left()
    val label = deviceLabel.trim().take(MAX_DEVICE_LABEL_LENGTH).ifBlank { "Unbekanntes Gerät" }
    subscriptionRepository.upsert(PushSubscription(endpoint, userId, p256dh, auth, label, language.trim(), Instant.now()))
    logger.info { "Registered push subscription for device '$label' of ${username.value}" }
    return Unit.right()
  }

  override fun unsubscribe(username: Username, endpoint: String) {
    val userId = userId(username) ?: return
    subscriptionRepository.delete(userId, endpoint)
    logger.info { "Removed push subscription of ${username.value}" }
  }

  override fun sendTest(username: Username): Either<DomainError, PushResult> {
    val userId = userId(username) ?: return NotificationError.USER_NOT_FOUND.left()
    val result = publish(userId, NotificationContent(NotificationType.TEST, NOTIFICATIONS_LINK))
    logger.info { "Sent test notification of ${username.value} to ${result.delivered}/${result.devices} device(s)" }
    return result.right()
  }

  private fun userId(username: Username): UserId? = userRepository.findByUsername(username)?.id

  /** Loads the VAPID key pair, generating and storing one on first use so no deployment configuration is needed. */
  @Synchronized
  private fun vapidKeys(): Either<DomainError, VapidKeys> {
    cachedVapidKeys?.let { return it.right() }
    val stored = settingsRepository.loadVapidKeys()
    val keys = if (stored != null) {
      tokenEncryption.decrypt(stored.encryptedPrivateKey)
        .onLeft { logger.error { "Failed to decrypt stored VAPID private key: ${it.code}" } }
        .getOrNull()
        ?.let { VapidKeys(stored.publicKey, it) }
        ?: return NotificationError.VAPID_KEYS_UNAVAILABLE.left()
    } else {
      val generated = webPush.generateVapidKeys()
      val encrypted = tokenEncryption.encrypt(generated.privateKey).getOrNull() ?: return NotificationError.VAPID_KEYS_UNAVAILABLE.left()
      settingsRepository.saveVapidKeys(StoredVapidKeys(generated.publicKey, encrypted))
      logger.info { "Generated new VAPID key pair for web push" }
      generated
    }
    cachedVapidKeys = keys
    return keys.right()
  }

  companion object : KLogging() {
    const val NOTIFICATIONS_LINK = "/ui/notifications"
    private const val LIST_LIMIT = 100
    private const val MAX_DEVICE_LABEL_LENGTH = 100
    private val READ_RETENTION: Duration = Duration.ofDays(7)
    private val UNREAD_RETENTION: Duration = Duration.ofDays(90)
  }
}
