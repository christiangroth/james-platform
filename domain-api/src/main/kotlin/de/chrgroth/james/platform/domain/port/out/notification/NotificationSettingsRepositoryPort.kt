package de.chrgroth.james.platform.domain.port.out.notification

import de.chrgroth.james.platform.domain.model.notification.NotificationSettings
import de.chrgroth.james.platform.domain.model.notification.NotificationType
import de.chrgroth.james.platform.domain.model.notification.StoredVapidKeys
import de.chrgroth.james.platform.domain.model.user.UserId

interface NotificationSettingsRepositoryPort {
  fun load(userId: UserId): NotificationSettings
  fun setPushEnabled(userId: UserId, type: NotificationType, enabled: Boolean)
  fun deleteAllOfUser(userId: UserId)

  /** Application-wide VAPID key pair; the private key is encrypted. */
  fun loadVapidKeys(): StoredVapidKeys?
  fun saveVapidKeys(keys: StoredVapidKeys)
}
