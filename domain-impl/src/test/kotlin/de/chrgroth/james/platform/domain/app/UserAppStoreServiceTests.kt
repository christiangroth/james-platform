package de.chrgroth.james.platform.domain.app

import de.chrgroth.james.platform.domain.app.AppManagementServiceTests.Companion.app
import de.chrgroth.james.platform.domain.app.AppManagementServiceTests.Companion.version
import arrow.core.left
import arrow.core.right
import de.chrgroth.james.platform.domain.error.AppVersionMigrationStepFailedError
import de.chrgroth.james.platform.domain.error.UserAppStoreError
import de.chrgroth.james.platform.domain.model.app.AggregationDefinition
import de.chrgroth.james.platform.domain.model.app.AggregationDefinitionId
import de.chrgroth.james.platform.domain.model.app.AggregationFunction
import de.chrgroth.james.platform.domain.model.app.AppColor
import de.chrgroth.james.platform.domain.model.app.AppIcon
import de.chrgroth.james.platform.domain.model.app.AppId
import de.chrgroth.james.platform.domain.model.app.AppStatus
import de.chrgroth.james.platform.domain.model.app.AppVersion
import de.chrgroth.james.platform.domain.model.app.AppVersionId
import de.chrgroth.james.platform.domain.model.app.AppVersionStatus
import de.chrgroth.james.platform.domain.model.app.EntityDefinition
import de.chrgroth.james.platform.domain.model.app.EntityDefinitionId
import de.chrgroth.james.platform.domain.model.app.InstalledApp
import de.chrgroth.james.platform.domain.model.app.InstalledAppId
import de.chrgroth.james.platform.domain.model.app.PropertyId
import de.chrgroth.james.platform.domain.model.app.VersionNumber
import de.chrgroth.james.platform.domain.outbox.DomainOutboxEvent
import de.chrgroth.james.platform.domain.port.`in`.app.AppConfigurationPort
import de.chrgroth.james.platform.domain.port.`in`.app.AppVersionMigrationPort
import de.chrgroth.james.platform.domain.port.out.app.AppDataRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.AppRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.AppVersionHeader
import de.chrgroth.james.platform.domain.port.out.app.AppVersionRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.InstalledAppRepositoryPort
import de.chrgroth.james.platform.domain.port.out.infra.OutboxPort
import de.chrgroth.james.platform.domain.port.out.readmodel.AggregationRepositoryPort
import de.chrgroth.james.platform.domain.port.out.user.UserRepositoryPort
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant

class UserAppStoreServiceTests {

  private val appRepository: AppRepositoryPort = mockk()
  private val appVersionRepository: AppVersionRepositoryPort = mockk()
  private val installedAppRepository: InstalledAppRepositoryPort = mockk()
  private val appDataRepository: AppDataRepositoryPort = mockk()
  private val aggregationRepository: AggregationRepositoryPort = mockk()
  private val userRepository: UserRepositoryPort = mockk()
  private val appVersionMigration: AppVersionMigrationPort = mockk()
  private val outboxPort: OutboxPort = mockk()
  private val appConfiguration: AppConfigurationPort = mockk(relaxed = true)
  private val service = UserAppStoreService(
    appRepository, appVersionRepository, installedAppRepository, appDataRepository, aggregationRepository, userRepository, appVersionMigration, outboxPort,
    appConfiguration, NavigationAppCache(), mockk(relaxed = true),
  )

  private val app1 = app(id = "app-1", name = "Alpha App", developerId = "dev-1")
  private val app2 = app(id = "app-2", name = "Beta App", developerId = "dev-2")
  // deterministic, strictly increasing timestamps: the latest published version is selected by createdAt,
  // and Instant.now() may return identical values for consecutive calls on platforms with coarse clock resolution
  private val baseTime = Instant.parse("2026-01-01T00:00:00Z")
  private val v1 = version(id = "ver-1", appId = "app-1", versionNumber = "1.0.0", status = AppVersionStatus.PUBLISHED, createdAt = baseTime)
  private val v2 = version(id = "ver-2", appId = "app-1", versionNumber = "2.0.0", status = AppVersionStatus.PUBLISHED, createdAt = baseTime.plusSeconds(60))
  private val v3 = version(id = "ver-3", appId = "app-2", versionNumber = "1.0.0", status = AppVersionStatus.PUBLISHED, createdAt = baseTime.plusSeconds(120))
  private val draft = version(id = "ver-draft", appId = "app-1", versionNumber = null, status = AppVersionStatus.DRAFT, createdAt = baseTime.plusSeconds(180))

  /** Backs the batch lookups (version headers, versions by id) with the given versions. */
  private fun stubVersions(vararg versions: AppVersion) {
    every { appVersionRepository.findHeadersByAppIds(any()) } answers {
      val appIds = firstArg<Collection<AppId>>()
      versions.filter { it.appId in appIds }.map { AppVersionHeader(it.id, it.appId, it.versionNumber, it.status, it.createdAt) }
    }
    every { appVersionRepository.findAllByIds(any()) } answers {
      val ids = firstArg<Collection<AppVersionId>>()
      versions.filter { it.id in ids }
    }
  }

  // region listAllPublishedApps

  @Test
  fun `listAllPublishedApps returns apps with latest published version sorted by name`() {
    every { appRepository.findAll() } returns listOf(app2, app1)
    stubVersions(v1, v2, draft, v3)
    every { userRepository.findById(any()) } returns null

    val result = service.listAllPublishedApps()

    assertThat(result).hasSize(2)
    assertThat(result[0].appName).isEqualTo("Alpha App")
    assertThat(result[0].latestVersion.id.value).isEqualTo("ver-2")
    assertThat(result[1].appName).isEqualTo("Beta App")
    // only the latest published versions are loaded in full
    verify { appVersionRepository.findAllByIds(match { it.toSet() == setOf(AppVersionId("ver-2"), AppVersionId("ver-3")) }) }
  }

  @Test
  fun `listAllPublishedApps excludes apps without published versions`() {
    every { appRepository.findAll() } returns listOf(app1)
    stubVersions(draft)

    val result = service.listAllPublishedApps()

    assertThat(result).isEmpty()
  }

  @Test
  fun `listAllPublishedApps excludes inactive apps`() {
    val inactiveApp = app1.copy(status = AppStatus.INACTIVE)
    every { appRepository.findAll() } returns listOf(inactiveApp)

    val result = service.listAllPublishedApps()

    assertThat(result).isEmpty()
  }

  // endregion

  // region getPublishedApp

  @Test
  fun `getPublishedApp returns detail for existing app with published version`() {
    every { appRepository.findById(AppId("app-1")) } returns app1
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(v1, v2)
    every { userRepository.findById(any()) } returns null

    val result = service.getPublishedApp("app-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.appId).isEqualTo("app-1")
    assertThat(result.getOrNull()?.appName).isEqualTo("Alpha App")
    assertThat(result.getOrNull()?.latestVersion?.id?.value).isEqualTo("ver-2")
    assertThat(result.getOrNull()?.allVersions).hasSize(2)
    assertThat(result.getOrNull()?.allVersions?.map { it.id.value }).containsExactly("ver-2", "ver-1")
  }

  @Test
  fun `getPublishedApp excludes draft versions from allVersions`() {
    every { appRepository.findById(AppId("app-1")) } returns app1
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(v1, v2, draft)
    every { userRepository.findById(any()) } returns null

    val result = service.getPublishedApp("app-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.allVersions).hasSize(2)
    assertThat(result.getOrNull()?.allVersions?.none { it.status.name == "DRAFT" }).isTrue()
  }

  @Test
  fun `getPublishedApp fails when app not found`() {
    every { appRepository.findById(AppId("unknown")) } returns null

    val result = service.getPublishedApp("unknown")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(UserAppStoreError.APP_NOT_FOUND)
  }

  @Test
  fun `getPublishedApp fails when no published version exists`() {
    every { appRepository.findById(AppId("app-1")) } returns app1
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draft)

    val result = service.getPublishedApp("app-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(UserAppStoreError.NO_PUBLISHED_VERSION)
  }

  // endregion

  // region getInstalledApps

  @Test
  fun `getInstalledApps returns installed apps for user sorted by name`() {
    val installed1 = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.0.0")
    val installed2 = installedApp(id = "inst-2", userId = "user-1", appId = "app-2", versionNumber = "1.0.0")
    every { installedAppRepository.findAllByUserId("user-1") } returns listOf(installed2, installed1)
    every { appRepository.findAllByIds(any()) } returns listOf(app1, app2)
    stubVersions(v1, v2, v3)

    val result = service.getInstalledApps("user-1")

    assertThat(result).hasSize(2)
    assertThat(result[0].appName).isEqualTo("Alpha App")
    assertThat(result[0].installedAppId).isEqualTo("inst-1")
    assertThat(result[0].installedVersion.id.value).isEqualTo("ver-1")
    assertThat(result[0].latestVersion.id.value).isEqualTo("ver-2")
    assertThat(result[1].appName).isEqualTo("Beta App")
    // one batch query for the needed versions, no per-app version lookups
    verify(exactly = 1) { appVersionRepository.findAllByIds(match { it.toSet() == setOf(AppVersionId("ver-1"), AppVersionId("ver-2"), AppVersionId("ver-3")) }) }
    verify(exactly = 0) { appVersionRepository.findAllByAppId(any()) }
  }

  @Test
  fun `getInstalledApps resolves a pinned version id before the version number`() {
    val pinned = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.0.0").copy(installedVersionId = AppVersionId("ver-draft"))
    every { installedAppRepository.findAllByUserId("user-1") } returns listOf(pinned)
    every { appRepository.findAllByIds(any()) } returns listOf(app1)
    stubVersions(v1, v2, draft)

    val result = service.getInstalledApps("user-1")

    assertThat(result).hasSize(1)
    assertThat(result[0].installedVersion.id.value).isEqualTo("ver-draft")
    assertThat(result[0].latestVersion.id.value).isEqualTo("ver-2")
  }

  @Test
  fun `getInstalledApps returns empty list when user has no installed apps`() {
    every { installedAppRepository.findAllByUserId("user-1") } returns emptyList()

    val result = service.getInstalledApps("user-1")

    assertThat(result).isEmpty()
  }

  @Test
  fun `getInstalledApps excludes test installations`() {
    val installed1 = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.0.0")
    val testInstalled = installedApp(id = "inst-2", userId = "user-1", appId = "app-2", versionNumber = "1.0.0", isTest = true)
    every { installedAppRepository.findAllByUserId("user-1") } returns listOf(installed1, testInstalled)
    every { appRepository.findAllByIds(any()) } returns listOf(app1)
    stubVersions(v1, v2)

    val result = service.getInstalledApps("user-1")

    assertThat(result).hasSize(1)
    assertThat(result[0].installedAppId).isEqualTo("inst-1")
  }

  // endregion

  // region getInstalledApp

  @Test
  fun `getInstalledApp returns installed app info for valid user and installed app id`() {
    val installed = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.0.0")
    every { installedAppRepository.findById(InstalledAppId("inst-1")) } returns installed
    every { appRepository.findById(AppId("app-1")) } returns app1
    every { appVersionRepository.findByAppIdAndVersionNumber(AppId("app-1"), VersionNumber("1.0.0")) } returns v1
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(v1, v2)

    val result = service.getInstalledApp("user-1", "inst-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.installedAppId).isEqualTo("inst-1")
    assertThat(result.getOrNull()?.appName).isEqualTo("Alpha App")
    assertThat(result.getOrNull()?.installedVersion?.id?.value).isEqualTo("ver-1")
    assertThat(result.getOrNull()?.latestVersion?.id?.value).isEqualTo("ver-2")
  }

  @Test
  fun `getInstalledApp reports appActive false when the underlying app is deactivated`() {
    val deactivatedApp = app1.copy(status = AppStatus.INACTIVE)
    val installed = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.0.0")
    every { installedAppRepository.findById(InstalledAppId("inst-1")) } returns installed
    every { appRepository.findById(AppId("app-1")) } returns deactivatedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(AppId("app-1"), VersionNumber("1.0.0")) } returns v1
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(v1, v2)

    val result = service.getInstalledApp("user-1", "inst-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.appActive).isFalse()
  }

  @Test
  fun `getInstalledApp fails when installed app not found`() {
    every { installedAppRepository.findById(InstalledAppId("unknown")) } returns null

    val result = service.getInstalledApp("user-1", "unknown")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(UserAppStoreError.INSTALLED_APP_NOT_FOUND)
  }

  @Test
  fun `getInstalledApp fails when installed app belongs to another user`() {
    val installed = installedApp(id = "inst-1", userId = "user-2", appId = "app-1", versionNumber = "1.0.0")
    every { installedAppRepository.findById(InstalledAppId("inst-1")) } returns installed

    val result = service.getInstalledApp("user-1", "inst-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(UserAppStoreError.INSTALLED_APP_NOT_FOUND)
  }

  @Test
  fun `getInstalledApp fails when underlying app not found`() {
    val installed = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.0.0")
    every { installedAppRepository.findById(InstalledAppId("inst-1")) } returns installed
    every { appRepository.findById(AppId("app-1")) } returns null

    val result = service.getInstalledApp("user-1", "inst-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(UserAppStoreError.INSTALLED_APP_NOT_FOUND)
  }

  @Test
  fun `getInstalledApp fails when installed version not found`() {
    val installed = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.0.0")
    every { installedAppRepository.findById(InstalledAppId("inst-1")) } returns installed
    every { appRepository.findById(AppId("app-1")) } returns app1
    every { appVersionRepository.findByAppIdAndVersionNumber(AppId("app-1"), VersionNumber("1.0.0")) } returns null

    val result = service.getInstalledApp("user-1", "inst-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(UserAppStoreError.INSTALLED_APP_NOT_FOUND)
  }

  @Test
  fun `getInstalledApp falls back to installed version as latest when no newer version exists`() {
    val installed = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "2.0.0")
    every { installedAppRepository.findById(InstalledAppId("inst-1")) } returns installed
    every { appRepository.findById(AppId("app-1")) } returns app1
    every { appVersionRepository.findByAppIdAndVersionNumber(AppId("app-1"), VersionNumber("2.0.0")) } returns v2
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(v2)

    val result = service.getInstalledApp("user-1", "inst-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.installedVersion?.id?.value).isEqualTo("ver-2")
    assertThat(result.getOrNull()?.latestVersion?.id?.value).isEqualTo("ver-2")
  }

  // endregion

  // region installApp

  @Test
  fun `installApp succeeds for valid app with published version`() {
    every { appRepository.findById(AppId("app-1")) } returns app1
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(v1, v2)
    every { installedAppRepository.findByUserIdAndAppId("user-1", AppId("app-1")) } returns null
    justRun { installedAppRepository.save(any()) }

    val result = service.installApp("user-1", "app-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.userId).isEqualTo("user-1")
    assertThat(result.getOrNull()?.appId).isEqualTo(AppId("app-1"))
    assertThat(result.getOrNull()?.installedVersionNumber).isEqualTo(VersionNumber("2.0.0"))
    verify { installedAppRepository.save(any()) }
    verify { appConfiguration.ensureConfiguration(result.getOrNull()!!.id) }
  }

  @Test
  fun `installApp fails when app not found`() {
    every { appRepository.findById(AppId("unknown")) } returns null

    val result = service.installApp("user-1", "unknown")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(UserAppStoreError.APP_NOT_FOUND)
  }

  @Test
  fun `installApp fails when no published version exists`() {
    every { appRepository.findById(AppId("app-1")) } returns app1
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draft)

    val result = service.installApp("user-1", "app-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(UserAppStoreError.NO_PUBLISHED_VERSION)
  }

  @Test
  fun `installApp fails when app already installed`() {
    val existing = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.0.0")
    every { appRepository.findById(AppId("app-1")) } returns app1
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(v1, v2)
    every { installedAppRepository.findByUserIdAndAppId("user-1", AppId("app-1")) } returns existing

    val result = service.installApp("user-1", "app-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(UserAppStoreError.ALREADY_INSTALLED)
  }

  // endregion

  // region upgradeApp

  @Test
  fun `upgradeApp succeeds when newer version is available`() {
    val existing = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.0.0")
    every { installedAppRepository.findById(InstalledAppId("inst-1")) } returns existing
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(v1, v2)
    every { appVersionMigration.migrateInstallation(InstalledAppId("inst-1"), AppId("app-1"), VersionNumber("1.0.0"), VersionNumber("2.0.0")) } returns Unit.right()
    val savedSlot = slot<InstalledApp>()
    justRun { installedAppRepository.save(capture(savedSlot)) }

    val result = service.upgradeApp("user-1", "inst-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.installedVersionNumber).isEqualTo(VersionNumber("2.0.0"))
    assertThat(savedSlot.captured.installedVersionNumber).isEqualTo(VersionNumber("2.0.0"))
  }

  @Test
  fun `upgradeApp enqueues a recompute for every aggregation of the target version`() {
    val aggregation = AggregationDefinition(id = AggregationDefinitionId("agg-1"), name = "Total", function = AggregationFunction.SUM, sourceProperty = PropertyId("prop-1"))
    val entity = EntityDefinition(id = EntityDefinitionId("entity-1"), name = "Lauf", aggregations = listOf(aggregation))
    val existing = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.0.0")
    every { installedAppRepository.findById(InstalledAppId("inst-1")) } returns existing
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(v1, v2.copy(entityDefinitions = listOf(entity)))
    every { appVersionMigration.migrateInstallation(InstalledAppId("inst-1"), AppId("app-1"), VersionNumber("1.0.0"), VersionNumber("2.0.0")) } returns Unit.right()
    justRun { installedAppRepository.save(any()) }
    justRun { outboxPort.enqueue(any()) }

    val result = service.upgradeApp("user-1", "inst-1")

    assertThat(result.isRight()).isTrue()
    verify(exactly = 1) { outboxPort.enqueue(DomainOutboxEvent.RecomputeAggregation(installedAppId = "inst-1", aggregationDefinitionId = "agg-1")) }
  }

  @Test
  fun `upgradeApp aborts and does not persist when migration fails`() {
    val existing = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.0.0")
    every { installedAppRepository.findById(InstalledAppId("inst-1")) } returns existing
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(v1, v2)
    val migrationError = AppVersionMigrationStepFailedError("Order", "data-1", "2.0.0", "boom")
    every {
      appVersionMigration.migrateInstallation(InstalledAppId("inst-1"), AppId("app-1"), VersionNumber("1.0.0"), VersionNumber("2.0.0"))
    } returns migrationError.left()

    val result = service.upgradeApp("user-1", "inst-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(migrationError)
    verify(exactly = 0) { installedAppRepository.save(any()) }
  }

  @Test
  fun `upgradeApp fails when installed app not found`() {
    every { installedAppRepository.findById(InstalledAppId("unknown")) } returns null

    val result = service.upgradeApp("user-1", "unknown")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(UserAppStoreError.INSTALLED_APP_NOT_FOUND)
  }

  @Test
  fun `upgradeApp fails when installed app belongs to another user`() {
    val existing = installedApp(id = "inst-1", userId = "user-2", appId = "app-1", versionNumber = "1.0.0")
    every { installedAppRepository.findById(InstalledAppId("inst-1")) } returns existing

    val result = service.upgradeApp("user-1", "inst-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(UserAppStoreError.INSTALLED_APP_NOT_FOUND)
  }

  @Test
  fun `upgradeApp fails when already on latest version`() {
    val existing = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "2.0.0")
    every { installedAppRepository.findById(InstalledAppId("inst-1")) } returns existing
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(v1, v2)

    val result = service.upgradeApp("user-1", "inst-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(UserAppStoreError.ALREADY_UP_TO_DATE)
  }

  // endregion

  // region uninstallApp

  @Test
  fun `uninstallApp enqueues an outbox event instead of deleting synchronously`() {
    val existing = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.0.0")
    every { installedAppRepository.findById(InstalledAppId("inst-1")) } returns existing
    val enqueued = slot<DomainOutboxEvent.UninstallApp>()
    justRun { outboxPort.enqueue(capture(enqueued)) }

    val result = service.uninstallApp("user-1", "inst-1")

    assertThat(result.isRight()).isTrue()
    assertThat(enqueued.captured).isEqualTo(DomainOutboxEvent.UninstallApp(installedAppId = "inst-1", userId = "user-1"))
    verify(exactly = 0) { appDataRepository.deleteAllByInstalledAppId(any()) }
    verify(exactly = 0) { installedAppRepository.delete(any()) }
  }

  @Test
  fun `uninstallApp fails when installed app not found`() {
    every { installedAppRepository.findById(InstalledAppId("unknown")) } returns null

    val result = service.uninstallApp("user-1", "unknown")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(UserAppStoreError.INSTALLED_APP_NOT_FOUND)
    verify(exactly = 0) { outboxPort.enqueue(any()) }
  }

  @Test
  fun `uninstallApp fails when installed app belongs to another user`() {
    val existing = installedApp(id = "inst-1", userId = "user-2", appId = "app-1", versionNumber = "1.0.0")
    every { installedAppRepository.findById(InstalledAppId("inst-1")) } returns existing

    val result = service.uninstallApp("user-1", "inst-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(UserAppStoreError.INSTALLED_APP_NOT_FOUND)
    verify(exactly = 0) { outboxPort.enqueue(any()) }
  }

  // endregion

  // region appearance

  @Test
  fun `getInstalledApp prefers the user's color and icon over the developer's pick`() {
    val installed = installedApp().copy(color = AppColor.TEAL, icon = AppIcon.SWIM)
    every { installedAppRepository.findById(InstalledAppId("inst-1")) } returns installed
    every { appRepository.findById(AppId("app-1")) } returns app1.copy(color = AppColor.RED, icon = AppIcon.BOOK)
    every { appVersionRepository.findByAppIdAndVersionNumber(AppId("app-1"), VersionNumber("1.0.0")) } returns v1
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(v1)

    val info = service.getInstalledApp("user-1", "inst-1").getOrNull()!!

    assertThat(info.appColor).isEqualTo(AppColor.TEAL)
    assertThat(info.appIcon).isEqualTo(AppIcon.SWIM)
    assertThat(info.appearanceCustomized).isTrue()
  }

  @Test
  fun `getInstalledApps and navigation fall back to the developer's pick, then the defaults`() {
    val installed = listOf(installedApp(id = "inst-1", appId = "app-1"), installedApp(id = "inst-2", appId = "app-2").copy(icon = AppIcon.MOON))
    every { installedAppRepository.findAllByUserId("user-1") } returns installed
    every { appRepository.findAllByIds(any()) } returns listOf(app1.copy(color = AppColor.RED, icon = AppIcon.BOOK), app2)
    stubVersions(v1, v3)

    val infos = service.getInstalledApps("user-1").associateBy { it.installedAppId }
    val nav = service.getNavigationApps("user-1").associateBy { it.installedAppId }

    assertThat(infos.getValue("inst-1").appColor).isEqualTo(AppColor.RED)
    assertThat(infos.getValue("inst-1").appIcon).isEqualTo(AppIcon.BOOK)
    assertThat(infos.getValue("inst-1").appearanceCustomized).isFalse()
    assertThat(infos.getValue("inst-2").appColor).isEqualTo(AppColor.defaultFor(AppId("app-2")))
    assertThat(infos.getValue("inst-2").appIcon).isEqualTo(AppIcon.MOON)
    assertThat(nav.getValue("inst-1").icon).isEqualTo(AppIcon.BOOK)
    assertThat(nav.getValue("inst-2").icon).isEqualTo(AppIcon.MOON)
    assertThat(nav.getValue("inst-2").color).isEqualTo(AppColor.defaultFor(AppId("app-2")))
  }

  @Test
  fun `customizeAppearance stores only values that differ from the App's own and refreshes the navigation`() {
    val saved = slot<InstalledApp>()
    every { installedAppRepository.findById(InstalledAppId("inst-1")) } returns installedApp()
    every { appRepository.findById(AppId("app-1")) } returns app1.copy(color = AppColor.RED)
    justRun { installedAppRepository.save(capture(saved)) }
    every { installedAppRepository.findAllByUserId("user-1") } returns listOf(installedApp())
    every { appRepository.findAllByIds(any()) } returns listOf(app1.copy(color = AppColor.RED))
    assertThat(service.getNavigationApps("user-1").single().icon).isEqualTo(AppIcon.GRID)
    every { installedAppRepository.findAllByUserId("user-1") } returns listOf(installedApp().copy(icon = AppIcon.HEART))

    val result = service.customizeAppearance("user-1", "inst-1", AppColor.RED, AppIcon.HEART)

    assertThat(result.isRight()).isTrue()
    assertThat(saved.captured.color).isNull()
    assertThat(saved.captured.icon).isEqualTo(AppIcon.HEART)
    assertThat(service.getNavigationApps("user-1").single().icon).isEqualTo(AppIcon.HEART)
  }

  @Test
  fun `customizeAppearance with no values resets the installation to the App's appearance`() {
    val saved = slot<InstalledApp>()
    every { installedAppRepository.findById(InstalledAppId("inst-1")) } returns installedApp().copy(color = AppColor.TEAL, icon = AppIcon.SWIM)
    every { appRepository.findById(AppId("app-1")) } returns app1
    justRun { installedAppRepository.save(capture(saved)) }

    service.customizeAppearance("user-1", "inst-1", null, null)

    assertThat(saved.captured.color).isNull()
    assertThat(saved.captured.icon).isNull()
  }

  @Test
  fun `customizeAppearance fails for an installation of another user`() {
    every { installedAppRepository.findById(InstalledAppId("inst-1")) } returns installedApp(userId = "user-2")

    val result = service.customizeAppearance("user-1", "inst-1", AppColor.TEAL, AppIcon.SWIM)

    assertThat(result).isEqualTo(UserAppStoreError.INSTALLED_APP_NOT_FOUND.left())
    verify(exactly = 0) { installedAppRepository.save(any()) }
  }

  // endregion

  // region handle(UninstallApp)

  @Test
  fun `handle uninstall app deletes app data, aggregation values and installed app`() {
    val existing = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.0.0")
    every { installedAppRepository.findById(InstalledAppId("inst-1")) } returns existing
    justRun { appDataRepository.deleteAllByInstalledAppId(InstalledAppId("inst-1")) }
    justRun { aggregationRepository.deleteAllByInstalledAppId(InstalledAppId("inst-1")) }
    justRun { installedAppRepository.delete(InstalledAppId("inst-1")) }

    val result = service.handle(DomainOutboxEvent.UninstallApp(installedAppId = "inst-1", userId = "user-1"))

    assertThat(result.isRight()).isTrue()
    verify { appDataRepository.deleteAllByInstalledAppId(InstalledAppId("inst-1")) }
    verify { aggregationRepository.deleteAllByInstalledAppId(InstalledAppId("inst-1")) }
    verify { installedAppRepository.delete(InstalledAppId("inst-1")) }
  }

  @Test
  fun `handle uninstall app is a no-op success when the installed app was already processed or deleted`() {
    every { installedAppRepository.findById(InstalledAppId("missing")) } returns null

    val result = service.handle(DomainOutboxEvent.UninstallApp(installedAppId = "missing", userId = "user-1"))

    assertThat(result.isRight()).isTrue()
    verify(exactly = 0) { appDataRepository.deleteAllByInstalledAppId(any()) }
    verify(exactly = 0) { installedAppRepository.delete(any()) }
  }

  // endregion

  companion object {
    fun installedApp(
      id: String = "inst-1",
      userId: String = "user-1",
      appId: String = "app-1",
      versionNumber: String = "1.0.0",
      isTest: Boolean = false,
    ) = InstalledApp(
      id = InstalledAppId(id),
      userId = userId,
      appId = AppId(appId),
      installedVersionNumber = VersionNumber(versionNumber),
      installedAt = Instant.now(),
      isTest = isTest,
    )
  }
}
