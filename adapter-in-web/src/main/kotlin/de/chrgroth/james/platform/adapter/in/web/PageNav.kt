package de.chrgroth.james.platform.adapter.`in`.web

import de.chrgroth.james.platform.adapter.`in`.web.i18n.AppMessages
import de.chrgroth.james.platform.adapter.`in`.web.i18n.DeveloperMessages
import de.chrgroth.james.platform.adapter.`in`.web.i18n.Language
import de.chrgroth.james.platform.adapter.`in`.web.i18n.UiMessages
import de.chrgroth.james.platform.adapter.`in`.web.i18n.UserMessages
import io.quarkus.qute.i18n.Localized
import io.quarkus.qute.i18n.MessageBundles
import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject

/** One link of the page head: the back link or a member of the context line. A null [href] renders as plain text (the "…" of a shortened context). */
data class NavLink(val label: String, val href: String? = null)

/**
 * Navigation of a page below the entry level (rendered by `tags/page-head.html`): a back link to the logical parent page and the context
 * line with the levels above that parent. "Back" is the parent in the page hierarchy, never the browser history.
 */
data class PageNav(val back: NavLink?, val context: List<NavLink> = emptyList()) {

  companion object {
    /** Context members shown before the line is shortened to the first one, "…" and the last two. */
    const val MAX_CONTEXT = 3
    const val ELLIPSIS = "…"

    /** [context] from the top level down to the level just above [back]. */
    fun of(back: NavLink?, context: List<NavLink> = emptyList()): PageNav = PageNav(back, shorten(context))

    fun shorten(context: List<NavLink>): List<NavLink> =
      if (context.size <= MAX_CONTEXT) context else listOf(context.first(), NavLink(ELLIPSIS)) + context.takeLast(MAX_CONTEXT - 1)
  }
}

/** Page hierarchy of the user area (shell.html): Mein Tag › App › Entity › record, Mehr › App-Store › App. */
object UserNav {
  const val HOME_URL = "/ui/user/dashboard"
  const val MORE_URL = "/ui/user/more"
  const val APP_STORE_URL = "/ui/user/app-store"

  fun appUrl(installedAppId: String): String = "/ui/user/apps/$installedAppId"

  fun toHome(homeLabel: String): PageNav = PageNav.of(NavLink(homeLabel, HOME_URL))

  fun toMore(moreLabel: String): PageNav = PageNav.of(NavLink(moreLabel, MORE_URL))

  fun toAppStore(appStoreLabel: String): PageNav = PageNav.of(NavLink(appStoreLabel, APP_STORE_URL))

  fun toApp(installedAppId: String, appName: String): PageNav = PageNav.of(NavLink(appName, appUrl(installedAppId)))

  /** Record forms (new / edit) go back to their entity list, whichever page they were opened from. */
  fun toEntity(installedAppId: String, appName: String, entityName: String, entityListUrl: String): PageNav =
    if (entityListUrl == appUrl(installedAppId)) {
      toApp(installedAppId, appName) // single-entity apps list their records on the app page
    } else {
      PageNav.of(NavLink(entityName, entityListUrl), listOf(NavLink(appName, appUrl(installedAppId))))
    }
}

/** Page hierarchy of the import area: Importe › Verbindungen / job; the steps of a job are siblings, each goes back to Importe. */
object ImportNav {
  const val IMPORTS_URL = "/ui/user/imports"

  fun toImports(importsLabel: String): PageNav = PageNav.of(NavLink(importsLabel, IMPORTS_URL))

  /** The context of a job step names its connection (plain text, it has no page of its own). */
  fun toJob(importsLabel: String, connectionName: String): PageNav =
    PageNav.of(NavLink(importsLabel, IMPORTS_URL), listOfNotNull(connectionName.takeIf { it.isNotBlank() }?.let { NavLink(it) }))
}

/** Static labels of the page heads in the language of the current request (bundles injected into beans would always be German). */
@ApplicationScoped
class NavLabels {

  @Inject
  private lateinit var templateGlobals: AppTemplateGlobals

  fun msg(): AppMessages = bundle(AppMessages::class.java)

  fun ui(): UiMessages = bundle(UiMessages::class.java)

  fun user(): UserMessages = bundle(UserMessages::class.java)

  fun developer(): DeveloperMessages = bundle(DeveloperMessages::class.java)

  private fun <T> bundle(type: Class<T>): T {
    val code = runCatching { templateGlobals.currentLanguage() }.getOrDefault(Language.GERMAN).code
    return runCatching { MessageBundles.get(type, Localized.Literal.of(code)) }.getOrNull() ?: MessageBundles.get(type)
  }
}
