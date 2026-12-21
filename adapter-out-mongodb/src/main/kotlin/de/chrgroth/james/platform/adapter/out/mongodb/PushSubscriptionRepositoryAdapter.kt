package de.chrgroth.james.platform.adapter.out.mongodb

import de.chrgroth.james.platform.domain.model.notification.PushSubscription
import de.chrgroth.james.platform.domain.model.user.UserId
import de.chrgroth.james.platform.domain.port.out.notification.PushSubscriptionRepositoryPort
import com.mongodb.client.model.Filters
import jakarta.enterprise.context.ApplicationScoped

@ApplicationScoped
class PushSubscriptionRepositoryAdapter(
  private val documentRepository: PushSubscriptionDocumentRepository,
  private val mongoQueryMetrics: MongoQueryMetrics,
) : PushSubscriptionRepositoryPort {

  override fun findByUser(userId: UserId): List<PushSubscription> =
    mongoQueryMetrics.timed("app_push_subscription.findByUser") {
      documentRepository.list(USER_ID_FIELD, userId.value).map { it.toDomain() }
    }

  override fun upsert(subscription: PushSubscription) {
    mongoQueryMetrics.timed("app_push_subscription.upsert") {
      documentRepository.persistOrUpdate(subscription.toDocument())
    }
  }

  override fun delete(userId: UserId, endpoint: String) {
    mongoQueryMetrics.timed("app_push_subscription.delete") {
      documentRepository.mongoCollection().deleteOne(Filters.and(Filters.eq(ID_FIELD, endpoint), Filters.eq(USER_ID_FIELD, userId.value)))
    }
  }

  override fun deleteAllOfUser(userId: UserId) {
    mongoQueryMetrics.timed("app_push_subscription.deleteAllOfUser") {
      documentRepository.mongoCollection().deleteMany(Filters.eq(USER_ID_FIELD, userId.value))
    }
  }

  private fun PushSubscription.toDocument() = PushSubscriptionDocument().also {
    it.endpoint = endpoint
    it.userId = userId.value
    it.p256dh = p256dh
    it.auth = auth
    it.deviceLabel = deviceLabel
    it.language = language
    it.createdAt = createdAt
  }

  private fun PushSubscriptionDocument.toDomain() = PushSubscription(endpoint, UserId(userId), p256dh, auth, deviceLabel, language, createdAt)

  companion object {
    internal const val ID_FIELD = "_id"
    internal const val USER_ID_FIELD = "userId"
  }
}
