package de.chrgroth.james.platform.adapter.`in`.web

import com.fasterxml.jackson.databind.ObjectMapper
import de.chrgroth.james.platform.domain.model.app.AppColor
import de.chrgroth.james.platform.domain.model.app.AppIcon
import de.chrgroth.james.platform.domain.port.`in`.app.UserAppStorePort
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

/**
 * Pages of the light user layout (shell.html) that have no older counterpart: the reports overview (reports of all installed Apps, grouped by
 * App), the "more" page (account, technical entry, display; also reachable for admins), the options of the capture picker ("+" in the
 * navigation) and the user's own color and icon of an
 * installed App.
 */
@Path("/ui")
@ApplicationScoped
@Authenticated
@Suppress("Unused")
class UserShellResource(
  private val securityIdentity: SecurityIdentity,
  private val userAppStore: UserAppStorePort,
  private val httpResponseMetrics: HttpResponseMetrics,
) {

  @GET
  @BlockAdminAccess
  @Path("/user/reports")
  @Produces(MediaType.TEXT_HTML)
  fun reports(): Response = httpResponseMetrics.timed("page.user-shell.reports") {
    val apps = userAppStore.getInstalledApps(securityIdentity.principal.name).filter { it.installedVersion.reports.isNotEmpty() }
    Response.ok(UserTemplates.reports(apps)).build()
  }

  @GET
  @Path("/user/more")
  @Produces(MediaType.TEXT_HTML)
  fun more(): Response = httpResponseMetrics.timed("page.user-shell.more") {
    Response.ok(UserTemplates.more()).build()
  }

  /** Apps and their data entities for the capture picker, loaded only when the picker opens (four queries, see getInstalledApps). */
  @GET
  @BlockAdminAccess
  @Path("/user/capture/options")
  @Produces(MediaType.APPLICATION_JSON)
  fun captureOptions(): Response = httpResponseMetrics.timed("rest.user-shell.capture-options") {
    val options = userAppStore.getInstalledApps(securityIdentity.principal.name)
      .filter { it.installedVersion.dataEntities.isNotEmpty() }
      .map { info ->
        mapOf(
          "installedAppId" to info.installedAppId,
          "name" to info.appName,
          "color" to info.appColor.name,
          "icon" to info.appIcon.name,
          "entities" to info.installedVersion.dataEntities.map { entity -> mapOf("id" to entity.id.value, "name" to entity.name) },
        )
      }
    Response.ok(OBJECT_MAPPER.writeValueAsString(options)).build()
  }

  /** The user's own color and icon of an installed App, preselected with the effective ones. */
  @GET
  @BlockAdminAccess
  @Path("/user/apps/{installedAppId}/appearance")
  @Produces(MediaType.TEXT_HTML)
  fun appearance(@PathParam("installedAppId") installedAppId: String): Response = httpResponseMetrics.timed("page.user-shell.app-appearance") {
    userAppStore.getInstalledApp(securityIdentity.principal.name, installedAppId).fold(
      ifLeft = { Response.seeOther(URI.create("/ui/user/dashboard")).build() },
      ifRight = { Response.ok(UserTemplates.`app-appearance`(it).data("nav", UserNav.toApp(installedAppId, it.appName))).build() },
    )
  }

  @POST
  @BlockAdminAccess
  @Path("/user/apps/{installedAppId}/appearance")
  @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
  fun saveAppearance(
    @PathParam("installedAppId") installedAppId: String,
    @FormParam("color") color: String?,
    @FormParam("icon") icon: String?,
  ): Response = httpResponseMetrics.timed("rest.user-shell.app-appearance-save") {
    customize(installedAppId, AppColor.fromName(color), AppIcon.fromName(icon))
  }

  @POST
  @BlockAdminAccess
  @Path("/user/apps/{installedAppId}/appearance/reset")
  fun resetAppearance(@PathParam("installedAppId") installedAppId: String): Response = httpResponseMetrics.timed("rest.user-shell.app-appearance-reset") {
    customize(installedAppId, null, null)
  }

  private fun customize(installedAppId: String, color: AppColor?, icon: AppIcon?): Response =
    userAppStore.customizeAppearance(securityIdentity.principal.name, installedAppId, color, icon).fold(
      ifLeft = { Response.seeOther(URI.create("/ui/user/dashboard")).build() },
      ifRight = { Response.seeOther(URI.create("/ui/user/apps/$installedAppId")).build() },
    )

  companion object {
    private val OBJECT_MAPPER = ObjectMapper()
  }
}
