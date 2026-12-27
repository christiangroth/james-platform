package de.chrgroth.james.platform.domain.model.dashboard

import de.chrgroth.james.platform.domain.model.app.ReportNotice
import de.chrgroth.james.platform.domain.model.app.StatPanelSpec
import de.chrgroth.james.platform.domain.port.`in`.app.InstalledAppInfo
import java.time.Instant
import java.time.LocalDate

/**
 * The personal dashboard "Mein Tag" of a user (ADR 0030): it belongs to the user, not to an App, and is the only place that reads several of the
 * user's installations at once. Its building blocks address an installation by id; entries whose installation, entity, report or panel is gone are
 * skipped when the dashboard is shown and can be removed when customizing it.
 */
data class PersonalDashboard(
  val userId: String,
  val captures: List<RegularCapture> = emptyList(),
  val pins: List<PinnedStat> = emptyList(),
)

/** "Regelmäßig erfassen": capture [entityId] of installation [installedAppId] in the given [rhythm]. [id] addresses the entry when customizing. */
data class RegularCapture(
  val id: String,
  val installedAppId: String,
  val entityId: String,
  val rhythm: CaptureRhythm,
  /** Expected objects per week for [CaptureRhythm.TIMES_PER_WEEK], ignored otherwise. */
  val timesPerWeek: Int = 1,
  /** Day the entry was added (or its rhythm changed); earlier periods are never reported as missing. */
  val since: LocalDate = LocalDate.EPOCH,
)

enum class CaptureRhythm {
  DAILY,
  WEEKDAYS,
  WEEKLY,
  TIMES_PER_WEEK,
}

/** A stat panel of an App report pinned to the dashboard; the panel is addressed by its title, its value stays computed by the App report. */
data class PinnedStat(
  val id: String,
  val installedAppId: String,
  val reportId: String,
  val panelTitle: String,
)

/** Status of a [RegularCapture] for the current period. */
enum class CaptureState {
  /** The current period is captured. */
  DONE,

  /** The current period is still open, earlier periods are complete. */
  OPEN,

  /** An earlier period of the last two weeks has no object ([CaptureStatus.missingDay]). */
  MISSING,
}

data class DashboardApp(val installedAppId: String, val name: String, val color: String, val icon: String = "GRID")

data class CaptureStatus(
  val capture: RegularCapture,
  val app: DashboardApp,
  val entityName: String,
  val state: CaptureState,
  /** First day (for weekly rhythms the Monday of the week) of the earliest missed period, for [CaptureState.MISSING]. */
  val missingDay: LocalDate? = null,
  /** Objects in the current week, for [CaptureRhythm.TIMES_PER_WEEK]. */
  val countThisWeek: Int = 0,
  val latestAt: Instant? = null,
  val latestDataId: String? = null,
)

data class PinnedStatView(val pin: PinnedStat, val app: DashboardApp, val reportName: String, val stat: StatPanelSpec)

data class DashboardNotice(val app: DashboardApp, val reportId: String, val reportName: String, val notice: ReportNotice)

/** Everything "Mein Tag" shows for [date]; built with a fixed number of queries, report results come from the report result cache. */
data class MyDayView(
  val date: LocalDate,
  /** The user's installed Apps (also for the App tiles of the page), loaded once for the whole view. */
  val apps: List<InstalledAppInfo>,
  val captures: List<CaptureStatus>,
  val pins: List<PinnedStatView>,
  val notices: List<DashboardNotice>,
)
