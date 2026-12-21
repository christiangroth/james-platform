package de.chrgroth.james.platform.adapter.`in`.starter

import de.chrgroth.james.platform.domain.port.`in`.imports.ImportDefinitionDataMigrationPort
import de.chrgroth.quarkus.starters.domain.Starter
import jakarta.enterprise.context.ApplicationScoped

@ApplicationScoped
@Suppress("Unused")
class ImportDefinitionNotifyOnSlackRemovalStarter(
  private val importDefinitionDataMigration: ImportDefinitionDataMigrationPort,
) : Starter {

  override val id = "ImportDefinitionNotifyOnSlackRemovalStarter-v1"

  override fun execute() {
    importDefinitionDataMigration.removeNotifyOnSlackField()
  }
}
