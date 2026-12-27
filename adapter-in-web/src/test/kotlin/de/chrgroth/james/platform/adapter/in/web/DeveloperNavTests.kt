package de.chrgroth.james.platform.adapter.`in`.web

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class DeveloperNavTests {

  private val base = "/ui/developer/apps/a1/versions/v1"

  private fun inEntity(vararg path: PropertyPathSegment) = DeveloperNav.inEntity("a1", "Schwimmen", "v1", "Entwurf", "e1", "Training", path.toList())

  @Test
  fun `the version page goes back to the app, its sub pages back to the version with the app as context`() {
    assertThat(DeveloperNav.toApp("a1", "Schwimmen").back).isEqualTo(NavLink("Schwimmen", "/ui/developer/apps/a1"))

    val nav = DeveloperNav.toVersion("a1", "Schwimmen", "v1", "Entwurf")

    assertThat(nav.back).isEqualTo(NavLink("Entwurf", base))
    assertThat(nav.context).containsExactly(NavLink("Schwimmen", "/ui/developer/apps/a1"))
  }

  @Test
  fun `a property of the entity itself goes back to the entity`() {
    val nav = inEntity()

    assertThat(nav.back).isEqualTo(NavLink("Training", "$base/entities/e1"))
    assertThat(nav.context.map { it.label }).containsExactly("Schwimmen", "Entwurf")
  }

  @Test
  fun `a nested level goes back to the object above it`() {
    val nav = inEntity(PropertyPathSegment("p1", "Bahnen", "p1"))

    assertThat(nav.back).isEqualTo(NavLink("Bahnen", "$base/entities/e1?path=p1"))
    assertThat(nav.context.map { it.label }).containsExactly("Schwimmen", "Entwurf", "Training")
  }

  @Test
  fun `deep paths shorten the context line to the app, an ellipsis and the last two levels`() {
    val nav = inEntity(PropertyPathSegment("p1", "Bahnen", "p1"), PropertyPathSegment("p2", "Abschnitt", "p1,p2"))

    assertThat(nav.back).isEqualTo(NavLink("Abschnitt", "$base/entities/e1?path=p1,p2"))
    assertThat(nav.context.map { it.label }).containsExactly("Schwimmen", PageNav.ELLIPSIS, "Training", "Bahnen")
  }
}
