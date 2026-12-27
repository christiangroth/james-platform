package de.chrgroth.james.platform.domain.model.app

import java.time.Instant

@JvmInline
value class AppId(val value: String)

@JvmInline
value class AppName(val value: String)

data class App(
  val id: AppId,
  val name: AppName,
  val description: String?,
  val developerId: String,
  val status: AppStatus,
  val createdAt: Instant,
  val updatedAt: Instant,
  /** Picked accent color, `null` when the developer has not picked one (see [effectiveColor]). */
  val color: AppColor? = null,
  /** Picked icon, `null` when the developer has not picked one (see [effectiveIcon]). */
  val icon: AppIcon? = null,
) {
  val effectiveColor: AppColor get() = color ?: AppColor.defaultFor(id)
  val effectiveIcon: AppIcon get() = icon ?: AppIcon.DEFAULT
}

enum class AppStatus {
  ACTIVE,
  INACTIVE,
}
