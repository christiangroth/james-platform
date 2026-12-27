package de.chrgroth.james.platform.adapter.out.mongodb

import de.chrgroth.james.platform.domain.model.app.DataStamp
import java.time.Instant
import java.util.Date
import org.bson.Document
import com.mongodb.client.model.Accumulators
import com.mongodb.client.model.Aggregates
import com.mongodb.client.model.Sorts
import com.mongodb.client.model.Filters
import com.mongodb.client.model.ReplaceOptions
import de.chrgroth.james.platform.domain.model.app.AppData
import de.chrgroth.james.platform.domain.model.app.AppDataId
import de.chrgroth.james.platform.domain.model.app.EntityDefinitionId
import de.chrgroth.james.platform.domain.model.app.ImportProvenance
import de.chrgroth.james.platform.domain.model.app.InstalledAppId
import de.chrgroth.james.platform.domain.model.app.VersionNumber
import de.chrgroth.james.platform.domain.model.imports.ImportConnectionId
import de.chrgroth.james.platform.domain.port.out.app.AppDataRepositoryPort
import jakarta.enterprise.context.ApplicationScoped

@ApplicationScoped
class AppDataRepositoryAdapter(
  private val appDataDocumentRepository: AppDataDocumentRepository,
  private val mongoQueryMetrics: MongoQueryMetrics,
) : AppDataRepositoryPort {

  override fun findAllByInstalledAppId(installedAppId: InstalledAppId): List<AppData> =
    mongoQueryMetrics.timed("app_data.findAllByInstalledAppId") {
      appDataDocumentRepository.find(INSTALLED_APP_ID_FIELD, installedAppId.value).list().map { it.toDomain() }
    }

  override fun findAllByInstalledAppIdAndEntityType(installedAppId: InstalledAppId, entityType: EntityDefinitionId): List<AppData> =
    mongoQueryMetrics.timed("app_data.findAllByInstalledAppIdAndEntityType") {
      appDataDocumentRepository.find(
        Filters.and(
          Filters.eq(INSTALLED_APP_ID_FIELD, installedAppId.value),
          Filters.eq(ENTITY_TYPE_FIELD, entityType.value),
        ),
      ).list().map { it.toDomain() }
    }

  override fun findAllByInstalledAppIdAndEntityTypes(installedAppId: InstalledAppId, entityTypes: Set<EntityDefinitionId>): List<AppData> =
    if (entityTypes.isEmpty()) {
      emptyList()
    } else {
      mongoQueryMetrics.timed("app_data.findAllByInstalledAppIdAndEntityTypes") {
        appDataDocumentRepository.find(
          Filters.and(
            Filters.eq(INSTALLED_APP_ID_FIELD, installedAppId.value),
            Filters.`in`(ENTITY_TYPE_FIELD, entityTypes.map { it.value }),
          ),
        ).list().map { it.toDomain() }
      }
    }

  override fun findAll(): List<AppData> =
    mongoQueryMetrics.timed("app_data.findAll") {
      appDataDocumentRepository.listAll().map { it.toDomain() }
    }

  override fun findLatestByInstalledAppIdAndEntityType(installedAppId: InstalledAppId, entityType: EntityDefinitionId): AppData? =
    mongoQueryMetrics.timed("app_data.findLatestByInstalledAppIdAndEntityType") {
      appDataDocumentRepository.mongoCollection()
        .find(Filters.and(Filters.eq(INSTALLED_APP_ID_FIELD, installedAppId.value), Filters.eq(ENTITY_TYPE_FIELD, entityType.value)))
        .sort(Sorts.descending(CREATED_AT_FIELD))
        .limit(1)
        .firstOrNull()
        ?.toDomain()
    }

  override fun findCreatedSince(installedAppIds: Set<InstalledAppId>, entityTypes: Set<EntityDefinitionId>, since: Instant): List<AppData> =
    if (installedAppIds.isEmpty() || entityTypes.isEmpty()) {
      emptyList()
    } else {
      mongoQueryMetrics.timed("app_data.findCreatedSince") {
        appDataDocumentRepository.find(
          Filters.and(
            Filters.`in`(INSTALLED_APP_ID_FIELD, installedAppIds.map { it.value }),
            Filters.`in`(ENTITY_TYPE_FIELD, entityTypes.map { it.value }),
            Filters.gte(CREATED_AT_FIELD, Date.from(since)),
          ),
        ).list().map { it.toDomain() }
      }
    }

  override fun dataStamps(installedAppIds: Set<InstalledAppId>): Map<InstalledAppId, DataStamp> =
    if (installedAppIds.isEmpty()) {
      emptyMap()
    } else {
      mongoQueryMetrics.timed("app_data.dataStamps") {
        appDataDocumentRepository.mongoCollection().aggregate(
          listOf(
            Aggregates.match(Filters.`in`(INSTALLED_APP_ID_FIELD, installedAppIds.map { it.value })),
            Aggregates.group("\$$INSTALLED_APP_ID_FIELD", Accumulators.sum("count", 1), Accumulators.max("last", "\$$LAST_CHANGED_AT_FIELD")),
          ),
          Document::class.java,
        ).associate { doc ->
          InstalledAppId(doc.getString("_id")) to DataStamp(doc.get("count", Number::class.java).toLong(), doc.getDate("last")?.toInstant())
        }
      }
    }

  override fun findById(id: AppDataId): AppData? =
    mongoQueryMetrics.timed("app_data.findById") {
      appDataDocumentRepository.findById(id.value)?.toDomain()
    }

  override fun save(appData: AppData) {
    mongoQueryMetrics.timed("app_data.save") {
      val doc = appData.toDocument()
      appDataDocumentRepository.mongoCollection().replaceOne(
        Filters.eq(ID_FIELD, appData.id.value),
        doc,
        ReplaceOptions().upsert(true),
      )
    }
  }

  override fun delete(id: AppDataId) {
    mongoQueryMetrics.timed("app_data.delete") {
      appDataDocumentRepository.deleteById(id.value)
    }
  }

  override fun deleteAllByInstalledAppId(installedAppId: InstalledAppId) {
    mongoQueryMetrics.timed("app_data.deleteAllByInstalledAppId") {
      appDataDocumentRepository.mongoCollection().deleteMany(Filters.eq(INSTALLED_APP_ID_FIELD, installedAppId.value))
    }
  }

  override fun deleteAllByInstalledAppIdAndEntityType(installedAppId: InstalledAppId, entityType: EntityDefinitionId) {
    mongoQueryMetrics.timed("app_data.deleteAllByInstalledAppIdAndEntityType") {
      appDataDocumentRepository.mongoCollection().deleteMany(
        Filters.and(
          Filters.eq(INSTALLED_APP_ID_FIELD, installedAppId.value),
          Filters.eq(ENTITY_TYPE_FIELD, entityType.value),
        ),
      )
    }
  }

  private fun AppDataDocument.toDomain() = AppData(
    id = AppDataId(id),
    userId = userId,
    installedAppId = InstalledAppId(installedAppId),
    appVersion = VersionNumber(appVersion),
    lastValidatedWithVersion = VersionNumber(lastValidatedWithVersion),
    entityType = EntityDefinitionId(entityType),
    objectVersion = objectVersion,
    createdAt = createdAt,
    lastChangedAt = lastChangedAt,
    data = data,
    importProvenance = importProvenance?.let {
      ImportProvenance(
        connectionId = it.connectionId?.let { id -> ImportConnectionId(id) },
        connectionName = it.connectionName,
        sourceUrl = it.sourceUrl,
      )
    },
  )

  private fun AppData.toDocument() = AppDataDocument().also { doc ->
    doc.id = id.value
    doc.userId = userId
    doc.installedAppId = installedAppId.value
    doc.appVersion = appVersion.value
    doc.lastValidatedWithVersion = lastValidatedWithVersion.value
    doc.entityType = entityType.value
    doc.objectVersion = objectVersion
    doc.createdAt = createdAt
    doc.lastChangedAt = lastChangedAt
    doc.data = data
    doc.importProvenance = importProvenance?.let {
      ImportProvenanceDocument().also { pd ->
        pd.connectionId = it.connectionId?.value
        pd.connectionName = it.connectionName
        pd.sourceUrl = it.sourceUrl
      }
    }
  }

  companion object {
    internal const val ID_FIELD = "_id"
    internal const val INSTALLED_APP_ID_FIELD = "installedAppId"
    internal const val ENTITY_TYPE_FIELD = "entityType"
    internal const val CREATED_AT_FIELD = "createdAt"
    internal const val LAST_CHANGED_AT_FIELD = "lastChangedAt"
  }
}
