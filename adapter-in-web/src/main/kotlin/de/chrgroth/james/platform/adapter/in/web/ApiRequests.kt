package de.chrgroth.james.platform.adapter.`in`.web

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonProperty

// Request bodies of the `/api/v1` personal access token API. They use an explicit @JsonCreator constructor (like SortCriteriaRequest), so Jackson
// does not need Kotlin reflection in native mode; every field is nullable so a missing field yields a 400 instead of a deserialization error.

/**
 * Values of a data object, keyed by property ID: a string for scalar properties, a list of strings for `LIST` properties and a nested map
 * (property ID to value) for `OBJECT` properties. Values are given in the same format as entered in the UI.
 */
data class ApiAppDataRequest @JsonCreator constructor(
  @param:JsonProperty("entityTypeId") val entityTypeId: String?,
  @param:JsonProperty("values") val values: Map<String, Any?>?,
)

data class ApiNameRequest @JsonCreator constructor(
  @param:JsonProperty("name") val name: String?,
)

data class ApiAppRequest @JsonCreator constructor(
  @param:JsonProperty("name") val name: String?,
  @param:JsonProperty("description") val description: String?,
  @param:JsonProperty("color") val color: String? = null,
  @param:JsonProperty("icon") val icon: String? = null,
)

/** The user's own color and icon of an installation; a missing or `null` field uses the App's own. Names as in `AppColor` / `AppIcon`. */
data class ApiAppearanceRequest @JsonCreator constructor(
  @param:JsonProperty("color") val color: String? = null,
  @param:JsonProperty("icon") val icon: String? = null,
)

data class ApiIdsRequest @JsonCreator constructor(
  @param:JsonProperty("ids") val ids: List<String>?,
  @param:JsonProperty("path") val path: List<String>?,
)

data class ApiTextRequest @JsonCreator constructor(
  @param:JsonProperty("value") val value: String?,
  @param:JsonProperty("path") val path: List<String>?,
)

data class ApiFlagRequest @JsonCreator constructor(
  @param:JsonProperty("value") val value: Boolean?,
)

data class ApiTextListRequest @JsonCreator constructor(
  @param:JsonProperty("values") val values: List<String>?,
  @param:JsonProperty("path") val path: List<String>?,
)

/** Reference lookup of a REF property (ADR 0026): a null/blank [lookupPropertyId] clears it. */
data class ApiReferenceLookupRequest @JsonCreator constructor(
  @param:JsonProperty("lookupPropertyId") val lookupPropertyId: String?,
  @param:JsonProperty("autoCreate") val autoCreate: Boolean?,
)

data class ApiSortCriteriaRequest @JsonCreator constructor(
  @param:JsonProperty("sortBy") val sortBy: List<ApiSortCriteriaItem>?,
)

data class ApiSortCriteriaItem @JsonCreator constructor(
  @param:JsonProperty("propertyId") val propertyId: String?,
  @param:JsonProperty("direction") val direction: String?,
)

data class ApiPropertyRequest @JsonCreator constructor(
  @param:JsonProperty("name") val name: String?,
  @param:JsonProperty("type") val type: String?,
  @param:JsonProperty("nullable") val nullable: Boolean?,
  @param:JsonProperty("targetEntityId") val targetEntityId: String?,
  @param:JsonProperty("listItemType") val listItemType: String?,
  @param:JsonProperty("path") val path: List<String>?,
)

data class ApiConstraintsRequest @JsonCreator constructor(
  @param:JsonProperty("constraints") val constraints: List<ApiConstraintItem>?,
  @param:JsonProperty("path") val path: List<String>?,
)

data class ApiConstraintItem @JsonCreator constructor(
  @param:JsonProperty("type") val type: String?,
  @param:JsonProperty("value") val value: String?,
)

/** [step]: increment of the -/+ buttons (> 0, LONG/DOUBLE only); [quick]: one-tap values; [hero]: shown prominently; [prefill]: starts with the latest value (default true). */
data class ApiInputHintsRequest @JsonCreator constructor(
  @param:JsonProperty("step") val step: Double?,
  @param:JsonProperty("quick") val quick: List<String>?,
  @param:JsonProperty("hero") val hero: Boolean?,
  @param:JsonProperty("prefill") val prefill: Boolean?,
  @param:JsonProperty("path") val path: List<String>?,
)

data class ApiUnitRequest @JsonCreator constructor(
  @param:JsonProperty("family") val family: String?,
  @param:JsonProperty("storageGranularity") val storageGranularity: String?,
  @param:JsonProperty("defaultGranularity") val defaultGranularity: String?,
  @param:JsonProperty("path") val path: List<String>?,
  @param:JsonProperty("maxDisplayGranularity") val maxDisplayGranularity: String? = null,
)

/**
 * [unit]: granularity name of a numeric result (e.g. `KILOMETERS`); [maxUnit]: the largest granularity it is shown in (e.g. `HOURS`, optional);
 * [expression]: the expression (ADR 0029), blank or missing clears it.
 */
data class ApiComputedPropertyRequest @JsonCreator constructor(
  @param:JsonProperty("name") val name: String?,
  @param:JsonProperty("type") val type: String?,
  @param:JsonProperty("unit") val unit: String?,
  @param:JsonProperty("expression") val expression: String?,
  @param:JsonProperty("maxUnit") val maxUnit: String? = null,
)

data class ApiAggregationRequest @JsonCreator constructor(
  @param:JsonProperty("name") val name: String?,
  @param:JsonProperty("function") val function: String?,
  @param:JsonProperty("sourceProperty") val sourceProperty: String?,
  @param:JsonProperty("refPath") val refPath: String?,
  @param:JsonProperty("timeBucket") val timeBucket: String?,
  @param:JsonProperty("timeProperty") val timeProperty: String?,
  @param:JsonProperty("groupBy") val groupBy: String?,
  @param:JsonProperty("periodStartDay") val periodStartDay: String?,
  @param:JsonProperty("periodStartMonth") val periodStartMonth: String?,
)

data class ApiMigrationStepRequest @JsonCreator constructor(
  @param:JsonProperty("type") val type: String?,
  @param:JsonProperty("propertyId") val propertyId: String?,
  @param:JsonProperty("sourcePropertyId") val sourcePropertyId: String?,
  @param:JsonProperty("targetPropertyId") val targetPropertyId: String?,
  @param:JsonProperty("sourceGranularity") val sourceGranularity: String?,
  @param:JsonProperty("value") val value: String?,
)

/** A report's name and YAML definition (see arc42 "Reports"); on update a missing name keeps the current one. */
data class ApiReportRequest @JsonCreator constructor(
  @param:JsonProperty("name") val name: String?,
  @param:JsonProperty("definition") val definition: String?,
)

/** Corrected release notes of a published version. */
data class ApiReleaseNotesRequest @JsonCreator constructor(
  @param:JsonProperty("releaseNotes") val releaseNotes: String?,
)

data class ApiPublishRequest @JsonCreator constructor(
  @param:JsonProperty("bumpType") val bumpType: String?,
  @param:JsonProperty("releaseNotes") val releaseNotes: String?,
)

data class ApiImportConnectionRequest @JsonCreator constructor(
  @param:JsonProperty("name") val name: String?,
  @param:JsonProperty("baseUrl") val baseUrl: String?,
  @param:JsonProperty("bearerToken") val bearerToken: String?,
  @param:JsonProperty("clearBearerToken") val clearBearerToken: Boolean?,
  @param:JsonProperty("testUrl") val testUrl: String? = null,
)

data class ApiImportStartRequest @JsonCreator constructor(
  @param:JsonProperty("installedAppId") val installedAppId: String?,
  @param:JsonProperty("connectionId") val connectionId: String?,
  @param:JsonProperty("targetEntityDefinitionId") val targetEntityDefinitionId: String?,
  @param:JsonProperty("urlPostfix") val urlPostfix: String?,
)

data class ApiImportTestUrlRequest @JsonCreator constructor(
  @param:JsonProperty("connectionId") val connectionId: String?,
  @param:JsonProperty("urlPostfix") val urlPostfix: String?,
)

/**
 * Schedule of an import definition, using the same presets as the UI: `mode` is `NONE`, `DAILY` (with `time` as `HH:mm` on the 15-minute raster)
 * or `INTERVAL` (with `intervalMinutes`, one of 15, 30, 60, 120, 180, 240, 360, 720).
 */
data class ApiImportScheduleRequest @JsonCreator constructor(
  @param:JsonProperty("mode") val mode: String?,
  @param:JsonProperty("time") val time: String?,
  @param:JsonProperty("intervalMinutes") val intervalMinutes: Int?,
  /** Deprecated and ignored: scheduled runs always notify the owner, push delivery is configured on `/ui/notifications`. Still accepted for older clients. */
  @param:JsonProperty("notifyOnSlack") val notifyOnSlack: Boolean? = null,
  @param:JsonProperty("replaceExistingOnRun") val replaceExistingOnRun: Boolean?,
)

/** Body of `PUT /api/v1/user/imports/definitions/{definitionId}/name`. */
data class ApiImportDefinitionNameRequest @JsonCreator constructor(
  @param:JsonProperty("name") val name: String?,
)

data class ApiDataPathRequest @JsonCreator constructor(
  @param:JsonProperty("dataPath") val dataPath: String?,
)

data class ApiFilterRulesRequest @JsonCreator constructor(
  @param:JsonProperty("rules") val rules: List<ApiFilterRuleDto>?,
)

data class ApiFieldMappingsRequest @JsonCreator constructor(
  @param:JsonProperty("fieldMappings") val fieldMappings: List<ApiFieldMappingDto>?,
)
