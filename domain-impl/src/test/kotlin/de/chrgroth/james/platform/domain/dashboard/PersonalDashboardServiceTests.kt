package de.chrgroth.james.platform.domain.dashboard

import arrow.core.right
import de.chrgroth.james.platform.domain.model.app.AppColor
import de.chrgroth.james.platform.domain.model.app.AppData
import de.chrgroth.james.platform.domain.model.app.AppDataId
import de.chrgroth.james.platform.domain.model.app.AppId
import de.chrgroth.james.platform.domain.model.app.AppVersion
import de.chrgroth.james.platform.domain.model.app.AppVersionId
import de.chrgroth.james.platform.domain.model.app.AppVersionStatus
import de.chrgroth.james.platform.domain.model.app.EntityDefinition
import de.chrgroth.james.platform.domain.model.app.EntityDefinitionId
import de.chrgroth.james.platform.domain.model.app.InstalledApp
import de.chrgroth.james.platform.domain.model.app.InstalledAppId
import de.chrgroth.james.platform.domain.model.app.Property
import de.chrgroth.james.platform.domain.model.app.PropertyId
import de.chrgroth.james.platform.domain.model.app.PropertyType
import de.chrgroth.james.platform.domain.model.app.Report
import de.chrgroth.james.platform.domain.model.app.ReportId
import de.chrgroth.james.platform.domain.model.app.ReportNotice
import de.chrgroth.james.platform.domain.model.app.ReportView
import de.chrgroth.james.platform.domain.model.app.ReportViewRow
import de.chrgroth.james.platform.domain.model.app.ReportViewTab
import de.chrgroth.james.platform.domain.model.app.StatPanelSpec
import de.chrgroth.james.platform.domain.model.app.VersionNumber
import de.chrgroth.james.platform.domain.model.dashboard.CaptureRhythm
import de.chrgroth.james.platform.domain.model.dashboard.CaptureState
import de.chrgroth.james.platform.domain.model.dashboard.PersonalDashboard
import de.chrgroth.james.platform.domain.model.dashboard.PinnedStat
import de.chrgroth.james.platform.domain.model.dashboard.RegularCapture
import de.chrgroth.james.platform.domain.model.infra.AppTimeZone
import de.chrgroth.james.platform.domain.port.`in`.app.InstalledAppInfo
import de.chrgroth.james.platform.domain.port.`in`.app.ReportPort
import de.chrgroth.james.platform.domain.port.`in`.app.UserAppStorePort
import de.chrgroth.james.platform.domain.port.out.app.AppDataRepositoryPort
import de.chrgroth.james.platform.domain.port.out.dashboard.PersonalDashboardRepositoryPort
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

class PersonalDashboardServiceTests {

  private val dashboards: PersonalDashboardRepositoryPort = mockk(relaxed = true)
  private val store: UserAppStorePort = mockk()
  private val appData: AppDataRepositoryPort = mockk()
  private val reports: ReportPort = mockk()
  // Wednesday 2026-12-23
  private val today = LocalDate.of(2026, 12, 23)
  private val service = PersonalDashboardService(dashboards, store, appData, reports).apply {
    clock = Clock.fixed(today.atTime(12, 0).atZone(AppTimeZone.zone).toInstant(), ZoneOffset.UTC)
  }

  private val datum = Property(PropertyId("p-datum"), "datum", PropertyType.DATE)
  private val entity = EntityDefinition(EntityDefinitionId("e-1"), "Arbeitszeit", properties = listOf(datum))
  private val checkReport = Report(ReportId("r-1"), "Arbeitszeiten", "checks:\n  luecken: { gap: q, every: TAG }\n")
  private val plainReport = Report(ReportId("r-2"), "Saldo", "tabs: []\n")
  private val installedApp = InstalledApp(InstalledAppId("i-1"), "user", AppId("a-1"), VersionNumber("1.0.0"), today.atStartOfDay(AppTimeZone.zone).toInstant())
  private val version = AppVersion(AppVersionId("v-1"), AppId("a-1"), VersionNumber("1.0.0"), null, listOf(entity), listOf(checkReport, plainReport), AppVersionStatus.PUBLISHED, installedApp.installedAt)
  private val info = InstalledAppInfo(installedApp, "i-1", "Arbeit", true, version, version, AppColor.BLUE)

  private fun capture(rhythm: CaptureRhythm, since: LocalDate, times: Int = 1) = RegularCapture("c-1", "i-1", "e-1", rhythm, times, since)

  private fun entry(id: String, day: LocalDate) = AppData(
    AppDataId(id), "user", InstalledAppId("i-1"), VersionNumber("1.0.0"), VersionNumber("1.0.0"), EntityDefinitionId("e-1"), 1,
    day.atTime(20, 0).atZone(AppTimeZone.zone).toInstant(), day.atTime(20, 0).atZone(AppTimeZone.zone).toInstant(), mapOf("p-datum" to day.toString()),
  )

  private fun given(dashboard: PersonalDashboard, entries: List<AppData>) {
    every { dashboards.findByUserId("user") } returns dashboard
    every { store.getInstalledApps("user") } returns listOf(info)
    every { appData.findCreatedSince(any(), any(), any()) } returns entries
    every { appData.dataStamps(any()) } returns emptyMap()
    every { reports.cachedReport(installedApp, version, any(), any()) } answers {
      val reportId = thirdArg<String>()
      ReportView(
        reportId, "x",
        listOf(ReportViewTab("t", listOf(ReportViewRow(listOf(StatPanelSpec("Saldo", 4.25, "+4:15")))))),
        notices = if (reportId == "r-1") listOf(ReportNotice("warning", "luecken", null, "Arbeitszeit für Di, 22.12. fehlt")) else emptyList(),
      ).right()
    }
  }

  @Test
  fun `a daily capture is done today and reports the earliest missed day since it was added`() {
    given(PersonalDashboard("user", captures = listOf(capture(CaptureRhythm.DAILY, today.minusDays(3)))), listOf(entry("d-1", today), entry("d-2", today.minusDays(1))))

    val status = service.myDay("user").captures.single()

    assertThat(status.state).isEqualTo(CaptureState.MISSING)
    assertThat(status.missingDay).isEqualTo(today.minusDays(3))
    assertThat(status.latestDataId).isEqualTo("d-1")
  }

  @Test
  fun `weekdays skip the weekend and an open today is no miss`() {
    // Saturday and Sunday before have no entries, Monday and Tuesday have
    val since = LocalDate.of(2026, 12, 19)
    given(PersonalDashboard("user", captures = listOf(capture(CaptureRhythm.WEEKDAYS, since))), listOf(entry("d-1", today.minusDays(1)), entry("d-2", today.minusDays(2))))

    val status = service.myDay("user").captures.single()

    assertThat(status.state).isEqualTo(CaptureState.OPEN)
    assertThat(status.missingDay).isNull()
  }

  @Test
  fun `times per week counts the objects of the current week`() {
    given(PersonalDashboard("user", captures = listOf(capture(CaptureRhythm.TIMES_PER_WEEK, today, times = 3))), listOf(entry("d-1", today), entry("d-2", today.minusDays(1))))

    val status = service.myDay("user").captures.single()

    assertThat(status.state).isEqualTo(CaptureState.OPEN)
    assertThat(status.countThisWeek).isEqualTo(2)
  }

  @Test
  fun `pinned stat panels and check notices come from the cached reports, only reports with checks are asked for notices`() {
    given(PersonalDashboard("user", pins = listOf(PinnedStat("p-1", "i-1", "r-2", "Saldo"), PinnedStat("p-2", "i-1", "r-2", "Gone"))), emptyList())

    val view = service.myDay("user")

    assertThat(view.pins.map { it.stat.text }).containsExactly("+4:15")
    assertThat(view.notices.map { it.notice.message }).containsExactly("Arbeitszeit für Di, 22.12. fehlt")
    verify(exactly = 1) { reports.cachedReport(installedApp, version, "r-1", any()) }
    verify(exactly = 1) { reports.cachedReport(installedApp, version, "r-2", any()) }
  }

  @Test
  fun `captures and pins of other users installations are rejected`() {
    every { store.getInstalledApp("user", "i-x") } returns de.chrgroth.james.platform.domain.error.UserAppStoreError.INSTALLED_APP_NOT_FOUND.let { arrow.core.Either.Left(it) }

    assertThat(service.addCapture("user", "i-x", "e-1", CaptureRhythm.DAILY, 1).isLeft()).isTrue()
    assertThat(service.pin("user", "i-x", "r-1", "Saldo").isLeft()).isTrue()
  }
}
