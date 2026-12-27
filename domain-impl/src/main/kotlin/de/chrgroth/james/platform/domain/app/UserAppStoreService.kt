package de.chrgroth.james.platform.domain.app

import de.chrgroth.james.platform.domain.port.`in`.app.NavigationApp
import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.chrgroth.james.platform.domain.error.DomainError
import de.chrgroth.james.platform.domain.error.UserAppStoreError
import de.chrgroth.james.platform.domain.model.app.AggregationDefinitionId
import de.chrgroth.james.platform.domain.model.app.AppAppearance
import de.chrgroth.james.platform.domain.model.app.AppColor
import de.chrgroth.james.platform.domain.model.app.AppIcon
import de.chrgroth.james.platform.domain.model.app.AppId
import de.chrgroth.james.platform.domain.model.app.AppStatus
import de.chrgroth.james.platform.domain.model.app.AppVersionId
import de.chrgroth.james.platform.domain.model.app.AppVersionStatus
import de.chrgroth.james.platform.domain.model.app.InstalledApp
import de.chrgroth.james.platform.domain.model.app.InstalledAppId
import de.chrgroth.james.platform.domain.model.user.UserId
import de.chrgroth.james.platform.domain.outbox.DomainOutboxEvent
import de.chrgroth.james.platform.domain.port.`in`.app.AppConfigurationPort
import de.chrgroth.james.platform.domain.port.`in`.app.AppVersionMigrationPort
import de.chrgroth.james.platform.domain.port.`in`.app.InstalledAppInfo
import de.chrgroth.james.platform.domain.port.`in`.app.PublishedAppDetail
import de.chrgroth.james.platform.domain.port.`in`.app.PublishedAppInfo
import de.chrgroth.james.platform.domain.port.`in`.app.UserAppStorePort
import de.chrgroth.james.platform.domain.port.out.app.AppDataRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.AppRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.AppVersionHeader
import de.chrgroth.james.platform.domain.port.out.app.AppVersionRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.InstalledAppRepositoryPort
import de.chrgroth.james.platform.domain.port.out.infra.OutboxPort
import de.chrgroth.james.platform.domain.port.out.readmodel.AggregationRepositoryPort
import de.chrgroth.james.platform.domain.port.out.user.UserRepositoryPort
import jakarta.enterprise.context.ApplicationScoped
import mu.KLogging
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

@ApplicationScoped
@Suppress("Unused")
class UserAppStoreService(
  private val appRepository: AppRepositoryPort,
  private val appVersionRepository: AppVersionRepositoryPort,
  private val installedAppRepository: InstalledAppRepositoryPort,
  private val appDataRepository: AppDataRepositoryPort,
  private val aggregationRepository: AggregationRepositoryPort,
  private val userRepository: UserRepositoryPort,
  private val appVersionMigration: AppVersionMigrationPort,
  private val outbox: OutboxPort,
  private val appConfiguration: AppConfigurationPort,
) : UserAppStorePort {

  private fun latestPublishedVersion(appId: AppId) =
    appVersionRepository.findAllByAppId(appId)
      .filter { it.status == AppVersionStatus.PUBLISHED }
      .maxByOrNull { it.createdAt }

  private fun latestPublishedVersionIds(headers: List<AppVersionHeader>): Map<AppId, AppVersionId> =
    headers
      .filter { it.status == AppVersionStatus.PUBLISHED }
      .groupBy { it.appId }
      .mapValues { (_, appHeaders) -> appHeaders.maxBy { it.createdAt }.id }

  override fun listAllPublishedApps(): List<PublishedAppInfo> {
    val apps = appRepository.findAll().filter { it.status == AppStatus.ACTIVE }
    if (apps.isEmpty()) return emptyList()
    // Fixed number of queries instead of loading every version of every app: headers first, then only the latest published versions.
    val latestIds = latestPublishedVersionIds(appVersionRepository.findHeadersByAppIds(apps.map { it.id }))
    val versionsById = appVersionRepository.findAllByIds(latestIds.values).associateBy { it.id }
    // Usually one developer owns all apps: look each one up only once.
    val developerNames = mutableMapOf<String, String>()
    return apps.mapNotNull { app ->
      latestIds[app.id]?.let { versionsById[it] }?.let {
        PublishedAppInfo(
          appId = app.id.value,
          appName = app.name.value,
          developerName = developerNames.getOrPut(app.developerId) {
            userRepository.findById(UserId(app.developerId))?.username?.value ?: app.developerId
          },
          latestVersion = it,
        )
      }
    }.sortedBy { it.appName }
  }

  override fun getPublishedApp(appId: String): Either<DomainError, PublishedAppDetail> {
    val app = appRepository.findById(AppId(appId)) ?: run {
      logger.warn { "Get published app failed: app not found: $appId" }
      return UserAppStoreError.APP_NOT_FOUND.left()
    }
    val allVersions = appVersionRepository.findAllByAppId(app.id)
      .filter { it.status == AppVersionStatus.PUBLISHED }
      .sortedByDescending { it.createdAt }
    val latestVersion = allVersions.firstOrNull() ?: run {
      logger.warn { "Get published app failed: no published version for app: $appId" }
      return UserAppStoreError.NO_PUBLISHED_VERSION.left()
    }
    return PublishedAppDetail(
      appId = app.id.value,
      appName = app.name.value,
      appDescription = app.description,
      developerName = userRepository.findById(UserId(app.developerId))?.username?.value ?: app.developerId,
      latestVersion = latestVersion,
      allVersions = allVersions,
    ).right()
  }

  // The navigation of every page lists the installed Apps; cached per user so a page view costs no extra database round trips.
  private val navigationCache = ConcurrentHashMap<String, Pair<Instant, List<NavigationApp>>>()

  override fun getNavigationApps(userId: String): List<NavigationApp> {
    val now = Instant.now()
    navigationCache[userId]?.let { (loadedAt, apps) -> if (loadedAt.plus(NAVIGATION_CACHE_TTL).isAfter(now)) return apps }
    val installed = installedAppRepository.findAllByUserId(userId).filter { !it.isTest }
    val appsById = if (installed.isEmpty()) emptyMap() else appRepository.findAllByIds(installed.map { it.appId }.distinct()).associateBy { it.id }
    val apps = installed.mapNotNull { installedApp ->
      appsById[installedApp.appId]?.let { app ->
        val appearance = AppAppearance.of(app, installedApp)
        NavigationApp(installedApp.id.value, app.name.value, appearance.color, appearance.icon)
      }
    }.sortedBy { it.name.lowercase() }
    navigationCache[userId] = now to apps
    return apps
  }

  private fun invalidateNavigation(userId: String) {
    navigationCache.remove(userId)
  }

  override fun getInstalledApps(userId: String): List<InstalledAppInfo> {
    // Test installations are excluded from this normal User-facing listing.
    val installed = installedAppRepository.findAllByUserId(userId).filter { !it.isTest }
    if (installed.isEmpty()) return emptyList()
    // The dashboard lists every installed app: load apps, version headers and only the needed versions in four queries in total,
    // instead of several queries per app (each one costs a database round trip).
    val appIds = installed.map { it.appId }.distinct()
    val appsById = appRepository.findAllByIds(appIds).associateBy { it.id }
    val headers = appVersionRepository.findHeadersByAppIds(appIds)
    val latestIds = latestPublishedVersionIds(headers)
    // Same resolution order as resolveInstalledAppVersion: pinned version id first, then the installed version number.
    val installedCandidates = installed.associate { installedApp ->
      installedApp.id to listOfNotNull(
        installedApp.installedVersionId,
        headers.firstOrNull { it.appId == installedApp.appId && it.versionNumber == installedApp.installedVersionNumber }?.id,
      )
    }
    val versionsById = appVersionRepository.findAllByIds((latestIds.values + installedCandidates.values.flatten()).toSet()).associateBy { it.id }
    return installed.mapNotNull { installedApp ->
      val app = appsById[installedApp.appId] ?: return@mapNotNull null
      val installedVersion = installedCandidates.getValue(installedApp.id).firstNotNullOfOrNull { versionsById[it] } ?: return@mapNotNull null
      val latestVersion = latestIds[installedApp.appId]?.let { versionsById[it] } ?: installedVersion
      InstalledAppInfo(
        installedApp = installedApp,
        installedAppId = installedApp.id.value,
        appName = app.name.value,
        appActive = app.status == AppStatus.ACTIVE,
        installedVersion = installedVersion,
        latestVersion = latestVersion,
        appColor = AppAppearance.of(app, installedApp).color,
        appIcon = AppAppearance.of(app, installedApp).icon,
      )
    }.sortedBy { it.appName }
  }

  override fun getInstalledApp(userId: String, installedAppId: String): Either<DomainError, InstalledAppInfo> {
    val installedApp = installedAppRepository.findById(InstalledAppId(installedAppId))
    if (installedApp == null || installedApp.userId != userId) {
      logger.warn { "Get installed app failed: installed app not found: $installedAppId for user: $userId" }
      return UserAppStoreError.INSTALLED_APP_NOT_FOUND.left()
    }
    val app = appRepository.findById(installedApp.appId) ?: run {
      logger.warn { "Get installed app failed: app not found for installed app: $installedAppId" }
      return UserAppStoreError.INSTALLED_APP_NOT_FOUND.left()
    }
    val installedVersion = resolveInstalledAppVersion(installedApp, appVersionRepository) ?: run {
      logger.warn { "Get installed app failed: version not found for installed app: $installedAppId" }
      return UserAppStoreError.INSTALLED_APP_NOT_FOUND.left()
    }
    val latestVersion = latestPublishedVersion(installedApp.appId) ?: installedVersion
    return InstalledAppInfo(
      installedApp = installedApp,
      installedAppId = installedApp.id.value,
      appName = app.name.value,
      appActive = app.status == AppStatus.ACTIVE,
      installedVersion = installedVersion,
      latestVersion = latestVersion,
      appColor = AppAppearance.of(app, installedApp).color,
      appIcon = AppAppearance.of(app, installedApp).icon,
    ).right()
  }

  override fun installApp(userId: String, appId: String): Either<DomainError, InstalledApp> {
    appRepository.findById(AppId(appId)) ?: run {
      logger.warn { "Install app failed: app not found: $appId" }
      return UserAppStoreError.APP_NOT_FOUND.left()
    }
    val latestVersion = latestPublishedVersion(AppId(appId)) ?: run {
      logger.warn { "Install app failed: no published version for app: $appId" }
      return UserAppStoreError.NO_PUBLISHED_VERSION.left()
    }
    if (installedAppRepository.findByUserIdAndAppId(userId, AppId(appId)) != null) {
      logger.warn { "Install app failed: app already installed for user: $userId, app: $appId" }
      return UserAppStoreError.ALREADY_INSTALLED.left()
    }
    val installedApp = InstalledApp(
      id = InstalledAppId(UUID.randomUUID().toString()),
      userId = userId,
      appId = AppId(appId),
      installedVersionNumber = latestVersion.versionNumber!!,
      installedAt = Instant.now(),
    )
    installedAppRepository.save(installedApp)
    appConfiguration.ensureConfiguration(installedApp.id)
    invalidateNavigation(userId)
    logger.info { "App installed: appId=$appId for user=$userId (version ${latestVersion.versionNumber!!.value})" }
    return installedApp.right()
  }

  override fun upgradeApp(userId: String, installedAppId: String): Either<DomainError, InstalledApp> {
    val existing = installedAppRepository.findById(InstalledAppId(installedAppId)) ?: run {
      logger.warn { "Upgrade app failed: installed app not found: $installedAppId" }
      return UserAppStoreError.INSTALLED_APP_NOT_FOUND.left()
    }
    if (existing.userId != userId) {
      logger.warn { "Upgrade app failed: installed app not found for user: $userId" }
      return UserAppStoreError.INSTALLED_APP_NOT_FOUND.left()
    }
    val latestVersion = latestPublishedVersion(existing.appId) ?: run {
      logger.warn { "Upgrade app failed: no published version for app: ${existing.appId.value}" }
      return UserAppStoreError.NO_PUBLISHED_VERSION.left()
    }
    if (existing.installedVersionNumber == latestVersion.versionNumber) {
      logger.warn { "Upgrade app failed: already up to date for installedAppId: $installedAppId" }
      return UserAppStoreError.ALREADY_UP_TO_DATE.left()
    }
    appVersionMigration.migrateInstallation(existing.id, existing.appId, existing.installedVersionNumber, latestVersion.versionNumber!!).fold(
      ifLeft = { return it.left() },
      ifRight = {},
    )
    val upgraded = existing.copy(installedVersionNumber = latestVersion.versionNumber!!)
    installedAppRepository.save(upgraded)
    appConfiguration.ensureConfiguration(upgraded.id)
    enqueueAggregationRecompute(upgraded.id, latestVersion.entityDefinitions.flatMap { it.aggregations }.map { it.id }.distinct())
    logger.info { "App upgraded: installedAppId=$installedAppId to version ${latestVersion.versionNumber!!.value}" }
    return upgraded.right()
  }

  override fun uninstallApp(userId: String, installedAppId: String): Either<DomainError, Unit> {
    val existing = installedAppRepository.findById(InstalledAppId(installedAppId)) ?: run {
      logger.warn { "Uninstall app failed: installed app not found: $installedAppId" }
      return UserAppStoreError.INSTALLED_APP_NOT_FOUND.left()
    }
    if (existing.userId != userId) {
      logger.warn { "Uninstall app failed: installed app not found for user: $userId" }
      return UserAppStoreError.INSTALLED_APP_NOT_FOUND.left()
    }
    outbox.enqueue(DomainOutboxEvent.UninstallApp(installedAppId = existing.id.value, userId = userId))
    logger.info { "Uninstall app enqueued: installedAppId=$installedAppId for user=$userId" }
    return Unit.right()
  }

  override fun customizeAppearance(userId: String, installedAppId: String, color: AppColor?, icon: AppIcon?): Either<DomainError, InstalledApp> {
    val existing = installedAppRepository.findById(InstalledAppId(installedAppId))
    if (existing == null || existing.userId != userId) {
      logger.warn { "Customize appearance failed: installed app not found: $installedAppId for user: $userId" }
      return UserAppStoreError.INSTALLED_APP_NOT_FOUND.left()
    }
    val app = appRepository.findById(existing.appId) ?: run {
      logger.warn { "Customize appearance failed: app not found for installed app: $installedAppId" }
      return UserAppStoreError.INSTALLED_APP_NOT_FOUND.left()
    }
    // A pick equal to the App's own appearance is no override, so later changes by the developer still reach this installation.
    val customized = existing.copy(color = color?.takeIf { it != app.effectiveColor }, icon = icon?.takeIf { it != app.effectiveIcon })
    installedAppRepository.save(customized)
    invalidateNavigation(userId)
    logger.info { "App appearance customized: installedAppId=$installedAppId color=${color?.name} icon=${icon?.name}" }
    return customized.right()
  }

  override fun handle(event: DomainOutboxEvent.UninstallApp): Either<DomainError, Unit> {
    val existing = installedAppRepository.findById(InstalledAppId(event.installedAppId)) ?: run {
      logger.info { "Uninstall app handler: installed app already gone, treating as already processed: installedAppId=${event.installedAppId}" }
      return Unit.right()
    }
    appDataRepository.deleteAllByInstalledAppId(existing.id)
    aggregationRepository.deleteAllByInstalledAppId(existing.id)
    installedAppRepository.delete(existing.id)
    invalidateNavigation(event.userId)
    logger.info { "App uninstalled: installedAppId=${event.installedAppId} for user=${event.userId}" }
    return Unit.right()
  }

  /**
   * Same as the auto-upgrade path: once an installation has migrated onto a new version, every aggregation declared there is
   * enqueued for a full outbox recompute, covering both changed AggregationDefinitions and migration steps invalidating
   * previously computed values (see docs/adr/0020-aggregation-definitions.md).
   */
  private fun enqueueAggregationRecompute(installedAppId: InstalledAppId, aggregationDefinitionIds: List<AggregationDefinitionId>) {
    aggregationDefinitionIds.forEach { aggregationDefinitionId ->
      outbox.enqueue(DomainOutboxEvent.RecomputeAggregation(installedAppId = installedAppId.value, aggregationDefinitionId = aggregationDefinitionId.value))
    }
    if (aggregationDefinitionIds.isNotEmpty()) {
      logger.info { "Aggregation recompute enqueued after upgrade: installedAppId=${installedAppId.value} aggregations=${aggregationDefinitionIds.size}" }
    }
  }

  companion object : KLogging() {
    private val NAVIGATION_CACHE_TTL: Duration = Duration.ofMinutes(5)
  }
}
