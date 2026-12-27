package de.chrgroth.james.platform.adapter.`in`.web

import de.chrgroth.james.platform.domain.model.user.UserRole
import de.chrgroth.james.platform.domain.port.out.user.UserRepositoryPort
import io.quarkus.security.identity.SecurityIdentity
import jakarta.annotation.security.RolesAllowed
import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject
import jakarta.ws.rs.GET
import jakarta.ws.rs.Path
import jakarta.ws.rs.Produces
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import java.net.URI

/**
 * The technical overview (health, configuration, logs, ...) on the light layout. It is the start page of admins and an entry under "Mehr" for
 * monitoring users. The old admin dashboard URL redirects here.
 */
@Path("/ui")
@ApplicationScoped
@Suppress("Unused")
class TechnicalResource {

  @Inject
  private lateinit var userRepository: UserRepositoryPort

  @Inject
  private lateinit var securityIdentity: SecurityIdentity

  @Inject
  private lateinit var navLabels: NavLabels

  @Inject
  private lateinit var httpResponseMetrics: HttpResponseMetrics

  @GET
  @Path("/technical")
  @RolesAllowed("ADMIN", "MONITORING")
  @Produces(MediaType.TEXT_HTML)
  fun technical() = httpResponseMetrics.timed("page.technical") {
    val isAdmin = securityIdentity.roles.contains(UserRole.ADMIN.name)
    // admins start here; everybody else comes from "Mehr"
    val nav = if (isAdmin) PageNav(null) else UserNav.toMore(navLabels.ui().uiNavMore())
    UiTemplates.technical(if (isAdmin) userRepository.findAll().size else null).data("nav", nav)
  }

  @GET
  @Path("/admin/dashboard")
  @RolesAllowed("ADMIN")
  fun adminDashboard(): Response = httpResponseMetrics.timed("page.dashboard.admin") {
    Response.seeOther(URI.create(TechnicalNav.TECHNICAL_URL)).build()
  }
}
