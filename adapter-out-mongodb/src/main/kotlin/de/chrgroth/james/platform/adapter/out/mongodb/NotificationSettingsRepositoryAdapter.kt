package de.chrgroth.james.platform.adapter.out.mongodb

import de.chrgroth.james.platform.domain.model.notification.NotificationSettings
import de.chrgroth.james.platform.domain.model.notification.NotificationType
import de.chrgroth.james.platform.domain.model.notification.StoredVapidKeys
import de.chrgroth.james.platform.domain.model.user.UserId
import de.chrgroth.james.platform.domain.port.out.notification.NotificationSettingsRepositoryPort
import com.mongodb.client.model.Filters
import com.mongodb.client.model.UpdateOptions
import com.mongodb.client.model.Updates
import jakarta.enterprise.context.ApplicationScoped
import org.bson.conversions.Bson

@ApplicationScoped
class NotificationSettingsRepositoryAdapter(
  private val documentRepository: NotificationSettingsDocumentRepository,
  private val mongoQueryMetrics: MongoQueryMetrics,
) : NotificationSettingsRepositoryPort {

  override fun load(userId: UserId): NotificationSettings =
    mongoQueryMetrics.timed("app_notification_settings.load") {
      val stored = documentRepository.findById(userId.value)?.pushEnabled.orEmpty()
      NotificationSettings(
        pushEnabled = stored.mapNotNull { (name, enabled) -> NotificationType.entries.firstOrNull { it.name == name }?.let { it to enabled } }.toMap(),
      )
    }

  override fun setPushEnabled(userId: UserId, type: NotificationType, enabled: Boolean) {
    mongoQueryMetrics.timed("app_notification_settings.setPushEnabled") {
      upsert(userId.value, Updates.set("$PUSH_ENABLED_FIELD.${type.name}", enabled))
    }
  }

  override fun deleteAllOfUser(userId: UserId) {
    mongoQueryMetrics.timed("app_notification_settings.deleteAllOfUser") {
      documentRepository.deleteById(userId.value)
    }
  }

  override fun loadVapidKeys(): StoredVapidKeys? =
    mongoQueryMetrics.timed("app_notification_settings.loadVapidKeys") {
      documentRepository.findById(NotificationSettingsDocument.VAPID_KEYS_ID)?.let { document ->
        val publicKey = document.vapidPublicKey
        val privateKey = document.vapidEncryptedPrivateKey
        if (publicKey != null && privateKey != null) StoredVapidKeys(publicKey, privateKey) else null
      }
    }

  override fun saveVapidKeys(keys: StoredVapidKeys) {
    mongoQueryMetrics.timed("app_notification_settings.saveVapidKeys") {
      upsert(
        NotificationSettingsDocument.VAPID_KEYS_ID,
        Updates.combine(Updates.set(VAPID_PUBLIC_KEY_FIELD, keys.publicKey), Updates.set(VAPID_PRIVATE_KEY_FIELD, keys.encryptedPrivateKey)),
      )
    }
  }

  private fun upsert(id: String, update: Bson) {
    documentRepository.mongoCollection().updateOne(Filters.eq(ID_FIELD, id), update, UpdateOptions().upsert(true))
  }

  companion object {
    private const val ID_FIELD = "_id"
    private const val PUSH_ENABLED_FIELD = "pushEnabled"
    private const val VAPID_PUBLIC_KEY_FIELD = "vapidPublicKey"
    private const val VAPID_PRIVATE_KEY_FIELD = "vapidEncryptedPrivateKey"
  }
}
