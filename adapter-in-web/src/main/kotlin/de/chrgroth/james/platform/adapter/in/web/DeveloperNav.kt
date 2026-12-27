package de.chrgroth.james.platform.adapter.`in`.web

/** One level of the path into OBJECT properties of an entity (`?path=` holds the ids down to it, comma separated). */
data class PropertyPathSegment(
  val id: String,
  val name: String,
  val path: String,
)

/**
 * Page hierarchy of the developer area: Entwicklung › App › Version › Entity › (nested objects, any depth) › property, next to it
 * Version › Report / Veröffentlichen / Vergleich. The context line starts at the App (Entwicklung is the menu entry itself).
 */
object DeveloperNav {
  const val DASHBOARD_URL = "/ui/developer/dashboard"

  fun appUrl(appId: String): String = "/ui/developer/apps/$appId"

  fun versionUrl(appId: String, versionId: String): String = "${appUrl(appId)}/versions/$versionId"

  fun entityUrl(appId: String, versionId: String, entityId: String, path: String = ""): String =
    "${versionUrl(appId, versionId)}/entities/$entityId" + if (path.isBlank()) "" else "?path=$path"

  /** App overview. */
  fun toDashboard(developmentLabel: String): PageNav = PageNav.of(NavLink(developmentLabel, DASHBOARD_URL))

  /** Version page. */
  fun toApp(appId: String, appName: String): PageNav = PageNav.of(NavLink(appName, appUrl(appId)))

  /** Entity, report, publish and diff pages. */
  fun toVersion(appId: String, appName: String, versionId: String, versionLabel: String): PageNav =
    PageNav.of(NavLink(versionLabel, versionUrl(appId, versionId)), listOf(NavLink(appName, appUrl(appId))))

  /**
   * A page inside an entity: a nested object level (with [objectPath] up to its parent object) or a property (with [objectPath] up to the
   * object holding it). Back goes to the deepest of entity and [objectPath], the levels above it form the context.
   */
  fun inEntity(
    appId: String,
    appName: String,
    versionId: String,
    versionLabel: String,
    entityId: String,
    entityName: String,
    objectPath: List<PropertyPathSegment>,
  ): PageNav {
    val levels = listOf(
      NavLink(appName, appUrl(appId)),
      NavLink(versionLabel, versionUrl(appId, versionId)),
      NavLink(entityName, entityUrl(appId, versionId, entityId)),
    ) + objectPath.map { NavLink(it.name, entityUrl(appId, versionId, entityId, it.path)) }
    return PageNav.of(levels.last(), levels.dropLast(1))
  }
}
