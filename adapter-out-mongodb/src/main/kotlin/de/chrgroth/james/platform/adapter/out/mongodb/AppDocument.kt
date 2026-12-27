package de.chrgroth.james.platform.adapter.out.mongodb

import io.quarkus.mongodb.panache.common.MongoEntity
import org.bson.codecs.pojo.annotations.BsonId
import java.time.Instant

@MongoEntity(collection = "app_app")
class AppDocument {

  @BsonId
  lateinit var id: String
  lateinit var name: String
  var description: String? = null
  var color: String? = null
  var icon: String? = null
  lateinit var developerId: String
  lateinit var status: String
  lateinit var createdAt: Instant
  lateinit var updatedAt: Instant
}
