package de.chrgroth.james.platform.adapter.`in`.web

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class TechnicalNavTests {

  @Test
  fun `technical sub pages go back to the technical overview without context`() {
    assertThat(TechnicalNav.toTechnical("Technik")).isEqualTo(PageNav(NavLink("Technik", "/ui/technical")))
  }
}
