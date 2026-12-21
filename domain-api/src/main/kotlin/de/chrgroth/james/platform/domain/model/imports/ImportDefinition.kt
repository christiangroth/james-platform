package de.chrgroth.james.platform.domain.model.imports

import de.chrgroth.james.platform.domain.model.app.EntityDefinitionId
import java.time.Instant

@JvmInline
value class ImportDefinitionId(val value: String)

/**
 * The reusable, user-owned configuration a job's fetch-to-mapping pipeline is built from: which [ImportConnection]
 * (and, via [urlPostfix], which endpoint on it) to fetch from, which [targetEntityDefinitionId] and
 * [selectedDataPath] to import into and read records from, and how to [filterRules]/[mapping] them once fetched.
 * Unlike an [ImportJob], a definition is independent of any single run's payload/schema snapshot and survives an
 * accepted job (see `ImportService.handle`) - see docs/adr/0021-import-definition-job-split.md.
 *
 * [schedule], when set, is a Quartz-style cron expression (matching the dialect already used for `@Scheduled(cron =
 * ...)` elsewhere in this codebase, e.g. `ImportJobCleanupJob`) whose next due occurrence is enqueued as a delayed
 * `DomainOutboxEvent.RunScheduledImport` outbox event (see `ImportService.rescheduleNextRun`/`triggerScheduledImport`
 * and ADR 0019's delayed-dispatch section) rather than evaluated by a poller. [lastKnownSchema] is the raw schema
 * detected by the most recent run that was allowed to proceed to accept (or by the interactive job whose filter/mapping
 * was last saved); a later unattended run aborts without accepting if a source path the definition uses went missing
 * since (see `SchemaDrift`), to avoid silently importing data that no longer matches the configured mapping. Every
 * scheduled run of this definition that changed data or failed notifies the owner via a user notification (`IMPORT_COMPLETED`/
 * `IMPORT_FAILED`, see `ImportService.handle`); push delivery is configured per type by the user. [replaceExistingOnRun], when set,
 * makes every unattended run (scheduled or "run now") replace all existing data of the target entity instead of appending to
 * it - meant for sources that are the system of record and whose records carry no usable unique key.
 */
data class ImportDefinition(
  val id: ImportDefinitionId,
  val userId: String,
  val connectionId: ImportConnectionId,
  val name: String,
  val urlPostfix: String? = null,
  val targetEntityDefinitionId: EntityDefinitionId,
  val selectedDataPath: String? = null,
  val filterRules: List<FilterRule> = emptyList(),
  val mapping: Mapping? = null,
  val schedule: String? = null,
  val lastRunAt: Instant? = null,
  val lastKnownSchema: List<SchemaProperty> = emptyList(),
  val replaceExistingOnRun: Boolean = false,
  val createdAt: Instant,
  val lastChangedAt: Instant,
)
