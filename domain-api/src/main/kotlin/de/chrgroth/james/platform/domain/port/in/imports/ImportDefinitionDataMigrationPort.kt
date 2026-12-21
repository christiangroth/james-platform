package de.chrgroth.james.platform.domain.port.`in`.imports

interface ImportDefinitionDataMigrationPort {
  /** Removes the `notifyOnSlack` flag, replaced by user notifications with a per-type push setting. */
  fun removeNotifyOnSlackField()
}
