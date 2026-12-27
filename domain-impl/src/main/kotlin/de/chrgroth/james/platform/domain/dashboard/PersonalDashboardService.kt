package de.chrgroth.james.platform.domain.dashboard

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.chrgroth.james.platform.domain.error.DomainError
import de.chrgroth.james.platform.domain.error.PersonalDashboardError
import de.chrgroth.james.platform.domain.model.app.AppData
import de.chrgroth.james.platform.domain.model.app.DataStamp
import de.chrgroth.james.platform.domain.model.app.EntityDefinition
import de.chrgroth.james.platform.domain.model.app.EntityDefinitionId
import de.chrgroth.james.platform.domain.model.app.InstalledAppId
import de.chrgroth.james.platform.domain.model.app.PropertyType
import de.chrgroth.james.platform.domain.model.app.ReportView
import de.chrgroth.james.platform.domain.model.app.StatPanelSpec
import de.chrgroth.james.platform.domain.model.dashboard.CaptureRhythm
import de.chrgroth.james.platform.domain.model.dashboard.CaptureState
import de.chrgroth.james.platform.domain.model.dashboard.CaptureStatus
import de.chrgroth.james.platform.domain.model.dashboard.DashboardApp
import de.chrgroth.james.platform.domain.model.dashboard.DashboardNotice
import de.chrgroth.james.platform.domain.model.dashboard.MyDayView
import de.chrgroth.james.platform.domain.model.dashboard.PersonalDashboard
import de.chrgroth.james.platform.domain.model.dashboard.PinnedStat
import de.chrgroth.james.platform.domain.model.dashboard.PinnedStatView
import de.chrgroth.james.platform.domain.model.dashboard.RegularCapture
import de.chrgroth.james.platform.domain.model.infra.AppTimeZone
import de.chrgroth.james.platform.domain.port.`in`.app.InstalledAppInfo
import de.chrgroth.james.platform.domain.port.`in`.app.ReportPort
import de.chrgroth.james.platform.domain.port.`in`.app.UserAppStorePort
import de.chrgroth.james.platform.domain.port.`in`.dashboard.PersonalDashboardPort
import de.chrgroth.james.platform.domain.port.out.app.AppDataRepositoryPort
import de.chrgroth.james.platform.domain.port.out.dashboard.PersonalDashboardRepositoryPort
import jakarta.enterprise.context.ApplicationScoped
import mu.KLogging
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.UUID

/**
 * The personal dashboard "Mein Tag" (ADR 0030). It reads the user's installations directly - the only place that combines several Apps - with a fixed
 * number of queries: installed Apps (four), the dashboard document, the objects of the regularly captured entities of the last two weeks and the data
 * stamps of the installations whose reports it shows. Report results (pinned stat panels, check notices) come from the report result cache and are
 * only recomputed when an installation's data, version or the day changed.
 */
@ApplicationScoped
class PersonalDashboardService(
  private val dashboardRepository: PersonalDashboardRepositoryPort,
  private val userAppStore: UserAppStorePort,
  private val appDataRepository: AppDataRepositoryPort,
  private val reports: ReportPort,
) : PersonalDashboardPort {

  /** Source of "today"; replaceable in tests. */
  internal var clock: Clock = Clock.system(AppTimeZone.zone)

  override fun dashboard(userId: String): PersonalDashboard = dashboardRepository.findByUserId(userId) ?: PersonalDashboard(userId)

  override fun myDay(userId: String): MyDayView {
    val today = LocalDate.now(clock)
    val dashboard = dashboard(userId)
    val apps = userAppStore.getInstalledApps(userId)
    val appsById = apps.associateBy { it.installedAppId }

    val captures = dashboard.captures.filter { capture -> appsById[capture.installedAppId]?.let { entityOf(it, capture.entityId) } != null }
    val recent = appDataRepository.findCreatedSince(
      captures.map { InstalledAppId(it.installedAppId) }.toSet(),
      captures.map { EntityDefinitionId(it.entityId) }.toSet(),
      today.minusDays(WINDOW_DAYS).atStartOfDay(AppTimeZone.zone).toInstant(),
    ).groupBy { it.installedAppId.value to it.entityType.value }
    val captureStatuses = captures.map { capture ->
      val info = appsById.getValue(capture.installedAppId)
      val entity = entityOf(info, capture.entityId)!!
      status(capture, info, entity, recent[capture.installedAppId to capture.entityId].orEmpty(), today)
    }

    // installations whose reports are needed: pinned panels and reports with checks
    val reportInstallations = (dashboard.pins.map { it.installedAppId } + apps.filter { info -> info.installedVersion.reports.any { it.hasChecks() } }.map { it.installedAppId })
      .filter { it in appsById }.toSet()
    val stamps = appDataRepository.dataStamps(reportInstallations.map { InstalledAppId(it) }.toSet())
    val views = mutableMapOf<Pair<String, String>, ReportView?>()
    fun view(info: InstalledAppInfo, reportId: String): ReportView? = views.getOrPut(info.installedAppId to reportId) {
      reports.cachedReport(info.installedApp, info.installedVersion, reportId, stamps[info.installedApp.id] ?: DataStamp.EMPTY).getOrNull()
    }

    val pins = dashboard.pins.mapNotNull { pin ->
      val info = appsById[pin.installedAppId] ?: return@mapNotNull null
      val report = info.installedVersion.reports.find { it.id.value == pin.reportId } ?: return@mapNotNull null
      val stat = view(info, pin.reportId)?.let { statPanel(it, pin.panelTitle) } ?: return@mapNotNull null
      PinnedStatView(pin, app(info), report.name, stat)
    }
    val notices = apps.flatMap { info ->
      info.installedVersion.reports.filter { it.hasChecks() }.flatMap { report ->
        view(info, report.id.value)?.notices.orEmpty().filter { it.check != null }.map { DashboardNotice(app(info), report.id.value, report.name, it) }
      }
    }.sortedBy { LEVEL_ORDER.indexOf(it.notice.level).let { index -> if (index < 0) LEVEL_ORDER.size else index } }.take(MAX_NOTICES)
    return MyDayView(today, apps, captureStatuses, pins, notices)
  }

  override fun addCapture(userId: String, installedAppId: String, entityId: String, rhythm: CaptureRhythm, timesPerWeek: Int): Either<DomainError, PersonalDashboard> {
    val info = ownedInstallation(userId, installedAppId) ?: return PersonalDashboardError.INSTALLED_APP_NOT_FOUND.left()
    entityOf(info, entityId) ?: return PersonalDashboardError.ENTITY_NOT_FOUND.left()
    val times = validTimes(rhythm, timesPerWeek) ?: return PersonalDashboardError.INVALID_RHYTHM.left()
    val dashboard = dashboard(userId)
    val capture = RegularCapture(UUID.randomUUID().toString(), installedAppId, entityId, rhythm, times, LocalDate.now(clock))
    return save(dashboard.copy(captures = dashboard.captures + capture)).right()
  }

  override fun updateCapture(userId: String, captureId: String, rhythm: CaptureRhythm, timesPerWeek: Int): Either<DomainError, PersonalDashboard> {
    val times = validTimes(rhythm, timesPerWeek) ?: return PersonalDashboardError.INVALID_RHYTHM.left()
    val dashboard = dashboard(userId)
    return save(
      dashboard.copy(
        captures = dashboard.captures.map {
          if (it.id == captureId && (it.rhythm != rhythm || it.timesPerWeek != times)) it.copy(rhythm = rhythm, timesPerWeek = times, since = LocalDate.now(clock)) else it
        },
      ),
    ).right()
  }

  override fun removeCapture(userId: String, captureId: String): PersonalDashboard {
    val dashboard = dashboard(userId)
    return save(dashboard.copy(captures = dashboard.captures.filterNot { it.id == captureId }))
  }

  override fun pin(userId: String, installedAppId: String, reportId: String, panelTitle: String): Either<DomainError, PersonalDashboard> {
    val info = ownedInstallation(userId, installedAppId) ?: return PersonalDashboardError.INSTALLED_APP_NOT_FOUND.left()
    if (info.installedVersion.reports.none { it.id.value == reportId }) return PersonalDashboardError.REPORT_NOT_FOUND.left()
    val dashboard = dashboard(userId)
    if (dashboard.pins.any { it.matches(installedAppId, reportId, panelTitle) }) return dashboard.right()
    return save(dashboard.copy(pins = dashboard.pins + PinnedStat(UUID.randomUUID().toString(), installedAppId, reportId, panelTitle))).right()
  }

  override fun unpin(userId: String, installedAppId: String, reportId: String, panelTitle: String): PersonalDashboard {
    val dashboard = dashboard(userId)
    return save(dashboard.copy(pins = dashboard.pins.filterNot { it.matches(installedAppId, reportId, panelTitle) }))
  }

  override fun removePin(userId: String, pinId: String): PersonalDashboard {
    val dashboard = dashboard(userId)
    return save(dashboard.copy(pins = dashboard.pins.filterNot { it.id == pinId }))
  }

  private fun save(dashboard: PersonalDashboard): PersonalDashboard = dashboard.also { dashboardRepository.save(it) }

  private fun ownedInstallation(userId: String, installedAppId: String): InstalledAppInfo? = userAppStore.getInstalledApp(userId, installedAppId).getOrNull()

  private fun entityOf(info: InstalledAppInfo, entityId: String): EntityDefinition? = info.installedVersion.dataEntities.find { it.id.value == entityId }

  private fun validTimes(rhythm: CaptureRhythm, timesPerWeek: Int): Int? = when (rhythm) {
    CaptureRhythm.TIMES_PER_WEEK -> timesPerWeek.takeIf { it in 1..MAX_TIMES_PER_WEEK }
    else -> 1
  }

  private fun PinnedStat.matches(installedAppId: String, reportId: String, panelTitle: String) =
    this.installedAppId == installedAppId && this.reportId == reportId && this.panelTitle == panelTitle

  private fun app(info: InstalledAppInfo) = DashboardApp(info.installedAppId, info.appName, info.appColor.name, info.appIcon.name)

  /** The day an object counts for: its first top-level date (or date-time) property, otherwise the day it was created. */
  private fun dayOf(entity: EntityDefinition, data: AppData): LocalDate {
    val dateProperty = entity.properties.firstOrNull { it.type == PropertyType.DATE || it.type == PropertyType.DATETIME }
    val raw = dateProperty?.let { data.data[it.id.value] }
    return raw?.takeIf { it.length >= DATE_LENGTH }?.let { runCatching { LocalDate.parse(it.substring(0, DATE_LENGTH)) }.getOrNull() }
      ?: data.createdAt.atZone(AppTimeZone.zone).toLocalDate()
  }

  @Suppress("CyclomaticComplexMethod")
  private fun status(capture: RegularCapture, info: InstalledAppInfo, entity: EntityDefinition, objects: List<AppData>, today: LocalDate): CaptureStatus {
    val days = objects.map { dayOf(entity, it) }
    val latest = objects.maxByOrNull { it.createdAt }
    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val countThisWeek = days.count { !it.isBefore(weekStart) && !it.isAfter(today) }
    val windowStart = maxOf(today.minusDays(MISSING_WINDOW_DAYS), capture.since)
    val missing: LocalDate?
    val currentDone: Boolean
    when (capture.rhythm) {
      CaptureRhythm.DAILY, CaptureRhythm.WEEKDAYS -> {
        val expected = { day: LocalDate -> capture.rhythm == CaptureRhythm.DAILY || day.dayOfWeek.value <= DayOfWeek.FRIDAY.value }
        missing = generateSequence(windowStart) { it.plusDays(1) }.takeWhile { it.isBefore(today) }.firstOrNull { expected(it) && it !in days }
        currentDone = !expected(today) || today in days
      }
      CaptureRhythm.WEEKLY, CaptureRhythm.TIMES_PER_WEEK -> {
        val previousWeek = weekStart.minusWeeks(1)
        val required = if (capture.rhythm == CaptureRhythm.WEEKLY) 1 else capture.timesPerWeek
        missing = previousWeek.takeIf { !it.isBefore(capture.since.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))) && capture.since.isBefore(weekStart) }
          ?.takeIf { start -> days.none { !it.isBefore(start) && it.isBefore(weekStart) } }
        currentDone = countThisWeek >= required
      }
    }
    val state = when {
      missing != null -> CaptureState.MISSING
      currentDone -> CaptureState.DONE
      else -> CaptureState.OPEN
    }
    return CaptureStatus(capture, app(info), entity.name, state, missing, countThisWeek, latest?.createdAt, latest?.id?.value)
  }

  private fun statPanel(view: ReportView, title: String): StatPanelSpec? =
    view.tabs.asSequence().flatMap { it.rows }.flatMap { it.panels }.filterIsInstance<StatPanelSpec>().firstOrNull { it.title == title }

  private fun de.chrgroth.james.platform.domain.model.app.Report.hasChecks(): Boolean = CHECKS_KEY.containsMatchIn(definition)

  companion object : KLogging() {
    private const val WINDOW_DAYS = 15L
    private const val MISSING_WINDOW_DAYS = 13L
    private const val MAX_TIMES_PER_WEEK = 7
    private const val MAX_NOTICES = 8
    private const val DATE_LENGTH = 10
    private val LEVEL_ORDER = listOf("error", "warning", "info")
    private val CHECKS_KEY = Regex("(?m)^checks\\s*:")
  }
}
