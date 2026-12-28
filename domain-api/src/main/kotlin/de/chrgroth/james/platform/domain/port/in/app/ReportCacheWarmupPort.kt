package de.chrgroth.james.platform.domain.port.`in`.app

import de.chrgroth.james.platform.domain.model.app.InstalledAppId

/**
 * Keeps the report result cache (see [ReportPort.cachedReport]) warm, so the first call of a report after a restart, a data change or a day change
 * is answered from the cache instead of computing it while the user waits. All work runs in the background and never blocks the caller.
 */
interface ReportCacheWarmupPort {

  /** Computes the default selection of every report of all (non-test) installations in the background and re-runs this daily shortly after midnight. */
  fun startWarmup()

  /**
   * Recomputes the reports of [installedAppId] in the background after its data, configuration or version changed. Calls within a short window are
   * merged into one run.
   */
  fun scheduleRefresh(installedAppId: InstalledAppId)
}
