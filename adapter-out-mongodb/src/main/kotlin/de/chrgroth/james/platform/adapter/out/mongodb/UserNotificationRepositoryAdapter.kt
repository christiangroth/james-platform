package de.chrgroth.james.platform.adapter.out.mongodb

import de.chrgroth.james.platform.domain.model.notification.NotificationType
import de.chrgroth.james.platform.domain.model.notification.UserNotification
import de.chrgroth.james.platform.domain.model.notification.UserNotificationId
import de.chrgroth.james.platform.domain.model.user.UserId
import de.chrgroth.james.platform.domain.port.out.notification.UserNotificationRepositoryPort
import com.mongodb.client.model.Filters
import com.mongodb.client.model.Sorts
import com.mongodb.client.model.Updates
import jakarta.enterprise.context.ApplicationScoped
import java.time.Instant

@ApplicationScoped
class UserNotificationRepositoryAdapter(
  private val documentRepository: UserNotificationDocumentRepository,
  private val mongoQueryMetrics: MongoQueryMetrics,
) : UserNotificationRepositoryPort {

  override fun insert(notification: UserNotification) {
    mongoQueryMetrics.timed("app_user_notification.insert") {
      documentRepository.persist(notification.toDocument())
    }
  }

  override fun findRecent(userId: UserId, limit: Int): List<UserNotification> =
    mongoQueryMetrics.timed("app_user_notification.findRecent") {
      documentRepository.mongoCollection()
        .find(Filters.eq(USER_ID_FIELD, userId.value))
        .sort(Sorts.descending(CREATED_AT_FIELD))
        .limit(limit)
        .mapNotNull { it.toDomain() }
    }

  override fun countUnread(userId: UserId): Long =
    mongoQueryMetrics.timed("app_user_notification.countUnread") {
      documentRepository.mongoCollection().countDocuments(Filters.and(Filters.eq(USER_ID_FIELD, userId.value), Filters.eq(READ_FIELD, false)))
    }

  override fun markRead(userId: UserId, id: UserNotificationId): Boolean =
    mongoQueryMetrics.timed("app_user_notification.markRead") {
      documentRepository.mongoCollection()
        .updateOne(Filters.and(Filters.eq(ID_FIELD, id.value), Filters.eq(USER_ID_FIELD, userId.value)), Updates.set(READ_FIELD, true))
        .matchedCount > 0
    }

  override fun markAllRead(userId: UserId) {
    mongoQueryMetrics.timed("app_user_notification.markAllRead") {
      documentRepository.mongoCollection()
        .updateMany(Filters.and(Filters.eq(USER_ID_FIELD, userId.value), Filters.eq(READ_FIELD, false)), Updates.set(READ_FIELD, true))
    }
  }

  override fun deleteCreatedBefore(threshold: Instant, readOnly: Boolean): Long =
    mongoQueryMetrics.timed("app_user_notification.deleteCreatedBefore") {
      val olderThan = Filters.lt(CREATED_AT_FIELD, threshold)
      documentRepository.mongoCollection()
        .deleteMany(if (readOnly) Filters.and(olderThan, Filters.eq(READ_FIELD, true)) else olderThan)
        .deletedCount
    }

  override fun deleteWithStoredTexts(): Long =
    mongoQueryMetrics.timed("app_user_notification.deleteWithStoredTexts") {
      documentRepository.mongoCollection().deleteMany(Filters.exists(LEGACY_TITLE_FIELD)).deletedCount
    }

  override fun deleteAllOfUser(userId: UserId) {
    mongoQueryMetrics.timed("app_user_notification.deleteAllOfUser") {
      documentRepository.mongoCollection().deleteMany(Filters.eq(USER_ID_FIELD, userId.value))
    }
  }

  private fun UserNotification.toDocument() = UserNotificationDocument().also {
    it.id = id.value
    it.userId = userId.value
    it.type = type.name
    it.params = params
    it.link = link
    it.createdAt = createdAt
    it.read = read
  }

  // notifications of a removed type are skipped instead of failing the whole list
  private fun UserNotificationDocument.toDomain(): UserNotification? {
    val notificationType = NotificationType.entries.firstOrNull { it.name == type } ?: return null
    return UserNotification(UserNotificationId(id), UserId(userId), notificationType, params, link, createdAt, read)
  }

  companion object {
    internal const val ID_FIELD = "_id"
    internal const val USER_ID_FIELD = "userId"
    internal const val READ_FIELD = "read"
    internal const val CREATED_AT_FIELD = "createdAt"
    private const val LEGACY_TITLE_FIELD = "title"
  }
}
