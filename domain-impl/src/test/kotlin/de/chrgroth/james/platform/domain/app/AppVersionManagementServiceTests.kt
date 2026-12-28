package de.chrgroth.james.platform.domain.app

import de.chrgroth.james.platform.domain.model.app.AppVersion
import de.chrgroth.james.platform.domain.error.DomainError
import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.chrgroth.james.platform.domain.app.AppManagementServiceTests.Companion.app
import de.chrgroth.james.platform.domain.app.AppManagementServiceTests.Companion.version
import de.chrgroth.james.platform.domain.app.UserAppStoreServiceTests.Companion.installedApp
import de.chrgroth.james.platform.domain.error.AppVersionError
import de.chrgroth.james.platform.domain.error.AppVersionMigrationStepFailedError
import de.chrgroth.james.platform.domain.error.ExpressionErrorCode
import de.chrgroth.james.platform.domain.error.InvalidExpressionError
import de.chrgroth.james.platform.domain.error.DisplayTextInvalidError
import de.chrgroth.james.platform.domain.error.InvalidAggregationDefinitionError
import de.chrgroth.james.platform.domain.error.InvalidMigrationStepError
import de.chrgroth.james.platform.domain.error.InvalidReferenceLookupError
import de.chrgroth.james.platform.domain.error.InvalidConfigurationError
import de.chrgroth.james.platform.domain.error.InvalidObjectStructureError
import de.chrgroth.james.platform.domain.model.app.AggregationDefinition
import de.chrgroth.james.platform.domain.model.app.AggregationDefinitionId
import de.chrgroth.james.platform.domain.model.app.AggregationFunction
import de.chrgroth.james.platform.domain.model.app.AppId
import de.chrgroth.james.platform.domain.model.app.AppStatus
import de.chrgroth.james.platform.domain.model.app.AppVersionId
import de.chrgroth.james.platform.domain.model.app.AppVersionStatus
import de.chrgroth.james.platform.domain.model.app.ComputedProperty
import de.chrgroth.james.platform.domain.model.app.ComputedPropertyId
import de.chrgroth.james.platform.domain.model.app.DistanceGranularity
import de.chrgroth.james.platform.domain.model.app.EntityDefinition
import de.chrgroth.james.platform.domain.model.app.EntityDefinitionId
import de.chrgroth.james.platform.domain.model.app.InstalledApp
import de.chrgroth.james.platform.domain.model.app.InstalledAppId
import de.chrgroth.james.platform.domain.model.app.MigrationPreviewSample
import de.chrgroth.james.platform.domain.model.app.MigrationStep
import de.chrgroth.james.platform.domain.model.app.MigrationStepId
import de.chrgroth.james.platform.domain.model.app.Property
import de.chrgroth.james.platform.domain.model.app.PropertyConstraint
import de.chrgroth.james.platform.domain.model.app.PropertyId
import de.chrgroth.james.platform.domain.model.app.PropertyInputHints
import de.chrgroth.james.platform.domain.model.app.PropertyType
import de.chrgroth.james.platform.domain.model.app.PropertyUnit
import de.chrgroth.james.platform.domain.model.app.ReferenceLookup
import de.chrgroth.james.platform.domain.model.app.Report
import de.chrgroth.james.platform.domain.model.app.ReportId
import de.chrgroth.james.platform.domain.model.app.ReportDefinitionErrorCode
import de.chrgroth.james.platform.domain.model.app.DiffLineStatus
import de.chrgroth.james.platform.domain.error.InvalidReportDefinitionError
import de.chrgroth.james.platform.domain.error.InvalidReportsError
import de.chrgroth.james.platform.domain.model.app.TimeBucket
import de.chrgroth.james.platform.domain.model.app.TimeGranularity
import de.chrgroth.james.platform.domain.model.app.UnitFamily
import de.chrgroth.james.platform.domain.model.app.VersionNumber
import de.chrgroth.james.platform.domain.model.app.SortCriteria
import de.chrgroth.james.platform.domain.model.app.SortDirection
import de.chrgroth.james.platform.domain.error.PropertyConstraintViolation
import de.chrgroth.james.platform.domain.outbox.DomainOutboxEvent
import de.chrgroth.james.platform.domain.port.`in`.app.AggregationInput
import de.chrgroth.james.platform.domain.port.`in`.app.MigrationStepInput
import de.chrgroth.james.platform.domain.port.`in`.app.AppVersionMigrationPort
import de.chrgroth.james.platform.domain.port.`in`.app.PropertyConstraintPort
import de.chrgroth.james.platform.domain.port.out.app.AppRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.AppVersionRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.InstalledAppRepositoryPort
import de.chrgroth.james.platform.domain.port.out.infra.OutboxPort
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource
import java.time.Instant
import java.time.MonthDay
import java.util.stream.Stream

class AppVersionManagementServiceTests {

  enum class NotFoundTarget { VERSION, ENTITY, PROPERTY }

  private val appRepository: AppRepositoryPort = mockk()
  private val appVersionRepository: AppVersionRepositoryPort = mockk()
  private val propertyConstraintPort: PropertyConstraintPort = mockk()
  private val installedAppRepository: InstalledAppRepositoryPort = mockk()
  private val appVersionMigration: AppVersionMigrationPort = mockk {
    every { migrateInstallation(any(), any(), any(), any()) } returns Unit.right()
    every { dryRunMigration(any(), any()) } returns Unit.right()
  }
  private val outbox: OutboxPort = mockk {
    justRun { enqueue(any()) }
  }
  private val service: AppVersionManagementService =
    AppVersionManagementService(appRepository, appVersionRepository, propertyConstraintPort, installedAppRepository, appVersionMigration, outbox, mockk(relaxed = true), NavigationAppCache())

  /** A migration step for property `p-1`, making an entity carry a (compensating) migration. */
  private val fillStep = MigrationStep.FillEmptyValue(MigrationStepId("m-fill"), PropertyId("p-1"), "x")

  private val existingApp = app(id = "app-1", name = "My App")
  private val draftVersion = version(id = "ver-1", appId = "app-1", versionNumber = null, status = AppVersionStatus.DRAFT)
  private val publishedVersion = version(id = "ver-2", appId = "app-1", versionNumber = "1.1.0", status = AppVersionStatus.PUBLISHED)
  private val draftVersionWithNewEntity = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-new"), name = "NewEntity")))
  private val releaseNotes = "Initial release notes."

  init {
    // Default: app "app-1" is active, as most tests below only exercise version/entity/property/report mutations and don't care about app status.
    every { appRepository.findById(AppId("app-1")) } returns existingApp
  }

  // region listVersions

  @Test
  fun `listVersions returns all versions for app`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion, publishedVersion)

    val result = service.listVersions("app-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).containsExactly(draftVersion, publishedVersion)
  }

  @Test
  fun `listVersions returns draft first then published sorted by createdAt descending`() {
    val olderPublished = version(id = "ver-3", appId = "app-1", versionNumber = "0.1.0", status = AppVersionStatus.PUBLISHED)
      .copy(createdAt = publishedVersion.createdAt.minusSeconds(100))
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(olderPublished, publishedVersion, draftVersion)

    val result = service.listVersions("app-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).containsExactly(draftVersion, publishedVersion, olderPublished)
  }

  @Test
  fun `listVersions fails when app not found`() {
    every { appRepository.findById(AppId("unknown")) } returns null

    val result = service.listVersions("unknown")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.APP_NOT_FOUND)
  }

  // endregion

  // region createVersion

  @Test
  fun `createVersion creates fresh draft when no versions exist`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns emptyList()
    justRun { appVersionRepository.save(any()) }

    val result = service.createVersion("app-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.versionNumber).isNull()
    assertThat(result.getOrNull()?.status).isEqualTo(AppVersionStatus.DRAFT)
  }

  @Test
  fun `createVersion copies from latest published version when one exists`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(publishedVersion)
    justRun { appVersionRepository.save(any()) }

    val result = service.createVersion("app-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.versionNumber).isNull()
    assertThat(result.getOrNull()?.status).isEqualTo(AppVersionStatus.DRAFT)
    assertThat(result.getOrNull()?.appId).isEqualTo(AppId("app-1"))
  }

  @Test
  fun `createVersion copies entity definitions and reports from latest published version`() {
    val entityDef = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val report = Report(id = ReportId("r-1"), name = "Sales Report")
    val publishedWithContent = publishedVersion.copy(entityDefinitions = listOf(entityDef), reports = listOf(report))
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(publishedWithContent)
    justRun { appVersionRepository.save(any()) }

    val result = service.createVersion("app-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.entityDefinitions).isEqualTo(listOf(entityDef))
    assertThat(result.getOrNull()?.reports).isEqualTo(listOf(report))
    assertThat(result.getOrNull()?.releaseNotes).isNull()
  }

  @Test
  fun `createVersion does not carry over migration steps of the latest published version`() {
    val step = MigrationStep.FillEmptyValue(MigrationStepId("m-1"), PropertyId("p-1"), "0")
    val entityDef = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", migrationSteps = listOf(step))
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(publishedVersion.copy(entityDefinitions = listOf(entityDef)))
    justRun { appVersionRepository.save(any()) }

    val result = service.createVersion("app-1")

    val draftEntity = result.getOrNull()!!.entityDefinitions.single()
    assertThat(draftEntity.migrationSteps).isEmpty()
    assertThat(draftEntity.copy(migrationSteps = listOf(step))).isEqualTo(entityDef)
  }

  @Test
  fun `createVersion fails when app not found`() {
    every { appRepository.findById(AppId("unknown")) } returns null

    val result = service.createVersion("unknown")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.APP_NOT_FOUND)
  }

  @Test
  fun `createVersion fails when a draft version already exists for the app`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion)

    val result = service.createVersion("app-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.DRAFT_VERSION_ALREADY_EXISTS)
  }

  @Test
  fun `createVersion fails when app is inactive`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp.copy(status = AppStatus.INACTIVE)

    val result = service.createVersion("app-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.APP_INACTIVE)
  }

  // endregion

  // region getVersion

  @Test
  fun `getVersion returns version when found and belongs to app`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion

    val result = service.getVersion("app-1", "ver-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).isEqualTo(draftVersion)
  }

  @Test
  fun `getVersion fails when version not found`() {
    every { appVersionRepository.findById(AppVersionId("unknown")) } returns null

    val result = service.getVersion("app-1", "unknown")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.VERSION_NOT_FOUND)
  }

  @Test
  fun `getVersion fails when version belongs to different app`() {
    val versionOfOtherApp = version(id = "ver-1", appId = "app-2")
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns versionOfOtherApp

    val result = service.getVersion("app-1", "ver-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.VERSION_NOT_FOUND)
  }

  // endregion

  // region publishVersion

  @Test
  fun `publishVersion succeeds as first version with any bump type`() {
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion)
    justRun { appVersionRepository.save(any()) }

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.status).isEqualTo(AppVersionStatus.PUBLISHED)
    assertThat(result.getOrNull()?.versionNumber).isEqualTo(VersionNumber(AppVersionManagementService.FIRST_VERSION))
    verify { appVersionRepository.save(match { it.status == AppVersionStatus.PUBLISHED && it.versionNumber == VersionNumber(AppVersionManagementService.FIRST_VERSION) }) }
  }

  @Test
  fun `publishVersion saves release notes in published version`() {
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion)
    justRun { appVersionRepository.save(any()) }

    val result = service.publishVersion("app-1", "BUGFIX", "  My release notes  ")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.releaseNotes).isEqualTo("My release notes")
    verify { appVersionRepository.save(match { it.releaseNotes == "My release notes" }) }
  }

  @Test
  fun `publishVersion fails when release notes are blank`() {
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion)
    listOf("", "   ").forEach { blankNotes ->
      val result = service.publishVersion("app-1", "BUGFIX", blankNotes)
      assertThat(result.isLeft()).withFailMessage { "Expected failure for notes: '$blankNotes'" }.isTrue()
      assertThat(result.leftOrNull()).withFailMessage { "Expected BLANK_RELEASE_NOTES for: '$blankNotes'" }
        .isEqualTo(AppVersionError.BLANK_RELEASE_NOTES)
    }
  }

  @Test
  fun `updateReleaseNotes replaces notes of a published version`() {
    every { appVersionRepository.findById(publishedVersion.id) } returns publishedVersion
    justRun { appVersionRepository.save(any()) }

    val result = service.updateReleaseNotes(publishedVersion.appId.value, publishedVersion.id.value, "  Fixed notes  ")

    assertThat(result.getOrNull()?.releaseNotes).isEqualTo("Fixed notes")
    verify { appVersionRepository.save(match { it.id == publishedVersion.id && it.releaseNotes == "Fixed notes" }) }
  }

  @Test
  fun `updateReleaseNotes rejects drafts and blank notes`() {
    every { appVersionRepository.findById(draftVersion.id) } returns draftVersion
    every { appVersionRepository.findById(publishedVersion.id) } returns publishedVersion

    assertThat(service.updateReleaseNotes(draftVersion.appId.value, draftVersion.id.value, "Notes").leftOrNull()).isEqualTo(AppVersionError.VERSION_NOT_PUBLISHED)
    assertThat(service.updateReleaseNotes(publishedVersion.appId.value, publishedVersion.id.value, "  ").leftOrNull()).isEqualTo(AppVersionError.BLANK_RELEASE_NOTES)
    verify(exactly = 0) { appVersionRepository.save(any()) }
  }

  @Test
  fun `publishVersion succeeds as feature bump`() {
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersionWithNewEntity, publishedVersion)
    justRun { appVersionRepository.save(any()) }
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns emptyList()

    val result = service.publishVersion("app-1", "FEATURE", releaseNotes)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.status).isEqualTo(AppVersionStatus.PUBLISHED)
    assertThat(result.getOrNull()?.versionNumber).isEqualTo(VersionNumber("1.2.0"))
  }

  @Test
  fun `publishVersion succeeds as bugfix bump`() {
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersionWithNewEntity, publishedVersion)
    justRun { appVersionRepository.save(any()) }
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns emptyList()

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.status).isEqualTo(AppVersionStatus.PUBLISHED)
    assertThat(result.getOrNull()?.versionNumber).isEqualTo(VersionNumber("1.1.1"))
  }

  @Test
  fun `publishVersion uses major bump when breaking changes are present regardless of bump type`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val publishedWithEntity = publishedVersion.copy(entityDefinitions = listOf(entity))
    val draftWithoutEntity = draftVersion.copy(entityDefinitions = emptyList(), reports = listOf(Report(ReportId("r-1"), "Report")))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftWithoutEntity, publishedWithEntity)
    justRun { appVersionRepository.save(any()) }

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.versionNumber).isEqualTo(VersionNumber("2.0.0"))
    verify(exactly = 0) { installedAppRepository.findAllByAppId(any()) }
  }

  @Test
  fun `publishVersion publishes as Feature bump and enqueues auto-upgrade for installations when a compensating migration dry-run reconciles a breaking change`() {
    every { propertyConstraintPort.checkValue(any(), any(), any()) } returns emptyList()
    val publishedProp = Property(id = PropertyId("p-1"), name = "Tag", type = PropertyType.STRING, nullable = true)
    val draftProp = publishedProp.copy(nullable = false)
    val publishedWithEntity =
      publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draftEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp), migrationSteps = listOf(fillStep))
    val draftWithMigrationSteps = draftVersion.copy(entityDefinitions = listOf(draftEntity))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftWithMigrationSteps, publishedWithEntity)
    justRun { appVersionRepository.save(any()) }
    val inst = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.1.0")
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns listOf(inst)

    val result = service.publishVersion("app-1", "FEATURE", releaseNotes)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.versionNumber).isEqualTo(VersionNumber("1.2.0"))
    verify(exactly = 1) { appVersionMigration.dryRunMigration(AppId("app-1"), any()) }
    verify(exactly = 1) {
      outbox.enqueue(DomainOutboxEvent.AutoUpgradeInstallation("inst-1", "app-1", "1.1.0", "1.2.0"))
    }
    verify(exactly = 0) { installedAppRepository.save(any()) }
  }

  @Test
  fun `publishVersion succeeds as first version without bump type`() {
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion)
    justRun { appVersionRepository.save(any()) }

    val result = service.publishVersion("app-1", null, releaseNotes)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.status).isEqualTo(AppVersionStatus.PUBLISHED)
    assertThat(result.getOrNull()?.versionNumber).isEqualTo(VersionNumber(AppVersionManagementService.FIRST_VERSION))
    verify { appVersionRepository.save(match { it.status == AppVersionStatus.PUBLISHED && it.versionNumber == VersionNumber(AppVersionManagementService.FIRST_VERSION) }) }
    verify(exactly = 0) { installedAppRepository.findAllByAppId(any()) }
  }

  @Test
  fun `publishVersion enqueues auto-upgrade for installations without breaking changes`() {
    val inst1 = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.1.0")
    val inst2 = installedApp(id = "inst-2", userId = "user-2", appId = "app-1", versionNumber = "1.1.0")
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersionWithNewEntity, publishedVersion)
    justRun { appVersionRepository.save(any()) }
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns listOf(inst1, inst2)

    val result = service.publishVersion("app-1", "FEATURE", releaseNotes)

    assertThat(result.isRight()).isTrue()
    verify(exactly = 1) { outbox.enqueue(DomainOutboxEvent.AutoUpgradeInstallation("inst-1", "app-1", "1.1.0", "1.2.0")) }
    verify(exactly = 1) { outbox.enqueue(DomainOutboxEvent.AutoUpgradeInstallation("inst-2", "app-1", "1.1.0", "1.2.0")) }
    verify(exactly = 0) { installedAppRepository.save(any()) }
  }

  @Test
  fun `publishVersion does not enqueue auto-upgrade for test installations`() {
    val inst = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.1.0")
    val testInst = installedApp(id = "inst-2", userId = "dev-1", appId = "app-1", versionNumber = "1.1.0", isTest = true)
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersionWithNewEntity, publishedVersion)
    justRun { appVersionRepository.save(any()) }
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns listOf(inst, testInst)

    val result = service.publishVersion("app-1", "FEATURE", releaseNotes)

    assertThat(result.isRight()).isTrue()
    verify(exactly = 1) { outbox.enqueue(any()) }
    verify(exactly = 1) { outbox.enqueue(DomainOutboxEvent.AutoUpgradeInstallation("inst-1", "app-1", "1.1.0", "1.2.0")) }
  }

  @Test
  fun `publishVersion also auto-upgrades installations of the same major that fell behind, from their own version`() {
    val instOnOldVersion = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.0.0")
    val instOnCurrentVersion = installedApp(id = "inst-2", userId = "user-2", appId = "app-1", versionNumber = "1.1.0")
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersionWithNewEntity, publishedVersion)
    justRun { appVersionRepository.save(any()) }
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns listOf(instOnOldVersion, instOnCurrentVersion)

    val result = service.publishVersion("app-1", "FEATURE", releaseNotes)

    assertThat(result.isRight()).isTrue()
    verify(exactly = 2) { outbox.enqueue(any()) }
    verify(exactly = 1) { outbox.enqueue(DomainOutboxEvent.AutoUpgradeInstallation("inst-1", "app-1", "1.0.0", "1.2.0")) }
    verify(exactly = 1) { outbox.enqueue(DomainOutboxEvent.AutoUpgradeInstallation("inst-2", "app-1", "1.1.0", "1.2.0")) }
  }

  @Test
  fun `publishVersion does not auto-upgrade installations of an older major`() {
    val instOnOldMajor = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "0.9.0")
    val instOnCurrentVersion = installedApp(id = "inst-2", userId = "user-2", appId = "app-1", versionNumber = "1.1.0")
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersionWithNewEntity, publishedVersion)
    justRun { appVersionRepository.save(any()) }
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns listOf(instOnOldMajor, instOnCurrentVersion)

    val result = service.publishVersion("app-1", "FEATURE", releaseNotes)

    assertThat(result.isRight()).isTrue()
    verify(exactly = 1) { outbox.enqueue(any()) }
    verify(exactly = 1) { outbox.enqueue(DomainOutboxEvent.AutoUpgradeInstallation("inst-2", "app-1", "1.1.0", "1.2.0")) }
  }

  @Test
  fun `publishVersion skips auto-upgrade when breaking changes are detected`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val publishedWithEntity = publishedVersion.copy(entityDefinitions = listOf(entity))
    val draftWithoutEntity = draftVersion.copy(entityDefinitions = emptyList(), reports = listOf(Report(ReportId("r-1"), "Report")))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftWithoutEntity, publishedWithEntity)
    justRun { appVersionRepository.save(any()) }

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.versionNumber).isEqualTo(VersionNumber("2.0.0"))
    verify(exactly = 0) { installedAppRepository.findAllByAppId(any()) }
    verify(exactly = 0) { installedAppRepository.save(any()) }
  }

  @Test
  fun `publishVersion fails for invalid bump type when not first version`() {
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersionWithNewEntity, publishedVersion)
    listOf("invalid", " ", "1.0.0", "PATCH", null, "").forEach { invalid ->
      val result = service.publishVersion("app-1", invalid, releaseNotes)
      assertThat(result.isLeft()).withFailMessage { "Expected failure for: $invalid" }.isTrue()
      assertThat(result.leftOrNull()).withFailMessage { "Expected INVALID_BUMP_TYPE for: $invalid" }
        .isEqualTo(AppVersionError.INVALID_BUMP_TYPE)
    }
  }

  @Test
  fun `publishVersion fails when no changes in entities or reports`() {
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion, publishedVersion)

    val result = service.publishVersion("app-1", "FEATURE", releaseNotes)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.NO_CHANGES)
  }

  @Test
  fun `publishVersion succeeds and enqueues auto-upgrade when only migration steps changed`() {
    every { propertyConstraintPort.checkValue(any(), any(), any()) } returns emptyList()
    val prop = Property(id = PropertyId("p-1"), name = "Tag", type = PropertyType.STRING, nullable = true)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(prop))
    val publishedWithEntity = publishedVersion.copy(entityDefinitions = listOf(entity))
    val draftWithMigrationSteps = draftVersion.copy(entityDefinitions = listOf(entity.copy(migrationSteps = listOf(fillStep))))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftWithMigrationSteps, publishedWithEntity)
    justRun { appVersionRepository.save(any()) }
    val inst = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.1.0")
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns listOf(inst)

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isRight()).isTrue()
    // a migration-steps-only change can never be breaking, so the bump stays a plain BUGFIX bump instead of a forced Major
    assertThat(result.getOrNull()?.versionNumber).isEqualTo(VersionNumber("1.1.1"))
    verify(exactly = 1) { outbox.enqueue(DomainOutboxEvent.AutoUpgradeInstallation("inst-1", "app-1", "1.1.0", "1.1.1")) }
    verify(exactly = 0) { installedAppRepository.save(any()) }
  }

  @Test
  fun `publishVersion fails when version number already exists for app`() {
    // collidingPublished is at 1.1.1 (the expected BUGFIX bump from publishedVersion 1.1.0),
    // with an older createdAt so publishedVersion is the latest and used as the base for bump calculation
    val collidingPublished = version(id = "ver-3", appId = "app-1", versionNumber = "1.1.1", status = AppVersionStatus.PUBLISHED)
      .copy(createdAt = publishedVersion.createdAt.minusSeconds(10))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersionWithNewEntity, publishedVersion, collidingPublished)

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.VERSION_NUMBER_ALREADY_EXISTS)
  }

  @Test
  fun `publishVersion fails when no draft version found for app`() {
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(publishedVersion)

    val result = service.publishVersion("app-1", "FEATURE", releaseNotes)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.VERSION_NOT_FOUND)
  }

  @Test
  fun `publishVersion fails when app not found`() {
    every { appRepository.findById(AppId("app-1")) } returns null

    val result = service.publishVersion("app-1", "FEATURE", releaseNotes)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.APP_NOT_FOUND)
  }

  @Test
  fun `publishVersion fails when app is inactive`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp.copy(status = AppStatus.INACTIVE)

    val result = service.publishVersion("app-1", "FEATURE", releaseNotes)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.APP_INACTIVE)
  }

  @Test
  fun `publishVersion fails with InvalidObjectStructureError when an OBJECT property has zero nested properties`() {
    val objectProp = Property(id = PropertyId("p-1"), name = "Meta", type = PropertyType.OBJECT)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(objectProp))
    val draftWithInvalidObject = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftWithInvalidObject)

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isLeft()).isTrue()
    val error = result.leftOrNull()
    assertThat(error).isInstanceOf(InvalidObjectStructureError::class.java)
    assertThat((error as InvalidObjectStructureError).entityNames).containsExactly("Order")
    assertThat(error.code).isEqualTo(AppVersionError.INVALID_OBJECT_STRUCTURE.code)
  }

  @Test
  fun `publishVersion fails with InvalidObjectStructureError when a nested OBJECT property has zero nested properties`() {
    val innerObjectProp = Property(id = PropertyId("p-2"), name = "Inner", type = PropertyType.OBJECT)
    val outerObjectProp = Property(id = PropertyId("p-1"), name = "Meta", type = PropertyType.OBJECT, nestedProperties = listOf(innerObjectProp))
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(outerObjectProp))
    val draftWithInvalidObject = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftWithInvalidObject)

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isInstanceOf(InvalidObjectStructureError::class.java)
  }

  @Test
  fun `publishVersion fails with InvalidObjectStructureError when a LIST of OBJECTs has no item fields`() {
    val listProp = Property(id = PropertyId("p-1"), name = "sessions", type = PropertyType.LIST, listItemType = PropertyType.OBJECT)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Schwimmen", properties = listOf(listProp))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion.copy(entityDefinitions = listOf(entity)))

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.leftOrNull()).isInstanceOf(InvalidObjectStructureError::class.java)
  }

  @Test
  fun `publishVersion succeeds when an OBJECT property has at least one nested property`() {
    val nestedProp = Property(id = PropertyId("p-2"), name = "Nested", type = PropertyType.STRING)
    val objectProp = Property(id = PropertyId("p-1"), name = "Meta", type = PropertyType.OBJECT, nestedProperties = listOf(nestedProp))
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(objectProp))
    val draftWithValidObject = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftWithValidObject)
    justRun { appVersionRepository.save(any()) }

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.status).isEqualTo(AppVersionStatus.PUBLISHED)
  }

  @Test
  fun `publishVersion fails with InvalidAggregationDefinitionError when sourceProperty no longer exists`() {
    val aggregation = AggregationDefinition(id = AggregationDefinitionId("agg-1"), name = "Total", function = AggregationFunction.SUM, sourceProperty = PropertyId("gone"))
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Lauf", aggregations = listOf(aggregation))
    val draftWithInvalidAggregation = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftWithInvalidAggregation)

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isLeft()).isTrue()
    val error = result.leftOrNull()
    assertThat(error).isInstanceOf(InvalidAggregationDefinitionError::class.java)
    assertThat((error as InvalidAggregationDefinitionError).entityNames).containsExactly("Lauf")
    assertThat(error.code).isEqualTo(AppVersionError.INVALID_AGGREGATION_DEFINITION.code)
  }

  @Test
  fun `publishVersion fails with InvalidAggregationDefinitionError when SUM sourceProperty is not numeric`() {
    val stringProp = Property(id = PropertyId("p-1"), name = "Name", type = PropertyType.STRING)
    val aggregation = AggregationDefinition(id = AggregationDefinitionId("agg-1"), name = "Total", function = AggregationFunction.SUM, sourceProperty = stringProp.id)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Lauf", properties = listOf(stringProp), aggregations = listOf(aggregation))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion.copy(entityDefinitions = listOf(entity)))

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isInstanceOf(InvalidAggregationDefinitionError::class.java)
  }

  @Test
  fun `publishVersion fails with InvalidAggregationDefinitionError when refPath and groupBy are both set`() {
    val kilometerProp = Property(id = PropertyId("p-1"), name = "Kilometer", type = PropertyType.DOUBLE)
    val shoeRefProp = Property(id = PropertyId("p-2"), name = "Laufschuh", type = PropertyType.REF, targetEntityId = EntityDefinitionId("e-2"))
    val sportProp = Property(id = PropertyId("p-3"), name = "Sportart", type = PropertyType.STRING)
    val aggregation = AggregationDefinition(
      id = AggregationDefinitionId("agg-1"),
      name = "Total",
      function = AggregationFunction.SUM,
      sourceProperty = kilometerProp.id,
      refPath = shoeRefProp.id,
      groupBy = sportProp.id,
    )
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Lauf", properties = listOf(kilometerProp, shoeRefProp, sportProp), aggregations = listOf(aggregation))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion.copy(entityDefinitions = listOf(entity)))

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isLeft()).isTrue()
    val error = result.leftOrNull()
    assertThat(error).isInstanceOf(InvalidAggregationDefinitionError::class.java)
    assertThat((error as InvalidAggregationDefinitionError).entityNames).containsExactly("Lauf")
  }

  @Test
  fun `publishVersion fails with InvalidAggregationDefinitionError when refPath is not a REF property`() {
    val kilometerProp = Property(id = PropertyId("p-1"), name = "Kilometer", type = PropertyType.DOUBLE)
    val notARefProp = Property(id = PropertyId("p-2"), name = "Note", type = PropertyType.STRING)
    val aggregation = AggregationDefinition(
      id = AggregationDefinitionId("agg-1"),
      name = "Total",
      function = AggregationFunction.SUM,
      sourceProperty = kilometerProp.id,
      refPath = notARefProp.id,
    )
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Lauf", properties = listOf(kilometerProp, notARefProp), aggregations = listOf(aggregation))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion.copy(entityDefinitions = listOf(entity)))

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isInstanceOf(InvalidAggregationDefinitionError::class.java)
  }

  @Test
  fun `publishVersion fails with InvalidAggregationDefinitionError when timeProperty is not a DATE or DATETIME property`() {
    val kilometerProp = Property(id = PropertyId("p-1"), name = "Kilometer", type = PropertyType.DOUBLE)
    val notADateProp = Property(id = PropertyId("p-2"), name = "Note", type = PropertyType.STRING)
    val aggregation = AggregationDefinition(
      id = AggregationDefinitionId("agg-1"),
      name = "Total",
      function = AggregationFunction.SUM,
      sourceProperty = kilometerProp.id,
      timeBucket = TimeBucket.MONAT,
      timeProperty = notADateProp.id,
    )
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Lauf", properties = listOf(kilometerProp, notADateProp), aggregations = listOf(aggregation))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion.copy(entityDefinitions = listOf(entity)))

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isInstanceOf(InvalidAggregationDefinitionError::class.java)
  }

  @Test
  fun `publishVersion fails with InvalidAggregationDefinitionError when timeProperty is set without timeBucket`() {
    val kilometerProp = Property(id = PropertyId("p-1"), name = "Kilometer", type = PropertyType.DOUBLE)
    val eventDateProp = Property(id = PropertyId("p-2"), name = "Event Date", type = PropertyType.DATE)
    val aggregation = AggregationDefinition(
      id = AggregationDefinitionId("agg-1"),
      name = "Total",
      function = AggregationFunction.SUM,
      sourceProperty = kilometerProp.id,
      timeProperty = eventDateProp.id,
    )
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Lauf", properties = listOf(kilometerProp, eventDateProp), aggregations = listOf(aggregation))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion.copy(entityDefinitions = listOf(entity)))

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isInstanceOf(InvalidAggregationDefinitionError::class.java)
  }

  @Test
  fun `publishVersion succeeds with a valid timeProperty overriding time bucketing, for both DATE and DATETIME`() {
    val kilometerProp = Property(id = PropertyId("p-1"), name = "Kilometer", type = PropertyType.DOUBLE)
    val eventDateProp = Property(id = PropertyId("p-2"), name = "Event Date", type = PropertyType.DATE)
    val eventDatetimeProp = Property(id = PropertyId("p-3"), name = "Event Datetime", type = PropertyType.DATETIME)
    val aggregationWithDate = AggregationDefinition(
      id = AggregationDefinitionId("agg-1"),
      name = "Total by date",
      function = AggregationFunction.SUM,
      sourceProperty = kilometerProp.id,
      timeBucket = TimeBucket.MONAT,
      timeProperty = eventDateProp.id,
    )
    val aggregationWithDatetime = AggregationDefinition(
      id = AggregationDefinitionId("agg-2"),
      name = "Total by datetime",
      function = AggregationFunction.SUM,
      sourceProperty = kilometerProp.id,
      timeBucket = TimeBucket.TAG,
      timeProperty = eventDatetimeProp.id,
    )
    val entity = EntityDefinition(
      id = EntityDefinitionId("e-1"),
      name = "Lauf",
      properties = listOf(kilometerProp, eventDateProp, eventDatetimeProp),
      aggregations = listOf(aggregationWithDate, aggregationWithDatetime),
    )
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion.copy(entityDefinitions = listOf(entity)))
    justRun { appVersionRepository.save(any()) }

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.status).isEqualTo(AppVersionStatus.PUBLISHED)
  }

  @Test
  fun `publishVersion fails with InvalidAggregationDefinitionError when two aggregations share a name`() {
    val kilometerProp = Property(id = PropertyId("p-1"), name = "Kilometer", type = PropertyType.DOUBLE)
    val aggregationA = AggregationDefinition(id = AggregationDefinitionId("agg-1"), name = "Total", function = AggregationFunction.SUM, sourceProperty = kilometerProp.id)
    val aggregationB = AggregationDefinition(id = AggregationDefinitionId("agg-2"), name = "total", function = AggregationFunction.AVG, sourceProperty = kilometerProp.id)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Lauf", properties = listOf(kilometerProp), aggregations = listOf(aggregationA, aggregationB))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion.copy(entityDefinitions = listOf(entity)))

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isInstanceOf(InvalidAggregationDefinitionError::class.java)
  }

  @Test
  fun `publishVersion succeeds with a valid cross-entity aggregation using refPath and timeBucket`() {
    val kilometerProp = Property(id = PropertyId("p-1"), name = "Kilometer", type = PropertyType.DOUBLE)
    val laufschuhRefProp = Property(id = PropertyId("p-2"), name = "Laufschuh", type = PropertyType.REF, targetEntityId = EntityDefinitionId("e-2"))
    val laufartProp = Property(id = PropertyId("p-3"), name = "Laufart", type = PropertyType.STRING)
    val aggregation = AggregationDefinition(
      id = AggregationDefinitionId("agg-1"),
      name = "Sum per Laufschuh per Month",
      function = AggregationFunction.SUM,
      sourceProperty = kilometerProp.id,
      refPath = laufschuhRefProp.id,
      timeBucket = TimeBucket.MONAT,
    )
    val laufEntity = EntityDefinition(
      id = EntityDefinitionId("e-1"),
      name = "Lauf",
      properties = listOf(kilometerProp, laufschuhRefProp, laufartProp),
      aggregations = listOf(aggregation),
    )
    val laufschuhEntity = EntityDefinition(id = EntityDefinitionId("e-2"), name = "Laufschuh")
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion.copy(entityDefinitions = listOf(laufEntity, laufschuhEntity)))
    justRun { appVersionRepository.save(any()) }

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.status).isEqualTo(AppVersionStatus.PUBLISHED)
  }

  @Test
  fun `publishVersion succeeds with a COUNT aggregation over a non-numeric sourceProperty`() {
    val noteProp = Property(id = PropertyId("p-1"), name = "Note", type = PropertyType.STRING)
    val aggregation = AggregationDefinition(id = AggregationDefinitionId("agg-1"), name = "Count", function = AggregationFunction.COUNT, sourceProperty = noteProp.id)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Lauf", properties = listOf(noteProp), aggregations = listOf(aggregation))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion.copy(entityDefinitions = listOf(entity)))
    justRun { appVersionRepository.save(any()) }

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isRight()).isTrue()
  }

  // endregion

  // region computeVersionBump

  @Test
  fun `computeVersionBump returns first version 0_1_0 when no published versions exist`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion)

    val result = service.computeVersionBump("app-1", "ver-1")

    assertThat(result.isRight()).isTrue()
    val bump = result.getOrNull()!!
    assertThat(bump.hasBreakingChanges).isFalse()
    assertThat(bump.hasChanges).isTrue()
    assertThat(bump.suggestedVersionOnFeature).isEqualTo(VersionNumber(AppVersionManagementService.FIRST_VERSION))
    assertThat(bump.suggestedVersionOnBugfix).isEqualTo(VersionNumber(AppVersionManagementService.FIRST_VERSION))
    assertThat(bump.suggestedVersionOnBreaking).isEqualTo(VersionNumber(AppVersionManagementService.FIRST_VERSION))
  }

  @Test
  fun `computeVersionBump suggests correct next versions based on latest published`() {
    val draft = version(id = "ver-draft", appId = "app-1", versionNumber = "2.0.0", status = AppVersionStatus.DRAFT)
      .copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-new"), name = "NewEntity")))
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findById(AppVersionId("ver-draft")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(publishedVersion, draft)

    val result = service.computeVersionBump("app-1", "ver-draft")

    assertThat(result.isRight()).isTrue()
    val bump = result.getOrNull()!!
    assertThat(bump.hasChanges).isTrue()
    assertThat(bump.suggestedVersionOnBreaking).isEqualTo(VersionNumber("2.0.0"))
    assertThat(bump.suggestedVersionOnFeature).isEqualTo(VersionNumber("1.2.0"))
    assertThat(bump.suggestedVersionOnBugfix).isEqualTo(VersionNumber("1.1.1"))
  }

  @Test
  fun `computeVersionBump returns hasChanges=false when draft is identical to published`() {
    val entityDef = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val pub = publishedVersion.copy(entityDefinitions = listOf(entityDef))
    val draft = version(id = "ver-draft", appId = "app-1", versionNumber = "2.0.0", status = AppVersionStatus.DRAFT)
      .copy(entityDefinitions = listOf(entityDef))
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findById(AppVersionId("ver-draft")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.computeVersionBump("app-1", "ver-draft")

    assertThat(result.isRight()).isTrue()
    val bump = result.getOrNull()!!
    assertThat(bump.hasChanges).isFalse()
    assertThat(bump.hasBreakingChanges).isFalse()
  }

  @Test
  fun `computeVersionBump detects no breaking changes when draft is identical to published`() {
    val entityDef = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val pub = publishedVersion.copy(entityDefinitions = listOf(entityDef))
    val draft = version(id = "ver-draft", appId = "app-1", versionNumber = "2.0.0", status = AppVersionStatus.DRAFT)
      .copy(entityDefinitions = listOf(entityDef))
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findById(AppVersionId("ver-draft")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.computeVersionBump("app-1", "ver-draft")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()!!.hasBreakingChanges).isFalse()
  }

  @Test
  fun `computeVersionBump returns hasChanges=true when property default changes`() {
    val prop = Property(id = PropertyId("p-1"), name = "Category", type = PropertyType.STRING, default = null)
    val entityDef = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(prop))
    val pub = publishedVersion.copy(entityDefinitions = listOf(entityDef))
    val draftProp = prop.copy(default = "new-default")
    val draft = version(id = "ver-draft", appId = "app-1", versionNumber = "2.0.0", status = AppVersionStatus.DRAFT)
      .copy(entityDefinitions = listOf(entityDef.copy(properties = listOf(draftProp))))
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findById(AppVersionId("ver-draft")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.computeVersionBump("app-1", "ver-draft")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()!!.hasChanges).isTrue()
  }

  @Test
  fun `computeVersionBump returns hasChanges=true when property smartDefault changes`() {
    val prop = Property(id = PropertyId("p-1"), name = "Category", type = PropertyType.STRING, smartDefault = null)
    val entityDef = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(prop))
    val pub = publishedVersion.copy(entityDefinitions = listOf(entityDef))
    val draftProp = prop.copy(smartDefault = "today()")
    val draft = version(id = "ver-draft", appId = "app-1", versionNumber = "2.0.0", status = AppVersionStatus.DRAFT)
      .copy(entityDefinitions = listOf(entityDef.copy(properties = listOf(draftProp))))
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findById(AppVersionId("ver-draft")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.computeVersionBump("app-1", "ver-draft")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()!!.hasChanges).isTrue()
  }

  @Test
  fun `computeVersionBump returns hasChanges=true when property valueProposals changes`() {
    val prop = Property(id = PropertyId("p-1"), name = "Category", type = PropertyType.STRING, valueProposals = emptyList())
    val filterProp = Property(id = PropertyId("p-2"), name = "Group", type = PropertyType.STRING)
    val entityDef = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(prop, filterProp))
    val pub = publishedVersion.copy(entityDefinitions = listOf(entityDef))
    val draftProp = prop.copy(valueProposals = listOf("p-2"))
    val draft = version(id = "ver-draft", appId = "app-1", versionNumber = "2.0.0", status = AppVersionStatus.DRAFT)
      .copy(entityDefinitions = listOf(entityDef.copy(properties = listOf(draftProp, filterProp))))
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findById(AppVersionId("ver-draft")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.computeVersionBump("app-1", "ver-draft")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()!!.hasChanges).isTrue()
  }

  @Test
  fun `computeVersionBump detects no breaking changes when entity definition added`() {
    val pub = publishedVersion.copy(entityDefinitions = emptyList())
    val newEntity = EntityDefinition(id = EntityDefinitionId("e-new"), name = "Customer")
    val draft = version(id = "ver-draft", appId = "app-1", versionNumber = "2.0.0", status = AppVersionStatus.DRAFT)
      .copy(entityDefinitions = listOf(newEntity))
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findById(AppVersionId("ver-draft")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.computeVersionBump("app-1", "ver-draft")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()!!.hasBreakingChanges).isFalse()
  }

  @Test
  fun `computeVersionBump detects no breaking changes when only unit default granularity changes`() {
    val prop = Property(
      id = PropertyId("p-1"), name = "Distance", type = PropertyType.LONG,
      unit = PropertyUnit(UnitFamily.DISTANCE, DistanceGranularity.METERS, DistanceGranularity.METERS),
    )
    val entityDef = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(prop))
    val pub = publishedVersion.copy(entityDefinitions = listOf(entityDef))
    val draftProp = prop.copy(unit = prop.unit!!.copy(defaultGranularity = DistanceGranularity.KILOMETERS))
    val draft = version(id = "ver-draft", appId = "app-1", versionNumber = "2.0.0", status = AppVersionStatus.DRAFT)
      .copy(entityDefinitions = listOf(entityDef.copy(properties = listOf(draftProp))))
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findById(AppVersionId("ver-draft")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.computeVersionBump("app-1", "ver-draft")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()!!.hasBreakingChanges).isFalse()
    assertThat(result.getOrNull()!!.hasChanges).isTrue()
  }

  @ParameterizedTest(name = "computeVersionBump detects breaking change when {0}")
  @MethodSource("breakingChangeCases")
  fun `computeVersionBump detects breaking changes`(
    caseName: String,
    publishedEntities: List<EntityDefinition>,
    draftEntities: List<EntityDefinition>,
  ) {
    val pub = publishedVersion.copy(entityDefinitions = publishedEntities)
    val draft = version(id = "ver-draft", appId = "app-1", versionNumber = "2.0.0", status = AppVersionStatus.DRAFT)
      .copy(entityDefinitions = draftEntities)
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findById(AppVersionId("ver-draft")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.computeVersionBump("app-1", "ver-draft")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()!!.hasBreakingChanges).isTrue()
  }

  @Test
  fun `computeVersionBump locates breaking changes on the affected entities and properties`() {
    val changedProp = Property(id = PropertyId("p-1"), name = "Tag", type = PropertyType.STRING, nullable = true)
    val removedProp = Property(id = PropertyId("p-2"), name = "Note", type = PropertyType.STRING)
    val unchangedProp = Property(id = PropertyId("p-3"), name = "Title", type = PropertyType.STRING)
    val order = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(changedProp, unchangedProp))
    val customer = EntityDefinition(id = EntityDefinitionId("e-2"), name = "Customer", properties = listOf(removedProp))
    val untouched = EntityDefinition(id = EntityDefinitionId("e-3"), name = "Invoice", properties = listOf(unchangedProp.copy(id = PropertyId("p-4"))))
    val deleted = EntityDefinition(id = EntityDefinitionId("e-4"), name = "Legacy")
    val pub = publishedVersion.copy(entityDefinitions = listOf(order, customer, untouched, deleted))
    val draft = version(id = "ver-draft", appId = "app-1", versionNumber = "2.0.0", status = AppVersionStatus.DRAFT).copy(
      entityDefinitions = listOf(
        order.copy(properties = listOf(changedProp.copy(nullable = false), unchangedProp)),
        customer.copy(properties = emptyList()),
        untouched,
      ),
    )
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findById(AppVersionId("ver-draft")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val bump = service.computeVersionBump("app-1", "ver-draft").getOrNull()!!

    assertThat(bump.hasBreakingChanges).isTrue()
    assertThat(bump.breakingEntityIds).containsExactlyInAnyOrder(EntityDefinitionId("e-1"), EntityDefinitionId("e-2"))
    assertThat(bump.breakingPropertyIds).containsExactly(PropertyId("p-1"))
  }

  @Test
  fun `computeVersionBump reclassifies a breaking change as non-breaking when the compensating migration dry-run succeeds`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Tag", type = PropertyType.STRING, nullable = true)
    val draftProp = publishedProp.copy(nullable = false)
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draftEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp), migrationSteps = listOf(fillStep))
    val draft = version(id = "ver-draft", appId = "app-1", versionNumber = "2.0.0", status = AppVersionStatus.DRAFT).copy(entityDefinitions = listOf(draftEntity))
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findById(AppVersionId("ver-draft")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.computeVersionBump("app-1", "ver-draft")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()!!.hasBreakingChanges).isFalse()
    assertThat(result.getOrNull()!!.breakingEntityIds).isEmpty()
    assertThat(result.getOrNull()!!.breakingPropertyIds).isEmpty()
    verify(exactly = 1) { appVersionMigration.dryRunMigration(AppId("app-1"), any()) }
  }

  @Test
  fun `computeVersionBump reclassifies a breaking change as non-breaking when a compensating migration step's dry-run succeeds`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Tag", type = PropertyType.STRING, nullable = true)
    val draftProp = publishedProp.copy(type = PropertyType.LONG)
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draftEntity = EntityDefinition(
      id = EntityDefinitionId("e-1"),
      name = "Order",
      properties = listOf(draftProp),
      migrationSteps = listOf(MigrationStep.ConvertType(MigrationStepId("step-1"), draftProp.id)),
    )
    val draft = version(id = "ver-draft", appId = "app-1", versionNumber = "2.0.0", status = AppVersionStatus.DRAFT).copy(entityDefinitions = listOf(draftEntity))
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findById(AppVersionId("ver-draft")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.computeVersionBump("app-1", "ver-draft")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()!!.hasBreakingChanges).isFalse()
    verify(exactly = 1) { appVersionMigration.dryRunMigration(AppId("app-1"), any()) }
  }

  @Test
  fun `computeVersionBump keeps a breaking change classified as breaking when the migration dry-run fails`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Tag", type = PropertyType.STRING, nullable = true)
    val draftProp = publishedProp.copy(nullable = false)
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draftEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp), migrationSteps = listOf(fillStep))
    val draft = version(id = "ver-draft", appId = "app-1", versionNumber = "2.0.0", status = AppVersionStatus.DRAFT).copy(entityDefinitions = listOf(draftEntity))
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findById(AppVersionId("ver-draft")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)
    every { appVersionMigration.dryRunMigration(AppId("app-1"), any()) } returns
      AppVersionMigrationStepFailedError("Order", "data-1", "", "boom").left()

    val result = service.computeVersionBump("app-1", "ver-draft")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()!!.hasBreakingChanges).isTrue()
  }

  @Test
  fun `computeVersionBump keeps a breaking change classified as breaking without dry-running when draft has no compensating migration steps`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Tag", type = PropertyType.STRING, nullable = true)
    val draftProp = publishedProp.copy(nullable = false)
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draftEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp))
    val draft = version(id = "ver-draft", appId = "app-1", versionNumber = "2.0.0", status = AppVersionStatus.DRAFT).copy(entityDefinitions = listOf(draftEntity))
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findById(AppVersionId("ver-draft")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.computeVersionBump("app-1", "ver-draft")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()!!.hasBreakingChanges).isTrue()
    verify(exactly = 0) { appVersionMigration.dryRunMigration(any(), any()) }
  }

  @Test
  fun `computeVersionBump fails when app not found`() {
    every { appRepository.findById(AppId("unknown")) } returns null

    val result = service.computeVersionBump("unknown", "ver-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.APP_NOT_FOUND)
  }

  @Test
  fun `computeVersionBump fails when version not found`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findById(AppVersionId("unknown")) } returns null

    val result = service.computeVersionBump("app-1", "unknown")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.VERSION_NOT_FOUND)
  }

  @Test
  fun `computeVersionBump fails when version belongs to different app`() {
    val versionOfOtherApp = version(id = "ver-1", appId = "app-2")
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns versionOfOtherApp

    val result = service.computeVersionBump("app-1", "ver-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.VERSION_NOT_FOUND)
  }

  @Test
  fun `computeVersionBump fails when version is not a draft`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp
    every { appVersionRepository.findById(AppVersionId("ver-2")) } returns publishedVersion

    val result = service.computeVersionBump("app-1", "ver-2")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.VERSION_NOT_IN_DRAFT)
  }

  // endregion

  // region addEntity

  @Test
  fun `addEntity adds entity to draft version`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion
    justRun { appVersionRepository.save(any()) }

    val result = service.addEntity("app-1", "ver-1", "Order")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.entityDefinitions).hasSize(1)
    assertThat(result.getOrNull()?.entityDefinitions?.first()?.name).isEqualTo("Order")
  }

  @Test
  fun `addEntity fails when name is blank`() {
    val result = service.addEntity("app-1", "ver-1", "  ")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.BLANK_INPUT)
  }

  @Test
  fun `addEntity fails when entity name already exists`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.addEntity("app-1", "ver-1", "Order")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.ENTITY_NAME_ALREADY_EXISTS)
  }

  @Test
  fun `addEntity fails when version not found`() {
    every { appVersionRepository.findById(AppVersionId("unknown")) } returns null

    val result = service.addEntity("app-1", "unknown", "Order")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.VERSION_NOT_FOUND)
  }

  @Test
  fun `addEntity fails when app is inactive`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp.copy(status = AppStatus.INACTIVE)

    val result = service.addEntity("app-1", "ver-1", "Order")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.APP_INACTIVE)
  }

  // endregion

  // region deleteEntity

  @Test
  fun `deleteEntity removes entity from draft version`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.deleteEntity("app-1", "ver-1", "e-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.entityDefinitions).isEmpty()
  }

  @Test
  fun `deleteEntity fails when entity not found`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion

    val result = service.deleteEntity("app-1", "ver-1", "unknown-entity")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.ENTITY_NOT_FOUND)
  }

  @Test
  fun `deleteEntity clears dangling target entity references on other entities`() {
    val targetEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Customer")
    val refProp = Property(id = PropertyId("p-1"), name = "Customer", type = PropertyType.REF, targetEntityId = EntityDefinitionId("e-1"))
    val sourceEntity = EntityDefinition(id = EntityDefinitionId("e-2"), name = "Order", properties = listOf(refProp))
    val version = draftVersion.copy(entityDefinitions = listOf(targetEntity, sourceEntity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.deleteEntity("app-1", "ver-1", "e-1")

    assertThat(result.isRight()).isTrue()
    val remainingProp = result.getOrNull()?.entityDefinitions?.first { it.id.value == "e-2" }?.properties?.first { it.id.value == "p-1" }
    assertThat(remainingProp?.targetEntityId).isNull()
  }

  // endregion

  // region reorderEntities

  @Test
  fun `reorderEntities reorders entities in draft version`() {
    val entity1 = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val entity2 = EntityDefinition(id = EntityDefinitionId("e-2"), name = "Product")
    val version = draftVersion.copy(entityDefinitions = listOf(entity1, entity2))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.reorderEntities("app-1", "ver-1", listOf("e-2", "e-1"))

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.entityDefinitions?.map { it.id.value }).containsExactly("e-2", "e-1")
  }

  @Test
  fun `reorderEntities fails when entity IDs mismatch`() {
    val entity1 = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val entity2 = EntityDefinition(id = EntityDefinitionId("e-2"), name = "Product")
    val version = draftVersion.copy(entityDefinitions = listOf(entity1, entity2))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.reorderEntities("app-1", "ver-1", listOf("e-1", "e-unknown"))

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.ENTITY_IDS_MISMATCH)
  }

  @Test
  fun `reorderEntities fails when entity IDs are missing`() {
    val entity1 = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val entity2 = EntityDefinition(id = EntityDefinitionId("e-2"), name = "Product")
    val version = draftVersion.copy(entityDefinitions = listOf(entity1, entity2))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.reorderEntities("app-1", "ver-1", listOf("e-1"))

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.ENTITY_IDS_MISMATCH)
  }

  @Test
  fun `reorderEntities fails when version not found`() {
    every { appVersionRepository.findById(AppVersionId("unknown")) } returns null

    val result = service.reorderEntities("app-1", "unknown", listOf("e-1"))

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.VERSION_NOT_FOUND)
  }

  // endregion

  // region updateEntitySortCriteria

  @Test
  fun `updateEntitySortCriteria updates sort criteria for entity`() {
    val prop1 = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG, nullable = false)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(prop1))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val sortBy = listOf(SortCriteria(propertyId = "p-1", direction = SortDirection.DESC))
    val result = service.updateEntitySortCriteria("app-1", "ver-1", "e-1", sortBy)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.entityDefinitions?.first()?.sortBy).hasSize(1)
    assertThat(result.getOrNull()?.entityDefinitions?.first()?.sortBy?.first()?.propertyId).isEqualTo("p-1")
    assertThat(result.getOrNull()?.entityDefinitions?.first()?.sortBy?.first()?.direction).isEqualTo(SortDirection.DESC)
  }

  @Test
  fun `updateEntitySortCriteria ignores unknown property IDs`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val sortBy = listOf(SortCriteria(propertyId = "unknown-prop", direction = SortDirection.ASC))
    val result = service.updateEntitySortCriteria("app-1", "ver-1", "e-1", sortBy)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.entityDefinitions?.first()?.sortBy).isEmpty()
  }

  @Test
  fun `updateEntitySortCriteria fails when entity not found`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion

    val result = service.updateEntitySortCriteria("app-1", "ver-1", "unknown-entity", emptyList())

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.ENTITY_NOT_FOUND)
  }

  // endregion

  // region addProperty

  @Test
  fun `addProperty adds property to entity in draft version`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.addProperty("app-1", "ver-1", "e-1", "Amount", "LONG", true, null)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.entityDefinitions?.first()?.properties).hasSize(1)
    assertThat(result.getOrNull()?.entityDefinitions?.first()?.properties?.first()?.name).isEqualTo("Amount")
  }

  @Test
  fun `addProperty fails when property type is invalid`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.addProperty("app-1", "ver-1", "e-1", "Amount", "INVALID_TYPE", true, null)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.INVALID_PROPERTY_TYPE)
  }

  @Test
  fun `addProperty fails when entity not found`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion

    val result = service.addProperty("app-1", "ver-1", "unknown-entity", "Amount", "LONG", true, null)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.ENTITY_NOT_FOUND)
  }

  @Test
  fun `addProperty sets target entity on REF property`() {
    val sourceEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val targetEntity = EntityDefinition(id = EntityDefinitionId("e-2"), name = "Customer")
    val version = draftVersion.copy(entityDefinitions = listOf(sourceEntity, targetEntity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.addProperty("app-1", "ver-1", "e-1", "Customer", "REF", true, "e-2")

    assertThat(result.isRight()).isTrue()
    val property = result.getOrNull()?.entityDefinitions?.first { it.id.value == "e-1" }?.properties?.first()
    assertThat(property?.targetEntityId).isEqualTo(EntityDefinitionId("e-2"))
  }

  @Test
  fun `addProperty fails when REF property has no target entity`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.addProperty("app-1", "ver-1", "e-1", "Customer", "REF", true, null)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.TARGET_ENTITY_REQUIRED)
  }

  @Test
  fun `addProperty fails when REF property target entity not found`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.addProperty("app-1", "ver-1", "e-1", "Customer", "REF", true, "unknown-entity")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.TARGET_ENTITY_NOT_FOUND)
  }

  @Test
  fun `addProperty sets list item type on LIST property`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.addProperty("app-1", "ver-1", "e-1", "Tags", "LIST", true, null, "STRING")

    assertThat(result.isRight()).isTrue()
    val property = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(property?.listItemType).isEqualTo(PropertyType.STRING)
  }

  @Test
  fun `addProperty fails when LIST property has no list item type`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.addProperty("app-1", "ver-1", "e-1", "Tags", "LIST", true, null, null)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.LIST_ITEM_TYPE_REQUIRED)
  }

  @Test
  fun `addProperty fails when LIST property has invalid list item type`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.addProperty("app-1", "ver-1", "e-1", "Tags", "LIST", true, null, "INVALID_TYPE")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.LIST_ITEM_TYPE_INVALID)
  }

  @Test
  fun `addProperty fails when non-LIST property has a list item type`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.addProperty("app-1", "ver-1", "e-1", "Amount", "LONG", true, null, "STRING")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.LIST_ITEM_TYPE_NOT_SUPPORTED)
  }

  @Test
  fun `addProperty sets target entity for LIST of REF property`() {
    val sourceEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val targetEntity = EntityDefinition(id = EntityDefinitionId("e-2"), name = "Customer")
    val version = draftVersion.copy(entityDefinitions = listOf(sourceEntity, targetEntity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.addProperty("app-1", "ver-1", "e-1", "Customers", "LIST", true, "e-2", "REF")

    assertThat(result.isRight()).isTrue()
    val property = result.getOrNull()?.entityDefinitions?.first { it.id.value == "e-1" }?.properties?.first()
    assertThat(property?.listItemType).isEqualTo(PropertyType.REF)
    assertThat(property?.targetEntityId).isEqualTo(EntityDefinitionId("e-2"))
  }

  @Test
  fun `addProperty fails when LIST of REF property has no target entity`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.addProperty("app-1", "ver-1", "e-1", "Customers", "LIST", true, null, "REF")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.TARGET_ENTITY_REQUIRED)
  }

  // endregion

  // region updateProperty

  @Test
  fun `updateProperty updates name, type and nullable of property in entity in draft version`() {
    val property = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG, nullable = true)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.updateProperty("app-1", "ver-1", "e-1", "p-1", "Total", "DOUBLE", false)

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(updatedProp?.name).isEqualTo("Total")
    assertThat(updatedProp?.type).isEqualTo(PropertyType.DOUBLE)
    assertThat(updatedProp?.nullable).isFalse()
  }

  @Test
  fun `updateProperty preserves constraints when type is unchanged`() {
    val property = Property(
      id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG,
      constraints = setOf(PropertyConstraint.MinLong(0L)),
    )
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.updateProperty("app-1", "ver-1", "e-1", "p-1", "Count", "LONG", true)

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(updatedProp?.constraints).containsExactly(PropertyConstraint.MinLong(0L))
  }

  @Test
  fun `updateProperty clears constraints when type changes`() {
    val property = Property(
      id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG,
      constraints = setOf(PropertyConstraint.MinLong(0L)),
    )
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.updateProperty("app-1", "ver-1", "e-1", "p-1", "Amount", "STRING", true)

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(updatedProp?.constraints).isEmpty()
  }

  @Test
  fun `updateProperty preserves target entity when type stays REF`() {
    val property = Property(id = PropertyId("p-1"), name = "Customer", type = PropertyType.REF, targetEntityId = EntityDefinitionId("e-2"))
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.updateProperty("app-1", "ver-1", "e-1", "p-1", "Buyer", "REF", true)

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(updatedProp?.targetEntityId).isEqualTo(EntityDefinitionId("e-2"))
  }

  @Test
  fun `updateProperty clears target entity when type changes away from REF`() {
    val property = Property(id = PropertyId("p-1"), name = "Customer", type = PropertyType.REF, targetEntityId = EntityDefinitionId("e-2"))
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.updateProperty("app-1", "ver-1", "e-1", "p-1", "Customer", "STRING", true)

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(updatedProp?.targetEntityId).isNull()
  }

  @Test
  fun `updateProperty fails when name is blank`() {
    val result = service.updateProperty("app-1", "ver-1", "e-1", "p-1", "  ", "LONG", true)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.BLANK_INPUT)
  }

  @Test
  fun `updateProperty fails when property type is invalid`() {
    val property = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.updateProperty("app-1", "ver-1", "e-1", "p-1", "Amount", "INVALID_TYPE", true)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.INVALID_PROPERTY_TYPE)
  }

  @Test
  fun `updateProperty fails when property name already exists on another property`() {
    val p1 = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG)
    val p2 = Property(id = PropertyId("p-2"), name = "Label", type = PropertyType.STRING)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(p1, p2))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.updateProperty("app-1", "ver-1", "e-1", "p-1", "Label", "LONG", true)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.PROPERTY_NAME_ALREADY_EXISTS)
  }

  @ParameterizedTest(name = "updateProperty fails when {0} not found")
  @EnumSource(NotFoundTarget::class)
  fun `updateProperty fails when target not found`(target: NotFoundTarget) {
    val versionId = if (target == NotFoundTarget.VERSION) "unknown" else "ver-1"
    val entityId = if (target == NotFoundTarget.ENTITY) "unknown-entity" else "e-1"
    val propertyId = if (target == NotFoundTarget.PROPERTY) "unknown-prop" else "p-1"
    val expectedError = when (target) {
      NotFoundTarget.VERSION -> {
        every { appVersionRepository.findById(AppVersionId("unknown")) } returns null
        AppVersionError.VERSION_NOT_FOUND
      }
      NotFoundTarget.ENTITY -> {
        every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion
        AppVersionError.ENTITY_NOT_FOUND
      }
      NotFoundTarget.PROPERTY -> {
        val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
        every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion.copy(entityDefinitions = listOf(entity))
        AppVersionError.PROPERTY_NOT_FOUND
      }
    }

    val result = service.updateProperty("app-1", versionId, entityId, propertyId, "Amount", "LONG", true)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(expectedError)
  }

  // endregion

  // region setPropertyConstraints

  @Test
  fun `setPropertyConstraints sets constraints on property`() {
    val property = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertyConstraints(
      "app-1", "ver-1", "e-1", "p-1",
      setOf(PropertyConstraint.MinLong(0L), PropertyConstraint.MaxLong(100L)),
    )

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(updatedProp?.constraints).containsExactlyInAnyOrder(
      PropertyConstraint.MinLong(0L),
      PropertyConstraint.MaxLong(100L),
    )
  }

  @Test
  fun `setPropertyConstraints ignores constraints not applicable to property type`() {
    val property = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertyConstraints(
      "app-1", "ver-1", "e-1", "p-1",
      setOf(PropertyConstraint.MinLong(0L), PropertyConstraint.MinLength(5)),
    )

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(updatedProp?.constraints).containsExactly(PropertyConstraint.MinLong(0L))
  }

  @Test
  fun `setPropertyConstraints clears constraints when empty set provided`() {
    val property = Property(
      id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG,
      constraints = setOf(PropertyConstraint.MinLong(0L)),
    )
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertyConstraints("app-1", "ver-1", "e-1", "p-1", emptySet())

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(updatedProp?.constraints).isEmpty()
  }

  @ParameterizedTest(name = "setPropertyConstraints fails when {0} not found")
  @EnumSource(NotFoundTarget::class)
  fun `setPropertyConstraints fails when target not found`(target: NotFoundTarget) {
    val versionId = if (target == NotFoundTarget.VERSION) "unknown" else "ver-1"
    val entityId = if (target == NotFoundTarget.ENTITY) "unknown-entity" else "e-1"
    val propertyId = if (target == NotFoundTarget.PROPERTY) "unknown-prop" else "p-1"
    val expectedError = when (target) {
      NotFoundTarget.VERSION -> {
        every { appVersionRepository.findById(AppVersionId("unknown")) } returns null
        AppVersionError.VERSION_NOT_FOUND
      }
      NotFoundTarget.ENTITY -> {
        every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion
        AppVersionError.ENTITY_NOT_FOUND
      }
      NotFoundTarget.PROPERTY -> {
        val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
        every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion.copy(entityDefinitions = listOf(entity))
        AppVersionError.PROPERTY_NOT_FOUND
      }
    }

    val result = service.setPropertyConstraints("app-1", versionId, entityId, propertyId, emptySet())

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(expectedError)
  }

  // endregion

  // region setPropertyDefault

  @Test
  fun `setPropertyDefault sets default on property`() {
    val property = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    every { propertyConstraintPort.checkValue(any(), any(), any()) } returns emptyList()
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertyDefault("app-1", "ver-1", "e-1", "p-1", "42")

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(updatedProp?.default).isEqualTo("42")
  }

  @Test
  fun `setPropertyDefault clears default when null provided`() {
    val property = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG, default = "10")
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertyDefault("app-1", "ver-1", "e-1", "p-1", null)

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(updatedProp?.default).isNull()
  }

  @Test
  fun `setPropertyDefault clears default when blank provided`() {
    val property = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG, default = "10")
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertyDefault("app-1", "ver-1", "e-1", "p-1", "  ")

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(updatedProp?.default).isNull()
  }

  @Test
  fun `setPropertyDefault fails when default violates constraint`() {
    val property = Property(
      id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG,
      constraints = setOf(PropertyConstraint.MinLong(10L)),
    )
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    every { propertyConstraintPort.checkValue(any(), any(), any()) } returns listOf(PropertyConstraintViolation.MinValueViolation(10L))

    val result = service.setPropertyDefault("app-1", "ver-1", "e-1", "p-1", "5")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.DEFAULT_VALUE_INVALID)
  }

  @Test
  fun `setPropertyDefault fails when default is not a valid number for LONG type`() {
    val property = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.setPropertyDefault("app-1", "ver-1", "e-1", "p-1", "notanumber")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.DEFAULT_VALUE_INVALID)
  }

  @ParameterizedTest(name = "setPropertyDefault fails for {0} type")
  @EnumSource(value = PropertyType::class, names = ["LIST", "OBJECT", "REF"])
  fun `setPropertyDefault fails for types not supporting a default`(type: PropertyType) {
    val property = Property(id = PropertyId("p-1"), name = "Prop", type = type)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.setPropertyDefault("app-1", "ver-1", "e-1", "p-1", "somevalue")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.DEFAULT_NOT_SUPPORTED)
  }

  @ParameterizedTest(name = "setPropertyDefault fails when {0} not found")
  @EnumSource(NotFoundTarget::class)
  fun `setPropertyDefault fails when target not found`(target: NotFoundTarget) {
    val versionId = if (target == NotFoundTarget.VERSION) "unknown" else "ver-1"
    val entityId = if (target == NotFoundTarget.ENTITY) "unknown-entity" else "e-1"
    val propertyId = if (target == NotFoundTarget.PROPERTY) "unknown-prop" else "p-1"
    val expectedError = when (target) {
      NotFoundTarget.VERSION -> {
        every { appVersionRepository.findById(AppVersionId("unknown")) } returns null
        AppVersionError.VERSION_NOT_FOUND
      }
      NotFoundTarget.ENTITY -> {
        every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion
        AppVersionError.ENTITY_NOT_FOUND
      }
      NotFoundTarget.PROPERTY -> {
        val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
        every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion.copy(entityDefinitions = listOf(entity))
        AppVersionError.PROPERTY_NOT_FOUND
      }
    }

    val result = service.setPropertyDefault("app-1", versionId, entityId, propertyId, "42")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(expectedError)
  }

  @Test
  fun `setPropertyDefault fails when smart default is already set`() {
    val property = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG, smartDefault = "42")
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.setPropertyDefault("app-1", "ver-1", "e-1", "p-1", "10")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.BOTH_DEFAULTS_SET)
  }

  // endregion

  // region setPropertySmartDefault

  @Test
  fun `setPropertySmartDefault sets smart default on property`() {
    val property = Property(id = PropertyId("p-1"), name = "CreatedDate", type = PropertyType.DATE)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertySmartDefault("app-1", "ver-1", "e-1", "p-1", "today()")

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(updatedProp?.smartDefault).isEqualTo("today()")
  }

  @Test
  fun `setPropertySmartDefault clears smart default when null provided`() {
    val property = Property(id = PropertyId("p-1"), name = "CreatedDate", type = PropertyType.DATE, smartDefault = "today()")
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertySmartDefault("app-1", "ver-1", "e-1", "p-1", null)

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(updatedProp?.smartDefault).isNull()
  }

  @Test
  fun `setPropertySmartDefault clears smart default when blank provided`() {
    val property = Property(id = PropertyId("p-1"), name = "CreatedDate", type = PropertyType.DATE, smartDefault = "today()")
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertySmartDefault("app-1", "ver-1", "e-1", "p-1", "  ")

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(updatedProp?.smartDefault).isNull()
  }

  @ParameterizedTest(name = "setPropertySmartDefault fails for {0} type when setting an expression")
  @EnumSource(value = PropertyType::class, names = ["LIST", "OBJECT"])
  fun `setPropertySmartDefault fails for types not supporting a smart default`(type: PropertyType) {
    val property = Property(id = PropertyId("p-1"), name = "Prop", type = type)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.setPropertySmartDefault("app-1", "ver-1", "e-1", "p-1", "today()")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.SMART_DEFAULT_NOT_SUPPORTED)
  }

  @Test
  fun `setPropertySmartDefault allows clearing smart default for non-supported types`() {
    val property = Property(id = PropertyId("p-1"), name = "ListProp", type = PropertyType.LIST, listItemType = PropertyType.STRING, smartDefault = "someScript")
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertySmartDefault("app-1", "ver-1", "e-1", "p-1", null)

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(updatedProp?.smartDefault).isNull()
  }

  @ParameterizedTest(name = "setPropertySmartDefault fails when {0} not found")
  @EnumSource(NotFoundTarget::class)
  fun `setPropertySmartDefault fails when target not found`(target: NotFoundTarget) {
    val versionId = if (target == NotFoundTarget.VERSION) "unknown" else "ver-1"
    val entityId = if (target == NotFoundTarget.ENTITY) "unknown-entity" else "e-1"
    val propertyId = if (target == NotFoundTarget.PROPERTY) "unknown-prop" else "p-1"
    val expectedError = when (target) {
      NotFoundTarget.VERSION -> {
        every { appVersionRepository.findById(AppVersionId("unknown")) } returns null
        AppVersionError.VERSION_NOT_FOUND
      }
      NotFoundTarget.ENTITY -> {
        every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion
        AppVersionError.ENTITY_NOT_FOUND
      }
      NotFoundTarget.PROPERTY -> {
        val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
        every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion.copy(entityDefinitions = listOf(entity))
        AppVersionError.PROPERTY_NOT_FOUND
      }
    }

    val result = service.setPropertySmartDefault("app-1", versionId, entityId, propertyId, "today()")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(expectedError)
  }

  @Test
  fun `setPropertySmartDefault fails when static default is already set`() {
    val property = Property(id = PropertyId("p-1"), name = "CreatedDate", type = PropertyType.DATE, default = "2025-01-01")
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.setPropertySmartDefault("app-1", "ver-1", "e-1", "p-1", "today()")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.BOTH_DEFAULTS_SET)
  }

  // endregion

  // region nested property editing via path

  @Test
  fun `addProperty adds a property nested inside an OBJECT property`() {
    val nestedExisting = Property(id = PropertyId("n-0"), name = "Existing", type = PropertyType.STRING)
    val property = Property(id = PropertyId("p-1"), name = "Meta", type = PropertyType.OBJECT, nestedProperties = listOf(nestedExisting))
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.addProperty("app-1", "ver-1", "e-1", "Nested", "STRING", false, null, null, listOf("p-1"))

    assertThat(result.isRight()).isTrue()
    val updatedNested = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()?.nestedProperties
    assertThat(updatedNested).extracting<String> { it.name }.containsExactly("Existing", "Nested")
  }

  @Test
  fun `addProperty fails when path does not resolve to an OBJECT property`() {
    val property = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.addProperty("app-1", "ver-1", "e-1", "Nested", "STRING", false, null, null, listOf("p-1"))

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.PROPERTY_NOT_FOUND)
  }

  private val objectList = Property(id = PropertyId("p-1"), name = "sessions", type = PropertyType.LIST, listItemType = PropertyType.OBJECT)
  private val objectHolder = Property(id = PropertyId("p-2"), name = "Meta", type = PropertyType.OBJECT, nestedProperties = listOf(Property(id = PropertyId("n-1"), name = "x", type = PropertyType.STRING)))

  private fun draftWith(vararg properties: Property): AppVersion {
    val version = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Schwimmen", properties = properties.toList())))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }
    return version
  }

  @Test
  fun `addProperty adds a simple field to the items of a LIST of OBJECTs`() {
    draftWith(objectList)

    val result = service.addProperty("app-1", "ver-1", "e-1", "bahnen", "LONG", false, null, null, listOf("p-1"))

    assertThat(result.getOrNull()?.entityDefinitions?.first()?.properties?.first()?.nestedProperties).extracting<String> { it.name }.containsExactly("bahnen")
  }

  @Test
  fun `addProperty rejects REF, LIST and OBJECT fields in the items of a LIST of OBJECTs`() {
    draftWith(objectList)

    assertThat(service.addProperty("app-1", "ver-1", "e-1", "o", "OBJECT", true, null, null, listOf("p-1")).leftOrNull()).isEqualTo(AppVersionError.OBJECT_LIST_NOT_SUPPORTED)
    assertThat(service.addProperty("app-1", "ver-1", "e-1", "l", "LIST", true, null, "STRING", listOf("p-1")).leftOrNull()).isEqualTo(AppVersionError.OBJECT_LIST_NOT_SUPPORTED)
  }

  @Test
  fun `addProperty and setPropertyListItemType reject a LIST of OBJECTs below the top level`() {
    draftWith(objectHolder.copy(nestedProperties = objectHolder.nestedProperties + Property(id = PropertyId("n-2"), name = "tags", type = PropertyType.LIST, listItemType = PropertyType.STRING)))

    assertThat(service.addProperty("app-1", "ver-1", "e-1", "items", "LIST", true, null, "OBJECT", listOf("p-2")).leftOrNull()).isEqualTo(AppVersionError.OBJECT_LIST_NOT_SUPPORTED)
    assertThat(service.setPropertyListItemType("app-1", "ver-1", "e-1", "n-2", "OBJECT", listOf("p-2")).leftOrNull()).isEqualTo(AppVersionError.OBJECT_LIST_NOT_SUPPORTED)
  }

  @Test
  fun `setPropertyListItemType keeps the item fields only while the items stay OBJECTs`() {
    draftWith(objectList.copy(nestedProperties = listOf(Property(id = PropertyId("n-1"), name = "bahnen", type = PropertyType.LONG))))

    val result = service.setPropertyListItemType("app-1", "ver-1", "e-1", "p-1", "STRING", emptyList())

    assertThat(result.getOrNull()?.entityDefinitions?.first()?.properties?.first()?.nestedProperties).isEmpty()
  }

  // endregion

  // region reorderProperties

  @Test
  fun `reorderProperties reorders properties in entity`() {
    val p1 = Property(id = PropertyId("p-1"), name = "First", type = PropertyType.STRING)
    val p2 = Property(id = PropertyId("p-2"), name = "Second", type = PropertyType.LONG)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(p1, p2))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.reorderProperties("app-1", "ver-1", "e-1", listOf("p-2", "p-1"))

    assertThat(result.isRight()).isTrue()
    val reordered = result.getOrNull()?.entityDefinitions?.first()?.properties
    assertThat(reordered?.map { it.id.value }).containsExactly("p-2", "p-1")
  }

  @Test
  fun `reorderProperties fails when IDs do not match`() {
    val p1 = Property(id = PropertyId("p-1"), name = "First", type = PropertyType.STRING)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(p1))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.reorderProperties("app-1", "ver-1", "e-1", listOf("p-1", "p-unknown"))

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.PROPERTY_IDS_MISMATCH)
  }

  @Test
  fun `reorderProperties fails when entity not found`() {
    val version = draftVersion.copy(entityDefinitions = emptyList())
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.reorderProperties("app-1", "ver-1", "unknown-entity", listOf("p-1"))

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.ENTITY_NOT_FOUND)
  }

  @Test
  fun `reorderProperties fails when version not found`() {
    every { appVersionRepository.findById(AppVersionId("unknown")) } returns null

    val result = service.reorderProperties("app-1", "unknown", "e-1", listOf("p-1"))

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.VERSION_NOT_FOUND)
  }

  // endregion

  // region addReport

  @Test
  fun `addReport adds report to draft version`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion
    justRun { appVersionRepository.save(any()) }

    val result = service.addReport("app-1", "ver-1", "Sales Report")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.reports).hasSize(1)
    assertThat(result.getOrNull()?.reports?.first()?.name).isEqualTo("Sales Report")
  }

  @Test
  fun `addReport fails when report name already exists`() {
    val report = Report(id = ReportId("r-1"), name = "Sales Report")
    val version = draftVersion.copy(reports = listOf(report))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.addReport("app-1", "ver-1", "Sales Report")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.REPORT_NAME_ALREADY_EXISTS)
  }

  // endregion

  // region deleteReport

  @Test
  fun `deleteReport removes report from draft version`() {
    val report = Report(id = ReportId("r-1"), name = "Sales Report")
    val version = draftVersion.copy(reports = listOf(report))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.deleteReport("app-1", "ver-1", "r-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.reports).isEmpty()
  }

  @Test
  fun `deleteReport fails when report not found`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion

    val result = service.deleteReport("app-1", "ver-1", "unknown-report")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.REPORT_NOT_FOUND)
  }

  // endregion

  // region updateReport

  @Test
  fun `updateReport renames the report and stores its normalized definition`() {
    val report = Report(id = ReportId("r-1"), name = "Sales Report")
    val version = draftVersion.copy(reports = listOf(report))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.updateReport("app-1", "ver-1", "r-1", " Umsatz ", "tabs:\r\n  - name: Übersicht\r\n\r\n")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.reports?.single()?.name).isEqualTo("Umsatz")
    assertThat(result.getOrNull()?.reports?.single()?.definition).isEqualTo("tabs:\n  - name: Übersicht\n")
  }

  @Test
  fun `updateReport keeps the name when none is given`() {
    val report = Report(id = ReportId("r-1"), name = "Sales Report")
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion.copy(reports = listOf(report))
    justRun { appVersionRepository.save(any()) }

    val result = service.updateReport("app-1", "ver-1", "r-1", null, "")

    assertThat(result.getOrNull()?.reports?.single()?.name).isEqualTo("Sales Report")
  }

  @Test
  fun `updateReport rejects a name used by another report`() {
    val reports = listOf(Report(ReportId("r-1"), "Sales"), Report(ReportId("r-2"), "Costs"))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion.copy(reports = reports)

    val result = service.updateReport("app-1", "ver-1", "r-1", "costs", "")

    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.REPORT_NAME_ALREADY_EXISTS)
  }

  @Test
  fun `updateReport rejects an invalid definition without saving`() {
    val report = Report(id = ReportId("r-1"), name = "Sales Report")
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion.copy(reports = listOf(report))

    val result = service.updateReport("app-1", "ver-1", "r-1", null, "queries:\n  q:\n    entity: Unknown\ntabs: []\n")

    val error = result.leftOrNull() as InvalidReportDefinitionError
    assertThat(error.errors.map { it.code }).containsExactly(ReportDefinitionErrorCode.ENTITY_NOT_FOUND)
    assertThat(error.errors.single().line).isEqualTo(3)
    verify(exactly = 0) { appVersionRepository.save(any()) }
  }

  @Test
  fun `updateReport rejects the removed kotlin step`() {
    val report = Report(id = ReportId("r-1"), name = "Sales Report")
    val version = draftVersionWithNewEntity.copy(reports = listOf(report))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.updateReport("app-1", "ver-1", "r-1", null, "queries:\n  q: { entity: NewEntity }\ntransforms:\n  q: [{ kotlin: \"rows\" }]\ntabs: []\n")

    val error = result.leftOrNull() as InvalidReportDefinitionError
    assertThat(error.errors.map { it.code to it.path }).containsExactly(ReportDefinitionErrorCode.KOTLIN_STEP_REMOVED to "transforms.q[0].kotlin")
    verify(exactly = 0) { appVersionRepository.save(any()) }
  }

  @Test
  fun `addReport validates a given definition`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion

    val result = service.addReport("app-1", "ver-1", "Sales", "tabs: nope")

    assertThat(result.leftOrNull()).isInstanceOf(InvalidReportDefinitionError::class.java)
  }

  @Test
  fun `updateReport fails when report not found`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion

    val result = service.updateReport("app-1", "ver-1", "unknown-report", null, "")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.REPORT_NOT_FOUND)
  }

  @Test
  fun `publishVersion fails when a report definition became invalid`() {
    val report = Report(ReportId("r-1"), "Sales", "queries:\n  q: { entity: Gone }\ntabs: []\n")
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion.copy(reports = listOf(report)))

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.leftOrNull()).isEqualTo(InvalidReportsError(listOf("Sales")))
  }

  @Test
  fun `getVersionDiff renders report definitions as diff lines`() {
    val predecessor = version(id = "ver-old", appId = "app-1", versionNumber = "1.0.0", status = AppVersionStatus.PUBLISHED)
      .copy(reports = listOf(Report(ReportId("r-1"), "Sales", "tabs:\n  - name: Alt\n")), createdAt = publishedVersion.createdAt.minusSeconds(100))
    val current = version(id = "ver-new", appId = "app-1", versionNumber = "1.1.0", status = AppVersionStatus.PUBLISHED)
      .copy(reports = listOf(Report(ReportId("r-1"), "Sales", "tabs:\n  - name: Neu\n")))
    every { appVersionRepository.findById(AppVersionId("ver-new")) } returns current
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(predecessor, current)

    val lines = service.getVersionDiff("app-1", "ver-new").getOrNull()!!.reportDiffs.single().lines

    assertThat(lines.filter { it.status == DiffLineStatus.REMOVED }.map { it.text.trim() }).containsExactly("- name: Alt")
    assertThat(lines.filter { it.status == DiffLineStatus.ADDED }.map { it.text.trim() }).containsExactly("- name: Neu")
  }

  // endregion

  // region getVersionDiff

  @Test
  fun `getVersionDiff returns diff for published version with predecessor`() {
    val predecessor = version(id = "ver-old", appId = "app-1", versionNumber = "1.0.0", status = AppVersionStatus.PUBLISHED)
      .copy(createdAt = publishedVersion.createdAt.minusSeconds(100))
    every { appVersionRepository.findById(AppVersionId("ver-2")) } returns publishedVersion
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(predecessor, publishedVersion)

    val result = service.getVersionDiff("app-1", "ver-2")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()!!.version).isEqualTo(publishedVersion)
    assertThat(result.getOrNull()!!.previousVersion).isEqualTo(predecessor)
  }

  @Test
  fun `getVersionDiff fails for published version when no predecessor exists`() {
    every { appVersionRepository.findById(AppVersionId("ver-2")) } returns publishedVersion
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(publishedVersion)

    val result = service.getVersionDiff("app-1", "ver-2")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.NO_PREDECESSOR_VERSION)
  }

  @Test
  fun `getVersionDiff returns diff for draft version against latest published version`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(publishedVersion, draftVersion)

    val result = service.getVersionDiff("app-1", "ver-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()!!.version).isEqualTo(draftVersion)
    assertThat(result.getOrNull()!!.previousVersion).isEqualTo(publishedVersion)
  }

  @Test
  fun `getVersionDiff fails for draft version when no published version exists`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion)

    val result = service.getVersionDiff("app-1", "ver-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.NO_PREDECESSOR_VERSION)
  }

  @Test
  fun `getVersionDiff fails when version not found`() {
    every { appVersionRepository.findById(AppVersionId("unknown")) } returns null

    val result = service.getVersionDiff("app-1", "unknown")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.VERSION_NOT_FOUND)
  }

  @Test
  fun `getVersionDiff fails when version does not belong to app`() {
    val otherAppVersion = version(id = "ver-2", appId = "other-app", versionNumber = "1.0.0", status = AppVersionStatus.PUBLISHED)
    every { appVersionRepository.findById(AppVersionId("ver-2")) } returns otherAppVersion

    val result = service.getVersionDiff("app-1", "ver-2")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.VERSION_NOT_FOUND)
  }

  /**
   * Guard against new fields on the versioned model silently escaping the version diff: adding a field to one of
   * these classes fails this test until it is either rendered by `entityToDslLines`/`reportToDslLines` (and covered by
   * a case in [versionDiffCases]) or deliberately listed as ignored here.
   */
  @Test
  fun `every field of the versioned model is either diffed or explicitly ignored`() {
    fun fieldsOf(type: Class<*>) = type.declaredFields.filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) }.map { it.name }

    // ids identify a section/line (renames show up as changed names); everything else must be rendered
    assertThat(fieldsOf(EntityDefinition::class.java)).containsExactlyInAnyOrder(
      "id", "name", "displayText", "properties", "sortBy", "computedProperties", "aggregations", "migrationSteps", "configuration",
    )
    assertThat(fieldsOf(Property::class.java)).containsExactlyInAnyOrder(
      "id", "name", "type", "nullable", "constraints", "default", "smartDefault", "legacySmartDefaultScript", "valueProposals", "targetEntityId",
      "listItemType", "itemConstraints", "nestedProperties", "unit", "referenceLookup", "inputHints",
    )
    assertThat(fieldsOf(ComputedProperty::class.java)).containsExactlyInAnyOrder("id", "name", "type", "expression", "unit", "legacyScript")
    assertThat(fieldsOf(AggregationDefinition::class.java)).containsExactlyInAnyOrder(
      "id", "name", "function", "sourceProperty", "refPath", "timeBucket", "timeProperty", "groupBy", "periodStart", "sourcePath",
    )
    assertThat(fieldsOf(Report::class.java)).containsExactlyInAnyOrder("id", "name", "definition")
    assertThat(fieldsOf(PropertyUnit::class.java)).containsExactlyInAnyOrder("family", "storageGranularity", "defaultGranularity", "maxDisplayGranularity")
    assertThat(fieldsOf(ReferenceLookup::class.java)).containsExactlyInAnyOrder("propertyId", "autoCreate")
    assertThat(fieldsOf(PropertyInputHints::class.java)).containsExactlyInAnyOrder("step", "quick", "hero", "prefill")
  }

  @ParameterizedTest(name = "getVersionDiff shows {0} in diff lines")
  @MethodSource("versionDiffCases")
  fun `getVersionDiff shows changes in diff lines`(
    caseName: String,
    predecessorEntities: List<EntityDefinition>,
    currentEntities: List<EntityDefinition>,
    expectedLineSubstringGroups: List<List<String>>,
  ) {
    val predecessor = version(id = "ver-old", appId = "app-1", versionNumber = "1.0.0", status = AppVersionStatus.PUBLISHED)
      .copy(entityDefinitions = predecessorEntities, createdAt = publishedVersion.createdAt.minusSeconds(100))
    val currentVersion = version(id = "ver-new", appId = "app-1", versionNumber = "1.1.0", status = AppVersionStatus.PUBLISHED)
      .copy(entityDefinitions = currentEntities)
    every { appVersionRepository.findById(AppVersionId("ver-new")) } returns currentVersion
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(predecessor, currentVersion)

    val result = service.getVersionDiff("app-1", "ver-new")

    assertThat(result.isRight()).isTrue()
    val diff = result.getOrNull()!!
    assertThat(diff.entityDiffs).isNotEmpty()
    val lines = diff.entityDiffs.first().lines.map { it.text }
    expectedLineSubstringGroups.forEach { group ->
      assertThat(lines).anyMatch { line -> group.all { line.contains(it) } }
    }
  }

  // endregion

  // region deleteDraftVersion

  @Test
  fun `deleteDraftVersion deletes draft version`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion
    justRun { appVersionRepository.delete(AppVersionId("ver-1")) }

    val result = service.deleteDraftVersion("app-1", "ver-1")

    assertThat(result.isRight()).isTrue()
    verify { appVersionRepository.delete(AppVersionId("ver-1")) }
  }

  @Test
  fun `deleteDraftVersion fails when version not found`() {
    every { appVersionRepository.findById(AppVersionId("unknown")) } returns null

    val result = service.deleteDraftVersion("app-1", "unknown")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.VERSION_NOT_FOUND)
  }

  @Test
  fun `deleteDraftVersion fails when version is not in draft status`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns publishedVersion

    val result = service.deleteDraftVersion("app-1", "ver-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.VERSION_NOT_FOUND)
  }

  @Test
  fun `deleteDraftVersion fails when app is inactive`() {
    every { appRepository.findById(AppId("app-1")) } returns existingApp.copy(status = AppStatus.INACTIVE)

    val result = service.deleteDraftVersion("app-1", "ver-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.APP_INACTIVE)
  }

  // endregion

  // region configuration entity (ADR 0027)

  private val configRequired = Property(id = PropertyId("p-c-1"), name = "Ziel", type = PropertyType.LONG, nullable = false, default = "10")
  private val configEntity = EntityDefinition(id = EntityDefinitionId("e-config"), name = "Settings", properties = listOf(configRequired))
  private val dataEntity = EntityDefinition(id = EntityDefinitionId("e-data"), name = "Run")

  @Test
  fun `setEntityConfiguration marks and unmarks an entity as configuration`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion.copy(entityDefinitions = listOf(dataEntity, configEntity))
    justRun { appVersionRepository.save(any()) }

    val marked = service.setEntityConfiguration("app-1", "ver-1", "e-config", true)
    assertThat(marked.getOrNull()?.configurationEntity?.id).isEqualTo(configEntity.id)
    assertThat(marked.getOrNull()?.dataEntities).containsExactly(dataEntity)

    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns marked.getOrNull()!!
    assertThat(service.setEntityConfiguration("app-1", "ver-1", "e-config", false).getOrNull()?.configurationEntity).isNull()
  }

  @Test
  fun `setEntityConfiguration rejects a second configuration entity`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion.copy(
      entityDefinitions = listOf(dataEntity, configEntity, EntityDefinition(EntityDefinitionId("e-other"), "Other", configuration = true)),
    )

    assertThat(service.setEntityConfiguration("app-1", "ver-1", "e-config", true).leftOrNull()).isEqualTo(AppVersionError.CONFIGURATION_ALREADY_DEFINED)
  }

  @Test
  fun `setEntityConfiguration rejects an entity targeted by a REF property`() {
    val ref = Property(id = PropertyId("p-ref"), name = "Settings", type = PropertyType.REF, targetEntityId = configEntity.id)
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion.copy(entityDefinitions = listOf(dataEntity.copy(properties = listOf(ref)), configEntity))

    assertThat(service.setEntityConfiguration("app-1", "ver-1", "e-config", true).leftOrNull()).isEqualTo(AppVersionError.CONFIGURATION_REFERENCED)
  }

  @Test
  fun `setPropertyTargetEntity rejects the configuration entity as target`() {
    val ref = Property(id = PropertyId("p-ref"), name = "Settings", type = PropertyType.REF)
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion.copy(
      entityDefinitions = listOf(dataEntity.copy(properties = listOf(ref)), configEntity.copy(configuration = true)),
    )

    val result = service.setPropertyTargetEntity("app-1", "ver-1", "e-data", "p-ref", "e-config", emptyList())

    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.CONFIGURATION_REFERENCED)
  }

  @Test
  fun `publishVersion accepts a configuration entity whose required properties have defaults`() {
    val nested = Property(id = PropertyId("p-n"), name = "Gelb", type = PropertyType.DOUBLE, nullable = false, default = "0.5")
    val obj = Property(id = PropertyId("p-o"), name = "Schwellen", type = PropertyType.OBJECT, nullable = false, nestedProperties = listOf(nested))
    val smart = Property(id = PropertyId("p-s"), name = "Start", type = PropertyType.DATE, nullable = false, smartDefault = "today()")
    val flag = Property(id = PropertyId("p-b"), name = "Aktiv", type = PropertyType.BOOLEAN, nullable = false)
    val config = configEntity.copy(configuration = true, properties = listOf(configRequired, obj, smart, flag))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion.copy(entityDefinitions = listOf(dataEntity, config)))
    justRun { appVersionRepository.save(any()) }

    assertThat(service.publishVersion("app-1", "BUGFIX", releaseNotes).isRight()).isTrue()
  }

  @Test
  fun `publishVersion rejects invalid configuration entities`() {
    val missingDefault = configEntity.copy(configuration = true, properties = listOf(configRequired.copy(default = null)))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion.copy(entityDefinitions = listOf(dataEntity, missingDefault)))
    assertThat(service.publishVersion("app-1", "BUGFIX", releaseNotes).leftOrNull()).isEqualTo(InvalidConfigurationError(listOf("Settings")))

    val nestedMissing = Property(id = PropertyId("p-o"), name = "Schwellen", type = PropertyType.OBJECT, nullable = false,
      nestedProperties = listOf(Property(id = PropertyId("p-n"), name = "Gelb", type = PropertyType.DOUBLE, nullable = false)))
    val nestedConfig = configEntity.copy(configuration = true, properties = listOf(nestedMissing))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion.copy(entityDefinitions = listOf(nestedConfig)))
    assertThat(service.publishVersion("app-1", "BUGFIX", releaseNotes).leftOrNull()).isEqualTo(InvalidConfigurationError(listOf("Settings")))

    val two = listOf(configEntity.copy(configuration = true), dataEntity.copy(configuration = true))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion.copy(entityDefinitions = two))
    assertThat(service.publishVersion("app-1", "BUGFIX", releaseNotes).leftOrNull()).isEqualTo(InvalidConfigurationError(listOf("Settings", "Run")))
    verify(exactly = 0) { appVersionRepository.save(any()) }
  }

  // endregion

  // region updateEntityDisplayText

  @Test
  fun `updateEntityDisplayText sets display text using property names`() {
    val prop = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG, nullable = false)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(prop))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.updateEntityDisplayText("app-1", "ver-1", "e-1", "Order {Amount}")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.entityDefinitions?.first()?.displayText).isEqualTo("Order {Amount}")
  }

  @Test
  fun `updateEntityDisplayText clears display text when blank`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", displayText = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.updateEntityDisplayText("app-1", "ver-1", "e-1", "  ")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.entityDefinitions?.first()?.displayText).isNull()
  }

  @Test
  fun `updateEntityDisplayText fails when display text references nullable property name`() {
    val prop = Property(id = PropertyId("p-1"), name = "Tag", type = PropertyType.STRING, nullable = true)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(prop))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.updateEntityDisplayText("app-1", "ver-1", "e-1", "Order {Tag}")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.DISPLAY_TEXT_USES_NULLABLE_PROPERTY)
  }

  @Test
  fun `updateEntityDisplayText fails when display text references unknown property name`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.updateEntityDisplayText("app-1", "ver-1", "e-1", "Order {UnknownProp}")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.DISPLAY_TEXT_USES_NULLABLE_PROPERTY)
  }

  @Test
  fun `updateEntityDisplayText allows a nullable property inside an expression placeholder`() {
    val prop = Property(id = PropertyId("p-1"), name = "Tag", type = PropertyType.STRING, nullable = true)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(prop))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.updateEntityDisplayText("app-1", "ver-1", "e-1", "Order \${Tag}")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.entityDefinitions?.first()?.displayText).isEqualTo("Order \${Tag}")
  }

  @Test
  fun `updateEntityDisplayText rejects an invalid expression with its reason`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val unknownField = service.updateEntityDisplayText("app-1", "ver-1", "e-1", "Order \${Tag}")
    val syntax = service.updateEntityDisplayText("app-1", "ver-1", "e-1", "Order \${1 +")

    assertThat((unknownField.leftOrNull() as? InvalidExpressionError)?.reason).isEqualTo(ExpressionErrorCode.UNKNOWN_FIELD)
    assertThat((syntax.leftOrNull() as? InvalidExpressionError)?.reason).isEqualTo(ExpressionErrorCode.SYNTAX)
  }

  @Test
  fun `updateEntityDisplayText allows id token`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.updateEntityDisplayText("app-1", "ver-1", "e-1", "Order {id}")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.entityDefinitions?.first()?.displayText).isEqualTo("Order {id}")
  }

  // endregion

  // region migration steps

  @Test
  fun `addMigrationStep adds a ConvertType step when the type changed and is convertible`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Code", type = PropertyType.STRING)
    val draftProp = publishedProp.copy(type = PropertyType.LONG)
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp))))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)
    justRun { appVersionRepository.save(any()) }

    val result = service.addMigrationStep("app-1", "ver-1", "e-1", MigrationStepInput(type = "CONVERT_TYPE", propertyId = "p-1"))

    assertThat(result.isRight()).isTrue()
    val step = result.getOrNull()?.entityDefinitions?.first()?.migrationSteps?.single()
    assertThat(step).isInstanceOf(MigrationStep.ConvertType::class.java)
    assertThat((step as MigrationStep.ConvertType).propertyId).isEqualTo(PropertyId("p-1"))
  }

  @Test
  fun `addMigrationStep adds a CopyValue step when source and target are convertible`() {
    val sourceProp = Property(id = PropertyId("p-1"), name = "Legacy", type = PropertyType.STRING)
    val targetProp = Property(id = PropertyId("p-2"), name = "LegacyNew", type = PropertyType.LONG)
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(sourceProp))))
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(targetProp))))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)
    justRun { appVersionRepository.save(any()) }

    val result = service.addMigrationStep(
      "app-1", "ver-1", "e-1",
      MigrationStepInput(type = "COPY_VALUE", sourcePropertyId = "p-1", targetPropertyId = "p-2"),
    )

    assertThat(result.isRight()).isTrue()
    val step = result.getOrNull()?.entityDefinitions?.first()?.migrationSteps?.single()
    assertThat(step).isEqualTo(MigrationStep.CopyValue((step as MigrationStep.CopyValue).id, PropertyId("p-1"), PropertyId("p-2")))
  }

  @Test
  fun `addMigrationStep fails when entity not found`() {
    val draft = draftVersion.copy(entityDefinitions = emptyList())
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft

    val result = service.addMigrationStep("app-1", "ver-1", "unknown", MigrationStepInput(type = "CONVERT_TYPE", propertyId = "p-1"))

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.ENTITY_NOT_FOUND)
  }

  @Test
  fun `addMigrationStep fails when source property does not exist in the last published version`() {
    val draftProp = Property(id = PropertyId("p-1"), name = "Code", type = PropertyType.LONG)
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp))))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draft)

    val result = service.addMigrationStep("app-1", "ver-1", "e-1", MigrationStepInput(type = "CONVERT_TYPE", propertyId = "p-1"))

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.MIGRATION_STEP_SOURCE_PROPERTY_NOT_FOUND)
  }

  @Test
  fun `addMigrationStep fails when target property does not exist in the draft`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Legacy", type = PropertyType.STRING)
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = emptyList())))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.addMigrationStep(
      "app-1", "ver-1", "e-1",
      MigrationStepInput(type = "COPY_VALUE", sourcePropertyId = "p-1", targetPropertyId = "gone"),
    )

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.MIGRATION_STEP_TARGET_PROPERTY_NOT_FOUND)
  }

  @Test
  fun `addMigrationStep fails when the source and target types are not convertible`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Flag", type = PropertyType.BOOLEAN)
    val draftProp = Property(id = PropertyId("p-1"), name = "Flag", type = PropertyType.DATE)
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp))))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.addMigrationStep("app-1", "ver-1", "e-1", MigrationStepInput(type = "CONVERT_TYPE", propertyId = "p-1"))

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.MIGRATION_STEP_TYPE_NOT_CONVERTIBLE)
  }

  @Test
  fun `addMigrationStep fails when another step already targets the same property`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Code", type = PropertyType.STRING)
    val draftProp = publishedProp.copy(type = PropertyType.LONG)
    val existingStep = MigrationStep.ConvertType(MigrationStepId("step-1"), PropertyId("p-1"))
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draft = draftVersion.copy(
      entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp), migrationSteps = listOf(existingStep))),
    )
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.addMigrationStep("app-1", "ver-1", "e-1", MigrationStepInput(type = "CONVERT_TYPE", propertyId = "p-1"))

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.MIGRATION_STEP_TARGET_ALREADY_USED)
  }

  @Test
  fun `updateMigrationStep replaces an existing step`() {
    val publishedProps = listOf(Property(id = PropertyId("p-1"), name = "Legacy", type = PropertyType.STRING))
    val draftProps = listOf(Property(id = PropertyId("p-2"), name = "LegacyNew", type = PropertyType.LONG))
    val existingStep = MigrationStep.ConvertType(MigrationStepId("step-1"), PropertyId("p-1"))
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = publishedProps)))
    val draft = draftVersion.copy(
      entityDefinitions = listOf(
        EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = publishedProps + draftProps, migrationSteps = listOf(existingStep)),
      ),
    )
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)
    justRun { appVersionRepository.save(any()) }

    val result = service.updateMigrationStep(
      "app-1", "ver-1", "e-1", "step-1",
      MigrationStepInput(type = "COPY_VALUE", sourcePropertyId = "p-1", targetPropertyId = "p-2"),
    )

    assertThat(result.isRight()).isTrue()
    val step = result.getOrNull()?.entityDefinitions?.first()?.migrationSteps?.single()
    assertThat(step).isEqualTo(MigrationStep.CopyValue(MigrationStepId("step-1"), PropertyId("p-1"), PropertyId("p-2")))
  }

  @Test
  fun `updateMigrationStep fails when step not found`() {
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft

    val result = service.updateMigrationStep("app-1", "ver-1", "e-1", "unknown", MigrationStepInput(type = "CONVERT_TYPE", propertyId = "p-1"))

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.MIGRATION_STEP_NOT_FOUND)
  }

  @Test
  fun `deleteMigrationStep removes a step`() {
    val step = MigrationStep.ConvertType(MigrationStepId("step-1"), PropertyId("p-1"))
    val draft = draftVersion.copy(
      entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", migrationSteps = listOf(step))),
    )
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    justRun { appVersionRepository.save(any()) }

    val result = service.deleteMigrationStep("app-1", "ver-1", "e-1", "step-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.entityDefinitions?.first()?.migrationSteps).isEmpty()
  }

  @Test
  fun `deleteMigrationStep fails when step not found`() {
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft

    val result = service.deleteMigrationStep("app-1", "ver-1", "e-1", "unknown")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.MIGRATION_STEP_NOT_FOUND)
  }

  @Test
  fun `reorderMigrationSteps reorders steps`() {
    val step1 = MigrationStep.ConvertType(MigrationStepId("step-1"), PropertyId("p-1"))
    val step2 = MigrationStep.ConvertType(MigrationStepId("step-2"), PropertyId("p-2"))
    val draft = draftVersion.copy(
      entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", migrationSteps = listOf(step1, step2))),
    )
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    justRun { appVersionRepository.save(any()) }

    val result = service.reorderMigrationSteps("app-1", "ver-1", "e-1", listOf("step-2", "step-1"))

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.entityDefinitions?.first()?.migrationSteps?.map { it.id.value }).containsExactly("step-2", "step-1")
  }

  @Test
  fun `reorderMigrationSteps fails when step ids do not match`() {
    val step1 = MigrationStep.ConvertType(MigrationStepId("step-1"), PropertyId("p-1"))
    val draft = draftVersion.copy(
      entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", migrationSteps = listOf(step1))),
    )
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft

    val result = service.reorderMigrationSteps("app-1", "ver-1", "e-1", listOf("unknown"))

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.MIGRATION_STEP_IDS_MISMATCH)
  }

  @Test
  fun `publishVersion fails with InvalidMigrationStepError when a migration step's source property no longer exists`() {
    val prop = Property(id = PropertyId("p-1"), name = "Code", type = PropertyType.STRING)
    val entity = EntityDefinition(
      id = EntityDefinitionId("e-1"),
      name = "Lauf",
      properties = listOf(prop),
      migrationSteps = listOf(MigrationStep.ConvertType(MigrationStepId("step-1"), PropertyId("gone"))),
    )
    val draftWithInvalidStep = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftWithInvalidStep)

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isLeft()).isTrue()
    val error = result.leftOrNull()
    assertThat(error).isInstanceOf(InvalidMigrationStepError::class.java)
    assertThat((error as InvalidMigrationStepError).entityNames).containsExactly("Lauf")
    assertThat(error.code).isEqualTo(AppVersionError.INVALID_MIGRATION_STEP.code)
  }

  @Test
  fun `publishVersion succeeds with a valid migration step`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Code", type = PropertyType.STRING)
    val draftProp = publishedProp.copy(type = PropertyType.LONG)
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draftEntity = EntityDefinition(
      id = EntityDefinitionId("e-1"),
      name = "Order",
      properties = listOf(draftProp),
      migrationSteps = listOf(MigrationStep.ConvertType(MigrationStepId("step-1"), draftProp.id)),
    )
    val draft = draftVersion.copy(entityDefinitions = listOf(draftEntity))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns emptyList()
    justRun { appVersionRepository.save(any()) }

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isRight()).isTrue()
  }

  @Test
  fun `addMigrationStep adds a ConvertUnit step when the target property has a unit and granularity family matches`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Duration", type = PropertyType.LONG)
    val draftProp = publishedProp.copy(unit = PropertyUnit(UnitFamily.TIME, TimeGranularity.MILLISECONDS, TimeGranularity.SECONDS))
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp))))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)
    justRun { appVersionRepository.save(any()) }

    val result = service.addMigrationStep(
      "app-1", "ver-1", "e-1",
      MigrationStepInput(type = "CONVERT_UNIT", propertyId = "p-1", sourceGranularity = "SECONDS"),
    )

    assertThat(result.isRight()).isTrue()
    val step = result.getOrNull()?.entityDefinitions?.first()?.migrationSteps?.single()
    assertThat(step).isInstanceOf(MigrationStep.ConvertUnit::class.java)
    assertThat((step as MigrationStep.ConvertUnit).sourceGranularity).isEqualTo(TimeGranularity.SECONDS)
  }

  @Test
  fun `addMigrationStep fails for ConvertUnit when target property has no unit`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Duration", type = PropertyType.LONG)
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.addMigrationStep(
      "app-1", "ver-1", "e-1",
      MigrationStepInput(type = "CONVERT_UNIT", propertyId = "p-1", sourceGranularity = "SECONDS"),
    )

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.MIGRATION_STEP_UNIT_REQUIRED)
  }

  @Test
  fun `addMigrationStep fails for ConvertUnit when source granularity family does not match the unit`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Distance", type = PropertyType.LONG)
    val draftProp = publishedProp.copy(unit = PropertyUnit(UnitFamily.DISTANCE, DistanceGranularity.METERS, DistanceGranularity.METERS))
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp))))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.addMigrationStep(
      "app-1", "ver-1", "e-1",
      MigrationStepInput(type = "CONVERT_UNIT", propertyId = "p-1", sourceGranularity = "SECONDS"),
    )

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.MIGRATION_STEP_UNIT_GRANULARITY_INVALID)
  }

  @Test
  fun `addMigrationStep adds a FillEmptyValue step with a fixed value satisfying constraints`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Status", type = PropertyType.STRING, nullable = true)
    val draftProp = publishedProp.copy(nullable = false)
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp))))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)
    every { propertyConstraintPort.checkValue(any(), any(), any()) } returns emptyList()
    justRun { appVersionRepository.save(any()) }

    val result = service.addMigrationStep(
      "app-1", "ver-1", "e-1",
      MigrationStepInput(type = "FILL_EMPTY_VALUE", propertyId = "p-1", value = "active"),
    )

    assertThat(result.isRight()).isTrue()
    val step = result.getOrNull()?.entityDefinitions?.first()?.migrationSteps?.single()
    assertThat(step).isEqualTo(MigrationStep.FillEmptyValue((step as MigrationStep.FillEmptyValue).id, PropertyId("p-1"), "active"))
  }

  @Test
  fun `addMigrationStep fails for FillEmptyValue when the fixed value violates constraints`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG, nullable = true)
    val draftProp = publishedProp.copy(nullable = false, constraints = setOf(PropertyConstraint.MinLong(10)))
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp))))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)
    every { propertyConstraintPort.checkValue(any(), any(), any()) } returns listOf(PropertyConstraintViolation.MinValueViolation(10L))

    val result = service.addMigrationStep(
      "app-1", "ver-1", "e-1",
      MigrationStepInput(type = "FILL_EMPTY_VALUE", propertyId = "p-1", value = "5"),
    )

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.MIGRATION_STEP_FILL_VALUE_INVALID)
  }

  @Test
  fun `addMigrationStep adds a FillEmptyValue step without a value when the property has a default`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Status", type = PropertyType.STRING, nullable = true)
    val draftProp = publishedProp.copy(nullable = false, default = "unknown")
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp))))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)
    justRun { appVersionRepository.save(any()) }

    val result = service.addMigrationStep(
      "app-1", "ver-1", "e-1",
      MigrationStepInput(type = "FILL_EMPTY_VALUE", propertyId = "p-1"),
    )

    assertThat(result.isRight()).isTrue()
    val step = result.getOrNull()?.entityDefinitions?.first()?.migrationSteps?.single()
    assertThat(step).isEqualTo(MigrationStep.FillEmptyValue((step as MigrationStep.FillEmptyValue).id, PropertyId("p-1"), null))
  }

  @Test
  fun `addMigrationStep fails for FillEmptyValue when no value is given and the property has no default`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Status", type = PropertyType.STRING, nullable = true)
    val draftProp = publishedProp.copy(nullable = false)
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp))))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.addMigrationStep(
      "app-1", "ver-1", "e-1",
      MigrationStepInput(type = "FILL_EMPTY_VALUE", propertyId = "p-1"),
    )

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.MIGRATION_STEP_FILL_VALUE_INVALID)
  }

  @Test
  fun `addMigrationStep adds an AdjustToConstraints step`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG)
    val draftProp = publishedProp.copy(constraints = setOf(PropertyConstraint.MaxLong(100)))
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp))))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)
    justRun { appVersionRepository.save(any()) }

    val result = service.addMigrationStep("app-1", "ver-1", "e-1", MigrationStepInput(type = "ADJUST_TO_CONSTRAINTS", propertyId = "p-1"))

    assertThat(result.isRight()).isTrue()
    val step = result.getOrNull()?.entityDefinitions?.first()?.migrationSteps?.single()
    assertThat(step).isEqualTo(MigrationStep.AdjustToConstraints((step as MigrationStep.AdjustToConstraints).id, PropertyId("p-1")))
  }

  @Test
  fun `addMigrationStep fails for AdjustToConstraints when another step already targets the same property`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG)
    val draftProp = publishedProp.copy(constraints = setOf(PropertyConstraint.MaxLong(100)))
    val existingStep = MigrationStep.AdjustToConstraints(MigrationStepId("step-existing"), PropertyId("p-1"))
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draft = draftVersion.copy(
      entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp), migrationSteps = listOf(existingStep))),
    )
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.addMigrationStep("app-1", "ver-1", "e-1", MigrationStepInput(type = "ADJUST_TO_CONSTRAINTS", propertyId = "p-1"))

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.MIGRATION_STEP_TARGET_ALREADY_USED)
  }

  @Test
  fun `publishVersion succeeds with valid ConvertUnit, FillEmptyValue and AdjustToConstraints steps`() {
    val publishedProps = listOf(
      Property(id = PropertyId("p-1"), name = "Duration", type = PropertyType.LONG),
      Property(id = PropertyId("p-2"), name = "Status", type = PropertyType.STRING, nullable = true),
      Property(id = PropertyId("p-3"), name = "Amount", type = PropertyType.LONG),
    )
    val draftProps = listOf(
      publishedProps[0].copy(unit = PropertyUnit(UnitFamily.TIME, TimeGranularity.MILLISECONDS, TimeGranularity.SECONDS)),
      publishedProps[1].copy(nullable = false, default = "unknown"),
      publishedProps[2].copy(constraints = setOf(PropertyConstraint.MaxLong(100))),
    )
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = publishedProps)))
    val draftEntity = EntityDefinition(
      id = EntityDefinitionId("e-1"),
      name = "Order",
      properties = draftProps,
      migrationSteps = listOf(
        MigrationStep.ConvertUnit(MigrationStepId("step-1"), PropertyId("p-1"), TimeGranularity.SECONDS),
        MigrationStep.FillEmptyValue(MigrationStepId("step-2"), PropertyId("p-2"), null),
        MigrationStep.AdjustToConstraints(MigrationStepId("step-3"), PropertyId("p-3")),
      ),
    )
    val draft = draftVersion.copy(entityDefinitions = listOf(draftEntity))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns emptyList()
    justRun { appVersionRepository.save(any()) }

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isRight()).isTrue()
  }

  // endregion

  // region suggestMigrationSteps

  @Test
  fun `suggestMigrationSteps suggests a ConvertType step for a convertible type change without an existing step`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Duration", type = PropertyType.STRING)
    val draftProp = publishedProp.copy(type = PropertyType.LONG)
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp))))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.suggestMigrationSteps("app-1", "ver-1", "e-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).containsExactly(MigrationStepInput(type = "CONVERT_TYPE", propertyId = "p-1"))
  }

  @Test
  fun `suggestMigrationSteps does not suggest a ConvertType step when the types are not convertible`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Flag", type = PropertyType.LONG)
    val draftProp = publishedProp.copy(type = PropertyType.OBJECT, nestedProperties = emptyList())
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp))))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.suggestMigrationSteps("app-1", "ver-1", "e-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).isEmpty()
  }

  @Test
  fun `suggestMigrationSteps suggests a FillEmptyValue step when a property became non-nullable`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Status", type = PropertyType.STRING, nullable = true)
    val draftProp = publishedProp.copy(nullable = false)
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp))))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.suggestMigrationSteps("app-1", "ver-1", "e-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).containsExactly(MigrationStepInput(type = "FILL_EMPTY_VALUE", propertyId = "p-1"))
  }

  @Test
  fun `suggestMigrationSteps suggests an AdjustToConstraints step when a more restrictive constraint was added`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG)
    val draftProp = publishedProp.copy(constraints = setOf(PropertyConstraint.MaxLong(100)))
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp))))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.suggestMigrationSteps("app-1", "ver-1", "e-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).containsExactly(MigrationStepInput(type = "ADJUST_TO_CONSTRAINTS", propertyId = "p-1"))
  }

  @Test
  fun `suggestMigrationSteps suggests a ConvertUnit step when a unit was added`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Distance", type = PropertyType.LONG)
    val draftProp = publishedProp.copy(unit = PropertyUnit(UnitFamily.DISTANCE, DistanceGranularity.METERS, DistanceGranularity.KILOMETERS))
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(publishedProp))))
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(draftProp))))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.suggestMigrationSteps("app-1", "ver-1", "e-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).containsExactly(MigrationStepInput(type = "CONVERT_UNIT", propertyId = "p-1"))
  }

  @Test
  fun `suggestMigrationSteps suggests a CopyValue step pairing a removed and an added property`() {
    val removedProp = Property(id = PropertyId("p-1"), name = "Strecke", type = PropertyType.LONG)
    val addedProp = Property(id = PropertyId("p-2"), name = "Strecke (m)", type = PropertyType.LONG)
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(removedProp))))
    val draft = draftVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(addedProp))))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.suggestMigrationSteps("app-1", "ver-1", "e-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).containsExactly(MigrationStepInput(type = "COPY_VALUE", sourcePropertyId = "p-1", targetPropertyId = "p-2"))
  }

  @Test
  fun `suggestMigrationSteps does not suggest a step for a property already covered by an existing step`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Duration", type = PropertyType.STRING)
    val draftProp = publishedProp.copy(type = PropertyType.LONG)
    val pub = publishedVersion.copy(entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))))
    val draftEntity = EntityDefinition(
      id = EntityDefinitionId("e-1"),
      name = "Order",
      properties = listOf(draftProp),
      migrationSteps = listOf(MigrationStep.ConvertType(MigrationStepId("step-1"), PropertyId("p-1"))),
    )
    val draft = draftVersion.copy(entityDefinitions = listOf(draftEntity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)

    val result = service.suggestMigrationSteps("app-1", "ver-1", "e-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).isEmpty()
  }

  @Test
  fun `suggestMigrationSteps returns an empty list when there is no predecessor version`() {
    val prop = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG)
    val draft = draftVersion.copy(
      entityDefinitions = listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(prop))),
    )
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draft)

    val result = service.suggestMigrationSteps("app-1", "ver-1", "e-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).isEmpty()
  }

  @Test
  fun `suggestMigrationSteps fails when entity not found`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion

    val result = service.suggestMigrationSteps("app-1", "ver-1", "unknown")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.ENTITY_NOT_FOUND)
  }

  // endregion

  // region resolveMigrationPreviewSample

  @Test
  fun `resolveMigrationPreviewSample delegates to AppVersionMigrationPort with the entity's previous published shape`() {
    val publishedProp = Property(id = PropertyId("p-1"), name = "Duration", type = PropertyType.STRING)
    val draftProp = publishedProp.copy(type = PropertyType.LONG)
    val publishedEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(publishedProp))
    val draftEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(draftProp))
    val pub = publishedVersion.copy(entityDefinitions = listOf(publishedEntity))
    val draft = draftVersion.copy(entityDefinitions = listOf(draftEntity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(pub, draft)
    val expectedSample = MigrationPreviewSample(3, null)
    every { appVersionMigration.resolveMigrationPreviewSample(AppId("app-1"), publishedEntity, draftEntity, 1) } returns expectedSample

    val result = service.resolveMigrationPreviewSample("app-1", "ver-1", "e-1", 1)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).isEqualTo(expectedSample)
  }

  @Test
  fun `resolveMigrationPreviewSample returns an empty sample when there is no predecessor version`() {
    val draftEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val draft = draftVersion.copy(entityDefinitions = listOf(draftEntity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draft
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draft)

    val result = service.resolveMigrationPreviewSample("app-1", "ver-1", "e-1", 0)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).isEqualTo(MigrationPreviewSample(0, null))
  }

  @Test
  fun `resolveMigrationPreviewSample fails when entity not found`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion

    val result = service.resolveMigrationPreviewSample("app-1", "ver-1", "unknown", 0)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.ENTITY_NOT_FOUND)
  }

  // endregion

  // region deleteProperty with display text

  @Test
  fun `deleteProperty removes property name token from display text`() {
    val prop = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG, nullable = false)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(prop), displayText = "{Amount}")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.deleteProperty("app-1", "ver-1", "e-1", "p-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.entityDefinitions?.first()?.displayText).isNull()
  }

  // endregion

  // region updateProperty with display text

  @Test
  fun `updateProperty removes old property name from display text when making property nullable`() {
    val prop = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG, nullable = false)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(prop), displayText = "{Amount}")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.updateProperty("app-1", "ver-1", "e-1", "p-1", "Amount", "LONG", true)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.entityDefinitions?.first()?.displayText).isNull()
  }

  @Test
  fun `updateProperty does not modify display text when property stays non-nullable`() {
    val prop = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG, nullable = false)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(prop), displayText = "Order {Amount}")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.updateProperty("app-1", "ver-1", "e-1", "p-1", "Amount", "LONG", false)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.entityDefinitions?.first()?.displayText).isEqualTo("Order {Amount}")
  }

  // endregion

  // region publishVersion display text validation

  @Test
  fun `publishVersion fails when entity display text references unknown property name`() {
    val prop = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG, nullable = false)
    val entity = EntityDefinition(
      id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(prop),
      displayText = "Order {OldName}",
    )
    val draft = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draft)
    justRun { appVersionRepository.save(any()) }

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isInstanceOf(DisplayTextInvalidError::class.java)
    assertThat((result.leftOrNull() as DisplayTextInvalidError).entityNames).containsExactly("Order")
  }

  @Test
  fun `publishVersion fails when entity display text references nullable property name`() {
    val prop = Property(id = PropertyId("p-1"), name = "Tag", type = PropertyType.STRING, nullable = true)
    val entity = EntityDefinition(
      id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(prop),
      displayText = "Order {Tag}",
    )
    val draft = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draft)
    justRun { appVersionRepository.save(any()) }

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isInstanceOf(DisplayTextInvalidError::class.java)
    assertThat((result.leftOrNull() as DisplayTextInvalidError).entityNames).containsExactly("Order")
  }

  @Test
  fun `publishVersion collects all entities with invalid display text`() {
    val propA = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG, nullable = false)
    val entityA = EntityDefinition(
      id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(propA),
      displayText = "{OldName}",
    )
    val propB = Property(id = PropertyId("p-2"), name = "Label", type = PropertyType.STRING, nullable = false)
    val entityB = EntityDefinition(
      id = EntityDefinitionId("e-2"), name = "Product", properties = listOf(propB),
      displayText = "{Gone}",
    )
    val draft = draftVersion.copy(entityDefinitions = listOf(entityA, entityB))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draft)

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isInstanceOf(DisplayTextInvalidError::class.java)
    assertThat((result.leftOrNull() as DisplayTextInvalidError).entityNames).containsExactlyInAnyOrder("Order", "Product")
  }

  @Test
  fun `publishVersion succeeds when all display text references are valid property names`() {
    val prop = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG, nullable = false)
    val entity = EntityDefinition(
      id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(prop),
      displayText = "Order {Amount}",
    )
    val draft = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draft)
    justRun { appVersionRepository.save(any()) }

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isRight()).isTrue()
  }

  @Test
  fun `publishVersion succeeds when entity has no display text`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val draft = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draft)
    justRun { appVersionRepository.save(any()) }

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    assertThat(result.isRight()).isTrue()
  }

  // endregion

  // region setPropertyReferenceLookup

  private val lookupName = Property(id = PropertyId("t-name"), name = "Name", type = PropertyType.STRING, constraints = setOf(PropertyConstraint.UniqueKey))
  private val lookupCity = Property(id = PropertyId("t-city"), name = "City", type = PropertyType.STRING)
  private val lookupTargetEntity = EntityDefinition(id = EntityDefinitionId("e-target"), name = "Location", properties = listOf(lookupName, lookupCity))
  private val lookupRefProp = Property(id = PropertyId("p-ref"), name = "Location", type = PropertyType.REF, targetEntityId = lookupTargetEntity.id)
  private val lookupEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Gig", properties = listOf(lookupRefProp))

  private fun givenLookupDraft(vararg entities: EntityDefinition) {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion.copy(entityDefinitions = entities.toList())
    justRun { appVersionRepository.save(any()) }
  }

  private fun Either<DomainError, AppVersion>.lookupOf(propertyId: String) =
    getOrNull()?.entityDefinitions?.flatMap { it.properties }?.first { it.id.value == propertyId }?.referenceLookup

  @Test
  fun `setPropertyReferenceLookup sets lookup property and auto-create on a REF property`() {
    givenLookupDraft(lookupEntity, lookupTargetEntity)

    val result = service.setPropertyReferenceLookup("app-1", "ver-1", "e-1", "p-ref", "t-name", autoCreate = true)

    assertThat(result.lookupOf("p-ref")).isEqualTo(ReferenceLookup(PropertyId("t-name"), autoCreate = true))
  }

  @Test
  fun `setPropertyReferenceLookup clears the lookup when no lookup property is given`() {
    givenLookupDraft(lookupEntity.copy(properties = listOf(lookupRefProp.copy(referenceLookup = ReferenceLookup(lookupName.id)))), lookupTargetEntity)

    val result = service.setPropertyReferenceLookup("app-1", "ver-1", "e-1", "p-ref", null, autoCreate = true)

    assertThat(result.isRight()).isTrue()
    assertThat(result.lookupOf("p-ref")).isNull()
  }

  @Test
  fun `setPropertyReferenceLookup fails for a non-REF property`() {
    givenLookupDraft(lookupEntity.copy(properties = listOf(lookupRefProp, lookupCity.copy(id = PropertyId("p-text")))), lookupTargetEntity)

    val result = service.setPropertyReferenceLookup("app-1", "ver-1", "e-1", "p-text", "t-name", autoCreate = false)

    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.REFERENCE_LOOKUP_NOT_SUPPORTED)
  }

  @Test
  fun `setPropertyReferenceLookup fails when the lookup property is not the target's unique key`() {
    givenLookupDraft(lookupEntity, lookupTargetEntity)

    val result = service.setPropertyReferenceLookup("app-1", "ver-1", "e-1", "p-ref", "t-city", autoCreate = false)

    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.REFERENCE_LOOKUP_PROPERTY_INVALID)
  }

  @Test
  fun `setPropertyReferenceLookup fails when the target's unique key is composite`() {
    val compositeTarget = lookupTargetEntity.copy(properties = listOf(lookupName, lookupCity.copy(constraints = setOf(PropertyConstraint.UniqueKey))))
    givenLookupDraft(lookupEntity, compositeTarget)

    val result = service.setPropertyReferenceLookup("app-1", "ver-1", "e-1", "p-ref", "t-name", autoCreate = false)

    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.REFERENCE_LOOKUP_PROPERTY_INVALID)
  }

  @Test
  fun `setPropertyTargetEntity drops the reference lookup when the target entity changes`() {
    val otherTarget = EntityDefinition(id = EntityDefinitionId("e-other"), name = "Venue")
    givenLookupDraft(lookupEntity.copy(properties = listOf(lookupRefProp.copy(referenceLookup = ReferenceLookup(lookupName.id)))), lookupTargetEntity, otherTarget)

    val unchanged = service.setPropertyTargetEntity("app-1", "ver-1", "e-1", "p-ref", "e-target")
    val changed = service.setPropertyTargetEntity("app-1", "ver-1", "e-1", "p-ref", "e-other")

    assertThat(unchanged.lookupOf("p-ref")).isEqualTo(ReferenceLookup(lookupName.id))
    assertThat(changed.lookupOf("p-ref")).isNull()
  }

  @Test
  fun `publishVersion fails with InvalidReferenceLookupError when the lookup property is no longer the target's only unique key`() {
    val compositeTarget = lookupTargetEntity.copy(properties = listOf(lookupName, lookupCity.copy(constraints = setOf(PropertyConstraint.UniqueKey))))
    val entity = lookupEntity.copy(properties = listOf(lookupRefProp.copy(referenceLookup = ReferenceLookup(lookupName.id))))
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(draftVersion.copy(entityDefinitions = listOf(entity, compositeTarget)))

    val result = service.publishVersion("app-1", "BUGFIX", releaseNotes)

    val error = result.leftOrNull()
    assertThat(error).isInstanceOf(InvalidReferenceLookupError::class.java)
    assertThat((error as InvalidReferenceLookupError).entityNames).containsExactly("Gig")
    assertThat(error.code).isEqualTo(AppVersionError.INVALID_REFERENCE_LOOKUP.code)
  }

  // endregion

  // region setPropertyValueProposals

  @Test
  fun `setPropertyValueProposals sets value proposals on STRING property`() {
    val prop1 = Property(id = PropertyId("p-1"), name = "Category", type = PropertyType.STRING)
    val prop2 = Property(id = PropertyId("p-2"), name = "Group", type = PropertyType.STRING)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Item", properties = listOf(prop1, prop2))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertyValueProposals("app-1", "ver-1", "e-1", "p-1", listOf("p-2"))

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first { it.id.value == "p-1" }
    assertThat(updatedProp?.valueProposals).containsExactly("p-2")
  }

  @Test
  fun `setPropertyValueProposals clears value proposals when empty list provided`() {
    val prop1 = Property(id = PropertyId("p-1"), name = "Category", type = PropertyType.STRING, valueProposals = listOf("p-2"))
    val prop2 = Property(id = PropertyId("p-2"), name = "Group", type = PropertyType.STRING)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Item", properties = listOf(prop1, prop2))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertyValueProposals("app-1", "ver-1", "e-1", "p-1", emptyList())

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first { it.id.value == "p-1" }
    assertThat(updatedProp?.valueProposals).isEmpty()
  }

  @Test
  fun `setPropertyValueProposals filters out invalid property IDs and self-reference`() {
    val prop1 = Property(id = PropertyId("p-1"), name = "Category", type = PropertyType.STRING)
    val prop2 = Property(id = PropertyId("p-2"), name = "Group", type = PropertyType.STRING)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Item", properties = listOf(prop1, prop2))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertyValueProposals("app-1", "ver-1", "e-1", "p-1", listOf("p-1", "p-2", "unknown-prop"))

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first { it.id.value == "p-1" }
    assertThat(updatedProp?.valueProposals).containsExactly("p-2")
  }

  @Test
  fun `setPropertyValueProposals fails for non-STRING property`() {
    val property = Property(id = PropertyId("p-1"), name = "Count", type = PropertyType.LONG)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Item", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.setPropertyValueProposals("app-1", "ver-1", "e-1", "p-1", listOf("p-2"))

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.VALUE_PROPOSALS_NOT_SUPPORTED)
  }

  @ParameterizedTest(name = "setPropertyValueProposals fails when {0} not found")
  @EnumSource(NotFoundTarget::class)
  fun `setPropertyValueProposals fails when target not found`(target: NotFoundTarget) {
    val entityId = if (target == NotFoundTarget.ENTITY) "unknown-entity" else "e-1"
    val propertyId = if (target == NotFoundTarget.PROPERTY) "unknown-prop" else "p-1"
    val expectedError = when (target) {
      NotFoundTarget.VERSION -> {
        every { appVersionRepository.findById(AppVersionId("ver-1")) } returns null
        AppVersionError.VERSION_NOT_FOUND
      }
      NotFoundTarget.ENTITY -> {
        every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion.copy(entityDefinitions = emptyList())
        AppVersionError.ENTITY_NOT_FOUND
      }
      NotFoundTarget.PROPERTY -> {
        val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Item")
        every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion.copy(entityDefinitions = listOf(entity))
        AppVersionError.PROPERTY_NOT_FOUND
      }
    }

    val result = service.setPropertyValueProposals("app-1", "ver-1", entityId, propertyId, emptyList())

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(expectedError)
  }

  // endregion

  // region setPropertyTargetEntity

  @Test
  fun `setPropertyTargetEntity sets target entity on REF property`() {
    val refProp = Property(id = PropertyId("p-1"), name = "Customer", type = PropertyType.REF)
    val sourceEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(refProp))
    val targetEntity = EntityDefinition(id = EntityDefinitionId("e-2"), name = "Customer")
    val version = draftVersion.copy(entityDefinitions = listOf(sourceEntity, targetEntity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertyTargetEntity("app-1", "ver-1", "e-1", "p-1", "e-2")

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first { it.id.value == "e-1" }?.properties?.first { it.id.value == "p-1" }
    assertThat(updatedProp?.targetEntityId).isEqualTo(EntityDefinitionId("e-2"))
  }

  @Test
  fun `setPropertyTargetEntity fails when blank value provided for REF property`() {
    val refProp = Property(id = PropertyId("p-1"), name = "Customer", type = PropertyType.REF, targetEntityId = EntityDefinitionId("e-2"))
    val sourceEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(refProp))
    val targetEntity = EntityDefinition(id = EntityDefinitionId("e-2"), name = "Customer")
    val version = draftVersion.copy(entityDefinitions = listOf(sourceEntity, targetEntity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.setPropertyTargetEntity("app-1", "ver-1", "e-1", "p-1", "")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.TARGET_ENTITY_REQUIRED)
  }

  @Test
  fun `setPropertyTargetEntity allows self-referencing entity`() {
    val refProp = Property(id = PropertyId("p-1"), name = "Parent", type = PropertyType.REF)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Category", properties = listOf(refProp))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertyTargetEntity("app-1", "ver-1", "e-1", "p-1", "e-1")

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first { it.id.value == "p-1" }
    assertThat(updatedProp?.targetEntityId).isEqualTo(EntityDefinitionId("e-1"))
  }

  @Test
  fun `setPropertyTargetEntity fails for non-REF property`() {
    val property = Property(id = PropertyId("p-1"), name = "Count", type = PropertyType.LONG)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Item", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.setPropertyTargetEntity("app-1", "ver-1", "e-1", "p-1", "e-2")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.TARGET_ENTITY_NOT_SUPPORTED)
  }

  @Test
  fun `setPropertyTargetEntity fails when target entity not found`() {
    val refProp = Property(id = PropertyId("p-1"), name = "Customer", type = PropertyType.REF)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(refProp))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.setPropertyTargetEntity("app-1", "ver-1", "e-1", "p-1", "unknown-entity")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.TARGET_ENTITY_NOT_FOUND)
  }

  @ParameterizedTest(name = "setPropertyTargetEntity fails when {0} not found")
  @EnumSource(NotFoundTarget::class)
  fun `setPropertyTargetEntity fails when target not found`(target: NotFoundTarget) {
    val entityId = if (target == NotFoundTarget.ENTITY) "unknown-entity" else "e-1"
    val propertyId = if (target == NotFoundTarget.PROPERTY) "unknown-prop" else "p-1"
    val expectedError = when (target) {
      NotFoundTarget.VERSION -> {
        every { appVersionRepository.findById(AppVersionId("ver-1")) } returns null
        AppVersionError.VERSION_NOT_FOUND
      }
      NotFoundTarget.ENTITY -> {
        every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion.copy(entityDefinitions = emptyList())
        AppVersionError.ENTITY_NOT_FOUND
      }
      NotFoundTarget.PROPERTY -> {
        val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Item")
        every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion.copy(entityDefinitions = listOf(entity))
        AppVersionError.PROPERTY_NOT_FOUND
      }
    }

    val result = service.setPropertyTargetEntity("app-1", "ver-1", entityId, propertyId, "e-2")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(expectedError)
  }

  // endregion

  // region setPropertyListItemType

  @Test
  fun `setPropertyListItemType sets list item type on LIST property`() {
    val property = Property(id = PropertyId("p-1"), name = "Tags", type = PropertyType.LIST)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertyListItemType("app-1", "ver-1", "e-1", "p-1", "STRING")

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(updatedProp?.listItemType).isEqualTo(PropertyType.STRING)
  }

  @Test
  fun `setPropertyListItemType fails for non-LIST property`() {
    val property = Property(id = PropertyId("p-1"), name = "Count", type = PropertyType.LONG)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.setPropertyListItemType("app-1", "ver-1", "e-1", "p-1", "STRING")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.LIST_ITEM_TYPE_NOT_SUPPORTED)
  }

  @Test
  fun `setPropertyListItemType fails when blank value provided`() {
    val property = Property(id = PropertyId("p-1"), name = "Tags", type = PropertyType.LIST, listItemType = PropertyType.STRING)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.setPropertyListItemType("app-1", "ver-1", "e-1", "p-1", "")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.LIST_ITEM_TYPE_REQUIRED)
  }

  @Test
  fun `setPropertyListItemType fails for invalid item type`() {
    val property = Property(id = PropertyId("p-1"), name = "Tags", type = PropertyType.LIST)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.setPropertyListItemType("app-1", "ver-1", "e-1", "p-1", "INVALID_TYPE")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.LIST_ITEM_TYPE_INVALID)
  }

  @Test
  fun `setPropertyListItemType fails when property not found`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.setPropertyListItemType("app-1", "ver-1", "e-1", "unknown-prop", "STRING")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.PROPERTY_NOT_FOUND)
  }

  // endregion

  // region setPropertyInputHints

  private fun draftWithProperty(type: PropertyType): AppVersion {
    val property = Property(id = PropertyId("p-1"), name = "Distance", type = type)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(property))
    return draftVersion.copy(entityDefinitions = listOf(entity))
  }

  @Test
  fun `setPropertyInputHints stores trimmed distinct quick values, step, hero and prefill`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftWithProperty(PropertyType.LONG)
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertyInputHints("app-1", "ver-1", "e-1", "p-1", 50.0, listOf(" 500", "1000 ", "", "500"), hero = true, prefill = false)

    val hints = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()?.inputHints
    assertThat(hints).isEqualTo(PropertyInputHints(step = 50.0, quick = listOf("500", "1000"), hero = true, prefill = false))
  }

  @Test
  fun `setPropertyInputHints rejects a step of zero or on a non numeric property`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftWithProperty(PropertyType.LONG)
    assertThat(service.setPropertyInputHints("app-1", "ver-1", "e-1", "p-1", 0.0, emptyList(), hero = false, prefill = true).leftOrNull())
      .isEqualTo(AppVersionError.INPUT_HINT_STEP_INVALID)

    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftWithProperty(PropertyType.STRING)
    assertThat(service.setPropertyInputHints("app-1", "ver-1", "e-1", "p-1", 1.0, emptyList(), hero = false, prefill = true).leftOrNull())
      .isEqualTo(AppVersionError.INPUT_HINT_STEP_INVALID)
  }

  @Test
  fun `setPropertyInputHints rejects a quick value that does not fit the type`() {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftWithProperty(PropertyType.LONG)

    val result = service.setPropertyInputHints("app-1", "ver-1", "e-1", "p-1", null, listOf("abc"), hero = false, prefill = true)

    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.INPUT_HINT_QUICK_VALUE_INVALID)
  }

  @Test
  fun `getVersionDiff shows changed input hints as modified entity`() {
    val withHints = draftWithProperty(PropertyType.LONG).let { v ->
      v.copy(entityDefinitions = v.entityDefinitions.map { e -> e.copy(properties = e.properties.map { it.copy(inputHints = PropertyInputHints(step = 50.0, hero = true)) }) })
    }
    val predecessor = draftWithProperty(PropertyType.LONG).copy(id = AppVersionId("ver-old"), status = AppVersionStatus.PUBLISHED, versionNumber = VersionNumber("1.0.0"))
      .copy(createdAt = publishedVersion.createdAt.minusSeconds(100))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns withHints
    every { appVersionRepository.findAllByAppId(AppId("app-1")) } returns listOf(predecessor, withHints)

    val lines = service.getVersionDiff("app-1", "ver-1").getOrNull()!!.entityDiffs.single().lines

    assertThat(lines.filter { it.status == DiffLineStatus.ADDED }.map { it.text.trim() }).containsExactly("input-hints: step: 50; hero")
  }

  // endregion

  // region setPropertyUnit

  @Test
  fun `setPropertyUnit sets unit on LONG property`() {
    val property = Property(id = PropertyId("p-1"), name = "Distance", type = PropertyType.LONG)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertyUnit("app-1", "ver-1", "e-1", "p-1", "DISTANCE", "METERS", "KILOMETERS")

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(updatedProp?.unit).isEqualTo(PropertyUnit(UnitFamily.DISTANCE, DistanceGranularity.METERS, DistanceGranularity.KILOMETERS))
  }

  @Test
  fun `setPropertyUnit sets unit on DOUBLE property`() {
    val property = Property(id = PropertyId("p-1"), name = "Duration", type = PropertyType.DOUBLE)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertyUnit("app-1", "ver-1", "e-1", "p-1", "TIME", "SECONDS", "MINUTES")

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(updatedProp?.unit).isEqualTo(PropertyUnit(UnitFamily.TIME, TimeGranularity.SECONDS, TimeGranularity.MINUTES))
  }

  @Test
  fun `setPropertyUnit sets and validates the largest display granularity`() {
    val property = Property(id = PropertyId("p-1"), name = "Saldo", type = PropertyType.LONG)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Tag", properties = listOf(property))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion.copy(entityDefinitions = listOf(entity))
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertyUnit("app-1", "ver-1", "e-1", "p-1", "TIME", "MINUTES", "HOURS", maxDisplayGranularity = "HOURS")

    assertThat(result.getOrNull()?.entityDefinitions?.first()?.properties?.first()?.unit)
      .isEqualTo(PropertyUnit(UnitFamily.TIME, TimeGranularity.MINUTES, TimeGranularity.HOURS, TimeGranularity.HOURS))
    assertThat(service.setPropertyUnit("app-1", "ver-1", "e-1", "p-1", "TIME", "MINUTES", "HOURS", maxDisplayGranularity = "SECONDS").leftOrNull())
      .isEqualTo(AppVersionError.UNIT_MAX_DISPLAY_GRANULARITY_INVALID)
    assertThat(service.setPropertyUnit("app-1", "ver-1", "e-1", "p-1", "TIME", "MINUTES", "HOURS", maxDisplayGranularity = "KILOMETERS").leftOrNull())
      .isEqualTo(AppVersionError.UNIT_MAX_DISPLAY_GRANULARITY_INVALID)
  }

  @Test
  fun `setPropertyUnit clears unit when family is blank`() {
    val existingUnit = PropertyUnit(UnitFamily.DISTANCE, DistanceGranularity.METERS, DistanceGranularity.KILOMETERS)
    val property = Property(id = PropertyId("p-1"), name = "Distance", type = PropertyType.LONG, unit = existingUnit)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.setPropertyUnit("app-1", "ver-1", "e-1", "p-1", null, null, null)

    assertThat(result.isRight()).isTrue()
    val updatedProp = result.getOrNull()?.entityDefinitions?.first()?.properties?.first()
    assertThat(updatedProp?.unit).isNull()
  }

  @Test
  fun `setPropertyUnit fails for type that does not support units`() {
    val property = Property(id = PropertyId("p-1"), name = "Name", type = PropertyType.STRING)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.setPropertyUnit("app-1", "ver-1", "e-1", "p-1", "DISTANCE", "METERS", "KILOMETERS")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.UNIT_NOT_SUPPORTED)
  }

  @Test
  fun `setPropertyUnit fails for invalid family`() {
    val property = Property(id = PropertyId("p-1"), name = "Distance", type = PropertyType.LONG)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.setPropertyUnit("app-1", "ver-1", "e-1", "p-1", "WEIGHT", "METERS", "KILOMETERS")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.UNIT_FAMILY_INVALID)
  }

  @Test
  fun `setPropertyUnit fails for invalid storage granularity`() {
    val property = Property(id = PropertyId("p-1"), name = "Distance", type = PropertyType.LONG)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.setPropertyUnit("app-1", "ver-1", "e-1", "p-1", "DISTANCE", "SECONDS", "KILOMETERS")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.UNIT_GRANULARITY_INVALID)
  }

  @Test
  fun `setPropertyUnit fails for invalid default granularity`() {
    val property = Property(id = PropertyId("p-1"), name = "Distance", type = PropertyType.LONG)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(property))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.setPropertyUnit("app-1", "ver-1", "e-1", "p-1", "DISTANCE", "METERS", "SECONDS")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.UNIT_GRANULARITY_INVALID)
  }

  @Test
  fun `setPropertyUnit fails when property not found`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.setPropertyUnit("app-1", "ver-1", "e-1", "unknown-prop", "DISTANCE", "METERS", "KILOMETERS")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.PROPERTY_NOT_FOUND)
  }

  // endregion

  // region addComputedProperty

  @Test
  fun `addComputedProperty adds computed property to entity in draft version`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.addComputedProperty("app-1", "ver-1", "e-1", "Total", "LONG")

    assertThat(result.isRight()).isTrue()
    val updatedEntity = result.getOrNull()?.entityDefinitions?.first()
    assertThat(updatedEntity?.computedProperties).hasSize(1)
    assertThat(updatedEntity?.computedProperties?.first()?.name).isEqualTo("Total")
    assertThat(updatedEntity?.computedProperties?.first()?.type).isEqualTo(PropertyType.LONG)
  }

  @Test
  fun `addComputedProperty fails when type is invalid`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.addComputedProperty("app-1", "ver-1", "e-1", "Total", "INVALID_TYPE")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.INVALID_PROPERTY_TYPE)
  }

  @Test
  fun `addComputedProperty fails when type does not support computed properties`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.addComputedProperty("app-1", "ver-1", "e-1", "Total", "REF")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.COMPUTED_PROPERTY_TYPE_NOT_SUPPORTED)
  }

  @Test
  fun `addComputedProperty fails when name already exists`() {
    val existing = ComputedProperty(id = ComputedPropertyId("cp-1"), name = "Total", type = PropertyType.LONG)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", computedProperties = listOf(existing))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.addComputedProperty("app-1", "ver-1", "e-1", "Total", "LONG")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.COMPUTED_PROPERTY_NAME_ALREADY_EXISTS)
  }

  @Test
  fun `addComputedProperty fails when name is blank`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.addComputedProperty("app-1", "ver-1", "e-1", "  ", "LONG")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.BLANK_INPUT)
  }

  @Test
  fun `addComputedProperty fails when entity not found`() {
    val version = draftVersion.copy(entityDefinitions = emptyList())
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.addComputedProperty("app-1", "ver-1", "unknown-entity", "Total", "LONG")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.ENTITY_NOT_FOUND)
  }

  // endregion

  // region computed property and smart default expressions (ADR 0029)

  private val gewicht = Property(id = PropertyId("p-gewicht"), name = "gewicht", type = PropertyType.DOUBLE)
  private val groesse = Property(id = PropertyId("p-groesse"), name = "groesse", type = PropertyType.DOUBLE)
  private val datum = Property(id = PropertyId("p-datum"), name = "datum", type = PropertyType.DATE)
  private val notiz = Property(id = PropertyId("p-notiz"), name = "notiz", type = PropertyType.STRING)
  private val adresse = Property(
    id = PropertyId("p-adresse"),
    name = "adresse",
    type = PropertyType.OBJECT,
    nestedProperties = listOf(Property(id = PropertyId("p-plz"), name = "plz", type = PropertyType.LONG)),
  )
  private val koerper = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Koerper", properties = listOf(gewicht, groesse, datum, notiz, adresse))
  private val settings = EntityDefinition(
    id = EntityDefinitionId("e-config"),
    name = "Einstellungen",
    configuration = true,
    properties = listOf(Property(id = PropertyId("c-ziel"), name = "zielGewicht", type = PropertyType.DOUBLE)),
  )

  private fun expressionDraft(vararg entities: EntityDefinition): AppVersion {
    val version = draftVersion.copy(entityDefinitions = entities.toList())
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }
    return version
  }

  @Test
  fun `addComputedProperty stores a valid expression with unit`() {
    expressionDraft(koerper, settings)

    val result = service.addComputedProperty("app-1", "ver-1", "e-1", "Abstand", "DOUBLE", "KILOGRAMS", "gewicht - config.zielGewicht + adresse.plz * 0")

    val computed = result.getOrNull()!!.entityDefinitions.first().computedProperties.single()
    assertThat(computed.expression).isEqualTo("gewicht - config.zielGewicht + adresse.plz * 0")
    assertThat(computed.unit?.storageGranularity?.let { (it as Enum<*>).name }).isEqualTo("KILOGRAMS")
  }

  @Test
  fun `computed property expressions may read computed properties defined before them only`() {
    val bmi = ComputedProperty(id = ComputedPropertyId("cp-bmi"), name = "bmi", type = PropertyType.DOUBLE, expression = "gewicht / (groesse ^ 2)")
    val later = ComputedProperty(id = ComputedPropertyId("cp-later"), name = "spaeter", type = PropertyType.DOUBLE)
    expressionDraft(koerper.copy(computedProperties = listOf(bmi, later)))

    assertThat(service.updateComputedProperty("app-1", "ver-1", "e-1", "cp-later", "spaeter", "DOUBLE", null, "round(bmi, 1)").isRight()).isTrue()
    assertThat(service.updateComputedProperty("app-1", "ver-1", "e-1", "cp-bmi", "bmi", "DOUBLE", null, "spaeter * 2").leftOrNull())
      .isEqualTo(InvalidExpressionError(ExpressionErrorCode.UNKNOWN_FIELD, listOf("spaeter")))
  }

  @ParameterizedTest(name = "invalid computed property expression {0}")
  @MethodSource("invalidComputedExpressions")
  fun `addComputedProperty rejects invalid expressions with a reason`(expression: String, type: String, reason: ExpressionErrorCode) {
    expressionDraft(koerper)

    val result = service.addComputedProperty("app-1", "ver-1", "e-1", "X", type, null, expression)

    assertThat((result.leftOrNull() as InvalidExpressionError).reason).isEqualTo(reason)
    verify(exactly = 0) { appVersionRepository.save(any()) }
  }

  @Test
  fun `computed properties take an optional largest display granularity of their unit's family`() {
    expressionDraft(koerper)

    val computed = service.addComputedProperty("app-1", "ver-1", "e-1", "Dauer", "DOUBLE", "MINUTES", "1", maxUnit = "HOURS").getOrNull()!!
      .entityDefinitions.first().computedProperties.single()
    assertThat(computed.unit).isEqualTo(PropertyUnit(UnitFamily.TIME, TimeGranularity.MINUTES, TimeGranularity.MINUTES, TimeGranularity.HOURS))
    assertThat(service.addComputedProperty("app-1", "ver-1", "e-1", "X", "DOUBLE", "MINUTES", null, maxUnit = "SECONDS").leftOrNull())
      .isEqualTo(AppVersionError.UNIT_MAX_DISPLAY_GRANULARITY_INVALID)
    assertThat(service.addComputedProperty("app-1", "ver-1", "e-1", "X", "DOUBLE", null, null, maxUnit = "HOURS").leftOrNull())
      .isEqualTo(AppVersionError.UNIT_MAX_DISPLAY_GRANULARITY_INVALID)
  }

  @Test
  fun `addComputedProperty rejects a unit for a non-numeric type and an unknown unit`() {
    expressionDraft(koerper)

    assertThat(service.addComputedProperty("app-1", "ver-1", "e-1", "X", "STRING", "KILOGRAMS", null).leftOrNull()).isEqualTo(AppVersionError.UNIT_NOT_SUPPORTED)
    assertThat(service.addComputedProperty("app-1", "ver-1", "e-1", "X", "DOUBLE", "PARSEC", null).leftOrNull()).isEqualTo(AppVersionError.UNIT_GRANULARITY_INVALID)
  }

  @Test
  fun `updateComputedProperty replaces a stored Kotlin script by the expression`() {
    val legacy = ComputedProperty(id = ComputedPropertyId("cp-1"), name = "Total", type = PropertyType.DOUBLE, legacyScript = "it[\"a\"]")
    expressionDraft(koerper.copy(computedProperties = listOf(legacy)))

    val result = service.updateComputedProperty("app-1", "ver-1", "e-1", "cp-1", "Total", "DOUBLE", null, "gewicht * 2")

    val updated = result.getOrNull()!!.entityDefinitions.first().computedProperties.single()
    assertThat(updated.expression).isEqualTo("gewicht * 2")
    assertThat(updated.legacyScript).isNull()
  }

  @Test
  fun `setPropertySmartDefault validates the expression, entry functions and the result type`() {
    expressionDraft(koerper, settings)

    assertThat(service.setPropertySmartDefault("app-1", "ver-1", "e-1", "p-datum", "coalesce(next_day(datum), today())").isRight()).isTrue()
    assertThat(service.setPropertySmartDefault("app-1", "ver-1", "e-1", "p-gewicht", "coalesce(last(gewicht), config.zielGewicht)").isRight()).isTrue()
    assertThat((service.setPropertySmartDefault("app-1", "ver-1", "e-1", "p-datum", "today() +").leftOrNull() as InvalidExpressionError).reason)
      .isEqualTo(ExpressionErrorCode.SYNTAX)
    assertThat(service.setPropertySmartDefault("app-1", "ver-1", "e-1", "p-datum", "last(\"x\")").leftOrNull())
      .isEqualTo(InvalidExpressionError(ExpressionErrorCode.FIELD_ARGUMENT_REQUIRED, listOf("last")))
    assertThat(service.setPropertySmartDefault("app-1", "ver-1", "e-1", "p-gewicht", "datum").leftOrNull())
      .isEqualTo(InvalidExpressionError(ExpressionErrorCode.RESULT_TYPE, listOf("DOUBLE", "DATE")))
    assertThat(service.setPropertySmartDefault("app-1", "ver-1", "e-1", "p-gewicht", "config.unbekannt").leftOrNull())
      .isEqualTo(InvalidExpressionError(ExpressionErrorCode.UNKNOWN_CONFIG_FIELD, listOf("unbekannt")))
  }

  @Test
  fun `setPropertySmartDefault accepts last on a REF property and rejects nested properties`() {
    val schuh = EntityDefinition(id = EntityDefinitionId("e-schuh"), name = "Schuh")
    val schuhe = Property(id = PropertyId("p-schuhe"), name = "schuhe", type = PropertyType.REF, targetEntityId = schuh.id)
    expressionDraft(koerper.copy(properties = koerper.properties + schuhe), schuh)

    assertThat(service.setPropertySmartDefault("app-1", "ver-1", "e-1", "p-schuhe", "last(schuhe)").isRight()).isTrue()
    assertThat(service.setPropertySmartDefault("app-1", "ver-1", "e-1", "p-plz", "42", listOf("p-adresse")).leftOrNull())
      .isEqualTo(AppVersionError.SMART_DEFAULT_NOT_SUPPORTED)
  }

  @Test
  fun `setPropertySmartDefault replaces a stored Kotlin script`() {
    val legacy = datum.copy(legacySmartDefaultScript = "now.toString()")
    expressionDraft(koerper.copy(properties = listOf(legacy)))

    val result = service.setPropertySmartDefault("app-1", "ver-1", "e-1", "p-datum", null)

    val updated = result.getOrNull()!!.entityDefinitions.first().properties.single()
    assertThat(updated.smartDefault).isNull()
    assertThat(updated.legacySmartDefaultScript).isNull()
  }

  // endregion

  // region updateComputedProperty

  @Test
  fun `updateComputedProperty updates name and type`() {
    val existing = ComputedProperty(id = ComputedPropertyId("cp-1"), name = "Total", type = PropertyType.LONG)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", computedProperties = listOf(existing))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.updateComputedProperty("app-1", "ver-1", "e-1", "cp-1", "GrandTotal", "DOUBLE")

    assertThat(result.isRight()).isTrue()
    val updated = result.getOrNull()?.entityDefinitions?.first()?.computedProperties?.first()
    assertThat(updated?.name).isEqualTo("GrandTotal")
    assertThat(updated?.type).isEqualTo(PropertyType.DOUBLE)
  }

  @Test
  fun `updateComputedProperty fails when computed property not found`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.updateComputedProperty("app-1", "ver-1", "e-1", "unknown-cp", "Total", "LONG")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.COMPUTED_PROPERTY_NOT_FOUND)
  }

  // endregion

  // region reorderComputedProperties

  @Test
  fun `reorderComputedProperties reorders computed properties`() {
    val cp1 = ComputedProperty(id = ComputedPropertyId("cp-1"), name = "First", type = PropertyType.STRING)
    val cp2 = ComputedProperty(id = ComputedPropertyId("cp-2"), name = "Second", type = PropertyType.STRING)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", computedProperties = listOf(cp1, cp2))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.reorderComputedProperties("app-1", "ver-1", "e-1", listOf("cp-2", "cp-1"))

    assertThat(result.isRight()).isTrue()
    val reordered = result.getOrNull()?.entityDefinitions?.first()?.computedProperties
    assertThat(reordered?.map { it.id.value }).containsExactly("cp-2", "cp-1")
  }

  @Test
  fun `reorderComputedProperties fails when IDs do not match`() {
    val cp1 = ComputedProperty(id = ComputedPropertyId("cp-1"), name = "First", type = PropertyType.STRING)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", computedProperties = listOf(cp1))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.reorderComputedProperties("app-1", "ver-1", "e-1", listOf("cp-1", "cp-unknown"))

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.ENTITY_IDS_MISMATCH)
  }

  // endregion

  // region deleteComputedProperty

  @Test
  fun `deleteComputedProperty removes computed property from entity`() {
    val cp1 = ComputedProperty(id = ComputedPropertyId("cp-1"), name = "Total", type = PropertyType.LONG)
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", computedProperties = listOf(cp1))
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version
    justRun { appVersionRepository.save(any()) }

    val result = service.deleteComputedProperty("app-1", "ver-1", "e-1", "cp-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.entityDefinitions?.first()?.computedProperties).isEmpty()
  }

  @Test
  fun `deleteComputedProperty fails when computed property not found`() {
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
    val version = draftVersion.copy(entityDefinitions = listOf(entity))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.deleteComputedProperty("app-1", "ver-1", "e-1", "unknown-cp")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.COMPUTED_PROPERTY_NOT_FOUND)
  }

  @Test
  fun `deleteComputedProperty fails when entity not found`() {
    val version = draftVersion.copy(entityDefinitions = emptyList())
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns version

    val result = service.deleteComputedProperty("app-1", "ver-1", "unknown-entity", "cp-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.ENTITY_NOT_FOUND)
  }

  // endregion

  // region aggregation editor

  private val kilometerProp = Property(id = PropertyId("p-km"), name = "Kilometer", type = PropertyType.DOUBLE)
  private val noteProp = Property(id = PropertyId("p-note"), name = "Notiz", type = PropertyType.STRING)
  private val shoeRefProp = Property(id = PropertyId("p-shoe"), name = "Laufschuh", type = PropertyType.REF, targetEntityId = EntityDefinitionId("e-shoe"))
  private val dateProp = Property(id = PropertyId("p-date"), name = "Datum", type = PropertyType.DATE)
  private val tagsProp = Property(id = PropertyId("p-tags"), name = "Tags", type = PropertyType.LIST, listItemType = PropertyType.STRING)
  private val runEntity = EntityDefinition(id = EntityDefinitionId("e-run"), name = "Lauf", properties = listOf(kilometerProp, noteProp, shoeRefProp, dateProp, tagsProp))
  private val existingAggregation = AggregationDefinition(id = AggregationDefinitionId("agg-1"), name = "Total", function = AggregationFunction.SUM, sourceProperty = kilometerProp.id)

  private fun givenDraftWith(entity: EntityDefinition, testInstallations: List<InstalledApp> = emptyList()) {
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion.copy(entityDefinitions = listOf(entity))
    justRun { appVersionRepository.save(any()) }
    every { installedAppRepository.findAllByAppId(AppId("app-1")) } returns testInstallations
  }

  private fun input(
    name: String = "Kilometer gesamt",
    function: String = "SUM",
    sourceProperty: String = kilometerProp.id.value,
    refPath: String? = null,
    timeBucket: String? = null,
    timeProperty: String? = null,
    groupBy: String? = null,
    periodStartDay: String? = null,
    periodStartMonth: String? = null,
  ) = AggregationInput(name, function, sourceProperty, refPath, timeBucket, timeProperty, groupBy, periodStartDay, periodStartMonth)

  @Test
  fun `addAggregation adds a fully configured aggregation to the entity`() {
    givenDraftWith(runEntity)

    val result = service.addAggregation(
      "app-1", "ver-1", "e-run",
      input(name = "  Kilometer je Schuh  ", refPath = shoeRefProp.id.value, timeBucket = "MONAT", timeProperty = dateProp.id.value),
    )

    assertThat(result.isRight()).isTrue()
    val aggregation = result.getOrNull()!!.entityDefinitions.single().aggregations.single()
    assertThat(aggregation.name).isEqualTo("Kilometer je Schuh")
    assertThat(aggregation.function).isEqualTo(AggregationFunction.SUM)
    assertThat(aggregation.sourceProperty).isEqualTo(kilometerProp.id)
    assertThat(aggregation.refPath).isEqualTo(shoeRefProp.id)
    assertThat(aggregation.timeBucket).isEqualTo(TimeBucket.MONAT)
    assertThat(aggregation.timeProperty).isEqualTo(dateProp.id)
    assertThat(aggregation.groupBy).isNull()
    verify { appVersionRepository.save(any()) }
  }

  @Test
  fun `addAggregation accepts a numeric source property nested in an OBJECT property and stores its path`() {
    val mood = Property(id = PropertyId("p-mood"), name = "zufriedenheit", type = PropertyType.LONG)
    val note = Property(id = PropertyId("p-mood-note"), name = "notiz", type = PropertyType.STRING)
    val rating = Property(id = PropertyId("p-rating"), name = "bewertung", type = PropertyType.OBJECT, nestedProperties = listOf(mood, note))
    givenDraftWith(runEntity.copy(properties = runEntity.properties + rating))

    val result = service.addAggregation(
      "app-1", "ver-1", "e-run",
      input(name = "Zufriedenheit je Monat", function = "AVG", sourceProperty = mood.id.value, timeBucket = "MONAT", timeProperty = dateProp.id.value),
    )

    assertThat(result.isRight()).isTrue()
    val aggregation = result.getOrNull()!!.entityDefinitions.single().aggregations.single()
    assertThat(aggregation.sourceProperty).isEqualTo(mood.id)
    assertThat(aggregation.sourcePath).containsExactly(rating.id)
  }

  @Test
  fun `addAggregation accepts a computed property as source, numeric for SUM`() {
    val amount = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG)
    val doubled = ComputedProperty(id = ComputedPropertyId("c-1"), name = "doubled", type = PropertyType.LONG, expression = "Amount * 2")
    val label = ComputedProperty(id = ComputedPropertyId("c-2"), name = "label", type = PropertyType.STRING, expression = "'x'")
    val entity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(amount), computedProperties = listOf(doubled, label))
    every { appVersionRepository.findById(AppVersionId("ver-1")) } returns draftVersion.copy(entityDefinitions = listOf(entity))
    every { installedAppRepository.findAllByAppId(any()) } returns emptyList()
    justRun { appVersionRepository.save(any()) }

    val sum = service.addAggregation("app-1", "ver-1", "e-1", AggregationInput(name = "Doubled", function = "SUM", sourceProperty = "c-1"))
    val sumOfText = service.addAggregation("app-1", "ver-1", "e-1", AggregationInput(name = "Labels", function = "SUM", sourceProperty = "c-2"))
    val countOfText = service.addAggregation("app-1", "ver-1", "e-1", AggregationInput(name = "Labels", function = "COUNT", sourceProperty = "c-2"))

    assertThat(sum.getOrNull()?.entityDefinitions?.single()?.aggregations?.single()?.sourceProperty).isEqualTo(PropertyId("c-1"))
    assertThat(sumOfText.leftOrNull()).isEqualTo(AppVersionError.AGGREGATION_SOURCE_PROPERTY_INVALID)
    assertThat(countOfText.isRight()).isTrue()
  }

  @Test
  fun `addAggregation rejects SUM on a non-numeric nested property`() {
    val note = Property(id = PropertyId("p-mood-note"), name = "notiz", type = PropertyType.STRING)
    val rating = Property(id = PropertyId("p-rating"), name = "bewertung", type = PropertyType.OBJECT, nestedProperties = listOf(note))
    givenDraftWith(runEntity.copy(properties = runEntity.properties + rating))

    val result = service.addAggregation("app-1", "ver-1", "e-run", input(sourceProperty = note.id.value))

    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.AGGREGATION_SOURCE_PROPERTY_INVALID)
  }

  @Test
  fun `addAggregation adds an aggregation grouped by another property`() {
    givenDraftWith(runEntity)

    val result = service.addAggregation("app-1", "ver-1", "e-run", input(name = "Kilometer je Notiz", groupBy = noteProp.id.value))

    assertThat(result.isRight()).isTrue()
    val aggregation = result.getOrNull()!!.entityDefinitions.single().aggregations.single()
    assertThat(aggregation.groupBy).isEqualTo(noteProp.id)
    assertThat(aggregation.refPath).isNull()
  }

  @Test
  fun `addAggregation treats blank optional values as not set`() {
    givenDraftWith(runEntity)

    val result = service.addAggregation("app-1", "ver-1", "e-run", input(refPath = "", timeBucket = " ", timeProperty = "", groupBy = ""))

    val aggregation = result.getOrNull()!!.entityDefinitions.single().aggregations.single()
    assertThat(aggregation.refPath).isNull()
    assertThat(aggregation.timeBucket).isNull()
    assertThat(aggregation.timeProperty).isNull()
    assertThat(aggregation.groupBy).isNull()
  }

  @Test
  fun `addAggregation allows COUNT on a non-numeric property`() {
    givenDraftWith(runEntity)

    val result = service.addAggregation("app-1", "ver-1", "e-run", input(function = "COUNT", sourceProperty = noteProp.id.value))

    assertThat(result.isRight()).isTrue()
  }

  @Test
  fun `addAggregation stores periodStart for a QUARTAL aggregation`() {
    givenDraftWith(runEntity)

    val result = service.addAggregation("app-1", "ver-1", "e-run", input(timeBucket = "QUARTAL", periodStartDay = "10", periodStartMonth = "4"))

    assertThat(result.isRight()).isTrue()
    val aggregation = result.getOrNull()!!.entityDefinitions.single().aggregations.single()
    assertThat(aggregation.timeBucket).isEqualTo(TimeBucket.QUARTAL)
    assertThat(aggregation.periodStart).isEqualTo(MonthDay.of(4, 10))
  }

  @Test
  fun `addAggregation enqueues a recompute for test installations of this draft only`() {
    val draftTestInstallation = installedApp(id = "inst-draft", isTest = true).copy(installedVersionId = AppVersionId("ver-1"))
    val otherVersionTestInstallation = installedApp(id = "inst-other", isTest = true).copy(installedVersionId = AppVersionId("ver-2"))
    val realInstallation = installedApp(id = "inst-real")
    givenDraftWith(runEntity, listOf(draftTestInstallation, otherVersionTestInstallation, realInstallation))

    val result = service.addAggregation("app-1", "ver-1", "e-run", input())

    val aggregationId = result.getOrNull()!!.entityDefinitions.single().aggregations.single().id.value
    verify(exactly = 1) { outbox.enqueue(DomainOutboxEvent.RecomputeAggregation(installedAppId = "inst-draft", aggregationDefinitionId = aggregationId)) }
    verify(exactly = 1) { outbox.enqueue(any()) }
  }

  @ParameterizedTest(name = "addAggregation rejects {0}")
  @MethodSource("invalidAggregationInputs")
  fun `addAggregation rejects invalid input with a specific error and does not save`(case: String, invalid: AggregationInput, expected: AppVersionError) {
    givenDraftWith(runEntity.copy(aggregations = listOf(existingAggregation)))

    val result = service.addAggregation("app-1", "ver-1", "e-run", invalid)

    assertThat(result.leftOrNull()).describedAs(case).isEqualTo(expected)
    verify(exactly = 0) { appVersionRepository.save(any()) }
    verify(exactly = 0) { outbox.enqueue(any()) }
  }

  @Test
  fun `addAggregation fails when entity not found`() {
    givenDraftWith(runEntity)

    val result = service.addAggregation("app-1", "ver-1", "missing", input())

    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.ENTITY_NOT_FOUND)
  }

  @Test
  fun `addAggregation fails when version is not a draft`() {
    every { appVersionRepository.findById(AppVersionId("ver-2")) } returns publishedVersion.copy(entityDefinitions = listOf(runEntity))

    val result = service.addAggregation("app-1", "ver-2", "e-run", input())

    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.VERSION_NOT_FOUND)
  }

  @Test
  fun `updateAggregation replaces the aggregation and keeps its id and own name`() {
    givenDraftWith(runEntity.copy(aggregations = listOf(existingAggregation)))

    val result = service.updateAggregation("app-1", "ver-1", "e-run", "agg-1", input(name = "Total", function = "MAX"))

    val aggregation = result.getOrNull()!!.entityDefinitions.single().aggregations.single()
    assertThat(aggregation.id).isEqualTo(existingAggregation.id)
    assertThat(aggregation.function).isEqualTo(AggregationFunction.MAX)
  }

  @Test
  fun `updateAggregation fails with AGGREGATION_NAME_ALREADY_EXISTS when renamed to another aggregation's name`() {
    val other = existingAggregation.copy(id = AggregationDefinitionId("agg-2"), name = "Other")
    givenDraftWith(runEntity.copy(aggregations = listOf(existingAggregation, other)))

    val result = service.updateAggregation("app-1", "ver-1", "e-run", "agg-1", input(name = "other"))

    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.AGGREGATION_NAME_ALREADY_EXISTS)
  }

  @Test
  fun `updateAggregation fails when aggregation not found`() {
    givenDraftWith(runEntity)

    val result = service.updateAggregation("app-1", "ver-1", "e-run", "missing", input())

    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.AGGREGATION_NOT_FOUND)
  }

  @Test
  fun `deleteAggregation removes the aggregation and enqueues a recompute that clears test installation values`() {
    val draftTestInstallation = installedApp(id = "inst-draft", isTest = true).copy(installedVersionId = AppVersionId("ver-1"))
    givenDraftWith(runEntity.copy(aggregations = listOf(existingAggregation)), listOf(draftTestInstallation))

    val result = service.deleteAggregation("app-1", "ver-1", "e-run", "agg-1")

    assertThat(result.getOrNull()!!.entityDefinitions.single().aggregations).isEmpty()
    verify { outbox.enqueue(DomainOutboxEvent.RecomputeAggregation(installedAppId = "inst-draft", aggregationDefinitionId = "agg-1")) }
  }

  @Test
  fun `deleteAggregation fails when aggregation not found`() {
    givenDraftWith(runEntity)

    val result = service.deleteAggregation("app-1", "ver-1", "e-run", "missing")

    assertThat(result.leftOrNull()).isEqualTo(AppVersionError.AGGREGATION_NOT_FOUND)
  }

  // endregion

  // region handle(AutoUpgradeInstallation)

  @Test
  fun `handle AutoUpgradeInstallation migrates and advances the installation to the target version`() {
    val inst = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.1.0")
    every { installedAppRepository.findById(inst.id) } returns inst
    every { appVersionRepository.findByAppIdAndVersionNumber(AppId("app-1"), VersionNumber("1.2.0")) } returns null
    val savedSlot = slot<InstalledApp>()
    justRun { installedAppRepository.save(capture(savedSlot)) }

    val result = service.handle(DomainOutboxEvent.AutoUpgradeInstallation("inst-1", "app-1", "1.1.0", "1.2.0"))

    assertThat(result.isRight()).isTrue()
    verify(exactly = 1) { appVersionMigration.migrateInstallation(inst.id, AppId("app-1"), VersionNumber("1.1.0"), VersionNumber("1.2.0")) }
    assertThat(savedSlot.captured.installedVersionNumber).isEqualTo(VersionNumber("1.2.0"))
  }

  @Test
  fun `handle AutoUpgradeInstallation enqueues a recompute for every aggregation declared on the target version`() {
    val inst = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.1.0")
    val aggregation = AggregationDefinition(id = AggregationDefinitionId("agg-1"), name = "Total", function = AggregationFunction.SUM, sourceProperty = PropertyId("amount"))
    val entity = EntityDefinition(id = EntityDefinitionId("entity-1"), name = "Entity", aggregations = listOf(aggregation))
    val targetVersion = version(id = "ver-2", appId = "app-1", versionNumber = "1.2.0", status = AppVersionStatus.PUBLISHED).copy(entityDefinitions = listOf(entity))
    every { installedAppRepository.findById(inst.id) } returns inst
    every { appVersionRepository.findByAppIdAndVersionNumber(AppId("app-1"), VersionNumber("1.2.0")) } returns targetVersion
    justRun { installedAppRepository.save(any()) }
    justRun { outbox.enqueue(any()) }

    val result = service.handle(DomainOutboxEvent.AutoUpgradeInstallation("inst-1", "app-1", "1.1.0", "1.2.0"))

    assertThat(result.isRight()).isTrue()
    verify { outbox.enqueue(DomainOutboxEvent.RecomputeAggregation(installedAppId = "inst-1", aggregationDefinitionId = "agg-1")) }
  }

  @Test
  fun `handle AutoUpgradeInstallation treats an already gone installation as already processed`() {
    every { installedAppRepository.findById(InstalledAppId("inst-1")) } returns null

    val result = service.handle(DomainOutboxEvent.AutoUpgradeInstallation("inst-1", "app-1", "1.1.0", "1.2.0"))

    assertThat(result.isRight()).isTrue()
    verify(exactly = 0) { appVersionMigration.migrateInstallation(any(), any(), any(), any()) }
    verify(exactly = 0) { installedAppRepository.save(any()) }
  }

  @Test
  fun `handle AutoUpgradeInstallation skips migration when the installation is no longer on the expected version`() {
    val inst = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.2.0")
    every { installedAppRepository.findById(inst.id) } returns inst

    val result = service.handle(DomainOutboxEvent.AutoUpgradeInstallation("inst-1", "app-1", "1.1.0", "1.2.0"))

    assertThat(result.isRight()).isTrue()
    verify(exactly = 0) { appVersionMigration.migrateInstallation(any(), any(), any(), any()) }
    verify(exactly = 0) { installedAppRepository.save(any()) }
  }

  @Test
  fun `handle AutoUpgradeInstallation fails and leaves the installation unchanged when migration fails`() {
    val inst = installedApp(id = "inst-1", userId = "user-1", appId = "app-1", versionNumber = "1.1.0")
    every { installedAppRepository.findById(inst.id) } returns inst
    every {
      appVersionMigration.migrateInstallation(inst.id, AppId("app-1"), VersionNumber("1.1.0"), VersionNumber("1.2.0"))
    } returns AppVersionMigrationStepFailedError("Order", "data-1", "1.2.0", "boom").left()

    val result = service.handle(DomainOutboxEvent.AutoUpgradeInstallation("inst-1", "app-1", "1.1.0", "1.2.0"))

    assertThat(result.isLeft()).isTrue()
    verify(exactly = 0) { installedAppRepository.save(any()) }
  }

  // endregion

  companion object {
    @JvmStatic
    fun invalidComputedExpressions(): Stream<Arguments> = Stream.of(
      Arguments.of("gewicht +", "DOUBLE", ExpressionErrorCode.SYNTAX),
      Arguments.of("magic(gewicht)", "DOUBLE", ExpressionErrorCode.UNKNOWN_FUNCTION),
      Arguments.of("last(gewicht)", "DOUBLE", ExpressionErrorCode.FUNCTION_NOT_AVAILABLE),
      Arguments.of("unbekannt * 2", "DOUBLE", ExpressionErrorCode.UNKNOWN_FIELD),
      Arguments.of("config.zielGewicht", "DOUBLE", ExpressionErrorCode.UNKNOWN_CONFIG_FIELD),
      Arguments.of("notiz * 2", "DOUBLE", ExpressionErrorCode.OPERAND_TYPE),
      Arguments.of("days(gewicht, datum)", "DOUBLE", ExpressionErrorCode.ARGUMENT_TYPE),
      Arguments.of("datum > 3", "BOOLEAN", ExpressionErrorCode.INCOMPARABLE),
      Arguments.of("if(gewicht > 1, notiz, datum)", "STRING", ExpressionErrorCode.MIXED_TYPES),
      Arguments.of("datum", "DOUBLE", ExpressionErrorCode.RESULT_TYPE),
    )


    @JvmStatic
    fun invalidAggregationInputs(): Stream<Arguments> {
      fun input(
        name: String = "Neu",
        function: String = "SUM",
        sourceProperty: String = "p-km",
        refPath: String? = null,
        timeBucket: String? = null,
        timeProperty: String? = null,
        groupBy: String? = null,
        periodStartDay: String? = null,
        periodStartMonth: String? = null,
      ) = AggregationInput(name, function, sourceProperty, refPath, timeBucket, timeProperty, groupBy, periodStartDay, periodStartMonth)
      return Stream.of(
        Arguments.of("blank name", input(name = " "), AppVersionError.BLANK_INPUT),
        Arguments.of("duplicate name ignoring case", input(name = "total"), AppVersionError.AGGREGATION_NAME_ALREADY_EXISTS),
        Arguments.of("unknown function", input(function = "MEDIAN"), AppVersionError.AGGREGATION_FUNCTION_INVALID),
        Arguments.of("unknown source property", input(sourceProperty = "gone"), AppVersionError.AGGREGATION_SOURCE_PROPERTY_INVALID),
        Arguments.of("SUM on non-numeric property", input(sourceProperty = "p-note"), AppVersionError.AGGREGATION_SOURCE_PROPERTY_INVALID),
        Arguments.of("refPath that is not a REF", input(refPath = "p-note"), AppVersionError.AGGREGATION_REF_PATH_INVALID),
        Arguments.of("unknown time bucket", input(timeBucket = "SAISON"), AppVersionError.AGGREGATION_TIME_BUCKET_INVALID),
        Arguments.of("time property without time bucket", input(timeProperty = "p-date"), AppVersionError.AGGREGATION_TIME_PROPERTY_INVALID),
        Arguments.of("time property that is no date", input(timeBucket = "TAG", timeProperty = "p-note"), AppVersionError.AGGREGATION_TIME_PROPERTY_INVALID),
        Arguments.of("groupBy equal to source property", input(groupBy = "p-km"), AppVersionError.AGGREGATION_GROUP_BY_INVALID),
        Arguments.of("groupBy on a LIST property", input(groupBy = "p-tags"), AppVersionError.AGGREGATION_GROUP_BY_INVALID),
        Arguments.of("refPath combined with groupBy", input(refPath = "p-shoe", groupBy = "p-note"), AppVersionError.AGGREGATION_REF_PATH_AND_GROUP_BY_EXCLUSIVE),
        Arguments.of(
          "periodStart without JAHR/QUARTAL time bucket",
          input(timeBucket = "TAG", periodStartDay = "10", periodStartMonth = "4"),
          AppVersionError.AGGREGATION_PERIOD_START_INVALID,
        ),
        Arguments.of(
          "periodStart without any time bucket",
          input(periodStartDay = "10", periodStartMonth = "4"),
          AppVersionError.AGGREGATION_PERIOD_START_INVALID,
        ),
        Arguments.of(
          "periodStart on 29.02.",
          input(timeBucket = "JAHR", periodStartDay = "29", periodStartMonth = "2"),
          AppVersionError.AGGREGATION_PERIOD_START_INVALID,
        ),
        Arguments.of(
          "periodStart with non-existing day/month combination",
          input(timeBucket = "JAHR", periodStartDay = "31", periodStartMonth = "4"),
          AppVersionError.AGGREGATION_PERIOD_START_INVALID,
        ),
        Arguments.of(
          "periodStart with non-numeric day",
          input(timeBucket = "JAHR", periodStartDay = "abc", periodStartMonth = "4"),
          AppVersionError.AGGREGATION_PERIOD_START_INVALID,
        ),
        Arguments.of(
          "periodStart with only day set",
          input(timeBucket = "JAHR", periodStartDay = "10"),
          AppVersionError.AGGREGATION_PERIOD_START_INVALID,
        ),
      )
    }

    @JvmStatic
    fun breakingChangeCases(): Stream<Arguments> {
      val entityRemoved = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")

      val propRemovedProp = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG)
      val propRemovedWith = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(propRemovedProp))
      val propRemovedWithout = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = emptyList())

      val typeChangedPublishedProp = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.LONG)
      val typeChangedDraftProp = Property(id = PropertyId("p-1"), name = "Amount", type = PropertyType.STRING)
      val typeChangedPublished = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(typeChangedPublishedProp))
      val typeChangedDraft = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(typeChangedDraftProp))

      val nonNullablePublishedProp = Property(id = PropertyId("p-1"), name = "Tag", type = PropertyType.STRING, nullable = true)
      val nonNullableDraftProp = Property(id = PropertyId("p-1"), name = "Tag", type = PropertyType.STRING, nullable = false)
      val nonNullablePublished = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(nonNullablePublishedProp))
      val nonNullableDraft = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(nonNullableDraftProp))

      val constraintPublishedProp = Property(id = PropertyId("p-1"), name = "Tag", type = PropertyType.STRING)
      val constraintDraftProp = Property(
        id = PropertyId("p-1"), name = "Tag", type = PropertyType.STRING,
        constraints = setOf(PropertyConstraint.MaxLength(50)),
      )
      val constraintPublished = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(constraintPublishedProp))
      val constraintDraft = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(constraintDraftProp))

      val unitAddedPublishedProp = Property(id = PropertyId("p-1"), name = "Distance", type = PropertyType.LONG)
      val unitAddedDraftProp = unitAddedPublishedProp.copy(unit = PropertyUnit(UnitFamily.DISTANCE, DistanceGranularity.METERS, DistanceGranularity.KILOMETERS))
      val unitAddedPublished = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(unitAddedPublishedProp))
      val unitAddedDraft = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(unitAddedDraftProp))

      val unitWithUnitProp = Property(
        id = PropertyId("p-1"), name = "Distance", type = PropertyType.LONG,
        unit = PropertyUnit(UnitFamily.DISTANCE, DistanceGranularity.METERS, DistanceGranularity.KILOMETERS),
      )
      val unitRemovedPublished = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(unitWithUnitProp))
      val unitRemovedDraft = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(unitWithUnitProp.copy(unit = null)))

      val unitFamilyChangedDraftProp = unitWithUnitProp.copy(unit = PropertyUnit(UnitFamily.TIME, TimeGranularity.SECONDS, TimeGranularity.MINUTES))
      val unitFamilyChangedPublished = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(unitWithUnitProp))
      val unitFamilyChangedDraft = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(unitFamilyChangedDraftProp))

      val storageGranularityChangedDraftProp =
        unitWithUnitProp.copy(unit = PropertyUnit(UnitFamily.DISTANCE, DistanceGranularity.CENTIMETERS, DistanceGranularity.KILOMETERS))
      val storageGranularityChangedPublished = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(unitWithUnitProp))
      val storageGranularityChangedDraft = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(storageGranularityChangedDraftProp))

      return Stream.of(
        Arguments.of("entity definition removed", listOf(entityRemoved), emptyList<EntityDefinition>()),
        Arguments.of("property removed", listOf(propRemovedWith), listOf(propRemovedWithout)),
        Arguments.of("property type changed", listOf(typeChangedPublished), listOf(typeChangedDraft)),
        Arguments.of("property made non-nullable", listOf(nonNullablePublished), listOf(nonNullableDraft)),
        Arguments.of("type-specific constraint added to existing property", listOf(constraintPublished), listOf(constraintDraft)),
        Arguments.of("unit added to existing property", listOf(unitAddedPublished), listOf(unitAddedDraft)),
        Arguments.of("unit removed from existing property", listOf(unitRemovedPublished), listOf(unitRemovedDraft)),
        Arguments.of("unit family changed", listOf(unitFamilyChangedPublished), listOf(unitFamilyChangedDraft)),
        Arguments.of("unit storage granularity changed", listOf(storageGranularityChangedPublished), listOf(storageGranularityChangedDraft)),
      )
    }

    @JvmStatic
    fun versionDiffCases(): Stream<Arguments> {
      val defaultProp = Property(id = PropertyId("p-1"), name = "Category", type = PropertyType.STRING, default = null)
      val defaultEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(defaultProp))
      val defaultUpdatedEntity = defaultEntity.copy(properties = listOf(defaultProp.copy(default = "Alpha")))

      val valueProposalsProp = Property(id = PropertyId("p-1"), name = "Category", type = PropertyType.STRING, valueProposals = emptyList())
      val valueProposalsFilterProp = Property(id = PropertyId("p-2"), name = "Group", type = PropertyType.STRING)
      val valueProposalsEntity =
        EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(valueProposalsProp, valueProposalsFilterProp))
      val valueProposalsUpdatedEntity = valueProposalsEntity.copy(
        properties = listOf(valueProposalsProp.copy(valueProposals = listOf("p-2")), valueProposalsFilterProp),
      )

      val lookupTargetName = Property(id = PropertyId("t-1"), name = "Name", type = PropertyType.STRING, constraints = setOf(PropertyConstraint.UniqueKey))
      val lookupTarget = EntityDefinition(id = EntityDefinitionId("e-2"), name = "Artist", properties = listOf(lookupTargetName))
      val lookupRef = Property(id = PropertyId("p-1"), name = "Artist", type = PropertyType.REF, targetEntityId = lookupTarget.id)
      val lookupEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Gig", properties = listOf(lookupRef))
      val lookupUpdatedEntity = lookupEntity.copy(properties = listOf(lookupRef.copy(referenceLookup = ReferenceLookup(lookupTargetName.id, autoCreate = true))))

      val computedAddedEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order")
      val addedCp = ComputedProperty(id = ComputedPropertyId("cp-1"), name = "Total", type = PropertyType.LONG, expression = "42")
      val computedAddedUpdatedEntity = computedAddedEntity.copy(computedProperties = listOf(addedCp))

      val removedCp = ComputedProperty(id = ComputedPropertyId("cp-1"), name = "Total", type = PropertyType.LONG, expression = "42")
      val computedRemovedEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", computedProperties = listOf(removedCp))
      val computedRemovedUpdatedEntity = computedRemovedEntity.copy(computedProperties = emptyList())

      val scriptCp = ComputedProperty(id = ComputedPropertyId("cp-1"), name = "Total", type = PropertyType.LONG, expression = "0")
      val scriptEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", computedProperties = listOf(scriptCp))
      val scriptUpdatedEntity = scriptEntity.copy(computedProperties = listOf(scriptCp.copy(expression = "42")))

      val listItemProp = Property(id = PropertyId("p-1"), name = "Tags", type = PropertyType.LIST, listItemType = PropertyType.STRING)
      val listItemEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(listItemProp))
      val listItemUpdatedEntity = listItemEntity.copy(
        properties = listOf(listItemProp.copy(itemConstraints = setOf(PropertyConstraint.MaxLength(10)))),
      )

      val targetEntityRef = EntityDefinition(id = EntityDefinitionId("e-2"), name = "Customer")
      val targetProp = Property(id = PropertyId("p-1"), name = "Owner", type = PropertyType.REF)
      val targetEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(targetProp))
      val targetUpdatedEntity = targetEntity.copy(properties = listOf(targetProp.copy(targetEntityId = EntityDefinitionId("e-2"))))

      val nestedProp = Property(id = PropertyId("np-1"), name = "Street", type = PropertyType.STRING)
      val nestedParentProp = Property(id = PropertyId("p-1"), name = "Address", type = PropertyType.OBJECT, nestedProperties = listOf(nestedProp))
      val nestedEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Order", properties = listOf(nestedParentProp))
      val nestedUpdatedEntity = nestedEntity.copy(
        properties = listOf(nestedParentProp.copy(nestedProperties = listOf(nestedProp.copy(nullable = false)))),
      )

      val unitProp = Property(id = PropertyId("p-1"), name = "Distance", type = PropertyType.LONG)
      val unitEntity = EntityDefinition(id = EntityDefinitionId("e-1"), name = "Trip", properties = listOf(unitProp))
      val unitUpdatedEntity = unitEntity.copy(
        properties = listOf(unitProp.copy(unit = PropertyUnit(UnitFamily.DISTANCE, DistanceGranularity.METERS, DistanceGranularity.KILOMETERS))),
      )
      val maxDisplayEntity = unitUpdatedEntity.copy(
        properties = listOf(unitProp.copy(unit = PropertyUnit(UnitFamily.DISTANCE, DistanceGranularity.METERS, DistanceGranularity.KILOMETERS, DistanceGranularity.METERS))),
      )

      val displayTextEntity = defaultEntity.copy(displayText = "Order A")
      val displayTextUpdatedEntity = defaultEntity.copy(displayText = "Order B")

      val sortByEntity = defaultEntity
      val sortByUpdatedEntity = defaultEntity.copy(sortBy = listOf(SortCriteria("p-1", SortDirection.DESC)))

      val amountProp = Property(id = PropertyId("p-2"), name = "Amount", type = PropertyType.LONG)
      val aggregationEntity = defaultEntity.copy(properties = listOf(defaultProp, amountProp))
      val aggregationUpdatedEntity = aggregationEntity.copy(
        aggregations = listOf(
          AggregationDefinition(
            id = AggregationDefinitionId("agg-1"),
            name = "Total",
            function = AggregationFunction.SUM,
            sourceProperty = PropertyId("p-2"),
            groupBy = PropertyId("p-1"),
            timeBucket = TimeBucket.QUARTAL,
            periodStart = MonthDay.of(4, 10),
          ),
        ),
      )

      val migrationStepEntity = defaultEntity
      val migrationStepUpdatedEntity = defaultEntity.copy(
        migrationSteps = listOf(MigrationStep.ConvertType(MigrationStepId("step-1"), defaultProp.id)),
      )

      return Stream.of(
        Arguments.of("entity display text", listOf(displayTextEntity), listOf(displayTextUpdatedEntity), listOf(listOf("display-text: Order A"), listOf("display-text: Order B"))),
        Arguments.of(
          "entity configuration", listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Settings")),
          listOf(EntityDefinition(id = EntityDefinitionId("e-1"), name = "Settings", configuration = true)), listOf(listOf("configuration: true")),
        ),
        Arguments.of("entity sort-by", listOf(sortByEntity), listOf(sortByUpdatedEntity), listOf(listOf("sort-by: Category DESC"))),
        Arguments.of(
          "entity aggregation", listOf(aggregationEntity), listOf(aggregationUpdatedEntity),
          listOf(listOf("aggregation Total: SUM(Amount)"), listOf("group-by: Category"), listOf("time-bucket: QUARTAL"), listOf("period-start: 10.04.")),
        ),
        Arguments.of(
          "entity migration step", listOf(migrationStepEntity), listOf(migrationStepUpdatedEntity),
          listOf(listOf("migration-steps:"), listOf("convert-type: Category")),
        ),
        Arguments.of("default value", listOf(defaultEntity), listOf(defaultUpdatedEntity), listOf(listOf("default:"))),
        Arguments.of("value-proposals", listOf(valueProposalsEntity), listOf(valueProposalsUpdatedEntity), listOf(listOf("value-proposals:"))),
        Arguments.of(
          "reference lookup", listOf(lookupEntity, lookupTarget), listOf(lookupUpdatedEntity, lookupTarget),
          listOf(listOf("reference-lookup: Name (auto-create)")),
        ),
        Arguments.of(
          "added computed property", listOf(computedAddedEntity), listOf(computedAddedUpdatedEntity),
          listOf(listOf("computed Total: LONG"), listOf("expression: 42")),
        ),
        Arguments.of(
          "removed computed property", listOf(computedRemovedEntity), listOf(computedRemovedUpdatedEntity),
          listOf(listOf("computed Total: LONG")),
        ),
        Arguments.of(
          "changes to computed property expression", listOf(scriptEntity), listOf(scriptUpdatedEntity),
          listOf(listOf("expression: 42"), listOf("expression: 0")),
        ),
        Arguments.of(
          "list item type and item constraints", listOf(listItemEntity), listOf(listItemUpdatedEntity),
          listOf(listOf("item-type: STRING", "max-length:10")),
        ),
        Arguments.of(
          "target entity name", listOf(targetEntity, targetEntityRef), listOf(targetUpdatedEntity, targetEntityRef),
          listOf(listOf("target-entity: Customer")),
        ),
        Arguments.of(
          "nested properties", listOf(nestedEntity), listOf(nestedUpdatedEntity),
          listOf(listOf("Street: STRING!")),
        ),
        Arguments.of(
          "property unit", listOf(unitEntity), listOf(unitUpdatedEntity),
          listOf(listOf("unit: DISTANCE", "granularity: METERS", "default: KILOMETERS")),
        ),
        Arguments.of(
          "unit max display granularity", listOf(unitUpdatedEntity), listOf(maxDisplayEntity),
          listOf(listOf("unit: DISTANCE", "max display: METERS")),
        ),
      )
    }
  }
}
