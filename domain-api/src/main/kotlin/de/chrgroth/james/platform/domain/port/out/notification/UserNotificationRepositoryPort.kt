package de.chrgroth.james.platform.domain.port.out.notification

import de.chrgroth.james.platform.domain.model.notification.UserNotification
import de.chrgroth.james.platform.domain.model.notification.UserNotificationId
import de.chrgroth.james.platform.domain.model.user.UserId
import java.time.Instant

interface UserNotificationRepositoryPort {
  fun insert(notification: UserNotification)
  fun findRecent(userId: UserId, limit: Int): List<UserNotification>
  fun countUnread(userId: UserId): Long
  fun markRead(userId: UserId, id: UserNotificationId): Boolean
  fun markAllRead(userId: UserId)
  /** Deletes notifications created before [threshold], only read ones if [readOnly]; returns the number of deleted notifications. */
  fun deleteCreatedBefore(threshold: Instant, readOnly: Boolean): Long
  fun deleteAllOfUser(userId: UserId)

  /** Deletes notifications stored with fixed texts (`title` field) before texts were localized; returns the number deleted. */
  fun deleteWithStoredTexts(): Long
}
