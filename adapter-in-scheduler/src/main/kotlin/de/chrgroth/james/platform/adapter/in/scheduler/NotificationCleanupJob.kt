package de.chrgroth.james.platform.adapter.`in`.scheduler

import de.chrgroth.james.platform.domain.port.`in`.notification.NotificationCleanupPort
import de.chrgroth.quarkus.starters.domain.ScheduledSkipPredicate
import io.quarkus.scheduler.Scheduled
import jakarta.enterprise.context.ApplicationScoped

@ApplicationScoped
@Suppress("Unused")
class NotificationCleanupJob(
  private val cleanup: NotificationCleanupPort,
) {

  @Scheduled(cron = "{app.notifications.cleanup.cron}", skipExecutionIf = ScheduledSkipPredicate::class)
  fun run() {
    cleanup.deleteExpired()
  }
}
