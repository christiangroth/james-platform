package de.chrgroth.james.platform.domain.model.notification

import de.chrgroth.james.platform.domain.model.user.UserId
import java.time.Instant

@JvmInline
value class UserNotificationId(val value: String)

/**
 * User-facing notification types. Every notification lands in the user's in-app notification inbox; whether it is also
 * sent as push notification is decided per type by the user ([NotificationSettings]).
 *
 * Add new types here and publish them via `UserNotificationService.publish`.
 */
enum class NotificationType(val pushDefault: Boolean, val configurable: Boolean = true) {
  /** An administrator set a new password for the user. */
  PASSWORD_CHANGED_BY_ADMIN(pushDefault = true),

  /** A scheduled run of one of the user's import definitions failed. */
  IMPORT_FAILED(pushDefault = true),

  /** A scheduled run of one of the user's import definitions changed the target entity's data. */
  IMPORT_COMPLETED(pushDefault = false),

  /** Triggered by the user from the notifications page to verify the setup; always pushed, therefore not configurable. */
  TEST(pushDefault = true, configurable = false),
}

data class UserNotification(
  val id: UserNotificationId,
  val userId: UserId,
  val type: NotificationType,
  val title: String,
  val body: String,
  /** Relative app URL opened when the notification is tapped. */
  val link: String,
  val createdAt: Instant,
  val read: Boolean,
)

/** Content of a new notification, before it is persisted. */
data class NotificationContent(
  val type: NotificationType,
  val title: String,
  val body: String,
  val link: String,
)

/** Per-user push setting per notification type; types without an explicit setting use [NotificationType.pushDefault]. */
data class NotificationSettings(
  val pushEnabled: Map<NotificationType, Boolean>,
) {
  fun isPushEnabled(type: NotificationType): Boolean = !type.configurable || (pushEnabled[type] ?: type.pushDefault)
}
