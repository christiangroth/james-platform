package de.chrgroth.james.platform.domain.report

import arrow.core.right
import de.chrgroth.james.platform.domain.model.app.AppId
import de.chrgroth.james.platform.domain.model.app.AppVersion
import de.chrgroth.james.platform.domain.model.app.AppVersionId
import de.chrgroth.james.platform.domain.model.app.AppVersionStatus
import de.chrgroth.james.platform.domain.model.app.DataStamp
import de.chrgroth.james.platform.domain.model.app.InstalledApp
import de.chrgroth.james.platform.domain.model.app.InstalledAppId
import de.chrgroth.james.platform.domain.model.app.Report
import de.chrgroth.james.platform.domain.model.app.ReportId
import de.chrgroth.james.platform.domain.model.app.ReportView
import de.chrgroth.james.platform.domain.model.app.VersionNumber
import de.chrgroth.james.platform.domain.port.`in`.app.ReportPort
import de.chrgroth.james.platform.domain.port.out.app.AppDataRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.AppVersionHeader
import de.chrgroth.james.platform.domain.port.out.app.AppVersionRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.InstalledAppRepositoryPort
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.Executor

class ReportCacheWarmerTests {

  private val installedAppRepository: InstalledAppRepositoryPort = mockk()
  private val appVersionRepository: AppVersionRepositoryPort = mockk()
  private val appDataRepository: AppDataRepositoryPort = mockk()
  private val reports: ReportPort = mockk()
  private val meterRegistry = SimpleMeterRegistry()

  private val delayed = mutableListOf<Pair<Duration, Runnable>>()

  private fun warmer(enabled: Boolean = true) = ReportCacheWarmer(installedAppRepository, appVersionRepository, appDataRepository, reports, meterRegistry, enabled).apply {
    workers = Executor { it.run() }
    delayer = ReportCacheWarmer.Delayer { delay, task -> delayed += delay to task }
    clock = Clock.fixed(Instant.parse("2026-06-15T22:00:00Z"), ZoneOffset.UTC)
  }

  private fun installation(id: String, app: String, isTest: Boolean = false) =
    InstalledApp(InstalledAppId(id), "alice", AppId(app), VersionNumber("1.0.0"), Instant.EPOCH, isTest = isTest)

  private fun version(id: String, app: String, vararg reportIds: String) = AppVersion(
    id = AppVersionId(id),
    appId = AppId(app),
    versionNumber = VersionNumber("1.0.0"),
    releaseNotes = "x",
    entityDefinitions = emptyList(),
    reports = reportIds.map { Report(ReportId(it), it, "") },
    status = AppVersionStatus.PUBLISHED,
    createdAt = Instant.EPOCH,
  )

  private fun header(version: AppVersion) = AppVersionHeader(version.id, version.appId, version.versionNumber, version.status, version.createdAt)

  private val view: ReportView = mockk()

  @Test
  fun `startup warmup loads installations, versions and data stamps in batches and isolates failing reports`() {
    val a = installation("inst-a", "app-a")
    val b = installation("inst-b", "app-b")
    val versionA = version("ver-a", "app-a", "r-1", "r-2")
    val versionB = version("ver-b", "app-b", "r-3")
    every { installedAppRepository.findAllNonTest() } returns listOf(a, b)
    every { appVersionRepository.findHeadersByAppIds(any()) } returns listOf(header(versionA), header(versionB))
    every { appVersionRepository.findAllByIds(any()) } returns listOf(versionA, versionB)
    every { appDataRepository.dataStamps(any()) } returns mapOf(a.id to DataStamp(3, null))
    every { reports.cachedReport(any(), any(), any(), any()) } returns view.right()
    every { reports.cachedReport(a, versionA, "r-2", any()) } throws IllegalStateException("boom")

    warmer().startWarmup()

    verify(exactly = 1) { installedAppRepository.findAllNonTest() }
    verify(exactly = 1) { appVersionRepository.findHeadersByAppIds(setOf(AppId("app-a"), AppId("app-b"))) }
    verify(exactly = 1) { appVersionRepository.findAllByIds(setOf(AppVersionId("ver-a"), AppVersionId("ver-b"))) }
    verify(exactly = 1) { appDataRepository.dataStamps(setOf(a.id, b.id)) }
    verify { reports.cachedReport(a, versionA, "r-1", DataStamp(3, null)) }
    verify { reports.cachedReport(b, versionB, "r-3", DataStamp.EMPTY) }
    assertThat(meterRegistry.counter("report.cache.warmup", "outcome", "computed").count()).isEqualTo(2.0)
    assertThat(meterRegistry.counter("report.cache.warmup", "outcome", "failed").count()).isEqualTo(1.0)
    // the next run is scheduled for one minute after the coming midnight
    assertThat(delayed.single().first).isEqualTo(Duration.ofHours(2).plusMinutes(1))
  }

  @Test
  fun `refreshes of one installation within the debounce window are merged into one run`() {
    val a = installation("inst-a", "app-a")
    val versionA = version("ver-a", "app-a", "r-1")
    every { installedAppRepository.findById(a.id) } returns a
    every { appVersionRepository.findByAppIdAndVersionNumber(AppId("app-a"), VersionNumber("1.0.0")) } returns versionA
    every { appDataRepository.dataStamps(setOf(a.id)) } returns mapOf(a.id to DataStamp(5, null))
    every { reports.cachedReport(any(), any(), any(), any()) } returns view.right()
    val warmer = warmer()

    repeat(3) { warmer.scheduleRefresh(a.id) }
    assertThat(delayed).hasSize(1)
    verify(exactly = 0) { reports.cachedReport(any(), any(), any(), any()) }

    delayed.removeAt(0).second.run()
    verify(exactly = 1) { reports.cachedReport(a, versionA, "r-1", DataStamp(5, null)) }

    // a change after the run starts a new window
    warmer.scheduleRefresh(a.id)
    assertThat(delayed).hasSize(1)
  }

  @Test
  fun `refresh skips test installations and does nothing when disabled`() {
    val test = installation("inst-t", "app-a", isTest = true)
    every { installedAppRepository.findById(test.id) } returns test

    warmer().apply { scheduleRefresh(test.id) }
    delayed.removeAt(0).second.run()
    verify(exactly = 0) { reports.cachedReport(any(), any(), any(), any()) }

    warmer(enabled = false).apply {
      scheduleRefresh(test.id)
      startWarmup()
    }
    assertThat(delayed).isEmpty()
    verify(exactly = 0) { installedAppRepository.findAllNonTest() }
  }
}
