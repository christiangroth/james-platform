package de.chrgroth.james.platform.domain.port.out.notification

import de.chrgroth.james.platform.domain.model.notification.PushSubscription
import de.chrgroth.james.platform.domain.model.user.UserId

interface PushSubscriptionRepositoryPort {
  fun findByUser(userId: UserId): List<PushSubscription>

  /** Inserts or replaces the subscription with the same endpoint (a browser re-subscribing may switch users). */
  fun upsert(subscription: PushSubscription)
  fun delete(userId: UserId, endpoint: String)
  fun deleteAllOfUser(userId: UserId)
}
