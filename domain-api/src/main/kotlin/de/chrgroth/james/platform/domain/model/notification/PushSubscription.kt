package de.chrgroth.james.platform.domain.model.notification

import de.chrgroth.james.platform.domain.model.user.UserId
import java.time.Instant

/**
 * A Web Push subscription of one browser / home screen app of a user, as delivered by `PushManager.subscribe()`.
 * [p256dh] and [auth] are the base64url encoded client keys used to encrypt the payload.
 */
data class PushSubscription(
  val endpoint: String,
  val userId: UserId,
  val p256dh: String,
  val auth: String,
  val deviceLabel: String,
  /** Language code of the device's UI when push was enabled; push texts are rendered in it (blank: default language). */
  val language: String,
  val createdAt: Instant,
)

/** VAPID key pair identifying this server against the push services, both base64url encoded (raw EC P-256 format). */
data class VapidKeys(
  val publicKey: String,
  val privateKey: String,
)

/** Persisted form of [VapidKeys]: the private key is encrypted at rest. */
data class StoredVapidKeys(
  val publicKey: String,
  val encryptedPrivateKey: String,
)

data class PushMessage(
  val notificationId: String,
  val title: String,
  val body: String,
  val link: String,
  /** Notifications with the same tag replace each other on the device. */
  val tag: String,
  val unreadCount: Long,
)

enum class PushDeliveryResult {
  DELIVERED,

  /** The push service reports the subscription as expired or unsubscribed; it should be removed. */
  SUBSCRIPTION_GONE,
  FAILED,
}

data class PushResult(
  val devices: Int,
  val delivered: Int,
)
