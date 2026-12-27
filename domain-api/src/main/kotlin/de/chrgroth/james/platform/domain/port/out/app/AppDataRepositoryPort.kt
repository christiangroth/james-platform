package de.chrgroth.james.platform.domain.port.out.app

import de.chrgroth.james.platform.domain.model.app.AppData
import de.chrgroth.james.platform.domain.model.app.AppDataId
import de.chrgroth.james.platform.domain.model.app.EntityDefinitionId
import de.chrgroth.james.platform.domain.model.app.InstalledAppId

interface AppDataRepositoryPort {
  fun findAllByInstalledAppId(installedAppId: InstalledAppId): List<AppData>
  fun findAllByInstalledAppIdAndEntityType(installedAppId: InstalledAppId, entityType: EntityDefinitionId): List<AppData>

  /** The objects of the installation whose entity type is one of [entityTypes] (a single query; empty set yields an empty list). */
  fun findAllByInstalledAppIdAndEntityTypes(installedAppId: InstalledAppId, entityTypes: Set<EntityDefinitionId>): List<AppData>

  /** Returns every stored AppData object across all installed apps. Acceptable only for one-time startup migrations, never for request handling. */
  fun findAll(): List<AppData>

  /** The most recently created object of [entityType] in the installation, or `null` (one indexed query, for the "like last time" prefill). */
  fun findLatestByInstalledAppIdAndEntityType(installedAppId: InstalledAppId, entityType: EntityDefinitionId): AppData?
  fun findById(id: AppDataId): AppData?
  fun save(appData: AppData)
  fun delete(id: AppDataId)
  fun deleteAllByInstalledAppId(installedAppId: InstalledAppId)
  fun deleteAllByInstalledAppIdAndEntityType(installedAppId: InstalledAppId, entityType: EntityDefinitionId)
}
