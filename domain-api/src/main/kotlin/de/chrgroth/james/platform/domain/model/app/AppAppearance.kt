package de.chrgroth.james.platform.domain.model.app

/**
 * Effective accent color and icon of an installed App: the user's override stored at the installation, otherwise the developer's pick on the App,
 * otherwise the App's default (a color derived from its id, the neutral icon).
 */
data class AppAppearance(
  val color: AppColor,
  val icon: AppIcon,
) {
  companion object {
    fun of(app: App, installedApp: InstalledApp? = null): AppAppearance = AppAppearance(
      color = installedApp?.color ?: app.effectiveColor,
      icon = installedApp?.icon ?: app.effectiveIcon,
    )
  }
}
