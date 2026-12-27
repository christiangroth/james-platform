package de.chrgroth.james.platform.domain.port.out.app

import de.chrgroth.james.platform.domain.model.app.App
import de.chrgroth.james.platform.domain.model.app.AppId
import de.chrgroth.james.platform.domain.model.app.AppName

interface AppRepositoryPort {
  fun findById(appId: AppId): App?

  /** Loads several apps in one query; ids without a stored app are skipped. */
  fun findAllByIds(appIds: Collection<AppId>): List<App>
  fun findByName(name: AppName): App?
  fun findAll(): List<App>
  fun findAllByDeveloperId(developerId: String): List<App>
  fun deleteAllWithoutDeveloperId()
  fun deleteAll()
  fun delete(appId: AppId)
  fun save(app: App)
  fun renameToNewCollection()
}
