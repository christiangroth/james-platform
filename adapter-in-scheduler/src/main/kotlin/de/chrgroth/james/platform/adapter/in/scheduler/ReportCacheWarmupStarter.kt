package de.chrgroth.james.platform.adapter.`in`.scheduler

import de.chrgroth.james.platform.domain.port.`in`.app.ReportCacheWarmupPort
import io.quarkus.runtime.StartupEvent
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.event.Observes

/** Starts the report cache warmup once the application is up; the warmup itself runs in the background and does not delay the start. */
@ApplicationScoped
@Suppress("Unused")
class ReportCacheWarmupStarter(
  private val reportCacheWarmup: ReportCacheWarmupPort,
) {

  fun onStartup(@Observes event: StartupEvent) {
    reportCacheWarmup.startWarmup()
  }
}
