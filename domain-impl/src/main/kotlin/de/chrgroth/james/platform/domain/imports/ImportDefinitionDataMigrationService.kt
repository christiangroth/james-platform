package de.chrgroth.james.platform.domain.imports

import de.chrgroth.james.platform.domain.port.`in`.imports.ImportDefinitionDataMigrationPort
import de.chrgroth.james.platform.domain.port.out.imports.ImportDefinitionRepositoryPort
import jakarta.enterprise.context.ApplicationScoped
import mu.KLogging

@ApplicationScoped
@Suppress("Unused")
class ImportDefinitionDataMigrationService(
  private val importDefinitionRepository: ImportDefinitionRepositoryPort,
) : ImportDefinitionDataMigrationPort {

  override fun removeNotifyOnSlackField() {
    val changed = importDefinitionRepository.removeNotifyOnSlackField()
    logger.info { "Removed notifyOnSlack from $changed import definition(s)" }
  }

  companion object : KLogging()
}
