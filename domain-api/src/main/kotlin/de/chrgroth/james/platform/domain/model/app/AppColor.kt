package de.chrgroth.james.platform.domain.model.app

/**
 * Accent color of an App from a fixed palette, shown in the navigation and on tiles. The developer picks it; an App without a picked color gets a
 * deterministic one derived from its id, so it never changes between page loads or users.
 */
enum class AppColor {
  RED,
  ORANGE,
  AMBER,
  OLIVE,
  GREEN,
  TEAL,
  BLUE,
  INDIGO,
  PURPLE,
  PINK,
  ;

  companion object {
    fun defaultFor(appId: AppId): AppColor = entries[Math.floorMod(appId.value.hashCode(), entries.size)]

    fun fromName(name: String?): AppColor? = entries.find { it.name == name?.trim()?.uppercase() }
  }
}
