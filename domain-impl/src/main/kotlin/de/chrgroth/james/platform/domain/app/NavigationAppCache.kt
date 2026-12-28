package de.chrgroth.james.platform.domain.app

import de.chrgroth.james.platform.domain.port.`in`.app.NavigationApp
import jakarta.enterprise.context.ApplicationScoped
import java.time.Duration
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/**
 * The navigation of every page lists the installed Apps; cached per user (in memory, one instance) so a page view costs no extra database round trips.
 * A user's own changes drop only their entry, a developer's change of an App (name, color, icon, versions, deletion) drops all entries because any user may have it installed.
 */
@ApplicationScoped
class NavigationAppCache {

  private val entries = ConcurrentHashMap<String, Pair<Instant, List<NavigationApp>>>()

  fun get(userId: String, now: Instant): List<NavigationApp>? =
    entries[userId]?.let { (loadedAt, apps) -> apps.takeIf { loadedAt.plus(TTL).isAfter(now) } }

  fun put(userId: String, loadedAt: Instant, apps: List<NavigationApp>) {
    entries[userId] = loadedAt to apps
  }

  fun invalidate(userId: String) {
    entries.remove(userId)
  }

  fun invalidateAll() {
    entries.clear()
  }

  companion object {
    private val TTL: Duration = Duration.ofMinutes(5)
  }
}
