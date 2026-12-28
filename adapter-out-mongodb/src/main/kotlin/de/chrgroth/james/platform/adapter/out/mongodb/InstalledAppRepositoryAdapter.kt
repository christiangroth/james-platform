package de.chrgroth.james.platform.adapter.out.mongodb

import com.mongodb.client.model.Filters
import com.mongodb.client.model.ReplaceOptions
import de.chrgroth.james.platform.domain.model.app.AppColor
import de.chrgroth.james.platform.domain.model.app.AppIcon
import de.chrgroth.james.platform.domain.model.app.AppId
import de.chrgroth.james.platform.domain.model.app.AppVersionId
import de.chrgroth.james.platform.domain.model.app.EntityDefinitionId
import de.chrgroth.james.platform.domain.model.app.InstalledApp
import de.chrgroth.james.platform.domain.model.app.InstalledAppId
import de.chrgroth.james.platform.domain.model.app.VersionNumber
import de.chrgroth.james.platform.domain.port.out.app.InstalledAppRepositoryPort
import jakarta.enterprise.context.ApplicationScoped

@ApplicationScoped
class InstalledAppRepositoryAdapter(
  private val installedAppDocumentRepository: InstalledAppDocumentRepository,
  private val mongoQueryMetrics: MongoQueryMetrics,
) : InstalledAppRepositoryPort {

  override fun findById(id: InstalledAppId): InstalledApp? =
    mongoQueryMetrics.timed("installed_app.findById") {
      installedAppDocumentRepository.findById(id.value)?.toDomain()
    }

  override fun findByUserIdAndAppId(userId: String, appId: AppId): InstalledApp? =
    mongoQueryMetrics.timed("installed_app.findByUserIdAndAppId") {
      installedAppDocumentRepository.find(
        Filters.and(Filters.eq(USER_ID_FIELD, userId), Filters.eq(APP_ID_FIELD, appId.value)),
      ).firstResult()?.toDomain()
    }

  override fun findAllByUserId(userId: String): List<InstalledApp> =
    mongoQueryMetrics.timed("installed_app.findAllByUserId") {
      installedAppDocumentRepository.find(USER_ID_FIELD, userId).list().map { it.toDomain() }
    }

  override fun findAllNonTest(): List<InstalledApp> =
    mongoQueryMetrics.timed("installed_app.findAllNonTest") {
      installedAppDocumentRepository.listAll().filter { !it.isTest }.map { it.toDomain() }
    }

  override fun findAllByAppId(appId: AppId): List<InstalledApp> =
    mongoQueryMetrics.timed("installed_app.findAllByAppId") {
      installedAppDocumentRepository.find(APP_ID_FIELD, appId.value).list().map { it.toDomain() }
    }

  override fun save(installedApp: InstalledApp) {
    mongoQueryMetrics.timed("installed_app.save") {
      val doc = installedApp.toDocument()
      installedAppDocumentRepository.mongoCollection().replaceOne(
        Filters.eq(ID_FIELD, installedApp.id.value),
        doc,
        ReplaceOptions().upsert(true),
      )
    }
  }

  override fun delete(id: InstalledAppId) {
    mongoQueryMetrics.timed("installed_app.delete") {
      installedAppDocumentRepository.deleteById(id.value)
    }
  }

  private fun InstalledAppDocument.toDomain() = InstalledApp(
    id = InstalledAppId(id),
    userId = userId,
    appId = AppId(appId),
    installedVersionNumber = VersionNumber(installedVersionNumber),
    installedAt = installedAt,
    isTest = isTest,
    installedVersionId = installedVersionId?.let { AppVersionId(it) },
    generatingEntityId = generatingEntityId?.let { EntityDefinitionId(it) },
    color = AppColor.fromName(color),
    icon = AppIcon.fromName(icon),
  )

  private fun InstalledApp.toDocument() = InstalledAppDocument().also { doc ->
    doc.id = id.value
    doc.userId = userId
    doc.appId = appId.value
    doc.installedVersionNumber = installedVersionNumber.value
    doc.installedAt = installedAt
    doc.isTest = isTest
    doc.installedVersionId = installedVersionId?.value
    doc.generatingEntityId = generatingEntityId?.value
    doc.color = color?.name
    doc.icon = icon?.name
  }

  companion object {
    internal const val ID_FIELD = "_id"
    internal const val USER_ID_FIELD = "userId"
    internal const val APP_ID_FIELD = "appId"
  }
}
