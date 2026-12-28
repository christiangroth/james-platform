package de.chrgroth.james.platform.domain.report

import de.chrgroth.james.platform.domain.app.resolveInstalledAppVersion
import de.chrgroth.james.platform.domain.model.app.AppVersion
import de.chrgroth.james.platform.domain.model.app.DataStamp
import de.chrgroth.james.platform.domain.model.app.InstalledApp
import de.chrgroth.james.platform.domain.model.app.InstalledAppId
import de.chrgroth.james.platform.domain.model.infra.AppTimeZone
import de.chrgroth.james.platform.domain.port.`in`.app.ReportCacheWarmupPort
import de.chrgroth.james.platform.domain.port.`in`.app.ReportPort
import de.chrgroth.james.platform.domain.port.out.app.AppDataRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.AppVersionRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.InstalledAppRepositoryPort
import io.micrometer.core.instrument.MeterRegistry
import jakarta.annotation.PreDestroy
import jakarta.enterprise.context.ApplicationScoped
import mu.KLogging
import org.eclipse.microprofile.config.inject.ConfigProperty
import java.time.Clock
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.ThreadFactory
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Fills the report result cache in the background (see arc42 "Reports"): all installations at startup and shortly after midnight (the cache
 * fingerprint contains the day), and one installation a few seconds after its data, configuration or version changed. Report errors are only logged.
 */
@ApplicationScoped
class ReportCacheWarmer(
  private val installedAppRepository: InstalledAppRepositoryPort,
  private val appVersionRepository: AppVersionRepositoryPort,
  private val appDataRepository: AppDataRepositoryPort,
  private val reports: ReportPort,
  meterRegistry: MeterRegistry,
  @param:ConfigProperty(name = "app.reports.cache-warmup.enabled", defaultValue = "true")
  private val enabled: Boolean,
) : ReportCacheWarmupPort {

  /** Delays a task; replaceable in tests. */
  internal fun interface Delayer {
    fun schedule(delay: Duration, task: Runnable)
  }

  private val pool = ScheduledThreadPoolExecutor(PARALLELISM, daemonThreads()).apply { removeOnCancelPolicy = true }

  /** Runs the report computations with bounded parallelism; replaceable in tests. */
  internal var workers: Executor = pool
  internal var delayer: Delayer = Delayer { delay, task -> pool.schedule(task, delay.toMillis(), TimeUnit.MILLISECONDS) }
  internal var clock: Clock = Clock.system(AppTimeZone.zone)
  internal var refreshDelay: Duration = REFRESH_DELAY

  private val pendingRefreshes = ConcurrentHashMap.newKeySet<InstalledAppId>()
  private val dailyScheduled = AtomicBoolean(false)
  private val warmedCounter = meterRegistry.counter("report.cache.warmup", "outcome", "computed")
  private val failedCounter = meterRegistry.counter("report.cache.warmup", "outcome", "failed")

  override fun startWarmup() {
    if (!enabled) {
      logger.info { "Report cache warmup disabled" }
      return
    }
    workers.execute { warmAll("startup") }
  }

  override fun scheduleRefresh(installedAppId: InstalledAppId) {
    if (!enabled || !pendingRefreshes.add(installedAppId)) return
    delayer.schedule(refreshDelay) {
      pendingRefreshes.remove(installedAppId)
      refresh(installedAppId)
    }
  }

  /** Warms all non-test installations with a fixed number of batch queries, then re-schedules itself for shortly after the next midnight. */
  internal fun warmAll(trigger: String): CompletableFuture<Void> {
    val started = System.nanoTime()
    val jobs = runCatching { collectJobs() }.getOrElse {
      logger.error(it) { "Report cache warmup ($trigger) failed to load installations" }
      emptyList()
    }
    val failed = AtomicInteger()
    val futures = jobs.map { job -> CompletableFuture.runAsync({ if (!compute(job)) failed.incrementAndGet() }, workers) }
    return CompletableFuture.allOf(*futures.toTypedArray()).whenComplete { _, _ ->
      val millis = Duration.ofNanos(System.nanoTime() - started).toMillis()
      logger.info { "Report cache warmup ($trigger): ${jobs.size - failed.get()} of ${jobs.size} report(s) computed in $millis ms" }
      scheduleNextDailyWarmup()
    }
  }

  private fun scheduleNextDailyWarmup() {
    val now = ZonedDateTime.now(clock)
    val next = now.toLocalDate().plusDays(1).atStartOfDay(now.zone).plus(DAILY_OFFSET)
    if (dailyScheduled.compareAndSet(false, true)) {
      delayer.schedule(Duration.between(now, next)) {
        dailyScheduled.set(false)
        warmAll("daily")
      }
    }
  }

  private data class Job(val installedApp: InstalledApp, val version: AppVersion, val reportId: String, val stamp: DataStamp)

  private fun collectJobs(): List<Job> {
    val installations = installedAppRepository.findAllNonTest()
    if (installations.isEmpty()) return emptyList()
    val headers = appVersionRepository.findHeadersByAppIds(installations.map { it.appId }.toSet())
    val versionIdByNumber = headers.filter { it.versionNumber != null }.associate { (it.appId to it.versionNumber) to it.id }
    val versionIdOf = installations.associate { it.id to (it.installedVersionId ?: versionIdByNumber[it.appId to it.installedVersionNumber]) }
    val versions = appVersionRepository.findAllByIds(versionIdOf.values.filterNotNull().toSet()).associateBy { it.id }
    val withReports = installations.mapNotNull { app -> versionIdOf[app.id]?.let { versions[it] }?.takeIf { it.reports.isNotEmpty() }?.let { app to it } }
    if (withReports.isEmpty()) return emptyList()
    val stamps = appDataRepository.dataStamps(withReports.map { it.first.id }.toSet())
    return withReports.flatMap { (app, version) -> version.reports.map { Job(app, version, it.id.value, stamps[app.id] ?: DataStamp.EMPTY) } }
  }

  private fun refresh(installedAppId: InstalledAppId) {
    val started = System.nanoTime()
    val jobs = runCatching {
      val installedApp = installedAppRepository.findById(installedAppId)?.takeUnless { it.isTest } ?: return
      val version = resolveInstalledAppVersion(installedApp, appVersionRepository) ?: return
      if (version.reports.isEmpty()) return
      val stamp = appDataRepository.dataStamps(setOf(installedAppId))[installedAppId] ?: DataStamp.EMPTY
      version.reports.map { Job(installedApp, version, it.id.value, stamp) }
    }.getOrElse {
      logger.error(it) { "Report cache refresh of installation ${installedAppId.value} failed" }
      return
    }
    val computed = jobs.count { compute(it) }
    logger.debug { "Report cache refresh of installation ${installedAppId.value}: $computed of ${jobs.size} report(s) in ${Duration.ofNanos(System.nanoTime() - started).toMillis()} ms" }
  }

  private fun compute(job: Job): Boolean {
    val ok = runCatching { reports.cachedReport(job.installedApp, job.version, job.reportId, job.stamp).isRight() }.getOrElse {
      logger.warn(it) { "Report cache warmup of report ${job.reportId} in installation ${job.installedApp.id.value} failed" }
      false
    }
    (if (ok) warmedCounter else failedCounter).increment()
    return ok
  }

  @PreDestroy
  fun shutdown() {
    pool.shutdownNow()
  }

  companion object : KLogging() {
    private const val PARALLELISM = 2
    private val REFRESH_DELAY: Duration = Duration.ofSeconds(5)
    private val DAILY_OFFSET: Duration = Duration.ofMinutes(1)

    private fun daemonThreads(): ThreadFactory {
      val counter = AtomicInteger()
      return ThreadFactory { runnable -> Thread(runnable, "report-cache-warmup-${counter.incrementAndGet()}").apply { isDaemon = true } }
    }
  }
}
