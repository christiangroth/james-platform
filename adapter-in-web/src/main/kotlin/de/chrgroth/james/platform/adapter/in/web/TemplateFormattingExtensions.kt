package de.chrgroth.james.platform.adapter.`in`.web

import de.chrgroth.james.platform.domain.model.app.App
import de.chrgroth.james.platform.domain.model.app.AppData
import de.chrgroth.james.platform.domain.model.app.AppVersion
import de.chrgroth.james.platform.domain.model.app.ComputedProperty
import de.chrgroth.james.platform.domain.model.app.EntityDefinition
import de.chrgroth.james.platform.domain.model.app.Property
import de.chrgroth.james.platform.domain.model.app.PropertyConstraint
import de.chrgroth.james.platform.domain.model.app.PropertyType
import de.chrgroth.james.platform.domain.model.app.Report
import de.chrgroth.james.platform.domain.model.app.isObjectList
import de.chrgroth.james.platform.domain.model.app.unitFormatHint as domainUnitFormatHint
import de.chrgroth.james.platform.domain.model.infra.AppTimeZone
import de.chrgroth.james.platform.domain.model.user.User
import io.quarkus.qute.TemplateExtension
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import java.time.Instant as JavaInstant

@TemplateExtension
@Suppress("Unused")
object TemplateFormattingExtensions {

  /**
   * Returns the username string value. Used because Username is a JvmInline value class,
   * whose JVM getter is name-mangled, preventing Qute from resolving it via reflection.
   */
  @JvmStatic
  fun username(user: User): String = user.username.value

  /**
   * Returns the App id string value. Used because AppId is a JvmInline value class
   * whose JVM getter is name-mangled, preventing Qute from resolving it via reflection.
   */
  @JvmStatic
  fun id(app: App): String = app.id.value

  /**
   * Returns the App name string value. Used because AppName is a JvmInline value class
   * whose JVM getter is name-mangled, preventing Qute from resolving it via reflection.
   */
  @JvmStatic
  fun name(app: App): String = app.name.value

  /**
   * Returns the AppVersion id string value. Used because AppVersionId is a JvmInline value class
   * whose JVM getter is name-mangled, preventing Qute from resolving it via reflection.
   */
  @JvmStatic
  fun id(version: AppVersion): String = version.id.value

  /**
   * Returns the AppVersion versionNumber string value. Used because VersionNumber is a JvmInline value class
   * whose JVM getter is name-mangled, preventing Qute from resolving it via reflection.
   * Returns null when the draft version has no version number yet.
   */
  @JvmStatic
  fun versionNumber(version: AppVersion): String? = version.versionNumber?.value

  /**
   * Returns the EntityDefinition id string value. Used because EntityDefinitionId is a JvmInline value class
   * whose JVM getter is name-mangled, preventing Qute from resolving it via reflection.
   */
  @JvmStatic
  fun id(entity: EntityDefinition): String = entity.id.value

  /**
   * Returns the Report id string value. Used because ReportId is a JvmInline value class
   * whose JVM getter is name-mangled, preventing Qute from resolving it via reflection.
   */
  @JvmStatic
  fun id(report: Report): String = report.id.value

  /**
   * Returns the Property id string value. Used because PropertyId is a JvmInline value class
   * whose JVM getter is name-mangled, preventing Qute from resolving it via reflection.
   */
  @JvmStatic
  fun id(property: Property): String = property.id.value

  // Instants are stored in UTC and always rendered in the one shared UI zone, never the JVM default (see AppTimeZone).
  private val DATETIME_FORMATTER by lazy { DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(AppTimeZone.zone) }
  private val DATETIME_SHORT_FORMATTER by lazy { DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(AppTimeZone.zone) }

  private const val SECONDS_PER_MINUTE = 60L
  private const val SECONDS_PER_HOUR = 3600L

  @JvmStatic
  fun formatted(value: Long): String = String.format(Locale.US, "%,d", value).replace(",", ".")

  @JvmStatic
  fun formatted(value: Int): String = String.format(Locale.US, "%,d", value).replace(",", ".")

  private val AGGREGATION_VALUE_FORMAT by lazy { DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.GERMANY)) }

  /** Formats an aggregation value (see `AggregationRepositoryPort`) with up to two decimals, German grouping/decimal separators. */
  @JvmStatic
  fun formatted(value: Double): String = AGGREGATION_VALUE_FORMAT.format(value)

  @JvmStatic
  fun formatted(instant: Instant): String = DATETIME_FORMATTER.format(instant.toJavaInstant())

  @JvmStatic
  fun formatted(instant: JavaInstant): String = DATETIME_FORMATTER.format(instant)

  @JvmStatic
  fun formattedShort(instant: Instant): String = DATETIME_SHORT_FORMATTER.format(instant.toJavaInstant())

  /**
   * Exposes `kotlin.time.Instant.toEpochMilliseconds()` as a Qute template member. Calling it straight from a
   * template (`{job.nextExecution.toEpochMilliseconds()}`) relies on runtime reflection against kotlin.time.Instant,
   * which GraalVM native-image doesn't reliably resolve without explicit registration - this makes it a
   * build-time-registered @TemplateExtension member instead, avoiding the reflection gap entirely.
   */
  @JvmStatic
  fun toEpochMilliseconds(instant: Instant): Long = instant.toEpochMilliseconds()

  /** Formats a duration given in seconds as `m:ss` (e.g. for a recently-played track). */
  @JvmStatic
  fun formattedDuration(durationSeconds: Long): String {
    val minutes = durationSeconds / SECONDS_PER_MINUTE
    val seconds = durationSeconds % SECONDS_PER_MINUTE
    return "%d:%02d".format(minutes, seconds)
  }

  /** Returns the number of constraints on the property. */
  @JvmStatic
  fun constraintCount(property: Property): Int = property.constraints.size

  /** Returns true if the property has a UniqueKey constraint. */
  @JvmStatic
  fun constraintUniqueKey(property: Property): Boolean =
    property.constraints.any { it is PropertyConstraint.UniqueKey }

  private inline fun <reified T : PropertyConstraint> constraintValue(constraints: Set<PropertyConstraint>, selector: (T) -> Any): String =
    constraints.filterIsInstance<T>().firstOrNull()?.let { selector(it).toString() } ?: ""

  /** Returns the MinLong constraint value, or empty string if not set. */
  @JvmStatic
  fun constraintMinLong(property: Property): String = constraintValue<PropertyConstraint.MinLong>(property.constraints) { it.min }

  /** Returns the MaxLong constraint value, or empty string if not set. */
  @JvmStatic
  fun constraintMaxLong(property: Property): String = constraintValue<PropertyConstraint.MaxLong>(property.constraints) { it.max }

  /** Returns the StepLong constraint value, or empty string if not set. */
  @JvmStatic
  fun constraintStepLong(property: Property): String = constraintValue<PropertyConstraint.StepLong>(property.constraints) { it.step }

  /** Returns the MinDouble constraint value, or empty string if not set. */
  @JvmStatic
  fun constraintMinDouble(property: Property): String = constraintValue<PropertyConstraint.MinDouble>(property.constraints) { it.min }

  /** Returns the MaxDouble constraint value, or empty string if not set. */
  @JvmStatic
  fun constraintMaxDouble(property: Property): String = constraintValue<PropertyConstraint.MaxDouble>(property.constraints) { it.max }

  /** Returns the StepDouble constraint value, or empty string if not set. */
  @JvmStatic
  fun constraintStepDouble(property: Property): String = constraintValue<PropertyConstraint.StepDouble>(property.constraints) { it.step }

  /**
   * Returns the configured Step constraint value for LONG/DOUBLE properties, or empty string if none is set.
   * Used to decide whether to show increment/decrement buttons.
   */
  /** Increment of the -/+ buttons from the input hints (e.g. `250`, `0.5`), empty without one; it never becomes the HTML `step` (no validation effect). */
  @JvmStatic
  fun stepHint(property: Property): String = property.inputHints.step?.let { java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString() }.orEmpty()

  @JvmStatic
  fun constraintStep(property: Property): String = when (property.type) {
    PropertyType.LONG -> constraintStepLong(property)
    PropertyType.DOUBLE -> constraintStepDouble(property)
    else -> ""
  }

  /** Returns the configured Min constraint value for LONG/DOUBLE properties, or empty string if none is set. */
  @JvmStatic
  fun constraintMin(property: Property): String = when (property.type) {
    PropertyType.LONG -> constraintMinLong(property)
    PropertyType.DOUBLE -> constraintMinDouble(property)
    else -> ""
  }

  /** Returns the configured Max constraint value for LONG/DOUBLE properties, or empty string if none is set. */
  @JvmStatic
  fun constraintMax(property: Property): String = when (property.type) {
    PropertyType.LONG -> constraintMaxLong(property)
    PropertyType.DOUBLE -> constraintMaxDouble(property)
    else -> ""
  }

  /**
   * Returns the HTML `step` attribute value for LONG/DOUBLE properties: the configured Step constraint if set,
   * otherwise "any" for DOUBLE (to allow arbitrary decimals) or empty string for LONG (native default step of 1).
   * Returns empty string for all other property types.
   */
  @JvmStatic
  fun numberStepAttribute(property: Property): String {
    val step = constraintStep(property)
    return when {
      step.isNotEmpty() -> step
      property.type == PropertyType.DOUBLE -> "any"
      else -> ""
    }
  }

  /** Returns the MinDate constraint value, or empty string if not set. */
  @JvmStatic
  fun constraintMinDate(property: Property): String = constraintValue<PropertyConstraint.MinDate>(property.constraints) { it.min }

  /** Returns the MaxDate constraint value, or empty string if not set. */
  @JvmStatic
  fun constraintMaxDate(property: Property): String = constraintValue<PropertyConstraint.MaxDate>(property.constraints) { it.max }

  /** Returns the MinTime constraint value, or empty string if not set. */
  @JvmStatic
  fun constraintMinTime(property: Property): String = constraintValue<PropertyConstraint.MinTime>(property.constraints) { it.min }

  /** Returns the MaxTime constraint value, or empty string if not set. */
  @JvmStatic
  fun constraintMaxTime(property: Property): String = constraintValue<PropertyConstraint.MaxTime>(property.constraints) { it.max }

  /** Returns the MinDatetime constraint value, or empty string if not set. */
  @JvmStatic
  fun constraintMinDatetime(property: Property): String = constraintValue<PropertyConstraint.MinDatetime>(property.constraints) { it.min }

  /** Returns the MaxDatetime constraint value, or empty string if not set. */
  @JvmStatic
  fun constraintMaxDatetime(property: Property): String = constraintValue<PropertyConstraint.MaxDatetime>(property.constraints) { it.max }

  /** Returns the MinLength constraint value, or empty string if not set. */
  @JvmStatic
  fun constraintMinLength(property: Property): String = constraintValue<PropertyConstraint.MinLength>(property.constraints) { it.min }

  /** Returns the MaxLength constraint value, or empty string if not set. */
  @JvmStatic
  fun constraintMaxLength(property: Property): String = constraintValue<PropertyConstraint.MaxLength>(property.constraints) { it.max }

  /** Returns the Pattern constraint regex value, or empty string if not set. */
  @JvmStatic
  fun constraintPattern(property: Property): String = constraintValue<PropertyConstraint.Pattern>(property.constraints) { it.regex }

  /** Returns the MinSize constraint value, or empty string if not set. */
  @JvmStatic
  fun constraintMinSize(property: Property): String = constraintValue<PropertyConstraint.MinSize>(property.constraints) { it.min }

  /** Returns the MaxSize constraint value, or empty string if not set. */
  @JvmStatic
  fun constraintMaxSize(property: Property): String = constraintValue<PropertyConstraint.MaxSize>(property.constraints) { it.max }

  /** Returns the LIST item's MinLong constraint value, or empty string if not set. */
  @JvmStatic
  fun itemConstraintMinLong(property: Property): String = constraintValue<PropertyConstraint.MinLong>(property.itemConstraints) { it.min }

  /** Returns the LIST item's MaxLong constraint value, or empty string if not set. */
  @JvmStatic
  fun itemConstraintMaxLong(property: Property): String = constraintValue<PropertyConstraint.MaxLong>(property.itemConstraints) { it.max }

  /** Returns the LIST item's MinDouble constraint value, or empty string if not set. */
  @JvmStatic
  fun itemConstraintMinDouble(property: Property): String = constraintValue<PropertyConstraint.MinDouble>(property.itemConstraints) { it.min }

  /** Returns the LIST item's MaxDouble constraint value, or empty string if not set. */
  @JvmStatic
  fun itemConstraintMaxDouble(property: Property): String = constraintValue<PropertyConstraint.MaxDouble>(property.itemConstraints) { it.max }

  /** Returns the LIST item's MinLength constraint value, or empty string if not set. */
  @JvmStatic
  fun itemConstraintMinLength(property: Property): String = constraintValue<PropertyConstraint.MinLength>(property.itemConstraints) { it.min }

  /** Returns the LIST item's MaxLength constraint value, or empty string if not set. */
  @JvmStatic
  fun itemConstraintMaxLength(property: Property): String = constraintValue<PropertyConstraint.MaxLength>(property.itemConstraints) { it.max }

  /** Returns the LIST item's Pattern constraint regex value, or empty string if not set. */
  @JvmStatic
  fun itemConstraintPattern(property: Property): String = constraintValue<PropertyConstraint.Pattern>(property.itemConstraints) { it.regex }

  /** Returns the default value of the property, or empty string if not set. */
  @JvmStatic
  fun defaultValue(property: Property): String = property.default ?: ""

  /** Returns the smart default expression of the property, or empty string if not set. */
  @JvmStatic
  fun smartDefault(property: Property): String = property.smartDefault ?: ""

  /** Returns the Kotlin smart default script stored before ADR 0029 (no longer evaluated), or empty string if there is none. */
  @JvmStatic
  fun legacySmartDefaultScript(property: Property): String = property.legacySmartDefaultScript ?: ""

  /** Returns the value proposals property IDs as a JSON array string for use in data attributes. */
  @JvmStatic
  fun valueProposals(property: Property): String =
    property.valueProposals.joinToString(",")

  /** Returns true if the property has any value proposals defined. */
  @JvmStatic
  fun hasValueProposals(property: Property): Boolean = property.valueProposals.isNotEmpty()

  /** Returns the target entity id of a Reference property, or empty string if not set. */
  @JvmStatic
  fun targetEntityId(property: Property): String = property.targetEntityId?.value ?: ""

  /** Id of the target entity's lookup property of a REF property's reference lookup (ADR 0026), or "" if none is configured. */
  @JvmStatic
  fun referenceLookupPropertyId(property: Property): String = property.referenceLookup?.propertyId?.value ?: ""

  /** Whether a REF property's reference lookup auto-creates unknown target objects (ADR 0026). */
  @JvmStatic
  fun referenceLookupAutoCreate(property: Property): Boolean = property.referenceLookup?.autoCreate ?: false

  /** Step input hint as plain text (no trailing ".0"), or empty string if none is set. */
  @JvmStatic
  fun inputStep(property: Property): String = property.inputHints.step?.toString()?.removeSuffix(".0") ?: ""

  /** Quick values input hint, comma separated. */
  @JvmStatic
  fun inputQuick(property: Property): String = property.inputHints.quick.joinToString(", ")

  /** Whether the property is a hero field of the capture form. */
  @JvmStatic
  fun inputHero(property: Property): Boolean = property.inputHints.hero

  /** Whether a new object starts with the latest object's value of the property. */
  @JvmStatic
  fun inputPrefill(property: Property): Boolean = property.inputHints.prefill

  /** Returns true if the property has a [de.chrgroth.james.platform.domain.model.app.PropertyUnit] configured. */
  @JvmStatic
  fun hasUnit(property: Property): Boolean = property.unit != null

  /** Returns the unit family name (e.g. "TIME"), or empty string if the property has no unit configured. */
  @JvmStatic
  fun unitFamily(property: Property): String = property.unit?.family?.name ?: ""

  /** Returns the unit's storage granularity name (e.g. "SECONDS"), or empty string if the property has no unit configured. */
  @JvmStatic
  fun unitStorageGranularity(property: Property): String = (property.unit?.storageGranularity as? Enum<*>)?.name ?: ""

  /** Returns the unit's default granularity name (e.g. "MINUTES"), or empty string if the property has no unit configured. */
  @JvmStatic
  fun unitDefaultGranularity(property: Property): String = (property.unit?.defaultGranularity as? Enum<*>)?.name ?: ""

  /** Returns the unit's largest display granularity name (e.g. "HOURS"), or empty string if none is set or the property has no unit configured. */
  @JvmStatic
  fun unitMaxDisplayGranularity(property: Property): String = (property.unit?.maxDisplayGranularity as? Enum<*>)?.name ?: ""

  /** Returns the symbol of the unit's storage granularity (e.g. "s"), or empty string if the property has no unit configured. */
  @JvmStatic
  fun unitStorageGranularitySymbol(property: Property): String = property.unit?.storageGranularity?.symbol ?: ""

  /** Returns the symbol of the unit's default granularity (e.g. "min"), or empty string if the property has no unit configured. */
  @JvmStatic
  fun unitDefaultGranularitySymbol(property: Property): String = property.unit?.defaultGranularity?.symbol ?: ""

  /** Returns the placeholder/hint text describing the accepted unit text format, or empty string if the property has no unit configured. */
  @JvmStatic
  fun unitFormatHint(property: Property): String = property.unit?.let { domainUnitFormatHint(it.family) } ?: ""

  /** Returns the comma-joined `path` query value for descending into this OBJECT property, appending its id to the current path. */
  @JvmStatic
  fun childPath(property: Property, path: String): String = if (path.isBlank()) property.id.value else "$path,${property.id.value}"

  /** Returns the name of the target entity of a Reference property within the given version,
   * or empty string if not set or no longer found.
   */
  @JvmStatic
  fun targetEntityName(property: Property, version: AppVersion): String =
    property.targetEntityId?.let { id -> version.entityDefinitions.find { it.id == id }?.name } ?: ""

  /** Returns the entity's property names joined as a comma-separated string,
   * or an empty string if the entity has no properties.
   */
  @JvmStatic
  fun propertyNames(entity: EntityDefinition): String =
    entity.properties.joinToString(", ") { it.name }

  /** Returns the entity's sort order as a comma-separated string of "PropertyName ASC/DESC",
   * or an empty string if no sort criteria are defined.
   */
  @JvmStatic
  fun sortOrderText(entity: EntityDefinition): String =
    entity.sortBy.joinToString(", ") { criteria ->
      val propName = entity.properties.find { it.id.value == criteria.propertyId }?.name ?: criteria.propertyId
      "$propName ${criteria.direction.name}"
    }

  /** Returns the AppData id string value. Used because AppDataId is a JvmInline value class
   * whose JVM getter is name-mangled, preventing Qute from resolving it via reflection.
   */
  @JvmStatic
  fun id(appData: AppData): String = appData.id.value

  /**
   * Returns the HTML input type suitable for generating a form field for the given property.
   * Used in the app-data-new template to render the correct input element per property type.
   */
  @JvmStatic
  fun htmlInputType(property: Property): String = inputTypeFor(property.type)

  /**
   * Returns the HTML input type suitable for generating a form field for the items of a LIST property.
   * Used in the app-data templates to render the correct input element per list item type.
   */
  @JvmStatic
  fun itemHtmlInputType(property: Property): String = inputTypeFor(property.listItemType)

  /** Whether [property] is a LIST of OBJECTs, rendered client-side like an OBJECT property (one group of fields per item). */
  @JvmStatic
  fun objectList(property: Property): Boolean = property.isObjectList

  private fun inputTypeFor(type: PropertyType?): String = when (type) {
    PropertyType.BOOLEAN -> "checkbox"
    PropertyType.LONG, PropertyType.DOUBLE -> "number"
    PropertyType.DATE -> "date"
    PropertyType.TIME -> "time"
    PropertyType.DATETIME -> "datetime-local"
    PropertyType.REF -> "select"
    else -> "text"
  }

  /** Returns the LIST item type name of the property, or empty string if not a LIST or not set. */
  @JvmStatic
  fun listItemType(property: Property): String = property.listItemType?.name ?: ""

  /** Returns entity definitions in their stored order (as defined by the developer). */
  @JvmStatic
  fun sortedEntityDefinitions(version: AppVersion): List<EntityDefinition> =
    version.entityDefinitions

  /** Returns reports sorted alphabetically by name. */
  @JvmStatic
  fun sortedReports(version: AppVersion): List<Report> =
    version.reports.sortedBy { it.name }

  /**
   * Returns the ComputedProperty id string value. Used because ComputedPropertyId is a JvmInline value class
   * whose JVM getter is name-mangled, preventing Qute from resolving it via reflection.
   */
  @JvmStatic
  fun id(computedProperty: ComputedProperty): String = computedProperty.id.value

  /** Returns the expression of the computed property, or empty string if not set. */
  @JvmStatic
  fun expression(computedProperty: ComputedProperty): String = computedProperty.expression ?: ""

  /** Returns the Kotlin script stored before ADR 0029 (no longer evaluated), or empty string if there is none. */
  @JvmStatic
  fun legacyScript(computedProperty: ComputedProperty): String = computedProperty.legacyScript ?: ""

  /** Returns the granularity name of the computed property's unit (e.g. `KILOMETERS`), or empty string without unit. */
  @JvmStatic
  fun unitName(computedProperty: ComputedProperty): String = computedProperty.unit?.storageGranularity?.let { (it as Enum<*>).name } ?: ""

  /** The largest display granularity name of a computed property's unit (e.g. `HOURS`), empty without one. */
  @JvmStatic
  fun maxUnitName(computedProperty: ComputedProperty): String = computedProperty.unit?.maxDisplayGranularity?.let { (it as Enum<*>).name } ?: ""

  /**
   * Looks up the reference options for one property id in the app-data-new/app-data-edit "propertyId -> options"
   * map. Used instead of the plain `referenceOptions.get(prop.id)` map lookup in the templates, because Qute's
   * checked-template type resolution doesn't fully propagate the nested `Map<String, List<AppDataRow>>` generic
   * through a chained `.get()` call - it resolves the loop variable's type to the raw `List` element type variable
   * instead of [AppDataRow], which then fails build-time property validation. A dedicated extension method with a
   * concrete, non-generic return type sidesteps that limitation entirely.
   */
  @JvmStatic
  fun referenceOptionsFor(referenceOptions: Map<String, List<AppDataRow>>, propertyId: String): List<AppDataRow> =
    referenceOptions[propertyId].orEmpty()
}
