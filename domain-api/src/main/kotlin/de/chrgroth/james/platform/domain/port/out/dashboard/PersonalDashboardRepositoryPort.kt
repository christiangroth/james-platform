package de.chrgroth.james.platform.domain.port.out.dashboard

import de.chrgroth.james.platform.domain.model.dashboard.PersonalDashboard

interface PersonalDashboardRepositoryPort {
  fun findByUserId(userId: String): PersonalDashboard?
  fun save(dashboard: PersonalDashboard)
  fun deleteByUserId(userId: String)
}
