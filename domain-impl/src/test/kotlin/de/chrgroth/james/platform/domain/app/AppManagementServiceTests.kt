package de.chrgroth.james.platform.domain.app

import de.chrgroth.james.platform.domain.error.AppError
import de.chrgroth.james.platform.domain.model.app.App
import de.chrgroth.james.platform.domain.model.app.AppColor
import de.chrgroth.james.platform.domain.model.app.AppIcon
import de.chrgroth.james.platform.domain.model.app.AppId
import de.chrgroth.james.platform.domain.model.app.AppName
import de.chrgroth.james.platform.domain.model.app.AppStatus
import de.chrgroth.james.platform.domain.model.app.AppVersion
import de.chrgroth.james.platform.domain.model.app.AppVersionId
import de.chrgroth.james.platform.domain.model.app.AppVersionStatus
import de.chrgroth.james.platform.domain.model.app.InstalledApp
import de.chrgroth.james.platform.domain.model.app.InstalledAppId
import de.chrgroth.james.platform.domain.model.app.VersionNumber
import de.chrgroth.james.platform.domain.outbox.DomainOutboxEvent
import de.chrgroth.james.platform.domain.port.`in`.app.NavigationApp
import de.chrgroth.james.platform.domain.port.out.app.AppDataRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.AppRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.AppVersionRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.InstalledAppRepositoryPort
import de.chrgroth.james.platform.domain.port.out.infra.OutboxPort
import de.chrgroth.james.platform.domain.port.out.readmodel.AggregationRepositoryPort
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant

class AppManagementServiceTests {

  private val appRepository: AppRepositoryPort = mockk()
  private val appVersionRepository: AppVersionRepositoryPort = mockk()
  private val installedAppRepository: InstalledAppRepositoryPort = mockk()
  private val appDataRepository: AppDataRepositoryPort = mockk()
  private val aggregationRepository: AggregationRepositoryPort = mockk()
  private val outbox: OutboxPort = mockk()
  private val navigationCache = NavigationAppCache()
  private val service: AppManagementService =
    AppManagementService(appRepository, appVersionRepository, installedAppRepository, appDataRepository, aggregationRepository, outbox, navigationCache)

  private val existingApp = app(id = "app-1", name = "My App", developerId = "dev-1")

  // region listApps

  @Test
  fun `listApps returns apps for developer from repository`() {
    every { appRepository.findAllByDeveloperId("dev-1") } returns listOf(existingApp)

    val result = service.listApps("dev-1")

    assertThat(result).containsExactly(existingApp)
  }

  @Test
  fun `listApps returns empty list when developer has no apps`() {
    every { appRepository.findAllByDeveloperId("dev-1") } returns emptyList()

    val result = service.listApps("dev-1")

    assertThat(result).isEmpty()
  }

  @Test
  fun `listApps does not return apps belonging to other developers`() {
    val otherApp = app(id = "app-2", name = "Other App", developerId = "dev-2")
    every { appRepository.findAllByDeveloperId("dev-1") } returns emptyList()
    every { appRepository.findAllByDeveloperId("dev-2") } returns listOf(otherApp)

    val result = service.listApps("dev-1")

    assertThat(result).isEmpty()
  }

  // endregion

  // region createApp

  @Test
  fun `createApp succeeds with valid name`() {
    every { appRepository.findByName(AppName("New App")) } returns null
    justRun { appRepository.save(any()) }

    val result = service.createApp("New App", null, "dev-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.name).isEqualTo(AppName("New App"))
    assertThat(result.getOrNull()?.developerId).isEqualTo("dev-1")
    assertThat(result.getOrNull()?.status).isEqualTo(AppStatus.ACTIVE)
    assertThat(result.getOrNull()?.description).isNull()
  }

  @Test
  fun `createApp stores description when provided`() {
    every { appRepository.findByName(AppName("New App")) } returns null
    justRun { appRepository.save(any()) }

    val result = service.createApp("New App", "A description", "dev-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.description).isEqualTo("A description")
  }

  @Test
  fun `createApp discards blank description`() {
    every { appRepository.findByName(AppName("New App")) } returns null
    justRun { appRepository.save(any()) }

    val result = service.createApp("New App", "   ", "dev-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.description).isNull()
  }

  @Test
  fun `createApp fails when name is blank`() {
    val result = service.createApp("  ", null, "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.BLANK_INPUT)
  }

  @Test
  fun `createApp fails when name already exists`() {
    every { appRepository.findByName(AppName("My App")) } returns existingApp

    val result = service.createApp("My App", null, "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.APP_NAME_ALREADY_EXISTS)
  }

  @Test
  fun `createApp generates unique id`() {
    every { appRepository.findByName(AppName("App A")) } returns null
    every { appRepository.findByName(AppName("App B")) } returns null
    justRun { appRepository.save(any()) }

    val resultA = service.createApp("App A", null, "dev-1")
    val resultB = service.createApp("App B", null, "dev-1")

    assertThat(resultA.getOrNull()?.id).isNotEqualTo(resultB.getOrNull()?.id)
  }

  // endregion

  // region getApp

  @Test
  fun `getApp returns app when found and owned by developer`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp

    val result = service.getApp("app-1", "dev-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).isEqualTo(existingApp)
  }

  @Test
  fun `getApp fails when app not found`() {
    every { appRepository.findById(AppId("unknown")) } returns null

    val result = service.getApp("unknown", "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.APP_NOT_FOUND)
  }

  @Test
  fun `getApp fails when app belongs to another developer`() {
    val otherApp = app(id = "app-2", name = "Other App", developerId = "dev-2")
    every { appRepository.findById(AppId("app-2")) } returns otherApp

    val result = service.getApp("app-2", "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.APP_NOT_FOUND)
  }

  // endregion

  // region updateApp

  @Test
  fun `updateApp succeeds with new name`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appRepository.findByName(AppName("Updated App")) } returns null
    justRun { appRepository.save(any()) }

    val result = service.updateApp("app-1", "Updated App", "New description", "dev-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.name).isEqualTo(AppName("Updated App"))
    assertThat(result.getOrNull()?.description).isEqualTo("New description")
  }

  @Test
  fun `updateApp drops the cached navigation of every user`() {
    val now = Instant.now()
    navigationCache.put("user-1", now, listOf(NavigationApp("inst-1", "My App", AppColor.BLUE, AppIcon.GRID)))
    navigationCache.put("user-2", now, emptyList())
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appRepository.findByName(AppName("Updated App")) } returns null
    justRun { appRepository.save(any()) }

    service.updateApp("app-1", "Updated App", null, "dev-1", AppColor.GREEN, AppIcon.HEART)

    assertThat(navigationCache.get("user-1", now)).isNull()
    assertThat(navigationCache.get("user-2", now)).isNull()
  }

  @Test
  fun `updateApp sets color and icon and keeps them when none are given`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appRepository.findByName(AppName("My App")) } returns existingApp
    justRun { appRepository.save(any()) }

    val picked = service.updateApp("app-1", "My App", null, "dev-1", AppColor.TEAL, AppIcon.SWIM).getOrNull()!!
    every { appRepository.findById(AppId("app-1")) } returns picked
    val kept = service.updateApp("app-1", "My App", null, "dev-1").getOrNull()!!

    assertThat(picked.effectiveColor).isEqualTo(AppColor.TEAL)
    assertThat(picked.effectiveIcon).isEqualTo(AppIcon.SWIM)
    assertThat(kept.icon).isEqualTo(AppIcon.SWIM)
    assertThat(existingApp.effectiveIcon).isEqualTo(AppIcon.GRID)
  }

  @Test
  fun `updateApp succeeds when name is unchanged`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appRepository.findByName(AppName("My App")) } returns existingApp
    justRun { appRepository.save(any()) }

    val result = service.updateApp("app-1", "My App", null, "dev-1")

    assertThat(result.isRight()).isTrue()
  }

  @Test
  fun `updateApp clears description when blank`() {
    val appWithDescription = existingApp.copy(description = "Old description")
    every { appRepository.findById(AppId("app-1")) } returns appWithDescription
    every { appRepository.findByName(AppName("My App")) } returns appWithDescription
    justRun { appRepository.save(any()) }

    val result = service.updateApp("app-1", "My App", "  ", "dev-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.description).isNull()
  }

  @Test
  fun `updateApp fails when name is blank`() {
    val result = service.updateApp("app-1", "  ", null, "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.BLANK_INPUT)
  }

  @Test
  fun `updateApp fails when app not found`() {
    every { appRepository.findById(AppId("unknown")) } returns null

    val result = service.updateApp("unknown", "New Name", null, "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.APP_NOT_FOUND)
  }

  @Test
  fun `updateApp fails when app belongs to another developer`() {
    val otherApp = app(id = "app-2", name = "Other App", developerId = "dev-2")
    every { appRepository.findById(AppId("app-2")) } returns otherApp

    val result = service.updateApp("app-2", "New Name", null, "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.APP_NOT_FOUND)
  }

  @Test
  fun `updateApp fails when new name already taken by another app`() {
    val otherApp = app(id = "app-2", name = "Other App", developerId = "dev-2")
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appRepository.findByName(AppName("Other App")) } returns otherApp

    val result = service.updateApp("app-1", "Other App", null, "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.APP_NAME_ALREADY_EXISTS)
  }

  @Test
  fun `updateApp fails when app is inactive`() {
    val inactiveApp = existingApp.copy(status = AppStatus.INACTIVE)
    every { appRepository.findById(AppId("app-1")) } returns inactiveApp

    val result = service.updateApp("app-1", "New Name", null, "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.APP_INACTIVE)
  }

  // endregion

  // region deactivateApp

  @Test
  fun `deactivateApp succeeds for active app`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    justRun { appRepository.save(any()) }
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns emptyList()

    val result = service.deactivateApp("app-1", "dev-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.app?.status).isEqualTo(AppStatus.INACTIVE)
    assertThat(result.getOrNull()?.activeInstallationCount).isZero()
    verify { appRepository.save(match { it.status == AppStatus.INACTIVE }) }
  }

  @Test
  fun `deactivateApp returns active installation count without blocking deactivation`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    justRun { appRepository.save(any()) }
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns listOf(
      installedApp(id = "installed-1"),
      installedApp(id = "installed-2"),
    )

    val result = service.deactivateApp("app-1", "dev-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.app?.status).isEqualTo(AppStatus.INACTIVE)
    assertThat(result.getOrNull()?.activeInstallationCount).isEqualTo(2)
  }

  @Test
  fun `deactivateApp excludes test installations from active installation count`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    justRun { appRepository.save(any()) }
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns listOf(
      installedApp(id = "installed-1"),
      installedApp(id = "installed-2", isTest = true),
    )

    val result = service.deactivateApp("app-1", "dev-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.activeInstallationCount).isEqualTo(1)
  }

  @Test
  fun `deactivateApp fails when app not found`() {
    every { appRepository.findById(AppId("unknown")) } returns null

    val result = service.deactivateApp("unknown", "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.APP_NOT_FOUND)
  }

  @Test
  fun `deactivateApp fails when app belongs to another developer`() {
    val otherApp = app(id = "app-2", name = "Other App", developerId = "dev-2")
    every { appRepository.findById(AppId("app-2")) } returns otherApp

    val result = service.deactivateApp("app-2", "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.APP_NOT_FOUND)
  }

  @Test
  fun `deactivateApp fails when app is already inactive`() {
    val inactiveApp = existingApp.copy(status = AppStatus.INACTIVE)
    every { appRepository.findById(AppId("app-1")) } returns inactiveApp

    val result = service.deactivateApp("app-1", "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.ALREADY_INACTIVE)
  }

  // endregion

  // region activateApp

  @Test
  fun `activateApp succeeds for inactive app`() {
    val inactiveApp = existingApp.copy(status = AppStatus.INACTIVE)
    every { appRepository.findById(AppId("app-1")) } returns inactiveApp
    justRun { appRepository.save(any()) }

    val result = service.activateApp("app-1", "dev-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.status).isEqualTo(AppStatus.ACTIVE)
    verify { appRepository.save(match { it.status == AppStatus.ACTIVE }) }
  }

  @Test
  fun `activateApp fails when app not found`() {
    every { appRepository.findById(AppId("unknown")) } returns null

    val result = service.activateApp("unknown", "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.APP_NOT_FOUND)
  }

  @Test
  fun `activateApp fails when app belongs to another developer`() {
    val otherApp = app(id = "app-2", name = "Other App", developerId = "dev-2", status = AppStatus.INACTIVE)
    every { appRepository.findById(AppId("app-2")) } returns otherApp

    val result = service.activateApp("app-2", "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.APP_NOT_FOUND)
  }

  @Test
  fun `activateApp fails when app is already active`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp

    val result = service.activateApp("app-1", "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.ALREADY_ACTIVE)
  }

  // endregion

  // region deleteApp

  @Test
  fun `deleteApp enqueues a DeleteApp outbox event when no installations exist`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns emptyList()
    justRun { outbox.enqueue(any()) }

    val result = service.deleteApp("app-1", "dev-1")

    assertThat(result.isRight()).isTrue()
    verify { outbox.enqueue(DomainOutboxEvent.DeleteApp(appId = "app-1", developerId = "dev-1")) }
    verify(exactly = 0) { appRepository.delete(any()) }
  }

  @Test
  fun `deleteApp fails when app not found`() {
    every { appRepository.findById(AppId("unknown")) } returns null

    val result = service.deleteApp("unknown", "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.APP_NOT_FOUND)
  }

  @Test
  fun `deleteApp fails when app belongs to another developer`() {
    val otherApp = app(id = "app-2", name = "Other App", developerId = "dev-2")
    every { appRepository.findById(AppId("app-2")) } returns otherApp

    val result = service.deleteApp("app-2", "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.APP_NOT_FOUND)
  }

  @Test
  fun `deleteApp is blocked when active installations exist`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns listOf(installedApp(id = "installed-1"))

    val result = service.deleteApp("app-1", "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.HAS_ACTIVE_INSTALLATIONS)
    verify(exactly = 0) { outbox.enqueue(any()) }
  }

  @Test
  fun `deleteApp is blocked when installation exists regardless of app status`() {
    val inactiveApp = existingApp.copy(status = AppStatus.INACTIVE)
    every { appRepository.findById(AppId("app-1")) } returns inactiveApp
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns listOf(installedApp(id = "installed-1"))

    val result = service.deleteApp("app-1", "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.HAS_ACTIVE_INSTALLATIONS)
  }

  @Test
  fun `deleteApp is not blocked when only test installations exist`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns listOf(installedApp(id = "installed-1", isTest = true))
    justRun { outbox.enqueue(any()) }

    val result = service.deleteApp("app-1", "dev-1")

    assertThat(result.isRight()).isTrue()
    verify { outbox.enqueue(DomainOutboxEvent.DeleteApp(appId = "app-1", developerId = "dev-1")) }
  }

  // endregion

  // region handle(DeleteApp)

  @Test
  fun `handle DeleteApp cascades version deletion and deletes the app`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns emptyList()
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(
      version(id = "ver-1"),
      version(id = "ver-2"),
    )
    justRun { appVersionRepository.delete(any()) }
    justRun { appRepository.delete(any()) }

    val result = service.handle(DomainOutboxEvent.DeleteApp(appId = "app-1", developerId = "dev-1"))

    assertThat(result.isRight()).isTrue()
    verify { appVersionRepository.delete(AppVersionId("ver-1")) }
    verify { appVersionRepository.delete(AppVersionId("ver-2")) }
    verify { appRepository.delete(AppId("app-1")) }
  }

  @Test
  fun `handle DeleteApp succeeds when app has no versions`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns emptyList()
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns emptyList()
    justRun { appRepository.delete(any()) }

    val result = service.handle(DomainOutboxEvent.DeleteApp(appId = "app-1", developerId = "dev-1"))

    assertThat(result.isRight()).isTrue()
    verify { appRepository.delete(AppId("app-1")) }
  }

  @Test
  fun `handle DeleteApp cleans up any leftover test installations and their app data`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns listOf(installedApp(id = "installed-1", isTest = true))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns emptyList()
    justRun { appDataRepository.deleteAllByInstalledAppId(any()) }
    justRun { aggregationRepository.deleteAllByInstalledAppId(any()) }
    justRun { installedAppRepository.delete(any()) }
    justRun { appRepository.delete(any()) }

    val result = service.handle(DomainOutboxEvent.DeleteApp(appId = "app-1", developerId = "dev-1"))

    assertThat(result.isRight()).isTrue()
    verify { appDataRepository.deleteAllByInstalledAppId(InstalledAppId("installed-1")) }
    verify { aggregationRepository.deleteAllByInstalledAppId(InstalledAppId("installed-1")) }
    verify { installedAppRepository.delete(InstalledAppId("installed-1")) }
    verify { appRepository.delete(AppId("app-1")) }
  }

  @Test
  fun `handle DeleteApp treats an already deleted app as already processed`() {
    every { appRepository.findById(AppId("app-1")) } returns null

    val result = service.handle(DomainOutboxEvent.DeleteApp(appId = "app-1", developerId = "dev-1"))

    assertThat(result.isRight()).isTrue()
    verify(exactly = 0) { appRepository.delete(any()) }
  }

  // endregion

  // region getActiveInstallationCount

  @Test
  fun `getActiveInstallationCount returns number of installations`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns listOf(
      installedApp(id = "installed-1"),
      installedApp(id = "installed-2"),
    )

    val result = service.getActiveInstallationCount("app-1", "dev-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).isEqualTo(2)
  }

  @Test
  fun `getActiveInstallationCount excludes test installations`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns listOf(
      installedApp(id = "installed-1"),
      installedApp(id = "installed-2", isTest = true),
    )

    val result = service.getActiveInstallationCount("app-1", "dev-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).isEqualTo(1)
  }

  @Test
  fun `getActiveInstallationCount returns zero when no installations exist`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns emptyList()

    val result = service.getActiveInstallationCount("app-1", "dev-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).isZero()
  }

  @Test
  fun `getActiveInstallationCount fails when app not found`() {
    every { appRepository.findById(AppId("unknown")) } returns null

    val result = service.getActiveInstallationCount("unknown", "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.APP_NOT_FOUND)
  }

  @Test
  fun `getActiveInstallationCount fails when app belongs to another developer`() {
    val otherApp = app(id = "app-2", name = "Other App", developerId = "dev-2")
    every { appRepository.findById(AppId("app-2")) } returns otherApp

    val result = service.getActiveInstallationCount("app-2", "dev-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppError.APP_NOT_FOUND)
  }

  // endregion

  companion object {
    fun app(id: String = "app-1", name: String = "Test App", status: AppStatus = AppStatus.ACTIVE, developerId: String = "dev-1") = App(
      id = AppId(id),
      name = AppName(name),
      description = null,
      developerId = developerId,
      status = status,
      createdAt = Instant.now(),
      updatedAt = Instant.now(),
    )

    fun version(
      id: String = "ver-1",
      appId: String = "app-1",
      versionNumber: String? = null,
      status: AppVersionStatus = AppVersionStatus.DRAFT,
      createdAt: Instant = Instant.now(),
    ) = AppVersion(
      id = AppVersionId(id),
      appId = AppId(appId),
      versionNumber = versionNumber?.let { VersionNumber(it) },
      releaseNotes = null,
      entityDefinitions = emptyList(),
      reports = emptyList(),
      status = status,
      createdAt = createdAt,
    )

    fun installedApp(id: String = "installed-1", userId: String = "user-1", appId: String = "app-1", isTest: Boolean = false) = InstalledApp(
      id = InstalledAppId(id),
      userId = userId,
      appId = AppId(appId),
      installedVersionNumber = VersionNumber("1.0.0"),
      installedAt = Instant.now(),
      isTest = isTest,
    )
  }
}
