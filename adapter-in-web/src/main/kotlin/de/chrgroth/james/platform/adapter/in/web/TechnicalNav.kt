package de.chrgroth.james.platform.adapter.`in`.web

/** Page hierarchy of the technical area (shell.html): Mehr › Technik › Benutzer (admins start on Technik). */
object TechnicalNav {
  const val TECHNICAL_URL = "/ui/technical"

  fun toTechnical(technicalLabel: String): PageNav = PageNav.of(NavLink(technicalLabel, TECHNICAL_URL))
}
