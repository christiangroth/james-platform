package de.chrgroth.james.platform.domain.port.`in`.app

import de.chrgroth.james.platform.domain.model.app.InstalledApp
import arrow.core.Either
import de.chrgroth.james.platform.domain.error.DomainError
import de.chrgroth.james.platform.domain.model.app.AppData
import de.chrgroth.james.platform.domain.model.app.EntityDefinition
import de.chrgroth.james.platform.domain.model.app.EntityDefinitionId

interface AppDataPort {
  /**
   * Starting values "like last time" for a new object of [entity] in [installedApp] (already checked to belong to the user): the values of the latest
   * object for every property that allows it (see [de.chrgroth.james.platform.domain.model.app.PropertyInputHints.prefill]), by property id.
   */
  fun prefillValues(installedApp: InstalledApp, entity: EntityDefinition): Map<String, String>

  fun createAppData(
    userId: String,
    installedAppId: String,
    entityTypeId: String,
    data: Map<String, List<String>>,
  ): Either<DomainError, AppData>

  fun listAppData(userId: String, installedAppId: String): Either<DomainError, List<AppData>>

  /** Like [listAppData], but only the objects of the given entity types (loaded with a single filtered query). */
  fun listAppDataOfEntities(userId: String, installedAppId: String, entityTypes: Set<EntityDefinitionId>): Either<DomainError, List<AppData>>

  fun getAppData(userId: String, installedAppId: String, dataId: String): Either<DomainError, AppData>

  fun updateAppData(
    userId: String,
    installedAppId: String,
    dataId: String,
    data: Map<String, List<String>>,
  ): Either<DomainError, AppData>

  fun deleteAppData(userId: String, installedAppId: String, dataId: String): Either<DomainError, Int>

  fun getValueProposals(
    userId: String,
    installedAppId: String,
    entityTypeId: String,
    propertyId: String,
    currentData: Map<String, String>,
  ): Either<DomainError, List<String>>

  /**
   * Runs the same constraint validation [createAppData]/[updateAppData] apply, against already-stored-form [data] (no unit conversion or
   * form-value decoding), for reuse by callers that already hold data in that form, e.g. App Version Migration.
   * [excludingDataId], if given, excludes that object's own AppData row from sibling-uniqueness checks (as when re-validating that same object).
   */
  fun validateEntityData(entityDef: EntityDefinition, data: Map<String, String?>, installedAppId: String, excludingDataId: String? = null): Either<DomainError, Unit>
}
