package de.chrgroth.james.platform.domain.model.app

import java.time.Instant

/**
 * Cheap fingerprint of an installation's data: number of objects and latest change. Creating, editing, importing, migrating or deleting objects
 * changes it, so results computed from the data (report results) stay valid as long as the stamp, the installed version and the day are the same.
 */
data class DataStamp(val count: Long, val lastChangedAt: Instant?) {
  companion object {
    val EMPTY = DataStamp(0, null)
  }
}
