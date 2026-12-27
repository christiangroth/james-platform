package de.chrgroth.james.platform.adapter.`in`.web

import com.fasterxml.jackson.databind.ObjectMapper
import de.chrgroth.james.platform.domain.port.`in`.app.UserAppStorePort
import io.quarkus.security.Authenticated
import io.quarkus.security.identity.SecurityIdentity
import jakarta.enterprise.context.ApplicationScoped
import jakarta.ws.rs.GET
import jakarta.ws.rs.Path
import jakarta.ws.rs.Produces
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response

/**
 * Pages of the light user layout (shell.html) that have no older counterpart: the reports overview (reports of all installed Apps, grouped by
 * App), the "more" page (account, tools, display) and the options of the capture picker ("+" in the navigation).
 */
@Path("/ui")
@ApplicationScoped
@Authenticated
@BlockAdminAccess
@Suppress("Unused")
class UserShellResource(
  private val securityIdentity: SecurityIdentity,
  private val userAppStore: UserAppStorePort,
  private val httpResponseMetrics: HttpResponseMetrics,
) {

  @GET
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
          "entities" to info.installedVersion.dataEntities.map { entity -> mapOf("id" to entity.id.value, "name" to entity.name) },
        )
      }
    Response.ok(OBJECT_MAPPER.writeValueAsString(options)).build()
  }

  companion object {
    private val OBJECT_MAPPER = ObjectMapper()
  }
}
