package de.chrgroth.james.platform.domain.port.`in`.notification

/** Housekeeping of the notification inbox, triggered by a scheduled job. */
interface NotificationCleanupPort {
  /** Deletes read notifications older than 7 days and unread notifications older than 90 days. */
  fun deleteExpired()
}
