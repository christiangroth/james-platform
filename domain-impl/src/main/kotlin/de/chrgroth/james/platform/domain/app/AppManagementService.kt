package de.chrgroth.james.platform.domain.app

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.chrgroth.james.platform.domain.error.AppError
import de.chrgroth.james.platform.domain.error.DomainError
import de.chrgroth.james.platform.domain.model.app.App
import de.chrgroth.james.platform.domain.model.app.AppColor
import de.chrgroth.james.platform.domain.model.app.AppIcon
import de.chrgroth.james.platform.domain.model.app.AppId
import de.chrgroth.james.platform.domain.model.app.AppName
import de.chrgroth.james.platform.domain.model.app.AppStatus
import de.chrgroth.james.platform.domain.outbox.DomainOutboxEvent
import de.chrgroth.james.platform.domain.port.`in`.app.AppDeactivationResult
import de.chrgroth.james.platform.domain.port.`in`.app.AppManagementPort
import de.chrgroth.james.platform.domain.port.out.app.AppDataRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.AppRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.AppVersionRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.InstalledAppRepositoryPort
import de.chrgroth.james.platform.domain.port.out.infra.OutboxPort
import de.chrgroth.james.platform.domain.port.out.readmodel.AggregationRepositoryPort
import jakarta.enterprise.context.ApplicationScoped
import mu.KLogging
import java.time.Instant
import java.util.UUID

@ApplicationScoped
@Suppress("Unused")
class AppManagementService(
  private val appRepository: AppRepositoryPort,
  private val appVersionRepository: AppVersionRepositoryPort,
  private val installedAppRepository: InstalledAppRepositoryPort,
  private val appDataRepository: AppDataRepositoryPort,
  private val aggregationRepository: AggregationRepositoryPort,
  private val outbox: OutboxPort,
  private val navigationCache: NavigationAppCache,
) : AppManagementPort {

  override fun listApps(developerId: String): List<App> = appRepository.findAllByDeveloperId(developerId)

  override fun createApp(name: String, description: String?, developerId: String): Either<DomainError, App> {
    if (name.isBlank()) {
      logger.warn { "Create app failed: blank name" }
      return AppError.BLANK_INPUT.left()
    }
    if (appRepository.findByName(AppName(name)) != null) {
      logger.warn { "Create app failed: name already exists: $name" }
      return AppError.APP_NAME_ALREADY_EXISTS.left()
    }
    val now = Instant.now()
    val app = App(
      id = AppId(UUID.randomUUID().toString()),
      name = AppName(name),
      description = description?.takeIf { it.isNotBlank() },
      developerId = developerId,
      status = AppStatus.ACTIVE,
      createdAt = now,
      updatedAt = now,
    )
    appRepository.save(app)
    logger.info { "App created: $name (${app.id.value})" }
    return app.right()
  }

  override fun getApp(appId: String, developerId: String): Either<DomainError, App> {
    val app = appRepository.findById(AppId(appId)) ?: run {
      logger.warn { "Get app failed: not found: $appId" }
      return AppError.APP_NOT_FOUND.left()
    }
    if (app.developerId != developerId) {
      logger.warn { "Get app failed: not owned by developer: $appId" }
      return AppError.APP_NOT_FOUND.left()
    }
    return app.right()
  }

  override fun updateApp(appId: String, name: String, description: String?, developerId: String, color: AppColor?, icon: AppIcon?): Either<DomainError, App> {
    if (name.isBlank()) {
      logger.warn { "Update app failed: blank name" }
      return AppError.BLANK_INPUT.left()
    }
    val app = appRepository.findById(AppId(appId)) ?: run {
      logger.warn { "Update app failed: not found: $appId" }
      return AppError.APP_NOT_FOUND.left()
    }
    if (app.developerId != developerId) {
      logger.warn { "Update app failed: not owned by developer: $appId" }
      return AppError.APP_NOT_FOUND.left()
    }
    if (app.status == AppStatus.INACTIVE) {
      logger.warn { "Update app failed: app is inactive: $appId" }
      return AppError.APP_INACTIVE.left()
    }
    val existingWithName = appRepository.findByName(AppName(name))
    if (existingWithName != null && existingWithName.id != app.id) {
      logger.warn { "Update app failed: name already exists: $name" }
      return AppError.APP_NAME_ALREADY_EXISTS.left()
    }
    val updatedApp = app.copy(
      name = AppName(name),
      description = description?.takeIf { it.isNotBlank() },
      color = color ?: app.color,
      icon = icon ?: app.icon,
      updatedAt = Instant.now(),
    )
    appRepository.save(updatedApp)
    navigationCache.invalidateAll()
    logger.info { "App updated: $name (${app.id.value})" }
    return updatedApp.right()
  }

  override fun deactivateApp(appId: String, developerId: String): Either<DomainError, AppDeactivationResult> {
    val app = appRepository.findById(AppId(appId)) ?: run {
      logger.warn { "Deactivate app failed: not found: $appId" }
      return AppError.APP_NOT_FOUND.left()
    }
    if (app.developerId != developerId) {
      logger.warn { "Deactivate app failed: not owned by developer: $appId" }
      return AppError.APP_NOT_FOUND.left()
    }
    if (app.status == AppStatus.INACTIVE) {
      logger.warn { "Deactivate app failed: already inactive: $appId" }
      return AppError.ALREADY_INACTIVE.left()
    }
    val updatedApp = app.copy(status = AppStatus.INACTIVE, updatedAt = Instant.now())
    appRepository.save(updatedApp)
    // Test installations are not real Users, so they are excluded from this count.
    val activeInstallationCount = installedAppRepository.findAllByAppId(updatedApp.id).count { !it.isTest }
    logger.info { "App deactivated: $appId, active installations unaffected: $activeInstallationCount" }
    return AppDeactivationResult(app = updatedApp, activeInstallationCount = activeInstallationCount).right()
  }

  override fun activateApp(appId: String, developerId: String): Either<DomainError, App> {
    val app = appRepository.findById(AppId(appId)) ?: run {
      logger.warn { "Activate app failed: not found: $appId" }
      return AppError.APP_NOT_FOUND.left()
    }
    if (app.developerId != developerId) {
      logger.warn { "Activate app failed: not owned by developer: $appId" }
      return AppError.APP_NOT_FOUND.left()
    }
    if (app.status == AppStatus.ACTIVE) {
      logger.warn { "Activate app failed: already active: $appId" }
      return AppError.ALREADY_ACTIVE.left()
    }
    val updatedApp = app.copy(status = AppStatus.ACTIVE, updatedAt = Instant.now())
    appRepository.save(updatedApp)
    logger.info { "App activated: $appId" }
    return updatedApp.right()
  }

  override fun deleteApp(appId: String, developerId: String): Either<DomainError, Unit> {
    val app = appRepository.findById(AppId(appId)) ?: run {
      logger.warn { "Delete app failed: not found: $appId" }
      return AppError.APP_NOT_FOUND.left()
    }
    if (app.developerId != developerId) {
      logger.warn { "Delete app failed: not owned by developer: $appId" }
      return AppError.APP_NOT_FOUND.left()
    }
    // Test installations don't block deletion; any left over are cleaned up in the handler below.
    if (installedAppRepository.findAllByAppId(app.id).any { !it.isTest }) {
      logger.warn { "Delete app failed: has active installations: $appId" }
      return AppError.HAS_ACTIVE_INSTALLATIONS.left()
    }
    outbox.enqueue(DomainOutboxEvent.DeleteApp(appId = app.id.value, developerId = developerId))
    logger.info { "Delete app enqueued: $appId" }
    return Unit.right()
  }

  override fun handle(event: DomainOutboxEvent.DeleteApp): Either<DomainError, Unit> {
    val app = appRepository.findById(AppId(event.appId)) ?: run {
      logger.info { "Delete app handler: app already gone, treating as already processed: ${event.appId}" }
      return Unit.right()
    }
    // Only test installations can still exist here, real ones are guarded against in deleteApp above.
    installedAppRepository.findAllByAppId(app.id).forEach { installedApp ->
      appDataRepository.deleteAllByInstalledAppId(installedApp.id)
      aggregationRepository.deleteAllByInstalledAppId(installedApp.id)
      installedAppRepository.delete(installedApp.id)
    }
    appVersionRepository.findAllByAppId(app.id).forEach { version -> appVersionRepository.delete(version.id) }
    appRepository.delete(app.id)
    navigationCache.invalidateAll()
    logger.info { "App deleted: ${event.appId}" }
    return Unit.right()
  }

  override fun getActiveInstallationCount(appId: String, developerId: String): Either<DomainError, Int> {
    val app = appRepository.findById(AppId(appId)) ?: run {
      logger.warn { "Get active installation count failed: not found: $appId" }
      return AppError.APP_NOT_FOUND.left()
    }
    if (app.developerId != developerId) {
      logger.warn { "Get active installation count failed: not owned by developer: $appId" }
      return AppError.APP_NOT_FOUND.left()
    }
    // Test installations are not real Users, so they are excluded from this count.
    return installedAppRepository.findAllByAppId(app.id).count { !it.isTest }.right()
  }

  companion object : KLogging()
}
