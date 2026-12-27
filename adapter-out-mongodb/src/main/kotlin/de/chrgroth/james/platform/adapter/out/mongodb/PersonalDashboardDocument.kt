package de.chrgroth.james.platform.adapter.out.mongodb

import io.quarkus.mongodb.panache.common.MongoEntity
import org.bson.codecs.pojo.annotations.BsonId

/** The personal dashboard "Mein Tag" of a user (ADR 0030), one document per user keyed by the username. */
@MongoEntity(collection = "app_personal_dashboard")
class PersonalDashboardDocument {

  @BsonId
  lateinit var userId: String
  var captures: MutableList<RegularCaptureDocument> = mutableListOf()
  var pins: MutableList<PinnedStatDocument> = mutableListOf()
}

class RegularCaptureDocument {
  lateinit var id: String
  lateinit var installedAppId: String
  lateinit var entityId: String
  lateinit var rhythm: String
  var timesPerWeek: Int = 1
  var since: String? = null
}

class PinnedStatDocument {
  lateinit var id: String
  lateinit var installedAppId: String
  lateinit var reportId: String
  lateinit var panelTitle: String
}
