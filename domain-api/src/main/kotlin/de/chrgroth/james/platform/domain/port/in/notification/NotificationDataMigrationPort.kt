package de.chrgroth.james.platform.domain.port.`in`.notification

interface NotificationDataMigrationPort {
  /** Removes notifications stored with fixed texts; they have no params to render the now localized texts from. */
  fun deleteNotificationsWithStoredTexts()
}
