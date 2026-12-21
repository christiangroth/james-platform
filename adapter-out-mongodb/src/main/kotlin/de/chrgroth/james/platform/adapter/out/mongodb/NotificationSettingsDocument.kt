package de.chrgroth.james.platform.adapter.out.mongodb

import io.quarkus.mongodb.panache.common.MongoEntity
import org.bson.codecs.pojo.annotations.BsonId

/**
 * One document per user (id = user id) holding the push setting per notification type, plus one application-wide
 * document ([VAPID_KEYS_ID]) holding the VAPID key pair.
 */
@MongoEntity(collection = "app_notification_settings")
class NotificationSettingsDocument {

  @BsonId
  lateinit var id: String
  var pushEnabled: MutableMap<String, Boolean> = mutableMapOf()
  var vapidPublicKey: String? = null
  var vapidEncryptedPrivateKey: String? = null

  companion object {
    const val VAPID_KEYS_ID = "vapid-keys"
  }
}
