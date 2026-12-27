package de.chrgroth.james.platform.domain.port.`in`.dashboard

import arrow.core.Either
import de.chrgroth.james.platform.domain.error.DomainError
import de.chrgroth.james.platform.domain.model.dashboard.CaptureRhythm
import de.chrgroth.james.platform.domain.model.dashboard.MyDayView
import de.chrgroth.james.platform.domain.model.dashboard.PersonalDashboard

/** The user's personal dashboard "Mein Tag" (ADR 0030). [userId] is the username; every installation it addresses must belong to that user. */
interface PersonalDashboardPort {
  fun dashboard(userId: String): PersonalDashboard

  fun myDay(userId: String): MyDayView

  fun addCapture(userId: String, installedAppId: String, entityId: String, rhythm: CaptureRhythm, timesPerWeek: Int): Either<DomainError, PersonalDashboard>

  fun updateCapture(userId: String, captureId: String, rhythm: CaptureRhythm, timesPerWeek: Int): Either<DomainError, PersonalDashboard>

  fun removeCapture(userId: String, captureId: String): PersonalDashboard

  fun pin(userId: String, installedAppId: String, reportId: String, panelTitle: String): Either<DomainError, PersonalDashboard>

  fun unpin(userId: String, installedAppId: String, reportId: String, panelTitle: String): PersonalDashboard

  fun removePin(userId: String, pinId: String): PersonalDashboard
}
