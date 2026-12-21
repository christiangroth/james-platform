package de.chrgroth.james.platform.domain.port.`in`.notification

import de.chrgroth.james.platform.domain.error.DomainError
import de.chrgroth.james.platform.domain.model.notification.NotificationSettings
import de.chrgroth.james.platform.domain.model.notification.NotificationType
import de.chrgroth.james.platform.domain.model.notification.PushResult
import de.chrgroth.james.platform.domain.model.notification.PushSubscription
import de.chrgroth.james.platform.domain.model.user.Username
import arrow.core.Either

/** Push notification settings and devices of the logged-in user. */
interface PushSettingsPort {
  /** Public VAPID key the browser needs as `applicationServerKey` to subscribe. */
  fun getPublicKey(): Either<DomainError, String>
  fun getSettings(username: Username): NotificationSettings
  fun setPushEnabled(username: Username, type: NotificationType, enabled: Boolean): Either<DomainError, Unit>
  fun listSubscriptions(username: Username): List<PushSubscription>
  fun subscribe(username: Username, endpoint: String, p256dh: String, auth: String, deviceLabel: String, language: String): Either<DomainError, Unit>
  fun unsubscribe(username: Username, endpoint: String)

  /** Creates a test notification and pushes it to all devices of the user, regardless of the per-type settings. */
  fun sendTest(username: Username): Either<DomainError, PushResult>
}
