package de.chrgroth.james.platform.domain.port.`in`.app

import arrow.core.Either
import de.chrgroth.james.platform.domain.error.DomainError
import de.chrgroth.james.platform.domain.model.app.AppVersion
import de.chrgroth.james.platform.domain.model.app.MigrationPreviewSample
import de.chrgroth.james.platform.domain.model.app.PropertyConstraint
import de.chrgroth.james.platform.domain.model.app.SortCriteria
import de.chrgroth.james.platform.domain.model.app.VersionBumpResult
import de.chrgroth.james.platform.domain.model.app.VersionDiff
import de.chrgroth.james.platform.domain.outbox.DomainOutboxEvent

interface AppVersionManagementPort {
  fun listVersions(appId: String): Either<DomainError, List<AppVersion>>
  fun createVersion(appId: String): Either<DomainError, AppVersion>
  fun getVersion(appId: String, versionId: String): Either<DomainError, AppVersion>
  fun publishVersion(appId: String, bumpType: String?, releaseNotes: String): Either<DomainError, AppVersion>
  /** Corrects the release notes of an already published version (e.g. a typo or broken encoding); blank notes are rejected like on publish. */
  fun updateReleaseNotes(appId: String, versionId: String, releaseNotes: String): Either<DomainError, AppVersion>
  fun deleteDraftVersion(appId: String, versionId: String): Either<DomainError, Unit>
  fun computeVersionBump(appId: String, draftVersionId: String): Either<DomainError, VersionBumpResult>
  fun addEntity(appId: String, versionId: String, name: String): Either<DomainError, AppVersion>
  fun deleteEntity(appId: String, versionId: String, entityId: String): Either<DomainError, AppVersion>
  fun reorderEntities(appId: String, versionId: String, entityIds: List<String>): Either<DomainError, AppVersion>
  fun updateEntityDisplayText(appId: String, versionId: String, entityId: String, displayText: String?): Either<DomainError, AppVersion>

  /** Marks [entityId] as the version's configuration Entity (or unmarks it), see ADR 0027. At most one Entity per version, never a REF target. */
  fun setEntityConfiguration(appId: String, versionId: String, entityId: String, configuration: Boolean): Either<DomainError, AppVersion>
  fun addMigrationStep(appId: String, versionId: String, entityId: String, input: MigrationStepInput): Either<DomainError, AppVersion>
  fun updateMigrationStep(appId: String, versionId: String, entityId: String, stepId: String, input: MigrationStepInput): Either<DomainError, AppVersion>
  fun deleteMigrationStep(appId: String, versionId: String, entityId: String, stepId: String): Either<DomainError, AppVersion>
  fun reorderMigrationSteps(appId: String, versionId: String, entityId: String, stepIds: List<String>): Either<DomainError, AppVersion>

  /**
   * Proposes a [de.chrgroth.james.platform.domain.model.app.MigrationStep] (as prefilled editor input) for every breaking Property
   * change on [entityId]'s draft not yet covered by an existing step - see docs/adr/0023-migration-steps.md.
   */
  fun suggestMigrationSteps(appId: String, versionId: String, entityId: String): Either<DomainError, List<MigrationStepInput>>

  /**
   * Interactive preview of [entityId]'s draft migration steps against one of its existing AppData objects at [index] - see
   * docs/adr/0023-migration-steps.md. [index] out of range yields a [MigrationPreviewSample] with a null `previewObject`, not a
   * [DomainError]. Returns an empty sample (`total = 0`) if there is no predecessor Version to migrate from.
   */
  fun resolveMigrationPreviewSample(appId: String, versionId: String, entityId: String, index: Int): Either<DomainError, MigrationPreviewSample>
  fun updateEntitySortCriteria(appId: String, versionId: String, entityId: String, sortBy: List<SortCriteria>): Either<DomainError, AppVersion>
  fun addProperty(
    appId: String,
    versionId: String,
    entityId: String,
    name: String,
    type: String,
    nullable: Boolean,
    targetEntityId: String? = null,
    listItemType: String? = null,
    path: List<String> = emptyList(),
  ): Either<DomainError, AppVersion>
  fun updateProperty(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    name: String,
    type: String,
    nullable: Boolean,
    path: List<String> = emptyList(),
  ): Either<DomainError, AppVersion>
  fun setPropertyConstraints(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    constraints: Set<PropertyConstraint>,
    path: List<String> = emptyList(),
  ): Either<DomainError, AppVersion>
  fun setPropertyDefault(appId: String, versionId: String, entityId: String, propertyId: String, default: String?, path: List<String> = emptyList()): Either<DomainError, AppVersion>
  fun setPropertySmartDefault(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    smartDefault: String?,
    path: List<String> = emptyList(),
  ): Either<DomainError, AppVersion>
  fun setPropertyValueProposals(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    valueProposals: List<String>,
    path: List<String> = emptyList(),
  ): Either<DomainError, AppVersion>
  /**
   * Sets (or clears, with a null [lookupPropertyId]) the [de.chrgroth.james.platform.domain.model.app.ReferenceLookup] of a top-level REF
   * property: [lookupPropertyId] must be a STRING property of the REF's target entity and that entity's only unique key (ADR 0026).
   */
  fun setPropertyReferenceLookup(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    lookupPropertyId: String?,
    autoCreate: Boolean,
  ): Either<DomainError, AppVersion>
  fun setPropertyTargetEntity(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    targetEntityId: String?,
    path: List<String> = emptyList(),
  ): Either<DomainError, AppVersion>
  fun setPropertyListItemType(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    listItemType: String?,
    path: List<String> = emptyList(),
  ): Either<DomainError, AppVersion>
  fun setPropertyItemConstraints(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    itemConstraints: Set<PropertyConstraint>,
    path: List<String> = emptyList(),
  ): Either<DomainError, AppVersion>
  fun setPropertyUnit(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    family: String?,
    storageGranularity: String?,
    defaultGranularity: String?,
    path: List<String> = emptyList(),
    maxDisplayGranularity: String? = null,
  ): Either<DomainError, AppVersion>
  /**
   * Sets the [de.chrgroth.james.platform.domain.model.app.PropertyInputHints] of a property: [step] (> 0, LONG/DOUBLE only), the one-tap [quick]
   * values (each must parse as the property's type), [hero] and [prefill].
   */
  fun setPropertyInputHints(
    appId: String,
    versionId: String,
    entityId: String,
    propertyId: String,
    step: Double?,
    quick: List<String>,
    hero: Boolean,
    prefill: Boolean,
    path: List<String> = emptyList(),
  ): Either<DomainError, AppVersion>
  fun reorderProperties(appId: String, versionId: String, entityId: String, propertyIds: List<String>, path: List<String> = emptyList()): Either<DomainError, AppVersion>
  fun deleteProperty(appId: String, versionId: String, entityId: String, propertyId: String, path: List<String> = emptyList()): Either<DomainError, AppVersion>
  /**
   * Adds a computed property: [type] its result type, [unit] an optional granularity name for numeric results (e.g. `KILOMETERS`), [expression]
   * its expression (ADR 0029), validated against the entity's properties, the computed properties before it and the configuration. [maxUnit]
   * optionally caps the largest granularity the result is shown in (e.g. `HOURS`), same family as [unit] and not finer than it.
   */
  fun addComputedProperty(
    appId: String,
    versionId: String,
    entityId: String,
    name: String,
    type: String,
    unit: String? = null,
    expression: String? = null,
    maxUnit: String? = null,
  ): Either<DomainError, AppVersion>

  /** Replaces name, type, unit and expression of a computed property, see [addComputedProperty]; a null or blank [expression] clears it. */
  fun updateComputedProperty(
    appId: String,
    versionId: String,
    entityId: String,
    computedPropertyId: String,
    name: String,
    type: String,
    unit: String? = null,
    expression: String? = null,
    maxUnit: String? = null,
  ): Either<DomainError, AppVersion>
  fun reorderComputedProperties(appId: String, versionId: String, entityId: String, computedPropertyIds: List<String>): Either<DomainError, AppVersion>
  fun deleteComputedProperty(appId: String, versionId: String, entityId: String, computedPropertyId: String): Either<DomainError, AppVersion>
  fun addAggregation(appId: String, versionId: String, entityId: String, input: AggregationInput): Either<DomainError, AppVersion>
  fun updateAggregation(appId: String, versionId: String, entityId: String, aggregationId: String, input: AggregationInput): Either<DomainError, AppVersion>
  fun deleteAggregation(appId: String, versionId: String, entityId: String, aggregationId: String): Either<DomainError, AppVersion>
  /** Adds a report to the draft; a non-blank [definition] (YAML) is validated like [updateReport] does. */
  fun addReport(appId: String, versionId: String, name: String, definition: String = ""): Either<DomainError, AppVersion>

  /**
   * Renames the report (when [name] is not null) and replaces its YAML [definition]. An invalid definition is rejected with an
   * `InvalidReportDefinitionError` listing every problem found; nothing is saved then.
   */
  fun updateReport(appId: String, versionId: String, reportId: String, name: String?, definition: String): Either<DomainError, AppVersion>
  fun deleteReport(appId: String, versionId: String, reportId: String): Either<DomainError, AppVersion>
  fun getVersionDiff(appId: String, versionId: String): Either<DomainError, VersionDiff>

  /** Called by the outbox dispatcher, not directly by inbound adapters. */
  fun handle(event: DomainOutboxEvent.AutoUpgradeInstallation): Either<DomainError, Unit>
}

/**
 * Raw editor input for an `AggregationDefinition` (see docs/adr/0020-aggregation-definitions.md). [function] and [timeBucket] are enum
 * names, the property references are property IDs of the owning Entity; blank optional values mean "not set". Parsing and validation
 * happen in the domain, using the same rules the Version publish applies.
 */
data class AggregationInput(
  val name: String,
  val function: String,
  val sourceProperty: String,
  val refPath: String? = null,
  val timeBucket: String? = null,
  val timeProperty: String? = null,
  val groupBy: String? = null,
  val periodStartDay: String? = null,
  val periodStartMonth: String? = null,
)

/**
 * Raw editor input for a `MigrationStep` (see MigrationStep, docs/adr/0023-migration-steps.md). [type] is `CONVERT_TYPE`, `COPY_VALUE`,
 * `CONVERT_UNIT`, `FILL_EMPTY_VALUE` or `ADJUST_TO_CONSTRAINTS`. [propertyId] is used for all types except `COPY_VALUE`, which uses
 * [sourcePropertyId]/[targetPropertyId] instead. [sourceGranularity] (a [Granularity] enum name, e.g. `"SECONDS"`) is used for
 * `CONVERT_UNIT`; its family is resolved from the target property's own unit. [value] is used for `FILL_EMPTY_VALUE`; blank/absent
 * means "use the property's own default". Property references are property IDs of the owning Entity (top-level only).
 */
data class MigrationStepInput(
  val type: String,
  val propertyId: String? = null,
  val sourcePropertyId: String? = null,
  val targetPropertyId: String? = null,
  val sourceGranularity: String? = null,
  val value: String? = null,
)
