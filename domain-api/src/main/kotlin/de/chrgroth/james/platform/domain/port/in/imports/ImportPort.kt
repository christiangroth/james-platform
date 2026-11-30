package de.chrgroth.james.platform.domain.port.`in`.imports

import arrow.core.Either
import de.chrgroth.james.platform.domain.error.DomainError
import de.chrgroth.james.platform.domain.model.imports.DryRunReport
import de.chrgroth.james.platform.domain.model.imports.FieldMapping
import de.chrgroth.james.platform.domain.model.imports.FilterRule
import de.chrgroth.james.platform.domain.model.imports.FilterSample
import de.chrgroth.james.platform.domain.model.imports.FilterView
import de.chrgroth.james.platform.domain.model.imports.ImportDefinition
import de.chrgroth.james.platform.domain.model.imports.ImportJob
import de.chrgroth.james.platform.domain.model.imports.MappingSample
import de.chrgroth.james.platform.domain.model.imports.MappingView
import de.chrgroth.james.platform.domain.outbox.DomainOutboxEvent
import java.time.Instant

interface ImportPort {
  /** Lists all of [userId]'s import jobs across every installed app, newest first. */
  fun listAllImportJobs(userId: String): List<ImportJob>

  /** Lists all of [userId]'s import definitions, for bulk-joining connection/target entity/mapping data onto [listAllImportJobs] (see [ImportDefinition]). */
  fun listAllImportDefinitions(userId: String): List<ImportDefinition>

  /**
   * The next occurrence of [schedule] strictly after [after] - a pure, informational computation (not an actual
   * trigger), for a definitions overview to display a "next run" column without inbound adapters depending on the
   * cron evaluation library directly. Null if [schedule] is invalid or has no future occurrence.
   */
  fun nextScheduledRunAt(schedule: String, after: Instant): Instant?

  /**
   * Fetches from the connection's base URL - or, when [urlPostfix] is given, from the base URL with it appended -
   * through the connection's stored credentials, and creates a new job targeting [targetEntityDefinitionId]
   * within [installedAppId].
   */
  fun triggerImport(userId: String, installedAppId: String, connectionId: String, targetEntityDefinitionId: String, urlPostfix: String? = null): Either<DomainError, ImportJob>

  /**
   * Fetches from the connection's base URL - or, when [urlPostfix] is given, from the base URL with it appended -
   * through the connection's stored credentials, and checks that the response is a JSON object, without persisting
   * anything. Lets users verify a "New Import" form's inputs before submitting it.
   */
  fun testConnectionUrl(userId: String, connectionId: String, urlPostfix: String?): Either<DomainError, Unit>

  /**
   * Runs an unattended import from [definitionId]'s already-configured [ImportDefinition.selectedDataPath],
   * [ImportDefinition.filterRules] and [ImportDefinition.mapping] - no interactive steps. Aborts without creating or
   * accepting a job if the definition has no mapping/data path configured, if mapping validation is not blocking-issue-free,
   * or if a source path the definition uses is missing from the freshly detected schema although present in
   * [ImportDefinition.lastKnownSchema] (see `SchemaDrift`;
   * [de.chrgroth.james.platform.domain.model.imports.ImportTrigger.SYSTEM]). On every outcome
   * [ImportDefinition.lastRunAt] is set to now. Called by [handle] when a [DomainOutboxEvent.RunScheduledImport]
   * dispatches, not directly by inbound adapters.
   */
  fun triggerScheduledImport(definitionId: String): Either<DomainError, ImportJob>

  /**
   * Sets or clears (with `null`) [ImportDefinition.schedule], and sets [ImportDefinition.notifyOnSlack] and
   * [ImportDefinition.replaceExistingOnRun]; requires
   * the definition to already have a [ImportDefinition.selectedDataPath] and [ImportDefinition.mapping]. Cancels any
   * previously enqueued [DomainOutboxEvent.RunScheduledImport] for this definition and, when a schedule remains set,
   * enqueues a fresh one delayed until the new schedule's next due occurrence (see ADR 0019's delayed-dispatch
   * section) - replacing the previous cron-poll loop.
   */
  fun updateSchedule(
    userId: String,
    definitionId: String,
    schedule: String?,
    notifyOnSlack: Boolean,
    replaceExistingOnRun: Boolean,
  ): Either<DomainError, ImportDefinition>

  /**
   * Renames [definitionId] to the trimmed [name], e.g. to tell apart several definitions that got the same generated
   * "Connection: Entity" name; the name shows up in the definition list, the API and the Slack run summaries. A blank
   * name is rejected with [de.chrgroth.james.platform.domain.error.ImportError.BLANK_DEFINITION_NAME]; ownership-checked like [updateSchedule].
   */
  fun renameImportDefinition(userId: String, definitionId: String, name: String): Either<DomainError, ImportDefinition>

  /**
   * Runs the same unattended fetch-to-accept pipeline as [triggerScheduledImport], but for a user-initiated
   * one-off re-run of an already-configured [definitionId] - ownership-checked, and recorded with
   * [de.chrgroth.james.platform.domain.model.imports.ImportTrigger.USER] instead of `SYSTEM`. Shares the same
   * abort conditions (unconfigured definition, mapping not blocking-issue-free, schema drift) and the same
   * [ImportDefinition.lastRunAt]/[ImportDefinition.lastKnownSchema] bookkeeping.
   */
  fun triggerDefinitionRun(userId: String, definitionId: String): Either<DomainError, ImportJob>

  /**
   * Starts a fresh INTERACTIVE [ImportJob] for an already-existing [definitionId], reusing its
   * [ImportDefinition.connectionId], [ImportDefinition.urlPostfix] and [ImportDefinition.targetEntityDefinitionId]
   * instead of creating a new [ImportDefinition] - the escape hatch for a definition whose every job was deleted
   * (e.g. before the initial data-path/filter/mapping wizard was ever finished), which would otherwise be
   * permanently stuck: its "Run" ([triggerDefinitionRun]) stays disabled until it is fully configured, and until
   * now the only way back in was deleting the definition and starting over via "Neuer Import" (issue #679). Mirrors
   * [triggerImport]'s fetch/detect pipeline, but attaches the new job to [definitionId] rather than a newly created
   * definition; ownership-checked the same way as [triggerDefinitionRun].
   */
  fun startImportJob(userId: String, definitionId: String): Either<DomainError, ImportJob>

  /**
   * Deletes [definitionId] itself; any of its still-unaccepted [ImportJob]s are left in place, same as deleting an
   * [de.chrgroth.james.platform.domain.model.imports.ImportConnection] does not cascade to jobs referencing it.
   * Cancels any pending [DomainOutboxEvent.RunScheduledImport] for this definition, so a deleted definition's
   * previously scheduled run does not still fire.
   */
  fun deleteImportDefinition(userId: String, definitionId: String): Either<DomainError, Unit>
  fun deleteImportJob(userId: String, importJobId: String): Either<DomainError, Unit>
  fun selectDataPath(userId: String, importJobId: String, dataPath: String): Either<DomainError, ImportJob>
  fun getFilterView(userId: String, importJobId: String): Either<DomainError, FilterView>

  /** Replaces the job's definition's filter rules, applied in order before mapping/dry-run ever see a source record (see [FilterRule]). */
  fun updateFilter(userId: String, importJobId: String, filterRules: List<FilterRule>): Either<DomainError, FilterView>

  /** Distinct textual values found in the job's source records at [sourcePath], for the filter UI to offer as picks instead of free text (see [de.chrgroth.james.platform.domain.imports.FilterEvaluator.distinctValues]). */
  fun resolveFilterFieldValues(userId: String, importJobId: String, sourcePath: String): Either<DomainError, List<String>>

  /**
   * A single source record at [index] within the matched (or, with [matched] false, excluded) side of the job's
   * filter pipeline, for the filter step's live preview (see [FilterSample]).
   */
  fun resolveFilterSample(userId: String, importJobId: String, matched: Boolean, index: Int): Either<DomainError, FilterSample>
  fun getMappingView(userId: String, importJobId: String): Either<DomainError, MappingView>
  fun updateMapping(
    userId: String,
    importJobId: String,
    fieldMappings: List<FieldMapping>,
  ): Either<DomainError, MappingView>

  /** Builds all target objects for the mapping (without saving them) and validates each against the target entity definition's constraints. */
  fun dryRun(userId: String, importJobId: String): Either<DomainError, DryRunReport>

  /**
   * A single source record at [index] within the job's filtered record set, together with the [DryRunObject] the
   * given, not yet saved, [fieldMappings] would produce for it - the Mapping step's live preview (see
   * [MappingSample]). Runs the dry-run logic against a batch of one record only, so recalculating the preview after
   * a mapping rule change stays cheap regardless of import job size.
   */
  fun resolveMappingSample(userId: String, importJobId: String, index: Int, fieldMappings: List<FieldMapping>): Either<DomainError, MappingSample>

  /**
   * Marks the job as [de.chrgroth.james.platform.domain.model.imports.ImportStatus.ACCEPTING] and enqueues a
   * [DomainOutboxEvent.AcceptDryRun] outbox event for background processing (see [handle]), instead of running
   * the accept synchronously in the request - the source data volume is unbounded, so it could otherwise exceed
   * the request timeout. Returns the updated job immediately; the caller must poll or reload to observe completion
   * (the job transitions to [de.chrgroth.james.platform.domain.model.imports.ImportStatus.ACCEPTED] by [handle]
   * once processing finishes, and is kept as history rather than deleted - see docs/adr/0022-import-job-history.md).
   */
  fun acceptDryRun(userId: String, importJobId: String, replaceExisting: Boolean): Either<DomainError, ImportJob>

  /**
   * Performs the actual accept: saves every valid object from the current dry-run, discards invalid ones, and marks
   * the [ImportJob] [de.chrgroth.james.platform.domain.model.imports.ImportStatus.ACCEPTED] instead of deleting it,
   * so it remains available as a past run in its definition's "Historie" view (see docs/adr/0022-import-job-history.md)
   * until `ImportCleanupService` removes it by age - its [de.chrgroth.james.platform.domain.model.imports.ImportDefinition]
   * is left untouched so it can be reused for a later import. When [DomainOutboxEvent.AcceptDryRun.replaceExisting]
   * is set, every existing instance of the target entity is deleted first, and the dry-run is re-evaluated against
   * that now-empty state — so a record only skipped because it collided with data that is about to be deleted ends
   * up saved instead. Called by the outbox dispatcher, not directly by inbound adapters. A no-longer-existing
   * import job (already processed by a prior delivery, or deleted by the user) is treated as a no-op success.
   */
  fun handle(event: DomainOutboxEvent.AcceptDryRun): Either<DomainError, Unit>

  /**
   * Runs [event.importDefinitionId]'s due scheduled import (same fetch-to-accept pipeline as [triggerScheduledImport]),
   * notifying on Slack on failure when [ImportDefinition.notifyOnSlack] is set, then enqueues its own successor for
   * the schedule's next due occurrence - replacing the previous cron-poll loop (`ImportDefinitionScheduleJob`,
   * removed) with delayed dispatch, per ADR 0019. A no-longer-existing definition, or one whose schedule was cleared
   * since this event was enqueued, is a no-op success with no successor enqueued. Called by the outbox dispatcher,
   * not directly by inbound adapters.
   */
  fun handle(event: DomainOutboxEvent.RunScheduledImport): Either<DomainError, Unit>
}
