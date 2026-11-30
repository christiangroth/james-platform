package de.chrgroth.james.platform.domain.imports

import de.chrgroth.james.platform.domain.model.imports.ImportDefinition
import de.chrgroth.james.platform.domain.model.imports.SchemaProperty

/**
 * Decides whether a scheduled run's source structure has drifted from the baseline it was last allowed to accept
 * against (see `ImportService.triggerScheduledImport`) in a way that matters to the definition.
 *
 * Only the source paths the definition actually uses count ([usedSourcePaths]: mapping source paths, reference
 * lookup criteria and filter rules). Drift is reported only when such a path was present in the baseline and is
 * missing from the current schema. Added fields, unused fields and used fields that were already absent from the
 * baseline (optional fields no record carried) never block a run, so a source that merely grows does not stall the
 * schedule.
 *
 * A changed value type on a used path is deliberately not treated as drift: the unattended run validates the
 * mapping against the freshly detected schema anyway, and an incompatible type there already aborts the run as
 * not ready, while a compatible change (e.g. a numeric field that now also carries decimals) should keep importing.
 * Per-run statistics (type counts, mandatory-ness, ranges) naturally vary with the data and are ignored as well.
 */
object SchemaDrift {

  /** Every source path [definition] reads: field mapping source paths, reference lookup criteria and filter rule paths. */
  fun usedSourcePaths(definition: ImportDefinition): Set<String> {
    val fieldMappings = definition.mapping?.fieldMappings.orEmpty()
    return buildSet {
      fieldMappings.mapNotNullTo(this) { it.sourcePath }
      fieldMappings.flatMapTo(this) { mapping -> mapping.referenceLookup?.criteria.orEmpty().map { it.sourcePath } }
      definition.filterRules.mapTo(this) { it.sourcePath }
    }
  }

  /** The [usedPaths] present in [baseline] but missing from [current], sorted; empty means no drift. */
  fun missingPaths(usedPaths: Set<String>, baseline: List<SchemaProperty>, current: List<SchemaProperty>): List<String> {
    val baselinePaths = baseline.mapTo(HashSet()) { it.path }
    val currentPaths = current.mapTo(HashSet()) { it.path }
    return usedPaths.filter { it in baselinePaths && it !in currentPaths }.sorted()
  }

  /** [missingPaths] for [definition]'s used paths against its [ImportDefinition.lastKnownSchema]. */
  fun missingPaths(definition: ImportDefinition, current: List<SchemaProperty>): List<String> =
    missingPaths(usedSourcePaths(definition), definition.lastKnownSchema, current)
}
