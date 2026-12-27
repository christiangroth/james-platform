package de.chrgroth.james.platform.domain.model.app

/**
 * Icon of an App from a fixed set of simple line icons, shown next to its name wherever its accent color is shown. The developer picks it as the
 * App's default and every user can override it per installation (see [AppAppearance]); an App without a picked icon shows the neutral [GRID].
 */
enum class AppIcon {
  GRID,
  ACTIVITY,
  SWIM,
  BIKE,
  DUMBBELL,
  SCALE,
  HEART,
  HEALTH,
  JOURNAL,
  BOOK,
  CLOCK,
  BRIEFCASE,
  CALENDAR,
  CHECK,
  WALLET,
  TREND,
  MOON,
  SUN,
  FOOD,
  COFFEE,
  WATER,
  HOME,
  CAR,
  PLANT,
  PAW,
  MUSIC,
  STAR,
  SMILE,
  PIN,
  BOLT,
  PEOPLE,
  CART,
  ;

  companion object {
    val DEFAULT = GRID

    fun fromName(name: String?): AppIcon? = entries.find { it.name == name?.trim()?.uppercase() }
  }
}
