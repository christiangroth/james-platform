package de.chrgroth.james.platform.domain.port.`in`.notification

import de.chrgroth.james.platform.domain.error.DomainError
import de.chrgroth.james.platform.domain.model.notification.UserNotification
import de.chrgroth.james.platform.domain.model.notification.UserNotificationId
import de.chrgroth.james.platform.domain.model.user.Username
import arrow.core.Either

/** Notification inbox of the logged-in user. */
interface UserNotificationPort {
  fun listRecent(username: Username): List<UserNotification>
  fun countUnread(username: Username): Long
  fun markRead(username: Username, id: UserNotificationId): Either<DomainError, Unit>
  fun markAllRead(username: Username)
}
