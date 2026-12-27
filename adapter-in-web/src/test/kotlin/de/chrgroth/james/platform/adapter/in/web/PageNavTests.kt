package de.chrgroth.james.platform.adapter.`in`.web

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class PageNavTests {

  @Test
  fun `a short context line is kept as it is`() {
    val context = listOf(NavLink("A", "/a"), NavLink("B", "/b"), NavLink("C", "/c"))

    assertThat(PageNav.of(NavLink("D", "/d"), context).context).isEqualTo(context)
  }

  @Test
  fun `a long context line keeps the first and the last two members around an ellipsis`() {
    val context = listOf(NavLink("A", "/a"), NavLink("B", "/b"), NavLink("C", "/c"), NavLink("D", "/d"), NavLink("E", "/e"))

    assertThat(PageNav.of(NavLink("F", "/f"), context).context.map { it.label }).containsExactly("A", PageNav.ELLIPSIS, "D", "E")
    assertThat(PageNav.of(NavLink("F", "/f"), context).context[1].href).isNull()
  }

  @Test
  fun `app pages go back to my day, app sub pages to the app`() {
    assertThat(UserNav.toHome("Mein Tag")).isEqualTo(PageNav(NavLink("Mein Tag", "/ui/user/dashboard")))
    assertThat(UserNav.toApp("app-1", "Schwimmen")).isEqualTo(PageNav(NavLink("Schwimmen", "/ui/user/apps/app-1")))
  }

  @Test
  fun `record forms go back to the entity list with the app as context`() {
    val nav = UserNav.toEntity("app-1", "Schwimmen", "Training", "/ui/user/apps/app-1/entities/training")

    assertThat(nav.back).isEqualTo(NavLink("Training", "/ui/user/apps/app-1/entities/training"))
    assertThat(nav.context).containsExactly(NavLink("Schwimmen", "/ui/user/apps/app-1"))
  }

  @Test
  fun `record forms of a single-entity app go back to the app, which lists the records`() {
    assertThat(UserNav.toEntity("app-1", "Gewicht", "Messung", "/ui/user/apps/app-1")).isEqualTo(UserNav.toApp("app-1", "Gewicht"))
  }

  @Test
  fun `app store pages and the pages of the more menu go back up the more branch`() {
    assertThat(UserNav.toMore("Mehr").back?.href).isEqualTo("/ui/user/more")
    assertThat(UserNav.toAppStore("App-Store").back?.href).isEqualTo("/ui/user/app-store")
  }
}
