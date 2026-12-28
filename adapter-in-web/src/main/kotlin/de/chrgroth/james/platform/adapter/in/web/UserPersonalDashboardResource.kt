package de.chrgroth.james.platform.adapter.`in`.web

import de.chrgroth.james.platform.domain.model.app.StatPanelSpec
import de.chrgroth.james.platform.domain.model.dashboard.CaptureRhythm
import de.chrgroth.james.platform.domain.model.dashboard.CaptureState
import de.chrgroth.james.platform.domain.model.dashboard.MyDayView
import de.chrgroth.james.platform.domain.model.infra.AppTimeZone
import de.chrgroth.james.platform.domain.port.`in`.app.UserAppStorePort
import de.chrgroth.james.platform.domain.port.`in`.dashboard.PersonalDashboardPort
import io.quarkus.security.Authenticated
import io.quarkus.security.identity.SecurityIdentity
import jakarta.enterprise.context.ApplicationScoped
import jakarta.ws.rs.Consumes
import jakarta.ws.rs.FormParam
import jakarta.ws.rs.GET
import jakarta.ws.rs.POST
import jakarta.ws.rs.Path
import jakarta.ws.rs.PathParam
import jakarta.ws.rs.Produces
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import java.net.URI
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One "Regelmäßig erfassen" row of "Mein Tag": state `DONE`, `OPEN` or `MISSING`, [dayLabel] the missed day, [latestLabel] the latest entry. */
data class TodayCaptureRow(
  val id: String,
  val installedAppId: String,
  val entityId: String,
  val appName: String,
  val color: String,
  val icon: String,
  val entityName: String,
  val state: String,
  val rhythm: String,
  val times: Int,
  val countThisWeek: Int,
  val dayLabel: String,
  val latestLabel: String,
  val latestDataId: String,
)

data class TodayPinRow(
  val id: String,
  val title: String,
  val text: String,
  val detail: String,
  val trend: String,
  val goal: Boolean,
  val source: String,
  val color: String,
  val reportUrl: String,
  val icon: String = "GRID",
)

data class TodayNoticeRow(val level: String, val message: String, val source: String, val color: String, val reportUrl: String)

/** An entity of an installed App the user can add to "Regelmäßig erfassen". */
data class CaptureOption(val installedAppId: String, val entityId: String, val label: String)

data class TodayView(
  val done: Int,
  val captures: List<TodayCaptureRow>,
  val pins: List<TodayPinRow>,
  val notices: List<TodayNoticeRow>,
) {
  /** Share of the regular captures already done today, 0..100, drawn as the progress ring of the summary. */
  val donePercent: Int get() = if (captures.isEmpty()) 0 else (done * 100 / captures.size).coerceIn(0, 100)
}

/**
 * "Mein Tag", the user's personal dashboard (ADR 0030): the start page and its customizing page. The page reads everything through
 * [PersonalDashboardPort.myDay] (fixed number of queries, report results cached); customizing uses plain form posts.
 */
@Path("/ui")
@ApplicationScoped
@Authenticated
@BlockAdminAccess
@Suppress("Unused")
class UserPersonalDashboardResource(
  private val securityIdentity: SecurityIdentity,
  private val personalDashboard: PersonalDashboardPort,
  private val userAppStore: UserAppStorePort,
  private val templateGlobals: AppTemplateGlobals,
  private val navLabels: NavLabels,
  private val httpResponseMetrics: HttpResponseMetrics,
) {

  @GET
  @Path("/user/dashboard")
  @Produces(MediaType.TEXT_HTML)
  fun myDay(): Response = httpResponseMetrics.timed("page.dashboard.user") {
    val userId = securityIdentity.principal.name
    val view = personalDashboard.myDay(userId)
    Response.ok(UserTemplates.dashboard(userId, view.apps, todayView(view, templateGlobals.currentLanguage().locale))).build()
  }

  @GET
  @Path("/user/dashboard/customize")
  @Produces(MediaType.TEXT_HTML)
  fun customize(): Response = httpResponseMetrics.timed("page.dashboard.customize") {
    val userId = securityIdentity.principal.name
    val dashboard = personalDashboard.dashboard(userId)
    val apps = userAppStore.getInstalledApps(userId)
    val appsById = apps.associateBy { it.installedAppId }
    val captures = dashboard.captures.mapNotNull { capture ->
      val info = appsById[capture.installedAppId] ?: return@mapNotNull null
      val entity = info.installedVersion.dataEntities.find { it.id.value == capture.entityId } ?: return@mapNotNull null
      TodayCaptureRow(capture.id, info.installedAppId, entity.id.value, info.appName, info.appColor.name, info.appIcon.name, entity.name, "", rhythmValue(capture.rhythm, capture.timesPerWeek),
        capture.timesPerWeek, 0, "", "", "")
    }
    val pins = dashboard.pins.mapNotNull { pin ->
      val info = appsById[pin.installedAppId] ?: return@mapNotNull null
      val report = info.installedVersion.reports.find { it.id.value == pin.reportId } ?: return@mapNotNull null
      TodayPinRow(pin.id, pin.panelTitle, "", "", "", false, "${info.appName} · ${report.name}", info.appColor.name, reportUrl(info.installedAppId, pin.reportId), info.appIcon.name)
    }
    val options = apps.flatMap { info -> info.installedVersion.dataEntities.map { CaptureOption(info.installedAppId, it.id.value, "${info.appName} · ${it.name}") } }
    Response.ok(UserTemplates.`dashboard-customize`(captures, pins, options).data("nav", UserNav.toHome(navLabels.ui().uiNavHome()))).build()
  }

  @POST
  @Path("/user/dashboard/captures")
  @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
  fun addCapture(@FormParam("entity") entity: String?, @FormParam("rhythm") rhythm: String?): Response =
    httpResponseMetrics.timed("rest.dashboard.capture-add") {
      val (installedAppId, entityId) = entity.orEmpty().split("|").let { (it.getOrNull(0) ?: "") to (it.getOrNull(1) ?: "") }
      val (parsedRhythm, times) = parseRhythm(rhythm)
      personalDashboard.addCapture(securityIdentity.principal.name, installedAppId, entityId, parsedRhythm, times)
      backToCustomize()
    }

  @POST
  @Path("/user/dashboard/captures/{captureId}")
  @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
  fun updateCapture(@PathParam("captureId") captureId: String, @FormParam("rhythm") rhythm: String?): Response =
    httpResponseMetrics.timed("rest.dashboard.capture-update") {
      val (parsedRhythm, times) = parseRhythm(rhythm)
      personalDashboard.updateCapture(securityIdentity.principal.name, captureId, parsedRhythm, times)
      backToCustomize()
    }

  @POST
  @Path("/user/dashboard/captures/{captureId}/delete")
  fun removeCapture(@PathParam("captureId") captureId: String): Response = httpResponseMetrics.timed("rest.dashboard.capture-remove") {
    personalDashboard.removeCapture(securityIdentity.principal.name, captureId)
    backToCustomize()
  }

  @POST
  @Path("/user/dashboard/pins/{pinId}/delete")
  fun removePin(@PathParam("pinId") pinId: String): Response = httpResponseMetrics.timed("rest.dashboard.pin-remove") {
    personalDashboard.removePin(securityIdentity.principal.name, pinId)
    backToCustomize()
  }

  /** Pins or unpins a stat panel of a report (the report page's pin button); answers `{"pinned": true|false}`. */
  @POST
  @Path("/user/dashboard/pins")
  @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
  @Produces(MediaType.APPLICATION_JSON)
  fun togglePin(
    @FormParam("installedAppId") installedAppId: String?,
    @FormParam("reportId") reportId: String?,
    @FormParam("panelTitle") panelTitle: String?,
    @FormParam("pinned") pinned: Boolean?,
  ): Response = httpResponseMetrics.timed("rest.dashboard.pin-toggle") {
    val userId = securityIdentity.principal.name
    if (pinned == true) {
      personalDashboard.pin(userId, installedAppId.orEmpty(), reportId.orEmpty(), panelTitle.orEmpty()).fold(
        { Response.ok("""{"pinned":false}""").build() },
        { Response.ok("""{"pinned":true}""").build() },
      )
    } else {
      personalDashboard.unpin(userId, installedAppId.orEmpty(), reportId.orEmpty(), panelTitle.orEmpty())
      Response.ok("""{"pinned":false}""").build()
    }
  }

  private fun backToCustomize(): Response = Response.seeOther(URI.create("/ui/user/dashboard/customize")).build()

  private fun reportUrl(installedAppId: String, reportId: String) = "/ui/user/apps/$installedAppId/reports/$reportId"

  private fun todayView(view: MyDayView, locale: Locale): TodayView {
    val dayFormat = DateTimeFormatter.ofPattern("EEE, dd.MM.", locale)
    val timeFormat = DateTimeFormatter.ofPattern("HH:mm", locale)
    fun latestLabel(at: Instant?): String = at?.atZone(AppTimeZone.zone)?.let { zoned ->
      if (zoned.toLocalDate() == view.date) zoned.format(timeFormat) else zoned.format(dayFormat)
    }.orEmpty()
    val captures = view.captures.map { status ->
      TodayCaptureRow(
        id = status.capture.id,
        installedAppId = status.capture.installedAppId,
        entityId = status.capture.entityId,
        appName = status.app.name,
        color = status.app.color,
        icon = status.app.icon,
        entityName = status.entityName,
        state = status.state.name,
        rhythm = status.capture.rhythm.name,
        times = status.capture.timesPerWeek,
        countThisWeek = status.countThisWeek,
        dayLabel = status.missingDay?.format(dayFormat).orEmpty(),
        latestLabel = latestLabel(status.latestAt),
        latestDataId = status.latestDataId.orEmpty(),
      )
    }
    val pins = view.pins.map { pin ->
      TodayPinRow(pin.pin.id, pin.pin.panelTitle, pin.stat.text, statDetail(pin.stat), pin.stat.comparison?.trend.orEmpty(), pin.stat.comparison == null && pin.stat.goal != null, "${pin.app.name} · ${pin.reportName}", pin.app.color,
        reportUrl(pin.app.installedAppId, pin.pin.reportId), pin.app.icon)
    }
    val notices = view.notices.map {
      TodayNoticeRow(it.notice.level, it.notice.message, "${it.app.name} · ${it.reportName}", it.app.color, reportUrl(it.app.installedAppId, it.reportId))
    }
    return TodayView(view.captures.count { it.state == CaptureState.DONE }, captures, pins, notices)
  }

  private fun statDetail(stat: StatPanelSpec): String =
    stat.comparison?.let { listOfNotNull(it.deltaText, it.percentText?.let { percent -> "($percent)" }).joinToString(" ") }
      ?: stat.goal?.let { listOfNotNull(it.text, it.percentText?.let { percent -> "($percent)" }).joinToString(" ") }
      ?: ""

  companion object {
    private const val TIMES_PREFIX = "TIMES_"

    fun rhythmValue(rhythm: CaptureRhythm, times: Int): String = if (rhythm == CaptureRhythm.TIMES_PER_WEEK) "$TIMES_PREFIX$times" else rhythm.name

    fun parseRhythm(value: String?): Pair<CaptureRhythm, Int> = when {
      value == null -> CaptureRhythm.DAILY to 1
      value.startsWith(TIMES_PREFIX) -> CaptureRhythm.TIMES_PER_WEEK to (value.removePrefix(TIMES_PREFIX).toIntOrNull() ?: 0)
      else -> (CaptureRhythm.entries.find { it.name == value } ?: CaptureRhythm.DAILY) to 1
    }
  }
}
