package de.chrgroth.james.platform.adapter.out.mongodb

import de.chrgroth.james.platform.domain.model.dashboard.CaptureRhythm
import de.chrgroth.james.platform.domain.model.dashboard.PersonalDashboard
import de.chrgroth.james.platform.domain.model.dashboard.PinnedStat
import de.chrgroth.james.platform.domain.model.dashboard.RegularCapture
import de.chrgroth.james.platform.domain.port.out.dashboard.PersonalDashboardRepositoryPort
import jakarta.enterprise.context.ApplicationScoped
import java.time.LocalDate

@ApplicationScoped
class PersonalDashboardRepositoryAdapter(
  private val documentRepository: PersonalDashboardDocumentRepository,
  private val mongoQueryMetrics: MongoQueryMetrics,
) : PersonalDashboardRepositoryPort {

  override fun findByUserId(userId: String): PersonalDashboard? =
    mongoQueryMetrics.timed("app_personal_dashboard.findByUserId") {
      documentRepository.findById(userId)?.toDomain()
    }

  override fun save(dashboard: PersonalDashboard) {
    mongoQueryMetrics.timed("app_personal_dashboard.save") {
      documentRepository.persistOrUpdate(dashboard.toDocument())
    }
  }

  override fun deleteByUserId(userId: String) {
    mongoQueryMetrics.timed("app_personal_dashboard.deleteByUserId") {
      documentRepository.deleteById(userId)
    }
  }

  private fun PersonalDashboardDocument.toDomain() = PersonalDashboard(
    userId = userId,
    captures = captures.mapNotNull { capture ->
      val rhythm = CaptureRhythm.entries.find { it.name == capture.rhythm } ?: return@mapNotNull null
      RegularCapture(
        id = capture.id,
        installedAppId = capture.installedAppId,
        entityId = capture.entityId,
        rhythm = rhythm,
        timesPerWeek = capture.timesPerWeek,
        since = capture.since?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.EPOCH,
      )
    },
    pins = pins.map { PinnedStat(it.id, it.installedAppId, it.reportId, it.panelTitle) },
  )

  private fun PersonalDashboard.toDocument() = PersonalDashboardDocument().also { doc ->
    doc.userId = userId
    doc.captures = captures.map { capture ->
      RegularCaptureDocument().also {
        it.id = capture.id
        it.installedAppId = capture.installedAppId
        it.entityId = capture.entityId
        it.rhythm = capture.rhythm.name
        it.timesPerWeek = capture.timesPerWeek
        it.since = capture.since.toString()
      }
    }.toMutableList()
    doc.pins = pins.map { pin ->
      PinnedStatDocument().also {
        it.id = pin.id
        it.installedAppId = pin.installedAppId
        it.reportId = pin.reportId
        it.panelTitle = pin.panelTitle
      }
    }.toMutableList()
  }
}
