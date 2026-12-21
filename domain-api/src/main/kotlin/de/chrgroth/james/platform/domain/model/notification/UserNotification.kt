package de.chrgroth.james.platform.domain.model.notification

import de.chrgroth.james.platform.domain.model.user.UserId
import java.time.Instant

@JvmInline
value class UserNotificationId(val value: String)

/**
 * User-facing notification types. Every notification lands in the user's in-app notification inbox; whether it is also
 * sent as push notification is decided per type by the user ([NotificationSettings]).
 *
 * Add new types here and publish them via `UserNotificationService.publish`. Title and body are not stored but rendered in
 * the reader's language from the message bundle (`NotificationTextPort`), with the notification's `params` as placeholders.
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
  /** Values for the placeholders of the type's title and body texts, e.g. the name of a failed import. */
  val params: Map<String, String>,
  /** Relative app URL opened when the notification is tapped. */
  val link: String,
  val createdAt: Instant,
  val read: Boolean,
)

/** Content of a new notification, before it is persisted. */
data class NotificationContent(
  val type: NotificationType,
  val link: String,
  val params: Map<String, String> = emptyMap(),
)

/** Keys of [UserNotification.params], shared by the publishing domain services and the text rendering. */
object NotificationParams {
  /** Name of the import definition (`IMPORT_*`). */
  const val NAME = "name"

  /** Error code of a failed run (`IMPORT_FAILED`, unless [MISSING_PATHS] is set). */
  const val ERROR_CODE = "errorCode"

  /** Comma separated source paths missing on schema drift (`IMPORT_FAILED`), shortened to a few. */
  const val MISSING_PATHS = "missingPaths"

  /** Number of missing paths not listed in [MISSING_PATHS] (`IMPORT_FAILED`). */
  const val MORE_MISSING_PATHS = "moreMissingPaths"

  /** Object counts of a completed run (`IMPORT_COMPLETED`); [REPLACED] only for replacing runs. */
  const val SAVED = "saved"
  const val REPLACED = "replaced"
  const val DISCARDED = "discarded"
}

/** Title and body of a notification, rendered in one language. */
data class NotificationText(
  val title: String,
  val body: String,
)

/** Per-user push setting per notification type; types without an explicit setting use [NotificationType.pushDefault]. */
data class NotificationSettings(
  val pushEnabled: Map<NotificationType, Boolean>,
) {
  fun isPushEnabled(type: NotificationType): Boolean = !type.configurable || (pushEnabled[type] ?: type.pushDefault)
}
