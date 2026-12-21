package de.chrgroth.james.platform.adapter.out.mongodb

import io.quarkus.mongodb.panache.common.MongoEntity
import org.bson.codecs.pojo.annotations.BsonId
import java.time.Instant

@MongoEntity(collection = "app_user_notification")
class UserNotificationDocument {

  @BsonId
  lateinit var id: String
  lateinit var userId: String
  lateinit var type: String
  lateinit var title: String
  lateinit var body: String
  lateinit var link: String
  lateinit var createdAt: Instant
  var read: Boolean = false
}
