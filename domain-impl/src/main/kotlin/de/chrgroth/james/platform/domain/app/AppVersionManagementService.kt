package de.chrgroth.james.platform.domain.app

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.chrgroth.james.platform.domain.error.AppVersionError
import de.chrgroth.james.platform.domain.error.DisplayTextInvalidError
import de.chrgroth.james.platform.domain.error.DomainError
import de.chrgroth.james.platform.domain.error.InvalidAggregationDefinitionError
import de.chrgroth.james.platform.domain.error.InvalidConfigurationError
import de.chrgroth.james.platform.domain.error.InvalidMigrationStepError
import de.chrgroth.james.platform.domain.error.InvalidObjectStructureError
import de.chrgroth.james.platform.domain.error.InvalidReferenceLookupError
import de.chrgroth.james.platform.domain.error.InvalidReportDefinitionError
import de.chrgroth.james.platform.domain.error.InvalidReportsError
import de.chrgroth.james.platform.domain.expression.DisplayTextExpressions
import de.chrgroth.james.platform.domain.expression.EntityExpressions
import de.chrgroth.james.platform.domain.model.app.DisplayTextTemplate
import de.chrgroth.james.platform.domain.model.app.AggregationDefinition
import de.chrgroth.james.platform.domain.model.app.AggregationDefinitionId
import de.chrgroth.james.platform.domain.model.app.AggregationFunction
import de.chrgroth.james.platform.domain.model.app.AppId
import de.chrgroth.james.platform.domain.model.app.AppStatus
import de.chrgroth.james.platform.domain.model.app.AppVersion
import de.chrgroth.james.platform.domain.model.app.AppVersionId
import de.chrgroth.james.platform.domain.model.app.AppVersionStatus
import de.chrgroth.james.platform.domain.model.app.ComputedProperty
import de.chrgroth.james.platform.domain.model.app.ComputedPropertyId
import de.chrgroth.james.platform.domain.model.app.DiffLine
import de.chrgroth.james.platform.domain.model.app.DiffLineStatus
import de.chrgroth.james.platform.domain.model.app.DiffStatus
import de.chrgroth.james.platform.domain.model.app.EntityDefinition
import de.chrgroth.james.platform.domain.model.app.EntityDefinitionId
import de.chrgroth.james.platform.domain.model.app.Granularity
import de.chrgroth.james.platform.domain.model.app.InstalledAppId
import de.chrgroth.james.platform.domain.model.app.MigrationPreviewSample
import de.chrgroth.james.platform.domain.model.app.MigrationStep
import de.chrgroth.james.platform.domain.model.app.MigrationStepId
import de.chrgroth.james.platform.domain.model.app.Property
import de.chrgroth.james.platform.domain.model.app.PropertyChangeReason
import de.chrgroth.james.platform.domain.model.app.PropertyConstraint
import de.chrgroth.james.platform.domain.model.app.PropertyId
import de.chrgroth.james.platform.domain.model.app.PropertyInputHints
import de.chrgroth.james.platform.domain.model.app.PropertyType
import de.chrgroth.james.platform.domain.model.app.PropertyUnit
import de.chrgroth.james.platform.domain.model.app.ReferenceLookup
import de.chrgroth.james.platform.domain.model.app.Report
import de.chrgroth.james.platform.domain.model.app.ReportId
import de.chrgroth.james.platform.domain.model.app.SectionDiff
import de.chrgroth.james.platform.domain.model.app.computedSourceIn
import de.chrgroth.james.platform.domain.model.app.hasNestedProperties
import de.chrgroth.james.platform.domain.model.app.isObjectList
import de.chrgroth.james.platform.domain.model.app.SortCriteria
import de.chrgroth.james.platform.domain.model.app.TimeBucket
import de.chrgroth.james.platform.domain.model.app.UnitFamily
import de.chrgroth.james.platform.domain.model.app.ValueConversion
import de.chrgroth.james.platform.domain.model.app.VersionBumpResult
import de.chrgroth.james.platform.domain.model.app.VersionBumpType
import de.chrgroth.james.platform.domain.model.app.VersionDiff
import de.chrgroth.james.platform.domain.model.app.VersionNumber
import de.chrgroth.james.platform.domain.model.app.coveredPropertyId
import de.chrgroth.james.platform.domain.model.app.findPropertyPath
import de.chrgroth.james.platform.domain.model.app.granularityByName
import de.chrgroth.james.platform.domain.model.app.isValidReferenceLookupProperty
import de.chrgroth.james.platform.domain.model.app.propertyChangeReasons
import de.chrgroth.james.platform.domain.model.app.referenceLookupTarget
import de.chrgroth.james.platform.domain.outbox.DomainOutboxEvent
import de.chrgroth.james.platform.domain.port.`in`.app.AggregationInput
import de.chrgroth.james.platform.domain.port.`in`.app.AppConfigurationPort
import de.chrgroth.james.platform.domain.port.`in`.app.AppVersionManagementPort
import de.chrgroth.james.platform.domain.port.`in`.app.AppVersionMigrationPort
import de.chrgroth.james.platform.domain.port.`in`.app.MigrationStepInput
import de.chrgroth.james.platform.domain.port.`in`.app.PropertyConstraintPort
import de.chrgroth.james.platform.domain.port.out.app.AppRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.AppVersionRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.InstalledAppRepositoryPort
import de.chrgroth.james.platform.domain.port.out.infra.OutboxPort
import de.chrgroth.james.platform.domain.report.ReportDefinitionParser
import jakarta.enterprise.context.ApplicationScoped
import mu.KLogging
import java.time.Instant
import java.time.MonthDay
import java.util.UUID

@ApplicationScoped
@Suppress("Unused", "TooManyFunctions", "LargeClass")
class AppVersionManagementService(
  private val appRepository: AppRepositoryPort,
  private val appVersionRepository: AppVersionRepositoryPort,
  private val propertyConstraint: PropertyConstraintPort,
  private val installedAppRepository: InstalledAppRepositoryPort,
  private val appVersionMigration: AppVersionMigrationPort,
  private val outbox: OutboxPort,
  private val appConfiguration: AppConfigurationPort,
  private val navigationCache: NavigationAppCache,
) : AppVersionManagementPort {

  override fun listVersions(appId: String): Either<DomainError, List<AppVersion>> {
    appRepository.findById(AppId(appId)) ?: run {
      logger.warn { "List versions failed: app not found: $appId" }
      return AppVersionError.APP_NOT_FOUND.left()
    }
    val versions = appVersionRepository.findAllByAppId(AppId(appId))
    val sorted = versions.sortedWith(
      compareBy<AppVersion> { if (it.status == AppVersionStatus.DRAFT) 0 else 1 }
        .thenByDescending { it.createdAt },
    )
    return sorted.right()
  }

  override fun createVersion(appId: String): Either<DomainError, AppVersion> {
    val app = appRepository.findById(AppId(appId)) ?: run {
      logger.warn { "Create version failed: app not found: $appId" }
      return AppVersionError.APP_NOT_FOUND.left()
    }
    if (app.status != AppStatus.ACTIVE) {
      logger.warn { "Create version failed: app is not active: $appId" }
      return AppVersionError.APP_INACTIVE.left()
    }
    val existingVersions = appVersionRepository.findAllByAppId(AppId(appId))
    if (existingVersions.any { it.status == AppVersionStatus.DRAFT }) {
      logger.warn { "Create version failed: draft version already exists for app $appId" }
      return AppVersionError.DRAFT_VERSION_ALREADY_EXISTS.left()
    }
    val latestPublished = existingVersions
      .filter { it.status == AppVersionStatus.PUBLISHED }
      .maxByOrNull { it.createdAt }
    val newVersion = if (latestPublished != null) {
      latestPublished.copy(
        id = AppVersionId(UUID.randomUUID().toString()),
        versionNumber = null,
        releaseNotes = null,
        // migration steps describe the transition into the version they were authored on (ADR 0023) - carrying them over would re-run
        // them on every later upgrade (re-migrating all data, and re-applying non-idempotent steps such as a unit conversion)
        entityDefinitions = latestPublished.entityDefinitions.map { it.copy(migrationSteps = emptyList()) },
        status = AppVersionStatus.DRAFT,
        createdAt = Instant.now(),
      )
    } else {
      AppVersion(
        id = AppVersionId(UUID.randomUUID().toString()),
        appId = AppId(appId),
        versionNumber = null,
        releaseNotes = null,
        entityDefinitions = emptyList(),
        reports = emptyList(),
        status = AppVersionStatus.DRAFT,
        createdAt = Instant.now(),
      )
    }
    appVersionRepository.save(newVersion)
    logger.info { "App version created (draft) for app $appId (${newVersion.id.value})" }
    return newVersion.right()
  }

  override fun getVersion(appId: String, versionId: String): Either<DomainError, AppVersion> {
    val version = appVersionRepository.findById(AppVersionId(versionId)) ?: run {
      logger.warn { "Get version failed: not found: $versionId" }
      return AppVersionError.VERSION_NOT_FOUND.left()
    }
    if (version.appId != AppId(appId)) {
      logger.warn { "Get version failed: version $versionId does not belong to app $appId" }
      return AppVersionError.VERSION_NOT_FOUND.left()
    }
    return version.right()
  }

  override fun updateReleaseNotes(appId: String, versionId: String, releaseNotes: String): Either<DomainError, AppVersion> {
    val version = getVersion(appId, versionId).fold(ifLeft = { return it.left() }, ifRight = { it })
    if (version.status != AppVersionStatus.PUBLISHED) {
      logger.warn { "Update release notes failed: version $versionId of app $appId is not published" }
      return AppVersionError.VERSION_NOT_PUBLISHED.left()
    }
    val trimmedReleaseNotes = releaseNotes.trim().takeIf { it.isNotBlank() } ?: run {
      logger.warn { "Update release notes failed: blank release notes for version $versionId of app $appId" }
      return AppVersionError.BLANK_RELEASE_NOTES.left()
    }
    val updated = version.copy(releaseNotes = trimmedReleaseNotes)
    appVersionRepository.save(updated)
    logger.info { "Release notes updated for version $versionId of app $appId" }
    return updated.right()
  }

  override fun publishVersion(appId: String, bumpType: String?, releaseNotes: String): Either<DomainError, AppVersion> {
    val app = appRepository.findById(AppId(appId)) ?: run {
      logger.warn { "Publish version failed: app not found: $appId" }
      return AppVersionError.APP_NOT_FOUND.left()
    }
    if (app.status != AppStatus.ACTIVE) {
      logger.warn { "Publish version failed: app is not active: $appId" }
      return AppVersionError.APP_INACTIVE.left()
    }
    val trimmedReleaseNotes = releaseNotes.trim().takeIf { it.isNotBlank() } ?: run {
      logger.warn { "Publish version failed: blank release notes for app $appId" }
      return AppVersionError.BLANK_RELEASE_NOTES.left()
    }
    val allVersions = appVersionRepository.findAllByAppId(AppId(appId))
    val version = allVersions.find { it.status == AppVersionStatus.DRAFT } ?: run {
      logger.warn { "Publish version failed: no draft version found for app $appId" }
      return AppVersionError.VERSION_NOT_FOUND.left()
    }
    val latestPublished = allVersions
      .filter { it.status == AppVersionStatus.PUBLISHED }
      .maxByOrNull { it.createdAt }
    var hasBreaking = false
    val versionNumber = if (latestPublished == null) {
      VersionNumber(FIRST_VERSION)
    } else {
      if (!hasAnyChanges(latestPublished, version)) {
        logger.warn { "Publish version failed: no changes in entities or reports for app $appId" }
        return AppVersionError.NO_CHANGES.left()
      }
      val latestVersionNumber = latestPublished.versionNumber ?: run {
        logger.warn { "Publish version failed: latest published version has no version number for app $appId" }
        return AppVersionError.VERSION_NOT_FOUND.left()
      }
      val type = bumpType?.trim()?.takeIf { it.isNotBlank() }?.let {
        runCatching { VersionBumpType.valueOf(it.uppercase()) }.getOrNull()
      } ?: run {
        logger.warn { "Publish version failed: invalid bump type: $bumpType" }
        return AppVersionError.INVALID_BUMP_TYPE.left()
      }
      hasBreaking = resolveBreakingChanges(AppId(appId), latestPublished, version)
      val (onBreaking, onFeature, onBugfix) = nextVersions(latestVersionNumber)
      when {
        hasBreaking -> onBreaking
        type == VersionBumpType.FEATURE -> onFeature
        else -> onBugfix
      }
    }
    if (allVersions.any { it.versionNumber == versionNumber && it.id != version.id }) {
      logger.warn { "Publish version failed: version number already exists: ${versionNumber.value} in app $appId" }
      return AppVersionError.VERSION_NUMBER_ALREADY_EXISTS.left()
    }
    val invalidEntityNames = version.entityDefinitions.mapNotNull { entity ->
      val dt = entity.displayText ?: return@mapNotNull null
      val nonNullablePropNames = entity.properties.filter { !it.nullable }.map { it.name }.toSet()
      val usedPropNames = extractPropertyNames(dt)
      val invalidNames = usedPropNames - nonNullablePropNames
      val expressionError = DisplayTextExpressions.validate(entity, dt)
      if (invalidNames.isNotEmpty() || expressionError != null) {
        logger.warn { "Publish version failed: entity ${entity.id.value} has invalid display text references: $invalidNames $expressionError" }
        entity.name
      } else null
    }
    if (invalidEntityNames.isNotEmpty()) {
      return DisplayTextInvalidError(invalidEntityNames).left()
    }
    val invalidObjectStructureEntityNames = version.entityDefinitions.filter { hasInvalidObjectStructure(it.properties) }.map { it.name }
    if (invalidObjectStructureEntityNames.isNotEmpty()) {
      logger.warn { "Publish version failed: invalid object structure in entities: $invalidObjectStructureEntityNames" }
      return InvalidObjectStructureError(invalidObjectStructureEntityNames).left()
    }
    val invalidAggregationEntityNames = version.entityDefinitions.filter { hasInvalidAggregationDefinitions(it) }.map { it.name }
    if (invalidAggregationEntityNames.isNotEmpty()) {
      logger.warn { "Publish version failed: invalid aggregation definitions in entities: $invalidAggregationEntityNames" }
      return InvalidAggregationDefinitionError(invalidAggregationEntityNames).left()
    }
    val invalidMigrationStepEntityNames = version.entityDefinitions
      .filter { entity -> hasInvalidMigrationSteps(latestPublished?.entityDefinitions?.find { it.id == entity.id }, entity) }
      .map { it.name }
    if (invalidMigrationStepEntityNames.isNotEmpty()) {
      logger.warn { "Publish version failed: invalid migration steps in entities: $invalidMigrationStepEntityNames" }
      return InvalidMigrationStepError(invalidMigrationStepEntityNames).left()
    }
    val invalidReferenceLookupEntityNames = version.entityDefinitions
      .filter { entity -> entity.properties.any { it.referenceLookup != null && it.referenceLookupTarget(version.entityDefinitions) == null } }
      .map { it.name }
    if (invalidReferenceLookupEntityNames.isNotEmpty()) {
      logger.warn { "Publish version failed: invalid reference lookups in entities: $invalidReferenceLookupEntityNames" }
      return InvalidReferenceLookupError(invalidReferenceLookupEntityNames).left()
    }
    val invalidConfigurationEntityNames = invalidConfigurationEntities(version).map { it.name }
    if (invalidConfigurationEntityNames.isNotEmpty()) {
      logger.warn { "Publish version failed: invalid configuration entities: $invalidConfigurationEntityNames" }
      return InvalidConfigurationError(invalidConfigurationEntityNames).left()
    }
    val invalidReportNames = version.reports.filter { ReportDefinitionParser.parse(it.definition, version.entityDefinitions).errors.isNotEmpty() }.map { it.name }
    if (invalidReportNames.isNotEmpty()) {
      logger.warn { "Publish version failed: invalid report definitions: $invalidReportNames" }
      return InvalidReportsError(invalidReportNames).left()
    }
    val publishedVersion = version.copy(versionNumber = versionNumber, releaseNotes = trimmedReleaseNotes, status = AppVersionStatus.PUBLISHED)
    appVersionRepository.save(publishedVersion)
    logger.info { "App version published: ${versionNumber.value} (${version.id.value})" }
    if (latestPublished != null && !hasBreaking) {
      autoUpgradeInstallations(AppId(appId), latestPublished.versionNumber, versionNumber)
    }
    navigationCache.invalidateAll()
    return publishedVersion.right()
  }

  /**
   * Enqueues one [DomainOutboxEvent.AutoUpgradeInstallation] per installation of the same major as [newVersionNumber] that is not on it
   * yet - not only those on [previousVersionNumber], so an installation left behind (e.g. by two quick publishes, or a failed upgrade)
   * catches up, migrating across every skipped version. Installations of an older major stay put: crossing a breaking version needs the
   * user's confirmation. Each installation is migrated and
   * upgraded independently in the background by [handle] — see docs/adr/0019-persistent-outbox-for-long-running-domain-operations.md
   * ("Relationship to ADR 0018"). A failed migration only affects its own installation's outbox task, isolating failures the same
   * way the previous inline `forEach` did.
   */
  private fun autoUpgradeInstallations(appId: AppId, previousVersionNumber: VersionNumber?, newVersionNumber: VersionNumber) {
    if (previousVersionNumber == null) return
    val installations = installedAppRepository.findAllByAppId(appId)
    // Test installations stay pinned to the version the Developer explicitly chose for them.
    val toUpgrade = installations.filter {
      !it.isTest && it.installedVersionNumber != newVersionNumber && it.installedVersionNumber.major != null && it.installedVersionNumber.major == newVersionNumber.major
    }
    toUpgrade.forEach { installedApp ->
      outbox.enqueue(
        DomainOutboxEvent.AutoUpgradeInstallation(
          installedAppId = installedApp.id.value,
          appId = appId.value,
          fromVersionNumber = installedApp.installedVersionNumber.value,
          toVersionNumber = newVersionNumber.value,
        ),
      )
    }
    if (toUpgrade.isNotEmpty()) {
      logger.info { "Auto-upgrade enqueued for ${toUpgrade.size} installation(s) of app ${appId.value} from ${previousVersionNumber.value} to ${newVersionNumber.value}" }
    }
  }

  override fun handle(event: DomainOutboxEvent.AutoUpgradeInstallation): Either<DomainError, Unit> {
    val installedAppId = InstalledAppId(event.installedAppId)
    val installedApp = installedAppRepository.findById(installedAppId) ?: run {
      logger.info { "Auto-upgrade handler: installation already gone, treating as already processed: ${event.installedAppId}" }
      return Unit.right()
    }
    val fromVersionNumber = VersionNumber(event.fromVersionNumber)
    if (installedApp.installedVersionNumber != fromVersionNumber) {
      logger.info { "Auto-upgrade handler: installedAppId=${event.installedAppId} no longer on expected version ${event.fromVersionNumber}, skipping" }
      return Unit.right()
    }
    val toVersionNumber = VersionNumber(event.toVersionNumber)
    return appVersionMigration.migrateInstallation(installedAppId, AppId(event.appId), fromVersionNumber, toVersionNumber).fold(
      ifLeft = { error ->
        logger.warn { "Auto-upgrade failed for installedAppId=${event.installedAppId}: migration failed (${error.code}) — staying on ${event.fromVersionNumber}" }
        error.left()
      },
      ifRight = {
        installedAppRepository.save(installedApp.copy(installedVersionNumber = toVersionNumber))
        appConfiguration.ensureConfiguration(installedAppId)
        enqueueAggregationRecompute(installedAppId, AppId(event.appId), toVersionNumber)
        logger.info { "Auto-upgraded installedAppId=${event.installedAppId} from ${event.fromVersionNumber} to ${event.toVersionNumber}" }
        Unit.right()
      },
    )
  }

  /**
   * A structural AggregationDefinition change only ever reaches an existing installation via a Version publish +
   * auto-upgrade (there is no separate, direct edit path for an already-installed AggregationDefinition) - so once
   * an installation has migrated onto [toVersionNumber], every aggregation declared there is enqueued for a full
   * outbox recompute (see docs/adr/0020-aggregation-definitions.md), covering both a changed AggregationDefinition
   * and the App-Version migration itself invalidating previously computed values.
   */
  private fun enqueueAggregationRecompute(installedAppId: InstalledAppId, appId: AppId, toVersionNumber: VersionNumber) {
    val entityDefinitions = appVersionRepository.findByAppIdAndVersionNumber(appId, toVersionNumber)?.entityDefinitions.orEmpty()
    val aggregationDefinitionIds = entityDefinitions.flatMap { it.aggregations }.map { it.id }.distinct()
    aggregationDefinitionIds.forEach { aggregationDefinitionId ->
      outbox.enqueue(DomainOutboxEvent.RecomputeAggregation(installedAppId = installedAppId.value, aggregationDefinitionId = aggregationDefinitionId.value))
    }
    if (aggregationDefinitionIds.isNotEmpty()) {
      logger.info { "Aggregation recompute enqueued after auto-upgrade: installedAppId=${installedAppId.value} aggregations=${aggregationDefinitionIds.size}" }
    }
  }


  override fun deleteDraftVersion(appId: String, versionId: String): Either<DomainError, Unit> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    appVersionRepository.delete(version.id)
    logger.info { "Draft version deleted: $versionId from app $appId" }
    return Unit.right()
  }

  override fun computeVersionBump(appId: String, draftVersionId: String): Either<DomainError, VersionBumpResult> {
    appRepository.findById(AppId(appId)) ?: run {
      logger.warn { "Compute version bump failed: app not found: $appId" }
      return AppVersionError.APP_NOT_FOUND.left()
    }
    val draft = appVersionRepository.findById(AppVersionId(draftVersionId)) ?: run {
      logger.warn { "Compute version bump failed: version not found: $draftVersionId" }
      return AppVersionError.VERSION_NOT_FOUND.left()
    }
    if (draft.appId != AppId(appId)) {
      logger.warn { "Compute version bump failed: version $draftVersionId does not belong to app $appId" }
      return AppVersionError.VERSION_NOT_FOUND.left()
    }
    if (draft.status != AppVersionStatus.DRAFT) {
      logger.warn { "Compute version bump failed: version $draftVersionId is not in DRAFT status" }
      return AppVersionError.VERSION_NOT_IN_DRAFT.left()
    }
    val latestPublished = appVersionRepository.findAllByAppId(AppId(appId))
      .filter { it.status == AppVersionStatus.PUBLISHED }
      .maxByOrNull { it.createdAt }
    if (latestPublished == null) {
      val firstVersion = VersionNumber(FIRST_VERSION)
      logger.info { "Compute version bump: first release for app $appId → $FIRST_VERSION" }
      return VersionBumpResult(
        hasBreakingChanges = false,
        hasChanges = true,
        suggestedVersionOnBreaking = firstVersion,
        suggestedVersionOnFeature = firstVersion,
        suggestedVersionOnBugfix = firstVersion,
      ).right()
    }
    val hasChanges = hasAnyChanges(latestPublished, draft)
    val hasBreaking = resolveBreakingChanges(AppId(appId), latestPublished, draft)
    val draftEntityIds = draft.entityDefinitions.map { it.id }.toSet()
    val breakingEntityIds = if (hasBreaking) breakingChangeEntityIds(latestPublished, draft).intersect(draftEntityIds) else emptySet()
    val breakingPropertyIds = if (hasBreaking) breakingChangePropertyIds(latestPublished, draft) else emptySet()
    val latestVersionNumber = latestPublished.versionNumber ?: run {
      logger.warn { "Compute version bump failed: latest published version has no version number for app $appId" }
      return AppVersionError.VERSION_NOT_FOUND.left()
    }
    val (onBreaking, onFeature, onBugfix) = nextVersions(latestVersionNumber)
    logger.info { "Compute version bump for app $appId: hasChanges=$hasChanges, breaking=$hasBreaking, breaking→${onBreaking.value}, feature→${onFeature.value}, bugfix→${onBugfix.value}" }
    return VersionBumpResult(
      hasBreakingChanges = hasBreaking,
      hasChanges = hasChanges,
      suggestedVersionOnBreaking = onBreaking,
      suggestedVersionOnFeature = onFeature,
      suggestedVersionOnBugfix = onBugfix,
      breakingEntityIds = breakingEntityIds,
      breakingPropertyIds = breakingPropertyIds,
    ).right()
  }

  override fun addEntity(appId: String, versionId: String, name: String): Either<DomainError, AppVersion> {
    if (name.isBlank()) {
      logger.warn { "Add entity failed: blank name" }
      return AppVersionError.BLANK_INPUT.left()
    }
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    if (version.entityDefinitions.any { it.name.equals(name.trim(), ignoreCase = true) }) {
      logger.warn { "Add entity failed: entity name already exists: $name in version $versionId" }
      return AppVersionError.ENTITY_NAME_ALREADY_EXISTS.left()
    }
    val newEntity = EntityDefinition(id = EntityDefinitionId(UUID.randomUUID().toString()), name = name.trim())
    val updated = version.copy(entityDefinitions = version.entityDefinitions + newEntity)
    appVersionRepository.save(updated)
    logger.info { "Entity added: ${name.trim()} to version $versionId" }
    return updated.right()
  }

  override fun deleteEntity(appId: String, versionId: String, entityId: String): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    if (version.entityDefinitions.none { it.id.value == entityId }) {
      logger.warn { "Delete entity failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val remainingEntities = version.entityDefinitions.filter { it.id.value != entityId }.map { entity ->
      entity.copy(properties = entity.properties.map { prop -> if (prop.targetEntityId?.value == entityId) prop.copy(targetEntityId = null) else prop })
    }
    val updated = version.copy(entityDefinitions = remainingEntities)
    appVersionRepository.save(updated)
    logger.info { "Entity deleted: $entityId from version $versionId" }
    return updated.right()
  }

  override fun reorderEntities(appId: String, versionId: String, entityIds: List<String>): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val existingIds = version.entityDefinitions.map { it.id.value }.toSet()
    if (existingIds != entityIds.toSet() || entityIds.size != version.entityDefinitions.size) {
      logger.warn { "Reorder entities failed: entity IDs mismatch in version $versionId" }
      return AppVersionError.ENTITY_IDS_MISMATCH.left()
    }
    val entityById = version.entityDefinitions.associateBy { it.id.value }
    val reordered = entityIds.mapNotNull { entityById[it] }
    val updated = version.copy(entityDefinitions = reordered)
    appVersionRepository.save(updated)
    logger.info { "Entities reordered in version $versionId" }
    return updated.right()
  }

  override fun updateEntitySortCriteria(
    appId: String,
    versionId: String,
    entityId: String,
    sortBy: List<SortCriteria>,
  ): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Update entity sort criteria failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val propIds = entity.properties.map { it.id.value }.toSet()
    val validSortBy = sortBy.filter { it.propertyId in propIds }
    val updatedEntity = entity.copy(sortBy = validSortBy)
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Entity sort criteria updated: $entityId in version $versionId (${validSortBy.size} criteria)" }
    return updated.right()
  }

  override fun updateEntityDisplayText(
    appId: String,
    versionId: String,
    entityId: String,
    displayText: String?,
  ): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Update entity display text failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val trimmedDisplayText = displayText?.trim()?.takeIf { it.isNotBlank() }
    if (trimmedDisplayText != null) {
      val nonNullablePropNames = entity.properties.filter { !it.nullable }.map { it.name }.toSet()
      val usedPropNames = extractPropertyNames(trimmedDisplayText)
      val invalidPropNames = usedPropNames - nonNullablePropNames
      if (invalidPropNames.isNotEmpty()) {
        logger.warn { "Update entity display text failed: template references nullable/unknown properties: $invalidPropNames in entity $entityId" }
        return AppVersionError.DISPLAY_TEXT_USES_NULLABLE_PROPERTY.left()
      }
      DisplayTextExpressions.validate(entity, trimmedDisplayText)?.let { error ->
        logger.warn { "Update entity display text failed: invalid expression in entity $entityId: ${error.reason} ${error.args}" }
        return error.left()
      }
    }
    val updatedEntity = entity.copy(displayText = trimmedDisplayText)
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Entity display text updated: $entityId in version $versionId" }
    return updated.right()
  }

  override fun setEntityConfiguration(appId: String, versionId: String, entityId: String, configuration: Boolean): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Set entity configuration failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    if (configuration && version.entityDefinitions.any { it.configuration && it.id != entity.id }) {
      logger.warn { "Set entity configuration failed: version $versionId already has a configuration entity" }
      return AppVersionError.CONFIGURATION_ALREADY_DEFINED.left()
    }
    if (configuration && isReferenced(version, entity.id)) {
      logger.warn { "Set entity configuration failed: entity $entityId is the target of a REF property in version $versionId" }
      return AppVersionError.CONFIGURATION_REFERENCED.left()
    }
    val updated = version.withEntity(entity.copy(configuration = configuration))
    appVersionRepository.save(updated)
    logger.info { "Entity configuration flag set: $entityId in version $versionId (configuration=$configuration)" }
    return updated.right()
  }

  /** Whether any (nested or LIST item) REF property of [version] targets [entityId]. */
  private fun isReferenced(version: AppVersion, entityId: EntityDefinitionId): Boolean {
    fun targets(properties: List<Property>): Boolean = properties.any { it.targetEntityId == entityId || targets(it.nestedProperties) }
    return version.entityDefinitions.any { targets(it.properties) }
  }

  /**
   * Configuration Entities (ADR 0027) that cannot be published: all of them if there are several, those targeted by a REF property, and
   * those with a required property the object could not be created with on install (no default/smart default, or a required OBJECT whose
   * required nested properties lack a default; REF and LIST properties have no default and must be nullable).
   */
  private fun invalidConfigurationEntities(version: AppVersion): List<EntityDefinition> {
    val configurations = version.entityDefinitions.filter { it.configuration }
    if (configurations.size > 1) return configurations
    return configurations.filter { entity -> isReferenced(version, entity.id) || entity.properties.any { !creatableFromDefaults(it, topLevel = true) } }
  }

  private fun creatableFromDefaults(property: Property, topLevel: Boolean): Boolean = when {
    property.nullable || property.type == PropertyType.BOOLEAN -> true
    property.type == PropertyType.OBJECT -> property.nestedProperties.all { creatableFromDefaults(it, topLevel = false) }
    property.default != null -> true
    else -> topLevel && property.smartDefault != null
  }

  override fun addMigrationStep(appId: String, versionId: String, entityId: String, input: MigrationStepInput): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Add migration step failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val step = parseMigrationStep(MigrationStepId(UUID.randomUUID().toString()), entity, input).fold({ return it.left() }, { it })
    val previousEntity = latestPublishedVersion(AppId(appId))?.entityDefinitions?.find { it.id == entity.id }
    validateMigrationStep(previousEntity, entity, step)?.let { error ->
      logger.warn { "Add migration step failed: $error in entity $entityId" }
      return error.left()
    }
    val updatedEntity = entity.copy(migrationSteps = entity.migrationSteps + step)
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Migration step added: ${step.id.value} (${input.type}) to entity $entityId in version $versionId" }
    return updated.right()
  }

  override fun updateMigrationStep(appId: String, versionId: String, entityId: String, stepId: String, input: MigrationStepInput): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Update migration step failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val existingStep = entity.migrationSteps.find { it.id.value == stepId } ?: run {
      logger.warn { "Update migration step failed: step not found: $stepId in entity $entityId" }
      return AppVersionError.MIGRATION_STEP_NOT_FOUND.left()
    }
    val step = parseMigrationStep(existingStep.id, entity, input).fold({ return it.left() }, { it })
    val previousEntity = latestPublishedVersion(AppId(appId))?.entityDefinitions?.find { it.id == entity.id }
    validateMigrationStep(previousEntity, entity, step, ignoringStepId = existingStep.id)?.let { error ->
      logger.warn { "Update migration step failed: $error in entity $entityId" }
      return error.left()
    }
    val updatedEntity = entity.copy(migrationSteps = entity.migrationSteps.map { if (it.id == existingStep.id) step else it })
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Migration step updated: $stepId (${input.type}) in entity $entityId in version $versionId" }
    return updated.right()
  }

  override fun deleteMigrationStep(appId: String, versionId: String, entityId: String, stepId: String): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Delete migration step failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    if (entity.migrationSteps.none { it.id.value == stepId }) {
      logger.warn { "Delete migration step failed: step not found: $stepId in entity $entityId" }
      return AppVersionError.MIGRATION_STEP_NOT_FOUND.left()
    }
    val updatedEntity = entity.copy(migrationSteps = entity.migrationSteps.filter { it.id.value != stepId })
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Migration step deleted: $stepId from entity $entityId in version $versionId" }
    return updated.right()
  }

  override fun reorderMigrationSteps(appId: String, versionId: String, entityId: String, stepIds: List<String>): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Reorder migration steps failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val existingIds = entity.migrationSteps.map { it.id.value }.toSet()
    if (stepIds.toSet() != existingIds || stepIds.size != entity.migrationSteps.size) {
      logger.warn { "Reorder migration steps failed: IDs mismatch for entity $entityId" }
      return AppVersionError.MIGRATION_STEP_IDS_MISMATCH.left()
    }
    val reordered = stepIds.mapNotNull { id -> entity.migrationSteps.find { it.id.value == id } }
    val updatedEntity = entity.copy(migrationSteps = reordered)
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Migration steps reordered in entity $entityId in version $versionId" }
    return updated.right()
  }

  /**
   * Proposes a [MigrationStep] for every Property change between the last published Version and [entityId]'s draft shape that
   * is breaking (see [propertyChangeReasons]) but not yet covered by an existing step. A Property with several simultaneous
   * reasons only gets one suggestion, in priority order (type change, unit change, became required, tightened constraint) since
   * only one step may target a given Property anyway. Removed/added Property pairs (a delete-and-replace) are suggested as a
   * `CopyValue`, preferring a pairing whose types are convertible; a fixed `value`/`sourceGranularity` is deliberately left blank
   * for the Developer to fill in the editor rather than guessed. Returns an empty list once every breaking change already has a
   * step, or if there is no predecessor Version to compare against.
   */
  override fun suggestMigrationSteps(appId: String, versionId: String, entityId: String): Either<DomainError, List<MigrationStepInput>> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Suggest migration steps failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val previousEntity = latestPublishedVersion(AppId(appId))?.entityDefinitions?.find { it.id == entity.id } ?: return emptyList<MigrationStepInput>().right()

    val coveredPropertyIds = entity.migrationSteps.map { it.coveredPropertyId }.toSet()
    val suggestions = mutableListOf<MigrationStepInput>()

    for (draftProp in entity.properties) {
      if (draftProp.id in coveredPropertyIds) continue
      val publishedProp = previousEntity.properties.find { it.id == draftProp.id } ?: continue
      val reasons = propertyChangeReasons(publishedProp, draftProp)
      val suggestion = when {
        PropertyChangeReason.TYPE_CHANGED in reasons && ValueConversion.isConvertible(publishedProp.type, draftProp.type) ->
          MigrationStepInput(type = "CONVERT_TYPE", propertyId = draftProp.id.value)
        PropertyChangeReason.UNIT_ADDED_OR_CHANGED in reasons -> MigrationStepInput(type = "CONVERT_UNIT", propertyId = draftProp.id.value)
        PropertyChangeReason.BECAME_REQUIRED in reasons -> MigrationStepInput(type = "FILL_EMPTY_VALUE", propertyId = draftProp.id.value)
        PropertyChangeReason.CONSTRAINT_TIGHTENED in reasons -> MigrationStepInput(type = "ADJUST_TO_CONSTRAINTS", propertyId = draftProp.id.value)
        else -> null
      }
      if (suggestion != null) suggestions += suggestion
    }

    val copyValueSourceIds = entity.migrationSteps.filterIsInstance<MigrationStep.CopyValue>().map { it.sourcePropertyId }.toSet()
    val copyValueTargetIds = entity.migrationSteps.filterIsInstance<MigrationStep.CopyValue>().map { it.targetPropertyId }.toSet()
    val draftPropertyIds = entity.properties.map { it.id }.toSet()
    val previousPropertyIds = previousEntity.properties.map { it.id }.toSet()
    val removedProperties = previousEntity.properties.filter { it.id !in draftPropertyIds && it.id !in copyValueSourceIds }
    val unmatchedAddedProperties = entity.properties.filter { it.id !in previousPropertyIds && it.id !in copyValueTargetIds }.toMutableList()
    for (removedProperty in removedProperties) {
      val match = unmatchedAddedProperties.find { ValueConversion.isConvertible(removedProperty.type, it.type) } ?: unmatchedAddedProperties.firstOrNull() ?: continue
      unmatchedAddedProperties.remove(match)
      suggestions += MigrationStepInput(type = "COPY_VALUE", sourcePropertyId = removedProperty.id.value, targetPropertyId = match.id.value)
    }

    return suggestions.right()
  }

  override fun resolveMigrationPreviewSample(appId: String, versionId: String, entityId: String, index: Int): Either<DomainError, MigrationPreviewSample> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Resolve migration preview sample failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val previousEntity = latestPublishedVersion(AppId(appId))?.entityDefinitions?.find { it.id == entity.id }
      ?: return MigrationPreviewSample(0, null).right()
    return appVersionMigration.resolveMigrationPreviewSample(AppId(appId), previousEntity, entity, index).right()
  }

  private fun latestPublishedVersion(appId: AppId): AppVersion? =
    appVersionRepository.findAllByAppId(appId).filter { it.status == AppVersionStatus.PUBLISHED }.maxByOrNull { it.createdAt }

  private fun parseMigrationStep(
    id: MigrationStepId,
    entity: EntityDefinition,
    input: MigrationStepInput,
  ): Either<AppVersionError, MigrationStep> = when (input.type.trim().uppercase()) {
    "CONVERT_TYPE" -> {
      val propertyId = input.propertyId?.takeIf { it.isNotBlank() } ?: return AppVersionError.BLANK_INPUT.left()
      MigrationStep.ConvertType(id, PropertyId(propertyId)).right()
    }
    "COPY_VALUE" -> {
      val sourcePropertyId = input.sourcePropertyId?.takeIf { it.isNotBlank() } ?: return AppVersionError.BLANK_INPUT.left()
      val targetPropertyId = input.targetPropertyId?.takeIf { it.isNotBlank() } ?: return AppVersionError.BLANK_INPUT.left()
      MigrationStep.CopyValue(id, PropertyId(sourcePropertyId), PropertyId(targetPropertyId)).right()
    }
    "CONVERT_UNIT" -> {
      val propertyId = input.propertyId?.takeIf { it.isNotBlank() } ?: return AppVersionError.BLANK_INPUT.left()
      val targetUnit = entity.properties.find { it.id.value == propertyId }?.unit ?: return AppVersionError.MIGRATION_STEP_UNIT_REQUIRED.left()
      val sourceGranularity = granularityByName(targetUnit.family, input.sourceGranularity) ?: return AppVersionError.MIGRATION_STEP_UNIT_GRANULARITY_INVALID.left()
      MigrationStep.ConvertUnit(id, PropertyId(propertyId), sourceGranularity).right()
    }
    "FILL_EMPTY_VALUE" -> {
      val propertyId = input.propertyId?.takeIf { it.isNotBlank() } ?: return AppVersionError.BLANK_INPUT.left()
      MigrationStep.FillEmptyValue(id, PropertyId(propertyId), input.value?.trim()?.takeIf { it.isNotBlank() }).right()
    }
    "ADJUST_TO_CONSTRAINTS" -> {
      val propertyId = input.propertyId?.takeIf { it.isNotBlank() } ?: return AppVersionError.BLANK_INPUT.left()
      MigrationStep.AdjustToConstraints(id, PropertyId(propertyId)).right()
    }
    else -> AppVersionError.MIGRATION_STEP_TYPE_INVALID.left()
  }

  /** The property a [MigrationStep] writes its (possibly converted) value into — used to detect two steps of the same Entity targeting the same property. */
  private fun migrationStepTargetPropertyId(step: MigrationStep): PropertyId = when (step) {
    is MigrationStep.ConvertType -> step.propertyId
    is MigrationStep.CopyValue -> step.targetPropertyId
    is MigrationStep.ConvertUnit -> step.propertyId
    is MigrationStep.FillEmptyValue -> step.propertyId
    is MigrationStep.AdjustToConstraints -> step.propertyId
  }

  /**
   * Validates [step] against [previousEntity] (the Entity's shape in the last published Version, `null` if there is none yet) and [entity]
   * (the draft): its source property must exist in [previousEntity] and its target in [entity] (both top-level only, and the same property
   * for every kind except [MigrationStep.CopyValue]), the source/target type pair must be convertible (see [ValueConversion.isConvertible] -
   * trivially true when source and target are the same property), and no other step of [entity] (other than [ignoringStepId], when updating
   * an existing one) may already target the same property. [MigrationStep.ConvertUnit] additionally requires the target property to carry a
   * unit whose family matches [MigrationStep.ConvertUnit.sourceGranularity]'s, and [MigrationStep.FillEmptyValue] requires its fixed value
   * (if set) to satisfy the target property's own constraints, or - if unset - the target property to have a default configured. Returns the
   * specific [AppVersionError], or `null` if the step is valid.
   */
  private fun validateMigrationStep(
    previousEntity: EntityDefinition?,
    entity: EntityDefinition,
    step: MigrationStep,
    ignoringStepId: MigrationStepId? = null,
  ): AppVersionError? {
    val sourcePropertyId = when (step) {
      is MigrationStep.CopyValue -> step.sourcePropertyId
      else -> migrationStepTargetPropertyId(step)
    }
    val targetPropertyId = migrationStepTargetPropertyId(step)
    val sourceProperty = previousEntity?.properties?.find { it.id == sourcePropertyId } ?: return AppVersionError.MIGRATION_STEP_SOURCE_PROPERTY_NOT_FOUND
    val targetProperty = entity.properties.find { it.id == targetPropertyId } ?: return AppVersionError.MIGRATION_STEP_TARGET_PROPERTY_NOT_FOUND
    if (!ValueConversion.isConvertible(sourceProperty.type, targetProperty.type)) return AppVersionError.MIGRATION_STEP_TYPE_NOT_CONVERTIBLE
    val targetAlreadyUsed = entity.migrationSteps.any { it.id != ignoringStepId && migrationStepTargetPropertyId(it) == targetPropertyId }
    if (targetAlreadyUsed) return AppVersionError.MIGRATION_STEP_TARGET_ALREADY_USED
    return when (step) {
      is MigrationStep.ConvertUnit -> {
        val unit = targetProperty.unit ?: return AppVersionError.MIGRATION_STEP_UNIT_REQUIRED
        if (step.sourceGranularity.family != unit.family) AppVersionError.MIGRATION_STEP_UNIT_GRANULARITY_INVALID else null
      }
      is MigrationStep.FillEmptyValue -> validateFillEmptyValue(targetProperty, step)
      else -> null
    }
  }

  private fun validateFillEmptyValue(targetProperty: Property, step: MigrationStep.FillEmptyValue): AppVersionError? {
    val value = step.value
    if (value == null) {
      return if (targetProperty.default == null) AppVersionError.MIGRATION_STEP_FILL_VALUE_INVALID else null
    }
    val parsedValue = parseDefaultValue(targetProperty.type, value) ?: return AppVersionError.MIGRATION_STEP_FILL_VALUE_INVALID
    val violations = propertyConstraint.checkValue(targetProperty, parsedValue, emptyList())
    return if (violations.isNotEmpty()) AppVersionError.MIGRATION_STEP_FILL_VALUE_INVALID else null
  }

  /** Whether any of [entity]'s migration steps is no longer valid against [previousEntity] — see [validateMigrationStep]. */
  private fun hasInvalidMigrationSteps(previousEntity: EntityDefinition?, entity: EntityDefinition): Boolean =
    entity.migrationSteps.any { validateMigrationStep(previousEntity, entity, it, ignoringStepId = it.id) != null }

  override fun addProperty(
    appId: String,
    versionId: String,
    entityId: String,
    name: String,
    type: String,
    nullable: Boolean,
    targetEntityId: String?,
    listItemType: String?,
    path: List<String>,
  ): Either<DomainError, AppVersion> {
    if (name.isBlank()) {
      logger.warn { "Add property failed: blank name" }
      return AppVersionError.BLANK_INPUT.left()
    }
    val propertyType = runCatching { PropertyType.valueOf(type.uppercase()) }.getOrNull() ?: run {
      logger.warn { "Add property failed: invalid type: $type" }
      return AppVersionError.INVALID_PROPERTY_TYPE.left()
    }
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Add property failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val siblings = propertiesAtPath(entity, path) ?: run {
      logger.warn { "Add property failed: invalid path $path in entity $entityId" }
      return AppVersionError.PROPERTY_NOT_FOUND.left()
    }
    if (siblings.any { it.name.equals(name.trim(), ignoreCase = true) }) {
      logger.warn { "Add property failed: property name already exists: $name in entity $entityId" }
      return AppVersionError.PROPERTY_NAME_ALREADY_EXISTS.left()
    }
    val resolvedItemType = if (propertyType == PropertyType.LIST) {
      parseListItemType(listItemType).fold({ return it.left() }, { it })
    } else if (!listItemType.isNullOrBlank()) {
      logger.warn { "Add property failed: type $propertyType does not support list item type" }
      return AppVersionError.LIST_ITEM_TYPE_NOT_SUPPORTED.left()
    } else {
      null
    }
    if (!objectListAllowed(entity, path, propertyType, resolvedItemType)) {
      logger.warn { "Add property failed: type $propertyType<$resolvedItemType> not supported at path $path (LIST of OBJECTs top-level only, simple item fields)" }
      return AppVersionError.OBJECT_LIST_NOT_SUPPORTED.left()
    }
    val targetEntityRequired = propertyType == PropertyType.REF || resolvedItemType == PropertyType.REF
    val resolvedTargetEntityId = resolveTargetEntity(version, targetEntityRequired, targetEntityId).fold({ return it.left() }, { it })
    val newProperty = Property(
      id = PropertyId(UUID.randomUUID().toString()),
      name = name.trim(),
      type = propertyType,
      nullable = nullable,
      targetEntityId = resolvedTargetEntityId,
      listItemType = resolvedItemType,
    )
    val updatedEntity = withPropertiesAtPath(entity, path) { (it + newProperty).right() }.fold({ return it.left() }, { it })
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Property added: ${name.trim()} ($type) to entity $entityId in version $versionId" }
    return updated.right()
  }

  override fun updateProperty(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    name: String,
    type: String,
    nullable: Boolean,
    path: List<String>,
  ): Either<DomainError, AppVersion> {
    if (name.isBlank()) {
      logger.warn { "Update property failed: blank name" }
      return AppVersionError.BLANK_INPUT.left()
    }
    val propertyType = runCatching { PropertyType.valueOf(type.uppercase()) }.getOrNull() ?: run {
      logger.warn { "Update property failed: invalid type: $type" }
      return AppVersionError.INVALID_PROPERTY_TYPE.left()
    }
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Update property failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val siblings = propertiesAtPath(entity, path) ?: run {
      logger.warn { "Update property failed: invalid path $path in entity $entityId" }
      return AppVersionError.PROPERTY_NOT_FOUND.left()
    }
    val property = siblings.find { it.id.value == propertyId } ?: run {
      logger.warn { "Update property failed: property not found: $propertyId in entity $entityId" }
      return AppVersionError.PROPERTY_NOT_FOUND.left()
    }
    if (siblings.any { it.id.value != propertyId && it.name.equals(name.trim(), ignoreCase = true) }) {
      logger.warn { "Update property failed: property name already exists: $name in entity $entityId" }
      return AppVersionError.PROPERTY_NAME_ALREADY_EXISTS.left()
    }
    val constraintsToKeep = if (propertyType == property.type) property.constraints else emptySet()
    val listItemTypeToKeep = if (propertyType == PropertyType.LIST) property.listItemType else null
    if (!objectListAllowed(entity, path, propertyType, listItemTypeToKeep)) {
      logger.warn { "Update property failed: type $propertyType not supported at path $path (LIST of OBJECTs top-level only, simple item fields)" }
      return AppVersionError.OBJECT_LIST_NOT_SUPPORTED.left()
    }
    val itemConstraintsToKeep = if (propertyType == PropertyType.LIST) property.itemConstraints else emptySet()
    val targetEntityIdToKeep = if (propertyType == PropertyType.REF || listItemTypeToKeep == PropertyType.REF) property.targetEntityId else null
    val keepsNested = propertyType == PropertyType.OBJECT || (propertyType == PropertyType.LIST && listItemTypeToKeep == PropertyType.OBJECT)
    val nestedPropertiesToKeep = if (keepsNested) property.nestedProperties else emptyList()
    val updatedProperty = property.copy(
      name = name.trim(),
      type = propertyType,
      nullable = nullable,
      constraints = constraintsToKeep,
      targetEntityId = targetEntityIdToKeep,
      listItemType = listItemTypeToKeep,
      itemConstraints = itemConstraintsToKeep,
      nestedProperties = nestedPropertiesToKeep,
    )
    val updatedEntity = mutatePropertyAtPath(entity, path, propertyId) { updatedProperty.right() }.fold({ return it.left() }, { it })
    val newDisplayText = if (path.isEmpty() && nullable && !property.nullable) {
      removePropertyFromDisplayText(updatedEntity.displayText, property.name)
    } else {
      updatedEntity.displayText
    }
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity.copy(displayText = newDisplayText) else it })
    appVersionRepository.save(updated)
    logger.info { "Property updated: $propertyId (${name.trim()}, $type) in entity $entityId in version $versionId" }
    return updated.right()
  }

  override fun setPropertyConstraints(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    constraints: Set<PropertyConstraint>,
    path: List<String>,
  ): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Set property constraints failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    var validConstraints: Set<PropertyConstraint> = emptySet()
    val updatedEntity = mutatePropertyAtPath(entity, path, propertyId) { property ->
      val allowedConstraintClasses = property.type.availableConstraints().toSet()
      validConstraints = constraints.filter { c -> allowedConstraintClasses.any { it.isInstance(c) } }.toSet()
      property.copy(constraints = validConstraints).right()
    }.fold({ return it.left() }, { it })
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Property constraints set: $propertyId in entity $entityId in version $versionId (${validConstraints.size} constraints)" }
    return updated.right()
  }

  override fun setPropertyDefault(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    default: String?,
    path: List<String>,
  ): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Set property default failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val trimmedDefault = default?.takeIf { it.isNotBlank() }
    val updatedEntity = mutatePropertyAtPath(entity, path, propertyId) { property ->
      withPropertyDefault(property, propertyId, trimmedDefault)
    }.fold({ return it.left() }, { it })
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Property default set: $propertyId in entity $entityId in version $versionId (default=$trimmedDefault)" }
    return updated.right()
  }

  private fun withPropertyDefault(property: Property, propertyId: String, trimmedDefault: String?): Either<DomainError, Property> {
    if (!property.type.supportsDefault()) {
      logger.warn { "Set property default failed: type ${property.type} does not support defaults: $propertyId" }
      return AppVersionError.DEFAULT_NOT_SUPPORTED.left()
    }
    if (trimmedDefault != null && property.smartDefault != null) {
      logger.warn { "Set property default failed: property $propertyId already has a smart default set" }
      return AppVersionError.BOTH_DEFAULTS_SET.left()
    }
    if (trimmedDefault != null) {
      val parsedValue = parseDefaultValue(property.type, trimmedDefault) ?: run {
        logger.warn { "Set property default failed: invalid default value '$trimmedDefault' for type ${property.type}: $propertyId" }
        return AppVersionError.DEFAULT_VALUE_INVALID.left()
      }
      val violations = propertyConstraint.checkValue(property, parsedValue, emptyList())
      if (violations.isNotEmpty()) {
        logger.warn { "Set property default failed: constraint violations for default value '$trimmedDefault': $violations" }
        return AppVersionError.DEFAULT_VALUE_INVALID.left()
      }
    }
    return property.copy(default = trimmedDefault).right()
  }

  private fun parseDefaultValue(type: PropertyType, value: String): Any? = when (type) {
    PropertyType.LONG -> value.toLongOrNull()
    PropertyType.DOUBLE -> value.toDoubleOrNull()
    PropertyType.BOOLEAN -> if (value.equals("true", ignoreCase = true) || value.equals("false", ignoreCase = true)) {
      value.equals("true", ignoreCase = true)
    } else {
      null
    }
    else -> value
  }

  override fun setPropertySmartDefault(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    smartDefault: String?,
    path: List<String>,
  ): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Set property smart default failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val trimmedSmartDefault = smartDefault?.trim()?.takeIf { it.isNotBlank() }
    if (trimmedSmartDefault != null && path.isNotEmpty()) {
      logger.warn { "Set property smart default failed: smart defaults are only evaluated for top-level properties: $propertyId" }
      return AppVersionError.SMART_DEFAULT_NOT_SUPPORTED.left()
    }
    val updatedEntity = mutatePropertyAtPath(entity, path, propertyId) { property ->
      withPropertySmartDefault(property, propertyId, trimmedSmartDefault)
    }.fold({ return it.left() }, { it })
    if (trimmedSmartDefault != null) {
      val property = updatedEntity.properties.first { it.id.value == propertyId }
      EntityExpressions.validateSmartDefault(updatedEntity, property, trimmedSmartDefault, version.configurationEntity)?.let { error ->
        logger.warn { "Set property smart default failed: invalid expression for $propertyId: ${error.reason} ${error.args}" }
        return error.left()
      }
    }
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Property smart default set: $propertyId in entity $entityId in version $versionId (smartDefault=${trimmedSmartDefault?.let { "set" } ?: "cleared"})" }
    return updated.right()
  }

  private fun withPropertySmartDefault(property: Property, propertyId: String, trimmedSmartDefault: String?): Either<DomainError, Property> {
    if (trimmedSmartDefault != null && property.default != null) {
      logger.warn { "Set property smart default failed: property $propertyId already has a static default set" }
      return AppVersionError.BOTH_DEFAULTS_SET.left()
    }
    if (trimmedSmartDefault != null && !property.type.supportsSmartDefault()) {
      logger.warn { "Set property smart default failed: type ${property.type} does not support smart defaults: $propertyId" }
      return AppVersionError.SMART_DEFAULT_NOT_SUPPORTED.left()
    }
    // a stored Kotlin script (before ADR 0029) is replaced by the expression, or dropped when the smart default is cleared
    return property.copy(smartDefault = trimmedSmartDefault, legacySmartDefaultScript = null).right()
  }

  override fun setPropertyValueProposals(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    valueProposals: List<String>,
    path: List<String>,
  ): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Set property value proposals failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val siblings = propertiesAtPath(entity, path) ?: run {
      logger.warn { "Set property value proposals failed: invalid path $path in entity $entityId" }
      return AppVersionError.PROPERTY_NOT_FOUND.left()
    }
    val validProposalIds = siblings.map { it.id.value }.toSet()
    val updatedEntity = mutatePropertyAtPath(entity, path, propertyId) { property ->
      if (property.type != PropertyType.STRING) {
        logger.warn { "Set property value proposals failed: type ${property.type} does not support value proposals: $propertyId" }
        AppVersionError.VALUE_PROPOSALS_NOT_SUPPORTED.left()
      } else {
        val filteredProposals = valueProposals.filter { it in validProposalIds && it != propertyId }
        property.copy(valueProposals = filteredProposals).right()
      }
    }.fold({ return it.left() }, { it })
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Property value proposals set: $propertyId in entity $entityId in version $versionId" }
    return updated.right()
  }

  override fun setPropertyInputHints(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    step: Double?,
    quick: List<String>,
    hero: Boolean,
    prefill: Boolean,
    path: List<String>,
  ): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Set property input hints failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val updatedEntity = mutatePropertyAtPath(entity, path, propertyId) { property ->
      val numeric = property.type == PropertyType.LONG || property.type == PropertyType.DOUBLE
      if (step != null && (!numeric || !step.isFinite() || step <= 0.0)) {
        logger.warn { "Set property input hints failed: invalid step $step for type ${property.type}: $propertyId" }
        return@mutatePropertyAtPath AppVersionError.INPUT_HINT_STEP_INVALID.left()
      }
      val quickValues = quick.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
      if (quickValues.any { parseDefaultValue(property.type, it) == null }) {
        logger.warn { "Set property input hints failed: quick value does not fit type ${property.type}: $propertyId" }
        return@mutatePropertyAtPath AppVersionError.INPUT_HINT_QUICK_VALUE_INVALID.left()
      }
      property.copy(inputHints = PropertyInputHints(step = step, quick = quickValues, hero = hero, prefill = prefill)).right()
    }.fold({ return it.left() }, { it })
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Property input hints set: $propertyId in entity $entityId in version $versionId" }
    return updated.right()
  }

  override fun setPropertyReferenceLookup(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    lookupPropertyId: String?,
    autoCreate: Boolean,
  ): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Set property reference lookup failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val property = entity.properties.find { it.id.value == propertyId } ?: run {
      logger.warn { "Set property reference lookup failed: property not found: $propertyId in entity $entityId" }
      return AppVersionError.PROPERTY_NOT_FOUND.left()
    }
    if (property.type != PropertyType.REF) {
      logger.warn { "Set property reference lookup failed: type ${property.type} does not support a reference lookup: $propertyId" }
      return AppVersionError.REFERENCE_LOOKUP_NOT_SUPPORTED.left()
    }
    val lookup = lookupPropertyId?.takeIf { it.isNotBlank() }?.let { lookupId ->
      val target = version.entityDefinitions.find { it.id == property.targetEntityId }
      val lookupProperty = target?.properties?.find { it.id.value == lookupId }
      if (target == null || lookupProperty == null || !isValidReferenceLookupProperty(target, lookupProperty)) {
        logger.warn { "Set property reference lookup failed: $lookupId is no STRING sole unique key of the target of $propertyId" }
        return AppVersionError.REFERENCE_LOOKUP_PROPERTY_INVALID.left()
      }
      ReferenceLookup(propertyId = lookupProperty.id, autoCreate = autoCreate)
    }
    val updatedEntity = entity.copy(properties = entity.properties.map { if (it.id == property.id) it.copy(referenceLookup = lookup) else it })
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Property reference lookup set: $propertyId in entity $entityId in version $versionId (lookup=${lookup?.propertyId?.value}, autoCreate=${lookup?.autoCreate})" }
    return updated.right()
  }

  override fun setPropertyTargetEntity(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    targetEntityId: String?,
    path: List<String>,
  ): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Set property target entity failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    var resolvedTargetEntityId: EntityDefinitionId? = null
    val updatedEntity = mutatePropertyAtPath(entity, path, propertyId) { property ->
      withPropertyTargetEntity(version, property, propertyId, targetEntityId).map {
        resolvedTargetEntityId = it.targetEntityId
        it
      }
    }.fold({ return it.left() }, { it })
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Property target entity set: $propertyId in entity $entityId in version $versionId (targetEntityId=${resolvedTargetEntityId?.value})" }
    return updated.right()
  }

  private fun withPropertyTargetEntity(version: AppVersion, property: Property, propertyId: String, targetEntityId: String?): Either<DomainError, Property> {
    val targetEntityRequired = property.type == PropertyType.REF || (property.type == PropertyType.LIST && property.listItemType == PropertyType.REF)
    if (!targetEntityRequired) {
      logger.warn { "Set property target entity failed: type ${property.type} does not support target entity: $propertyId" }
      return AppVersionError.TARGET_ENTITY_NOT_SUPPORTED.left()
    }
    val resolvedTargetEntityId = resolveTargetEntity(version, targetEntityRequired, targetEntityId).fold({ return it.left() }, { it })
    val referenceLookup = property.referenceLookup.takeIf { resolvedTargetEntityId == property.targetEntityId }
    return property.copy(targetEntityId = resolvedTargetEntityId, referenceLookup = referenceLookup).right()
  }

  override fun setPropertyListItemType(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    listItemType: String?,
    path: List<String>,
  ): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Set property list item type failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    var parsedItemType: PropertyType? = null
    val updatedEntity = mutatePropertyAtPath(entity, path, propertyId) { property ->
      val withItemType = withPropertyListItemType(property, propertyId, listItemType).fold({ return@mutatePropertyAtPath it.left() }, { it })
      if (!objectListAllowed(entity, path, withItemType.type, withItemType.listItemType)) return@mutatePropertyAtPath AppVersionError.OBJECT_LIST_NOT_SUPPORTED.left()
      parsedItemType = withItemType.listItemType
      withItemType.right()
    }.fold({ return it.left() }, { it })
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Property list item type set: $propertyId in entity $entityId in version $versionId (listItemType=$parsedItemType)" }
    return updated.right()
  }

  private fun withPropertyListItemType(property: Property, propertyId: String, listItemType: String?): Either<DomainError, Property> {
    if (property.type != PropertyType.LIST) {
      logger.warn { "Set property list item type failed: type ${property.type} does not support list item type: $propertyId" }
      return AppVersionError.LIST_ITEM_TYPE_NOT_SUPPORTED.left()
    }
    val parsedItemType = parseListItemType(listItemType).fold({ return it.left() }, { it })
    val itemConstraintsToKeep = if (parsedItemType == property.listItemType) property.itemConstraints else emptySet()
    val targetEntityIdToKeep = if (parsedItemType == PropertyType.REF) property.targetEntityId else null
    val nestedPropertiesToKeep = if (parsedItemType == PropertyType.OBJECT) property.nestedProperties else emptyList()
    return property.copy(
      listItemType = parsedItemType,
      itemConstraints = itemConstraintsToKeep,
      targetEntityId = targetEntityIdToKeep,
      nestedProperties = nestedPropertiesToKeep,
    ).right()
  }

  override fun setPropertyItemConstraints(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    itemConstraints: Set<PropertyConstraint>,
    path: List<String>,
  ): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Set property item constraints failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    var validConstraints: Set<PropertyConstraint> = emptySet()
    val updatedEntity = mutatePropertyAtPath(entity, path, propertyId) { property ->
      val itemType = property.listItemType
      if (property.type != PropertyType.LIST || itemType == null) {
        logger.warn { "Set property item constraints failed: type ${property.type} does not support item constraints: $propertyId" }
        AppVersionError.LIST_ITEM_TYPE_NOT_SUPPORTED.left()
      } else {
        val allowedConstraintClasses = itemType.availableItemConstraints().toSet()
        validConstraints = itemConstraints.filter { c -> allowedConstraintClasses.any { it.isInstance(c) } }.toSet()
        property.copy(itemConstraints = validConstraints).right()
      }
    }.fold({ return it.left() }, { it })
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Property item constraints set: $propertyId in entity $entityId in version $versionId (${validConstraints.size} constraints)" }
    return updated.right()
  }

  override fun setPropertyUnit(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    family: String?,
    storageGranularity: String?,
    defaultGranularity: String?,
    path: List<String>,
    maxDisplayGranularity: String?,
  ): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Set property unit failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    var resolvedUnit: PropertyUnit? = null
    val updatedEntity = mutatePropertyAtPath(entity, path, propertyId) { property ->
      withPropertyUnit(property, propertyId, family, storageGranularity, defaultGranularity, maxDisplayGranularity).map {
        resolvedUnit = it.unit
        it
      }
    }.fold({ return it.left() }, { it })
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Property unit set: $propertyId in entity $entityId in version $versionId (unit=${resolvedUnit?.let { "${it.family}/${it.storageGranularity}" } ?: "cleared"})" }
    return updated.right()
  }

  private fun withPropertyUnit(
    property: Property,
    propertyId: String,
    family: String?,
    storageGranularity: String?,
    defaultGranularity: String?,
    maxDisplayGranularity: String?,
  ): Either<DomainError, Property> {
    val trimmedFamily = family?.trim()?.takeIf { it.isNotBlank() } ?: return property.copy(unit = null).right()
    if (!property.type.supportsUnit()) {
      logger.warn { "Set property unit failed: type ${property.type} does not support units: $propertyId" }
      return AppVersionError.UNIT_NOT_SUPPORTED.left()
    }
    val parsedFamily = runCatching { UnitFamily.valueOf(trimmedFamily.uppercase()) }.getOrNull() ?: run {
      logger.warn { "Set property unit failed: invalid family: $family" }
      return AppVersionError.UNIT_FAMILY_INVALID.left()
    }
    val parsedStorageGranularity = parseGranularity(parsedFamily, storageGranularity) ?: run {
      logger.warn { "Set property unit failed: invalid storage granularity: $storageGranularity for family $parsedFamily" }
      return AppVersionError.UNIT_GRANULARITY_INVALID.left()
    }
    val parsedDefaultGranularity = parseGranularity(parsedFamily, defaultGranularity) ?: run {
      logger.warn { "Set property unit failed: invalid default granularity: $defaultGranularity for family $parsedFamily" }
      return AppVersionError.UNIT_GRANULARITY_INVALID.left()
    }
    val parsedMaxDisplayGranularity = maxDisplayGranularity(parsedStorageGranularity, maxDisplayGranularity).fold({ return it.left() }, { it })
    return property.copy(unit = PropertyUnit(parsedFamily, parsedStorageGranularity, parsedDefaultGranularity, parsedMaxDisplayGranularity)).right()
  }

  /** The optional largest display granularity of a unit stored in [storage]: of the same family and not finer than [storage]. */
  private fun maxDisplayGranularity(storage: Granularity, name: String?): Either<DomainError, Granularity?> {
    val trimmed = name?.trim()?.takeIf { it.isNotEmpty() } ?: return null.right()
    val granularity = parseGranularity(storage.family, trimmed)?.takeIf { PropertyUnit.isValidMaxDisplayGranularity(storage, it) } ?: run {
      logger.warn { "Unit rejected: invalid max display granularity $trimmed for storage granularity $storage" }
      return AppVersionError.UNIT_MAX_DISPLAY_GRANULARITY_INVALID.left()
    }
    return granularity.right()
  }

  private fun parseGranularity(family: UnitFamily, value: String?): Granularity? = granularityByName(family, value)

  private fun parseListItemType(listItemType: String?): Either<DomainError, PropertyType> {
    val trimmedListItemType = listItemType?.trim()?.takeIf { it.isNotBlank() } ?: run {
      logger.warn { "Parse list item type failed: list item type is required" }
      return AppVersionError.LIST_ITEM_TYPE_REQUIRED.left()
    }
    val parsedItemType = runCatching { PropertyType.valueOf(trimmedListItemType.uppercase()) }.getOrNull()?.takeIf { it in PropertyType.LIST_ITEM_TYPES } ?: run {
      logger.warn { "Parse list item type failed: invalid item type: $trimmedListItemType" }
      return AppVersionError.LIST_ITEM_TYPE_INVALID.left()
    }
    return parsedItemType.right()
  }

  private fun resolveTargetEntity(version: AppVersion, requiresTargetEntity: Boolean, targetEntityId: String?): Either<DomainError, EntityDefinitionId?> {
    if (!requiresTargetEntity) return null.right()
    val trimmedTargetEntityId = targetEntityId?.trim()?.takeIf { it.isNotBlank() } ?: run {
      logger.warn { "Resolve target entity failed: target entity is required for Reference properties" }
      return AppVersionError.TARGET_ENTITY_REQUIRED.left()
    }
    val targetEntity = version.entityDefinitions.find { it.id.value == trimmedTargetEntityId } ?: run {
      logger.warn { "Resolve target entity failed: target entity not found: $trimmedTargetEntityId in version ${version.id.value}" }
      return AppVersionError.TARGET_ENTITY_NOT_FOUND.left()
    }
    if (targetEntity.configuration) {
      logger.warn { "Resolve target entity failed: target entity $trimmedTargetEntityId is the configuration entity of version ${version.id.value}" }
      return AppVersionError.CONFIGURATION_REFERENCED.left()
    }
    return targetEntity.id.right()
  }

  /**
   * Resolves the list of properties addressed by [path] (a chain of ancestor OBJECT property ids, root to immediate
   * parent) within [entity] and replaces it with the result of [transform], rebuilding every ancestor along the way.
   * An empty path addresses the entity's own top-level properties.
   */
  private fun withPropertiesAtPath(
    entity: EntityDefinition,
    path: List<String>,
    transform: (List<Property>) -> Either<DomainError, List<Property>>,
  ): Either<DomainError, EntityDefinition> =
    if (path.isEmpty()) {
      transform(entity.properties).map { entity.copy(properties = it) }
    } else {
      val parent = entity.properties.find { it.id.value == path.first() && it.hasNestedProperties }
        ?: return AppVersionError.PROPERTY_NOT_FOUND.left()
      withNestedPropertiesAtPath(parent, path.drop(1), transform).map { updatedParent ->
        entity.copy(properties = entity.properties.map { if (it.id.value == parent.id.value) updatedParent else it })
      }
    }

  private fun withNestedPropertiesAtPath(
    property: Property,
    path: List<String>,
    transform: (List<Property>) -> Either<DomainError, List<Property>>,
  ): Either<DomainError, Property> =
    if (path.isEmpty()) {
      transform(property.nestedProperties).map { property.copy(nestedProperties = it) }
    } else {
      val parent = property.nestedProperties.find { it.id.value == path.first() && it.hasNestedProperties }
        ?: return AppVersionError.PROPERTY_NOT_FOUND.left()
      withNestedPropertiesAtPath(parent, path.drop(1), transform).map { updatedParent ->
        property.copy(nestedProperties = property.nestedProperties.map { if (it.id.value == parent.id.value) updatedParent else it })
      }
    }

  /** Resolves the list of properties addressed by [path] within [entity], or null if the path does not resolve to nested OBJECT properties. */
  private fun propertiesAtPath(entity: EntityDefinition, path: List<String>): List<Property>? {
    var current = entity.properties
    for (id in path) {
      current = current.find { it.id.value == id && it.hasNestedProperties }?.nestedProperties ?: return null
    }
    return current
  }

  /**
   * Whether a property of [type] (LIST items of [itemType]) may live at [path] in [entity]: a LIST of OBJECTs only as top-level property, and
   * the fields of its items only of [PropertyType.OBJECT_LIST_ITEM_FIELD_TYPES].
   */
  private fun objectListAllowed(entity: EntityDefinition, path: List<String>, type: PropertyType, itemType: PropertyType?): Boolean {
    if (type == PropertyType.LIST && itemType == PropertyType.OBJECT && path.isNotEmpty()) return false
    val parent = path.lastOrNull()?.let { parentId -> propertiesAtPath(entity, path.dropLast(1))?.find { it.id.value == parentId } }
    return parent == null || !parent.isObjectList || type in PropertyType.OBJECT_LIST_ITEM_FIELD_TYPES
  }

  /** Mutates the single property identified by [propertyId] within the properties addressed by [path], rebuilding all ancestors. */
  private fun mutatePropertyAtPath(
    entity: EntityDefinition,
    path: List<String>,
    propertyId: String,
    mutate: (Property) -> Either<DomainError, Property>,
  ): Either<DomainError, EntityDefinition> = withPropertiesAtPath(entity, path) { properties ->
    val property = properties.find { it.id.value == propertyId }
    if (property == null) {
      AppVersionError.PROPERTY_NOT_FOUND.left()
    } else {
      mutate(property).map { updated -> properties.map { if (it.id.value == propertyId) updated else it } }
    }
  }

  override fun reorderProperties(
    appId: String,
    versionId: String,
    entityId: String,
    propertyIds: List<String>,
    path: List<String>,
  ): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Reorder properties failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val updatedEntity = withPropertiesAtPath(entity, path) { properties ->
      val existingIds = properties.map { it.id.value }.toSet()
      if (propertyIds.toSet() != existingIds || propertyIds.size != properties.size) {
        logger.warn { "Reorder properties failed: property IDs mismatch for entity $entityId" }
        AppVersionError.PROPERTY_IDS_MISMATCH.left()
      } else {
        val propertyById = properties.associateBy { it.id.value }
        propertyIds.mapNotNull { propertyById[it] }.right()
      }
    }.fold({ return it.left() }, { it })
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Properties reordered in entity $entityId in version $versionId" }
    return updated.right()
  }

  override fun deleteProperty(appId: String, versionId: String, entityId: String, propertyId: String, path: List<String>): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Delete property failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val siblings = propertiesAtPath(entity, path) ?: run {
      logger.warn { "Delete property failed: invalid path $path in entity $entityId" }
      return AppVersionError.PROPERTY_NOT_FOUND.left()
    }
    val propertyName = siblings.find { it.id.value == propertyId }?.name ?: run {
      logger.warn { "Delete property failed: property not found: $propertyId in entity $entityId" }
      return AppVersionError.PROPERTY_NOT_FOUND.left()
    }
    val withPropertyRemoved = withPropertiesAtPath(entity, path) { properties -> properties.filter { it.id.value != propertyId }.right() }
      .fold({ return it.left() }, { it })
    val updatedEntity = if (path.isEmpty()) {
      withPropertyRemoved.copy(displayText = removePropertyFromDisplayText(entity.displayText, propertyName))
    } else {
      withPropertyRemoved
    }
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Property deleted: $propertyId from entity $entityId in version $versionId" }
    return updated.right()
  }

  override fun addComputedProperty(
    appId: String,
    versionId: String,
    entityId: String,
    name: String,
    type: String,
    unit: String?,
    expression: String?,
    maxUnit: String?,
  ): Either<DomainError, AppVersion> {
    if (name.isBlank()) {
      logger.warn { "Add computed property failed: blank name" }
      return AppVersionError.BLANK_INPUT.left()
    }
    val propertyType = runCatching { PropertyType.valueOf(type) }.getOrNull() ?: run {
      logger.warn { "Add computed property failed: invalid type: $type" }
      return AppVersionError.INVALID_PROPERTY_TYPE.left()
    }
    if (!propertyType.supportsComputedProperty()) {
      logger.warn { "Add computed property failed: type does not support computed properties: $type" }
      return AppVersionError.COMPUTED_PROPERTY_TYPE_NOT_SUPPORTED.left()
    }
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Add computed property failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    if (entity.computedProperties.any { it.name.equals(name.trim(), ignoreCase = true) }) {
      logger.warn { "Add computed property failed: name already exists: $name in entity $entityId" }
      return AppVersionError.COMPUTED_PROPERTY_NAME_ALREADY_EXISTS.left()
    }
    val computedUnit = computedPropertyUnit(propertyType, unit, maxUnit).fold({ return it.left() }, { it })
    val newComputedProperty = ComputedProperty(id = ComputedPropertyId(UUID.randomUUID().toString()), name = name.trim(), type = propertyType, unit = computedUnit)
    val updatedEntity = entity.copy(computedProperties = entity.computedProperties + newComputedProperty)
    val withExpression = withComputedExpression(updatedEntity, newComputedProperty, expression, version).fold({ return it.left() }, { it })
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) withExpression else it })
    appVersionRepository.save(updated)
    logger.info { "Computed property added: ${name.trim()} to entity $entityId in version $versionId" }
    return updated.right()
  }

  override fun updateComputedProperty(
    appId: String,
    versionId: String,
    entityId: String,
    computedPropertyId: String,
    name: String,
    type: String,
    unit: String?,
    expression: String?,
    maxUnit: String?,
  ): Either<DomainError, AppVersion> {
    if (name.isBlank()) {
      logger.warn { "Update computed property failed: blank name" }
      return AppVersionError.BLANK_INPUT.left()
    }
    val propertyType = runCatching { PropertyType.valueOf(type) }.getOrNull() ?: run {
      logger.warn { "Update computed property failed: invalid type: $type" }
      return AppVersionError.INVALID_PROPERTY_TYPE.left()
    }
    if (!propertyType.supportsComputedProperty()) {
      logger.warn { "Update computed property failed: type does not support computed properties: $type" }
      return AppVersionError.COMPUTED_PROPERTY_TYPE_NOT_SUPPORTED.left()
    }
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Update computed property failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val computedProperty = entity.computedProperties.find { it.id.value == computedPropertyId } ?: run {
      logger.warn { "Update computed property failed: computed property not found: $computedPropertyId in entity $entityId" }
      return AppVersionError.COMPUTED_PROPERTY_NOT_FOUND.left()
    }
    if (entity.computedProperties.any { it.id.value != computedPropertyId && it.name.equals(name.trim(), ignoreCase = true) }) {
      logger.warn { "Update computed property failed: name already exists: $name in entity $entityId" }
      return AppVersionError.COMPUTED_PROPERTY_NAME_ALREADY_EXISTS.left()
    }
    val computedUnit = computedPropertyUnit(propertyType, unit, maxUnit).fold({ return it.left() }, { it })
    val updatedComputedProperty = computedProperty.copy(name = name.trim(), type = propertyType, unit = computedUnit)
    val updatedEntity = entity.copy(computedProperties = entity.computedProperties.map { if (it.id.value == computedPropertyId) updatedComputedProperty else it })
    val withExpression = withComputedExpression(updatedEntity, updatedComputedProperty, expression, version).fold({ return it.left() }, { it })
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) withExpression else it })
    appVersionRepository.save(updated)
    // aggregations over this computed property hold values of the old expression
    withExpression.aggregations.filter { it.computedSourceIn(withExpression)?.id == computedProperty.id }.forEach { enqueueTestInstallationAggregationRecompute(updated, it.id) }
    logger.info { "Computed property updated: $computedPropertyId in entity $entityId in version $versionId" }
    return updated.right()
  }

  /**
   * The unit of a computed property from a granularity name (e.g. `KILOMETERS`, stored and shown in that granularity), capped for display at
   * [maxUnit] if given; numeric types only.
   */
  private fun computedPropertyUnit(type: PropertyType, unit: String?, maxUnit: String?): Either<DomainError, PropertyUnit?> {
    val name = unit?.trim()?.takeIf { it.isNotEmpty() } ?: run {
      if (!maxUnit.isNullOrBlank()) {
        logger.warn { "Computed property unit rejected: max unit $maxUnit without unit" }
        return AppVersionError.UNIT_MAX_DISPLAY_GRANULARITY_INVALID.left()
      }
      return null.right()
    }
    if (!type.supportsUnit()) {
      logger.warn { "Computed property unit rejected: type $type does not support units" }
      return AppVersionError.UNIT_NOT_SUPPORTED.left()
    }
    val granularity = UnitFamily.entries.firstNotNullOfOrNull { granularityByName(it, name) } ?: run {
      logger.warn { "Computed property unit rejected: unknown granularity $name" }
      return AppVersionError.UNIT_GRANULARITY_INVALID.left()
    }
    val maxDisplay = maxDisplayGranularity(granularity, maxUnit).fold({ return it.left() }, { it })
    return PropertyUnit(granularity.family, granularity, granularity, maxDisplay).right()
  }

  /**
   * [entity] with [computed]'s expression set to [expression] (validated against the entity's properties, the computed properties before it and
   * the configuration, ADR 0029); a stored Kotlin script (before ADR 0029) is replaced or, without expression, dropped.
   */
  private fun withComputedExpression(entity: EntityDefinition, computed: ComputedProperty, expression: String?, version: AppVersion): Either<DomainError, EntityDefinition> {
    val trimmed = expression?.trim()?.takeIf { it.isNotEmpty() }
    if (trimmed != null) {
      EntityExpressions.validateComputed(entity, computed, trimmed, version.configurationEntity)?.let { error ->
        logger.warn { "Computed property expression rejected for ${computed.id.value} in entity ${entity.id.value}: ${error.reason} ${error.args}" }
        return error.left()
      }
    }
    val updated = computed.copy(expression = trimmed, legacyScript = null)
    return entity.copy(computedProperties = entity.computedProperties.map { if (it.id == computed.id) updated else it }).right()
  }

  override fun reorderComputedProperties(
    appId: String,
    versionId: String,
    entityId: String,
    computedPropertyIds: List<String>,
  ): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Reorder computed properties failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val existingIds = entity.computedProperties.map { it.id.value }.toSet()
    if (computedPropertyIds.toSet() != existingIds) {
      logger.warn { "Reorder computed properties failed: IDs mismatch for entity $entityId" }
      return AppVersionError.ENTITY_IDS_MISMATCH.left()
    }
    val reordered = computedPropertyIds.mapNotNull { id -> entity.computedProperties.find { it.id.value == id } }
    val updatedEntity = entity.copy(computedProperties = reordered)
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Computed properties reordered in entity $entityId in version $versionId" }
    return updated.right()
  }

  override fun deleteComputedProperty(
    appId: String,
    versionId: String,
    entityId: String,
    computedPropertyId: String,
  ): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Delete computed property failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    if (entity.computedProperties.none { it.id.value == computedPropertyId }) {
      logger.warn { "Delete computed property failed: computed property not found: $computedPropertyId in entity $entityId" }
      return AppVersionError.COMPUTED_PROPERTY_NOT_FOUND.left()
    }
    val updatedEntity = entity.copy(computedProperties = entity.computedProperties.filter { it.id.value != computedPropertyId })
    val updated = version.copy(entityDefinitions = version.entityDefinitions.map { if (it.id.value == entityId) updatedEntity else it })
    appVersionRepository.save(updated)
    logger.info { "Computed property deleted: $computedPropertyId from entity $entityId in version $versionId" }
    return updated.right()
  }

  override fun addAggregation(appId: String, versionId: String, entityId: String, input: AggregationInput): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Add aggregation failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    val aggregation = validatedAggregation(entity, AggregationDefinitionId(UUID.randomUUID().toString()), input).fold({ error ->
      logger.warn { "Add aggregation failed: ${error.name} for entity $entityId in version $versionId" }
      return error.left()
    }, { it })
    val updated = version.withEntity(entity.copy(aggregations = entity.aggregations + aggregation))
    appVersionRepository.save(updated)
    enqueueTestInstallationAggregationRecompute(updated, aggregation.id)
    logger.info { "Aggregation added: ${aggregation.name} to entity $entityId in version $versionId" }
    return updated.right()
  }

  override fun updateAggregation(appId: String, versionId: String, entityId: String, aggregationId: String, input: AggregationInput): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Update aggregation failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    if (entity.aggregations.none { it.id.value == aggregationId }) {
      logger.warn { "Update aggregation failed: aggregation not found: $aggregationId in entity $entityId" }
      return AppVersionError.AGGREGATION_NOT_FOUND.left()
    }
    val aggregation = validatedAggregation(entity, AggregationDefinitionId(aggregationId), input).fold({ error ->
      logger.warn { "Update aggregation failed: ${error.name} for aggregation $aggregationId in entity $entityId" }
      return error.left()
    }, { it })
    val updated = version.withEntity(entity.copy(aggregations = entity.aggregations.map { if (it.id == aggregation.id) aggregation else it }))
    appVersionRepository.save(updated)
    enqueueTestInstallationAggregationRecompute(updated, aggregation.id)
    logger.info { "Aggregation updated: $aggregationId in entity $entityId in version $versionId" }
    return updated.right()
  }

  override fun deleteAggregation(appId: String, versionId: String, entityId: String, aggregationId: String): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val entity = version.entityDefinitions.find { it.id.value == entityId } ?: run {
      logger.warn { "Delete aggregation failed: entity not found: $entityId in version $versionId" }
      return AppVersionError.ENTITY_NOT_FOUND.left()
    }
    if (entity.aggregations.none { it.id.value == aggregationId }) {
      logger.warn { "Delete aggregation failed: aggregation not found: $aggregationId in entity $entityId" }
      return AppVersionError.AGGREGATION_NOT_FOUND.left()
    }
    val updated = version.withEntity(entity.copy(aggregations = entity.aggregations.filter { it.id.value != aggregationId }))
    appVersionRepository.save(updated)
    // The recompute handler clears the values of an AggregationDefinition that no longer exists, so the same trigger covers deletion.
    enqueueTestInstallationAggregationRecompute(updated, AggregationDefinitionId(aggregationId))
    logger.info { "Aggregation deleted: $aggregationId from entity $entityId in version $versionId" }
    return updated.right()
  }

  private fun AppVersion.withEntity(entity: EntityDefinition): AppVersion =
    copy(entityDefinitions = entityDefinitions.map { if (it.id == entity.id) entity else it })

  /** Parses [input] and applies the same rules as the Version publish ([aggregationDefinitionError]) plus name uniqueness among [entity]'s other aggregations. */
  private fun validatedAggregation(entity: EntityDefinition, id: AggregationDefinitionId, input: AggregationInput): Either<AppVersionError, AggregationDefinition> {
    val function = runCatching { AggregationFunction.valueOf(input.function) }.getOrNull() ?: return AppVersionError.AGGREGATION_FUNCTION_INVALID.left()
    val timeBucket = input.timeBucket.blankToNull()?.let { runCatching { TimeBucket.valueOf(it) }.getOrNull() ?: return AppVersionError.AGGREGATION_TIME_BUCKET_INVALID.left() }
    val periodStart = parsePeriodStart(input).fold({ return it.left() }, { it })
    val aggregation = AggregationDefinition(
      id = id,
      name = input.name.trim(),
      function = function,
      sourceProperty = PropertyId(input.sourceProperty),
      sourcePath = entity.findPropertyPath(PropertyId(input.sourceProperty))?.parentIds.orEmpty(),
      refPath = input.refPath.blankToNull()?.let { PropertyId(it) },
      timeBucket = timeBucket,
      timeProperty = input.timeProperty.blankToNull()?.let { PropertyId(it) },
      groupBy = input.groupBy.blankToNull()?.let { PropertyId(it) },
      periodStart = periodStart,
    )
    aggregationDefinitionError(entity, aggregation)?.let { return it.left() }
    if (entity.aggregations.any { it.id != id && it.name.trim().equals(aggregation.name, ignoreCase = true) }) return AppVersionError.AGGREGATION_NAME_ALREADY_EXISTS.left()
    return aggregation.right()
  }

  /**
   * Parses [AggregationInput.periodStartDay]/[AggregationInput.periodStartMonth] into a [MonthDay], or null if both are blank (no
   * periodStart set). Rejects non-numeric input, day/month combinations that don't form a valid date (e.g. 31.04.), and 29.02. — a
   * period start that doesn't exist most years (see docs/adr/0020-aggregation-definitions.md, "Configurable period start").
   */
  private fun parsePeriodStart(input: AggregationInput): Either<AppVersionError, MonthDay?> {
    val day = input.periodStartDay.blankToNull()
    val month = input.periodStartMonth.blankToNull()
    if (day == null && month == null) return null.right()
    val parsedDay = day?.toIntOrNull() ?: return AppVersionError.AGGREGATION_PERIOD_START_INVALID.left()
    val parsedMonth = month?.toIntOrNull() ?: return AppVersionError.AGGREGATION_PERIOD_START_INVALID.left()
    if (parsedMonth == 2 && parsedDay == 29) return AppVersionError.AGGREGATION_PERIOD_START_INVALID.left()
    return runCatching { MonthDay.of(parsedMonth, parsedDay) }.getOrNull()?.right() ?: AppVersionError.AGGREGATION_PERIOD_START_INVALID.left()
  }

  private fun String?.blankToNull(): String? = this?.takeIf { it.isNotBlank() }

  /**
   * Test installations pin the DRAFT version by id, so an AggregationDefinition edited there never reaches them via publish +
   * auto-upgrade - enqueue a full outbox recompute for each of them instead (see docs/adr/0020-aggregation-definitions.md).
   */
  private fun enqueueTestInstallationAggregationRecompute(version: AppVersion, aggregationDefinitionId: AggregationDefinitionId) {
    val testInstallations = installedAppRepository.findAllByAppId(version.appId).filter { it.isTest && it.installedVersionId == version.id }
    testInstallations.forEach { installedApp ->
      outbox.enqueue(DomainOutboxEvent.RecomputeAggregation(installedAppId = installedApp.id.value, aggregationDefinitionId = aggregationDefinitionId.value))
    }
    if (testInstallations.isNotEmpty()) {
      logger.info { "Aggregation recompute enqueued for test installations: aggregationDefinitionId=${aggregationDefinitionId.value} installations=${testInstallations.size}" }
    }
  }

  override fun addReport(appId: String, versionId: String, name: String, definition: String): Either<DomainError, AppVersion> {
    if (name.isBlank()) {
      logger.warn { "Add report failed: blank name" }
      return AppVersionError.BLANK_INPUT.left()
    }
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    if (version.reports.any { it.name.equals(name.trim(), ignoreCase = true) }) {
      logger.warn { "Add report failed: report name already exists: $name in version $versionId" }
      return AppVersionError.REPORT_NAME_ALREADY_EXISTS.left()
    }
    validateReportDefinition(version, definition)?.let { return it.left() }
    val newReport = Report(id = ReportId(UUID.randomUUID().toString()), name = name.trim(), definition = normalizeDefinition(definition))
    val updated = version.copy(reports = version.reports + newReport)
    appVersionRepository.save(updated)
    logger.info { "Report added: ${name.trim()} to version $versionId" }
    return updated.right()
  }

  override fun updateReport(
    appId: String,
    versionId: String,
    reportId: String,
    name: String?,
    definition: String,
  ): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    val report = version.reports.find { it.id.value == reportId } ?: run {
      logger.warn { "Update report failed: report not found: $reportId in version $versionId" }
      return AppVersionError.REPORT_NOT_FOUND.left()
    }
    val newName = name?.trim() ?: report.name
    if (newName.isBlank()) {
      logger.warn { "Update report failed: blank name for report $reportId" }
      return AppVersionError.BLANK_INPUT.left()
    }
    if (version.reports.any { it.id != report.id && it.name.equals(newName, ignoreCase = true) }) {
      logger.warn { "Update report failed: report name already exists: $newName in version $versionId" }
      return AppVersionError.REPORT_NAME_ALREADY_EXISTS.left()
    }
    validateReportDefinition(version, definition)?.let { return it.left() }
    val updatedReport = report.copy(name = newName, definition = normalizeDefinition(definition))
    val updated = version.copy(reports = version.reports.map { if (it.id.value == reportId) updatedReport else it })
    appVersionRepository.save(updated)
    logger.info { "Report $reportId updated in version $versionId" }
    return updated.right()
  }

  /** Parses and validates a report definition against [version]'s entities; null when valid. See arc42 "Reports". */
  private fun validateReportDefinition(version: AppVersion, definition: String): InvalidReportDefinitionError? {
    val errors = ReportDefinitionParser.parse(definition, version.entityDefinitions).errors
    if (errors.isEmpty()) return null
    logger.warn { "Report definition invalid in version ${version.id.value}: ${errors.size} error(s)" }
    return InvalidReportDefinitionError(errors)
  }

  /** Stores definitions with LF line endings and a trailing newline (or empty), so diffs only show real changes. */
  private fun normalizeDefinition(definition: String): String {
    val normalized = definition.replace("\r\n", "\n").replace('\r', '\n').trimEnd()
    return if (normalized.isBlank()) "" else "$normalized\n"
  }

  override fun deleteReport(appId: String, versionId: String, reportId: String): Either<DomainError, AppVersion> {
    val version = getDraftVersion(appId, versionId).fold({ return it.left() }, { it })
    if (version.reports.none { it.id.value == reportId }) {
      logger.warn { "Delete report failed: report not found: $reportId in version $versionId" }
      return AppVersionError.REPORT_NOT_FOUND.left()
    }
    val updated = version.copy(reports = version.reports.filter { it.id.value != reportId })
    appVersionRepository.save(updated)
    logger.info { "Report deleted: $reportId from version $versionId" }
    return updated.right()
  }

  private fun getDraftVersion(appId: String, versionId: String): Either<DomainError, AppVersion> {
    val app = appRepository.findById(AppId(appId)) ?: return AppVersionError.VERSION_NOT_FOUND.left()
    if (app.status != AppStatus.ACTIVE) {
      logger.warn { "Operation failed: app $appId is not active" }
      return AppVersionError.APP_INACTIVE.left()
    }
    val version = appVersionRepository.findById(AppVersionId(versionId)) ?: return AppVersionError.VERSION_NOT_FOUND.left()
    if (version.appId != AppId(appId)) return AppVersionError.VERSION_NOT_FOUND.left()
    if (version.status != AppVersionStatus.DRAFT) {
      logger.warn { "Operation failed: version $versionId is not in DRAFT status" }
      return AppVersionError.VERSION_NOT_FOUND.left()
    }
    return version.right()
  }

  /** An OBJECT property (or a LIST of OBJECTs) is only valid once it has at least one nested property, and all of its nested properties are themselves valid (recursively). */
  private fun hasInvalidObjectStructure(properties: List<Property>): Boolean = properties.any {
    it.hasNestedProperties && (it.nestedProperties.isEmpty() || hasInvalidObjectStructure(it.nestedProperties))
  }

  /**
   * See docs/adr/0020-aggregation-definitions.md. An entity's aggregations are invalid once their name isn't unique, or once any of them
   * dangles (references a since-deleted/retyped property) — the same "publish revalidates cross-references" pattern as
   * [hasInvalidObjectStructure]/[extractPropertyNames] above, since an aggregation can be invalidated by editing a property it was never
   * directly involved in creating.
   */
  private fun hasInvalidAggregationDefinitions(entity: EntityDefinition): Boolean {
    if (entity.aggregations.isEmpty()) return false
    val hasDuplicateNames = entity.aggregations.groupBy { it.name.trim().lowercase() }.values.any { it.size > 1 }
    return hasDuplicateNames || entity.aggregations.any { !isValidAggregationDefinition(entity, it) }
  }

  /**
   * Ref-depth 1 only (see docs/adr/0020-aggregation-definitions.md): [AggregationDefinition.refPath], if set, must be a top-level REF
   * property of [entity], never a chain. [AggregationDefinition.timeProperty], if set, requires [AggregationDefinition.timeBucket] and
   * must be a top-level DATE/DATETIME property of [entity]. [AggregationDefinition.refPath] and [AggregationDefinition.groupBy] are mutually exclusive.
   */
  private fun isValidAggregationDefinition(entity: EntityDefinition, aggregation: AggregationDefinition): Boolean = aggregationDefinitionError(entity, aggregation) == null

  /** The first rule [aggregation] violates, or null if valid - shared by the Version publish and the aggregation editor's form feedback. */
  private fun aggregationDefinitionError(entity: EntityDefinition, aggregation: AggregationDefinition): AppVersionError? {
    if (aggregation.name.isBlank()) return AppVersionError.BLANK_INPUT
    val computedSource = aggregation.computedSourceIn(entity)
    if (computedSource != null) {
      // a computed property's values are evaluated per object; it needs an expression and, for SUM/AVG/MIN/MAX, a numeric result
      if (computedSource.expression == null) return AppVersionError.AGGREGATION_SOURCE_PROPERTY_INVALID
      if (aggregation.function.requiresNumericSourceProperty() && computedSource.type !in NUMERIC_PROPERTY_TYPES) return AppVersionError.AGGREGATION_SOURCE_PROPERTY_INVALID
    } else {
      // the source may be nested in OBJECT properties; its stored sourcePath must still match where the property lives in this entity
      val sourcePropertyPath = entity.findPropertyPath(aggregation.sourceProperty) ?: return AppVersionError.AGGREGATION_SOURCE_PROPERTY_INVALID
      if (sourcePropertyPath.parentIds != aggregation.sourcePath) return AppVersionError.AGGREGATION_SOURCE_PROPERTY_INVALID
      val sourceProperty = sourcePropertyPath.property
      if (aggregation.function.requiresNumericSourceProperty() && sourceProperty.type !in NUMERIC_PROPERTY_TYPES) return AppVersionError.AGGREGATION_SOURCE_PROPERTY_INVALID
    }
    // No combined grouping: groupKeyOf uses a single group key, so refPath and groupBy are mutually exclusive.
    if (aggregation.refPath != null && aggregation.groupBy != null) return AppVersionError.AGGREGATION_REF_PATH_AND_GROUP_BY_EXCLUSIVE
    aggregation.refPath?.let { refPath ->
      val refProperty = entity.properties.find { it.id == refPath } ?: return AppVersionError.AGGREGATION_REF_PATH_INVALID
      if (refProperty.type != PropertyType.REF) return AppVersionError.AGGREGATION_REF_PATH_INVALID
    }
    aggregation.timeProperty?.let { timeProperty ->
      if (aggregation.timeBucket == null) return AppVersionError.AGGREGATION_TIME_PROPERTY_INVALID
      val timePropertyDefinition = entity.properties.find { it.id == timeProperty } ?: return AppVersionError.AGGREGATION_TIME_PROPERTY_INVALID
      if (timePropertyDefinition.type !in DATE_TIME_PROPERTY_TYPES) return AppVersionError.AGGREGATION_TIME_PROPERTY_INVALID
    }
    aggregation.groupBy?.let { groupBy ->
      if (groupBy == aggregation.sourceProperty) return AppVersionError.AGGREGATION_GROUP_BY_INVALID
      val groupByProperty = entity.properties.find { it.id == groupBy } ?: return AppVersionError.AGGREGATION_GROUP_BY_INVALID
      if (groupByProperty.type == PropertyType.LIST || groupByProperty.type == PropertyType.OBJECT) return AppVersionError.AGGREGATION_GROUP_BY_INVALID
    }
    if (aggregation.periodStart != null && aggregation.timeBucket != TimeBucket.JAHR && aggregation.timeBucket != TimeBucket.QUARTAL) {
      return AppVersionError.AGGREGATION_PERIOD_START_INVALID
    }
    return null
  }

  private fun extractPropertyNames(template: String): Set<String> = DisplayTextTemplate.propertyNames(template)

  private fun removePropertyFromDisplayText(displayText: String?, propertyName: String): String? {
    if (displayText.isNullOrBlank()) return displayText
    val cleaned = displayText.replace(Regex("\\{${Regex.escape(propertyName)}\\}"), "").trim()
    return cleaned.takeIf { it.isNotBlank() }
  }

  private fun hasAnyChanges(published: AppVersion, draft: AppVersion): Boolean =
    draft.entityDefinitions != published.entityDefinitions || draft.reports != published.reports

  /**
   * Determines whether [draft] has breaking changes relative to [published]: if the change is breaking and [draft] declares migration
   * steps for every Entity whose change made it breaking, dry-runs those migrations
   * (via [appVersionMigration]) against all existing AppData of [appId] across every installation. A fully successful dry-run reclassifies
   * the change as non-breaking, allowing publish as Feature/Bugfix instead of a forced Major bump; a failed or incomplete dry-run leaves the
   * change breaking, exactly as before this reclassification existed.
   */
  private fun resolveBreakingChanges(appId: AppId, published: AppVersion, draft: AppVersion): Boolean {
    val breakingEntityIds = breakingChangeEntityIds(published, draft)
    if (breakingEntityIds.isEmpty()) return false
    val entityMigrations = breakingEntityIds.map { entityId ->
      val draftEntity = draft.entityDefinitions.find { it.id == entityId && it.migrationSteps.isNotEmpty() } ?: return true
      val previousEntity = published.entityDefinitions.find { it.id == entityId } ?: draftEntity
      previousEntity to draftEntity
    }
    return appVersionMigration.dryRunMigration(appId, entityMigrations).fold(
      ifLeft = { error ->
        logger.warn { "Migration dry-run failed to reconcile breaking change for app ${appId.value} (${error.code}) — Major bump remains mandatory" }
        true
      },
      ifRight = { false },
    )
  }

  /** The ids of Entities (present in [published]) whose change from [published] to [draft] is breaking. */
  private fun breakingChangeEntityIds(published: AppVersion, draft: AppVersion): Set<EntityDefinitionId> {
    val draftEntitiesById = draft.entityDefinitions.associateBy { it.id }
    return published.entityDefinitions.mapNotNullTo(mutableSetOf()) { publishedEntity ->
      val draftEntity = draftEntitiesById[publishedEntity.id]
      if (draftEntity == null || isEntityBreaking(publishedEntity, draftEntity)) publishedEntity.id else null
    }
  }

  /** The ids of Properties present in both [published] and [draft] whose change is breaking. */
  private fun breakingChangePropertyIds(published: AppVersion, draft: AppVersion): Set<PropertyId> {
    val draftEntitiesById = draft.entityDefinitions.associateBy { it.id }
    return published.entityDefinitions.flatMapTo(mutableSetOf()) { publishedEntity ->
      val draftEntity = draftEntitiesById[publishedEntity.id] ?: return@flatMapTo emptyList()
      publishedEntity.properties.mapNotNull { publishedProp ->
        val draftProp = draftEntity.properties.find { it.id == publishedProp.id }
        if (draftProp != null && isPropertyBreaking(publishedProp, draftProp)) draftProp.id else null
      }
    }
  }

  private fun isEntityBreaking(publishedEntity: EntityDefinition, draftEntity: EntityDefinition): Boolean =
    publishedEntity.properties.any { publishedProp ->
      val draftProp = draftEntity.properties.find { it.id == publishedProp.id }
      draftProp == null || isPropertyBreaking(publishedProp, draftProp)
    }

  private fun isPropertyBreaking(publishedProp: Property, draftProp: Property): Boolean =
    propertyChangeReasons(publishedProp, draftProp).isNotEmpty()

  private fun nextVersions(current: VersionNumber): Triple<VersionNumber, VersionNumber, VersionNumber> {
    val parts = current.value.split(".").map { it.toInt() }
    val major = parts[0]
    val minor = parts[1]
    val patch = parts[2]
    return Triple(
      VersionNumber("${major + 1}.0.0"),
      VersionNumber("$major.${minor + 1}.0"),
      VersionNumber("$major.$minor.${patch + 1}"),
    )
  }

  override fun getVersionDiff(appId: String, versionId: String): Either<DomainError, VersionDiff> {
    val version = appVersionRepository.findById(AppVersionId(versionId)) ?: run {
      logger.warn { "Get version diff failed: version not found: $versionId" }
      return AppVersionError.VERSION_NOT_FOUND.left()
    }
    if (version.appId != AppId(appId)) {
      logger.warn { "Get version diff failed: version $versionId does not belong to app $appId" }
      return AppVersionError.VERSION_NOT_FOUND.left()
    }
    if (version.status != AppVersionStatus.PUBLISHED && version.status != AppVersionStatus.DRAFT) {
      logger.warn { "Get version diff failed: version $versionId has unsupported status ${version.status}" }
      return AppVersionError.VERSION_NOT_PUBLISHED.left()
    }
    val predecessor = if (version.status == AppVersionStatus.DRAFT) {
      appVersionRepository.findAllByAppId(AppId(appId))
        .filter { it.status == AppVersionStatus.PUBLISHED }
        .maxByOrNull { it.createdAt }
    } else {
      appVersionRepository.findAllByAppId(AppId(appId))
        .filter { it.status == AppVersionStatus.PUBLISHED && it.createdAt < version.createdAt }
        .maxByOrNull { it.createdAt }
    } ?: run {
      logger.warn { "Get version diff failed: no predecessor found for version $versionId" }
      return AppVersionError.NO_PREDECESSOR_VERSION.left()
    }
    val entityDiffs = computeEntityDiffs(predecessor, version)
    val reportDiffs = computeReportDiffs(predecessor, version)
    return VersionDiff(version, predecessor, entityDiffs, reportDiffs).right()
  }

  private fun computeEntityDiffs(predecessor: AppVersion, version: AppVersion): List<SectionDiff> {
    val result = mutableListOf<SectionDiff>()
    val predMap = predecessor.entityDefinitions.associateBy { it.id }
    val versionMap = version.entityDefinitions.associateBy { it.id }

    // Removed entities (in predecessor but not in version)
    for (entity in predecessor.entityDefinitions.sortedBy { it.name }) {
      if (entity.id !in versionMap) {
        val lines = entityToDslLines(entity, predecessor.entityDefinitions).map { DiffLine(it, DiffLineStatus.REMOVED) }
        result.add(SectionDiff(entity.name, DiffStatus.REMOVED, lines))
      }
    }

    // Added entities (in version but not in predecessor)
    for (entity in version.entityDefinitions.sortedBy { it.name }) {
      if (entity.id !in predMap) {
        val lines = entityToDslLines(entity, version.entityDefinitions).map { DiffLine(it, DiffLineStatus.ADDED) }
        result.add(SectionDiff(entity.name, DiffStatus.ADDED, lines))
      }
    }

    // Modified or unchanged entities (in both)
    for (entity in version.entityDefinitions.sortedBy { it.name }) {
      val predEntity = predMap[entity.id] ?: continue
      val oldLines = entityToDslLines(predEntity, predecessor.entityDefinitions)
      val newLines = entityToDslLines(entity, version.entityDefinitions)
      val diffLines = diffLines(oldLines, newLines)
      val status = if (diffLines.any { it.status != DiffLineStatus.UNCHANGED }) DiffStatus.MODIFIED else DiffStatus.UNCHANGED
      if (status != DiffStatus.UNCHANGED) {
        result.add(SectionDiff(entity.name, status, diffLines))
      }
    }

    return result.sortedBy { it.name }
  }

  private fun computeReportDiffs(predecessor: AppVersion, version: AppVersion): List<SectionDiff> {
    val result = mutableListOf<SectionDiff>()
    val predMap = predecessor.reports.associateBy { it.id }
    val versionMap = version.reports.associateBy { it.id }

    // Removed reports (in predecessor but not in version)
    for (report in predecessor.reports.sortedBy { it.name }) {
      if (report.id !in versionMap) {
        val lines = reportToDslLines(report).map { DiffLine(it, DiffLineStatus.REMOVED) }
        result.add(SectionDiff(report.name, DiffStatus.REMOVED, lines))
      }
    }

    // Added reports (in version but not in predecessor)
    for (report in version.reports.sortedBy { it.name }) {
      if (report.id !in predMap) {
        val lines = reportToDslLines(report).map { DiffLine(it, DiffLineStatus.ADDED) }
        result.add(SectionDiff(report.name, DiffStatus.ADDED, lines))
      }
    }

    // Modified or unchanged reports (in both)
    for (report in version.reports.sortedBy { it.name }) {
      val predReport = predMap[report.id] ?: continue
      val oldLines = reportToDslLines(predReport)
      val newLines = reportToDslLines(report)
      val diffLines = diffLines(oldLines, newLines)
      val status = if (diffLines.any { it.status != DiffLineStatus.UNCHANGED }) DiffStatus.MODIFIED else DiffStatus.UNCHANGED
      if (status != DiffStatus.UNCHANGED) {
        result.add(SectionDiff(report.name, status, diffLines))
      }
    }

    return result.sortedBy { it.name }
  }

  private fun entityToDslLines(entity: EntityDefinition, allEntities: List<EntityDefinition>): List<String> {
    val lines = mutableListOf<String>()
    lines.add("entity ${entity.name} {")
    if (entity.configuration) {
      lines.add("  configuration: true")
    }
    if (entity.displayText != null) {
      lines.add("  display-text: ${entity.displayText}")
    }
    for (prop in entity.properties.sortedBy { it.name }) {
      lines.addAll(propertyToDslLines(prop, allEntities, "  "))
    }
    for (cp in entity.computedProperties) {
      lines.add("  computed ${cp.name}: ${cp.type}")
      cp.unit?.let { lines.add("    unit: ${it.storageGranularity}${it.maxDisplayGranularity?.let { max -> " (max display: $max)" }.orEmpty()}") }
      cp.expression?.let { lines.add("    expression: $it") }
      cp.legacyScript?.let { lines.add("    kotlin-script (no longer supported): $it") }
    }
    if (entity.sortBy.isNotEmpty()) {
      lines.add("  sort-by: ${entity.sortBy.joinToString(", ") { "${propertyNameOf(entity, it.propertyId)} ${it.direction}" }}")
    }
    for (aggregation in entity.aggregations.sortedBy { it.name }) {
      lines.addAll(aggregationToDslLines(aggregation, entity))
    }
    if (entity.migrationSteps.isNotEmpty()) {
      lines.add("  migration-steps:")
      for (step in entity.migrationSteps) {
        lines.add(
          when (step) {
            is MigrationStep.ConvertType -> "    convert-type: ${propertyNameOf(entity, step.propertyId.value)}"
            is MigrationStep.CopyValue -> "    copy-value: ${propertyNameOf(entity, step.sourcePropertyId.value)} -> ${propertyNameOf(entity, step.targetPropertyId.value)}"
            is MigrationStep.ConvertUnit -> "    convert-unit: ${propertyNameOf(entity, step.propertyId.value)} (from ${step.sourceGranularity})"
            is MigrationStep.FillEmptyValue -> "    fill-empty-value: ${propertyNameOf(entity, step.propertyId.value)}${step.value?.let { " = $it" }.orEmpty()}"
            is MigrationStep.AdjustToConstraints -> "    adjust-to-constraints: ${propertyNameOf(entity, step.propertyId.value)}"
          },
        )
      }
    }
    lines.add("}")
    return lines
  }

  private fun propertyNameOf(entity: EntityDefinition, propertyId: String): String =
    entity.properties.find { it.id.value == propertyId }?.name ?: propertyId

  private fun aggregationToDslLines(aggregation: AggregationDefinition, entity: EntityDefinition): List<String> {
    val sourceName = entity.findPropertyPath(aggregation.sourceProperty)?.displayName ?: aggregation.computedSourceIn(entity)?.name ?: aggregation.sourceProperty.value
    val lines = mutableListOf("  aggregation ${aggregation.name}: ${aggregation.function}($sourceName)")
    aggregation.refPath?.let { lines.add("    ref-path: ${propertyNameOf(entity, it.value)}") }
    aggregation.groupBy?.let { lines.add("    group-by: ${propertyNameOf(entity, it.value)}") }
    aggregation.timeBucket?.let { lines.add("    time-bucket: $it") }
    aggregation.timeProperty?.let { lines.add("    time-property: ${propertyNameOf(entity, it.value)}") }
    aggregation.periodStart?.let { lines.add("    period-start: %02d.%02d.".format(it.dayOfMonth, it.monthValue)) }
    return lines
  }

  private fun propertyToDslLines(prop: Property, allEntities: List<EntityDefinition>, indent: String): List<String> {
    val lines = mutableListOf<String>()
    val nullable = if (prop.nullable) "?" else "!"
    val constraintsStr = constraintsToDslString(prop.constraints)
    lines.add("$indent${prop.name}: ${prop.type}$nullable$constraintsStr")
    val unit = prop.unit
    if (unit != null) {
      val maxDisplay = unit.maxDisplayGranularity?.let { ", max display: $it" }.orEmpty()
      lines.add("$indent  unit: ${unit.family} (granularity: ${unit.storageGranularity}, default: ${unit.defaultGranularity}$maxDisplay)")
    }
    if (prop.default != null) {
      lines.add("$indent  default: ${prop.default}")
    }
    if (prop.smartDefault != null) {
      lines.add("$indent  smart-default: ${prop.smartDefault}")
    }
    if (prop.legacySmartDefaultScript != null) {
      lines.add("$indent  smart-default kotlin-script (no longer supported): ${prop.legacySmartDefaultScript}")
    }
    if (prop.valueProposals.isNotEmpty()) {
      lines.add("$indent  value-proposals: ${prop.valueProposals.joinToString(", ")}")
    }
    val hints = prop.inputHints
    if (hints != PropertyInputHints()) {
      val parts = listOfNotNull(
        hints.step?.let { "step: ${it.toString().removeSuffix(".0")}" },
        hints.quick.takeIf { it.isNotEmpty() }?.let { "quick: ${it.joinToString(", ")}" },
        "hero".takeIf { hints.hero },
        "no prefill".takeIf { !hints.prefill },
      )
      lines.add("$indent  input-hints: ${parts.joinToString("; ")}")
    }
    val targetEntityId = prop.targetEntityId
    if (targetEntityId != null) {
      val targetName = allEntities.find { it.id == targetEntityId }?.name ?: targetEntityId.value
      lines.add("$indent  target-entity: $targetName")
    }
    val referenceLookup = prop.referenceLookup
    if (referenceLookup != null) {
      val lookupName = allEntities.find { it.id == targetEntityId }?.properties?.find { it.id == referenceLookup.propertyId }?.name ?: referenceLookup.propertyId.value
      lines.add("$indent  reference-lookup: $lookupName${if (referenceLookup.autoCreate) " (auto-create)" else ""}")
    }
    if (prop.listItemType != null) {
      val itemConstraintsStr = constraintsToDslString(prop.itemConstraints)
      lines.add("$indent  item-type: ${prop.listItemType}$itemConstraintsStr")
    }
    if (prop.nestedProperties.isNotEmpty()) {
      lines.add("$indent  properties {")
      for (nested in prop.nestedProperties.sortedBy { it.name }) {
        lines.addAll(propertyToDslLines(nested, allEntities, "$indent    "))
      }
      lines.add("$indent  }")
    }
    return lines
  }

  private fun constraintsToDslString(constraints: Set<PropertyConstraint>): String {
    val constraintParts = constraints
      .sortedWith(compareBy({ it.javaClass.name }, { it.toString() }))
      .map { constraintToString(it) }
    return if (constraintParts.isNotEmpty()) " [${constraintParts.joinToString(", ")}]" else ""
  }

  private fun reportToDslLines(report: Report): List<String> {
    val lines = mutableListOf<String>()
    lines.add("report ${report.name} {")
    if (report.definition.isNotBlank()) lines.addAll(report.definition.trimEnd().lines().map { "  $it" })
    lines.add("}")
    return lines
  }

  private fun constraintToString(constraint: PropertyConstraint): String = when (constraint) {
    is PropertyConstraint.UniqueKey -> "unique-key"
    is PropertyConstraint.MinLong -> "min:${constraint.min}"
    is PropertyConstraint.MaxLong -> "max:${constraint.max}"
    is PropertyConstraint.StepLong -> "step:${constraint.step}"
    is PropertyConstraint.MinDouble -> "min:${constraint.min}"
    is PropertyConstraint.MaxDouble -> "max:${constraint.max}"
    is PropertyConstraint.StepDouble -> "step:${constraint.step}"
    is PropertyConstraint.MinLength -> "min-length:${constraint.min}"
    is PropertyConstraint.MaxLength -> "max-length:${constraint.max}"
    is PropertyConstraint.Pattern -> "pattern:${constraint.regex}"
    is PropertyConstraint.MinSize -> "min-size:${constraint.min}"
    is PropertyConstraint.MaxSize -> "max-size:${constraint.max}"
    is PropertyConstraint.MinDate -> "min:${constraint.min}"
    is PropertyConstraint.MaxDate -> "max:${constraint.max}"
    is PropertyConstraint.MinTime -> "min:${constraint.min}"
    is PropertyConstraint.MaxTime -> "max:${constraint.max}"
    is PropertyConstraint.MinDatetime -> "min:${constraint.min}"
    is PropertyConstraint.MaxDatetime -> "max:${constraint.max}"
  }

  @Suppress("NestedBlockDepth")
  private fun diffLines(oldLines: List<String>, newLines: List<String>): List<DiffLine> {
    val m = oldLines.size
    val n = newLines.size
    val dp = Array(m + 1) { IntArray(n + 1) }
    for (i in 1..m) {
      for (j in 1..n) {
        dp[i][j] = if (oldLines[i - 1] == newLines[j - 1]) dp[i - 1][j - 1] + 1
        else maxOf(dp[i - 1][j], dp[i][j - 1])
      }
    }
    val result = mutableListOf<DiffLine>()
    var i = m
    var j = n
    while (i > 0 || j > 0) {
      when {
        i > 0 && j > 0 && oldLines[i - 1] == newLines[j - 1] -> {
          result.add(DiffLine(oldLines[i - 1], DiffLineStatus.UNCHANGED))
          i--
          j--
        }
        j > 0 && (i == 0 || dp[i][j - 1] >= dp[i - 1][j]) -> {
          result.add(DiffLine(newLines[j - 1], DiffLineStatus.ADDED))
          j--
        }
        else -> {
          result.add(DiffLine(oldLines[i - 1], DiffLineStatus.REMOVED))
          i--
        }
      }
    }
    return result.reversed()
  }

  companion object : KLogging() {
    internal const val FIRST_VERSION = "0.1.0"
    private val NUMERIC_PROPERTY_TYPES = setOf(PropertyType.LONG, PropertyType.DOUBLE)
    private val DATE_TIME_PROPERTY_TYPES = setOf(PropertyType.DATE, PropertyType.DATETIME)
  }
}
