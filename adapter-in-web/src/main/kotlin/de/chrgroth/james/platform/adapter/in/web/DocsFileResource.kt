package de.chrgroth.james.platform.adapter.`in`.web

import de.chrgroth.james.platform.adapter.`in`.web.i18n.AppMessages
import io.quarkus.qute.TemplateInstance
import io.quarkus.security.Authenticated
import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject
import jakarta.ws.rs.GET
import jakarta.ws.rs.NotFoundException
import jakarta.ws.rs.Path
import jakarta.ws.rs.PathParam
import jakarta.ws.rs.Produces
import jakarta.ws.rs.core.MediaType
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

@Path("/docs/{subdir}/{filename}")
@ApplicationScoped
@Suppress("Unused")
class DocsFileResource {

  @Inject
  private lateinit var msg: AppMessages

  @Inject
  private lateinit var httpResponseMetrics: HttpResponseMetrics

  private val allowedSubdirs = setOf("arc42", "adr", "coding-guidelines", "releasenotes")

  @GET
  @Authenticated
  @Produces(MediaType.TEXT_HTML)
  fun docs(
    @PathParam("subdir") subdir: String,
    @PathParam("filename") filename: String,
  ): TemplateInstance = httpResponseMetrics.timed("page.docs.view") {
    val decodedFilename = URLDecoder.decode(filename, StandardCharsets.UTF_8)
    if (subdir !in allowedSubdirs || isInvalidFilename(decodedFilename)) {
      throw NotFoundException("Doc not found: $subdir/$filename")
    }
    val content = DocsUtils.readMarkdown("docs/$subdir/$decodedFilename")
      ?: throw NotFoundException("Doc not found: $subdir/$filename")
    // the arc42 document is the entry of the documentation (below Technik), every other document goes back to it
    val nav = if (subdir == ARC42_DIR && decodedFilename == ARC42_FILE) {
      TechnicalNav.toTechnical(msg.layoutNavTechnicalTitle())
    } else {
      PageNav.of(NavLink(msg.layoutNavDocsLabel(), "/docs/$ARC42_DIR/$ARC42_FILE"))
    }
    Templates.docs(DocsUtils.extractTitle(content, decodedFilename), content).data("nav", nav)
  }

  private fun isInvalidFilename(filename: String): Boolean =
    !filename.endsWith(".md") || filename.contains("/") || filename.contains("..")

  companion object {
    private const val ARC42_DIR = "arc42"
    private const val ARC42_FILE = "arc42.md"
  }
}
