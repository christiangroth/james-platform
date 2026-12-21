package de.chrgroth.james.platform.domain.notification

import de.chrgroth.james.platform.domain.port.`in`.notification.NotificationDataMigrationPort
import de.chrgroth.james.platform.domain.port.out.notification.UserNotificationRepositoryPort
import jakarta.enterprise.context.ApplicationScoped
import mu.KLogging

@ApplicationScoped
@Suppress("Unused")
class NotificationDataMigrationService(
  private val notificationRepository: UserNotificationRepositoryPort,
) : NotificationDataMigrationPort {

  override fun deleteNotificationsWithStoredTexts() {
    val deleted = notificationRepository.deleteWithStoredTexts()
    logger.info { "Deleted $deleted notification(s) stored with fixed texts" }
  }

  companion object : KLogging()
}
