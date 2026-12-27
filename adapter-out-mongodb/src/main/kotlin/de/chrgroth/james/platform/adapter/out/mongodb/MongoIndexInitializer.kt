package de.chrgroth.james.platform.adapter.out.mongodb

import com.mongodb.client.model.IndexOptions
import com.mongodb.client.model.Indexes
import io.quarkus.runtime.StartupEvent
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.event.Observes
import mu.KLogging

@ApplicationScoped
@Suppress("UnusedParameter")
class MongoIndexInitializer(
  private val appDocumentRepository: AppDocumentRepository,
  private val appDataDocumentRepository: AppDataDocumentRepository,
  private val appVersionDocumentRepository: AppVersionDocumentRepository,
  private val installedAppDocumentRepository: InstalledAppDocumentRepository,
  private val userDocumentRepository: UserDocumentRepository,
  private val importJobDocumentRepository: ImportJobDocumentRepository,
  private val importConnectionDocumentRepository: ImportConnectionDocumentRepository,
  private val apiTokenDocumentRepository: ApiTokenDocumentRepository,
  private val userNotificationDocumentRepository: UserNotificationDocumentRepository,
  private val pushSubscriptionDocumentRepository: PushSubscriptionDocumentRepository,
) {

  fun onStartup(@Observes event: StartupEvent) {
    // app_user_notification: inbox of a user (newest first), unread badge and cleanup by age
    userNotificationDocumentRepository.mongoCollection().createIndex(
      Indexes.compoundIndex(
        Indexes.ascending(UserNotificationRepositoryAdapter.USER_ID_FIELD),
        Indexes.descending(UserNotificationRepositoryAdapter.CREATED_AT_FIELD),
      ),
    )
    userNotificationDocumentRepository.mongoCollection().createIndex(
      Indexes.compoundIndex(
        Indexes.ascending(UserNotificationRepositoryAdapter.USER_ID_FIELD),
        Indexes.ascending(UserNotificationRepositoryAdapter.READ_FIELD),
      ),
    )
    userNotificationDocumentRepository.mongoCollection().createIndex(
      Indexes.ascending(UserNotificationRepositoryAdapter.CREATED_AT_FIELD),
    )
    // app_push_subscription: devices of a user
    pushSubscriptionDocumentRepository.mongoCollection().createIndex(
      Indexes.ascending(PushSubscriptionRepositoryAdapter.USER_ID_FIELD),
    )
    // app: speed up findAllByDeveloperId
    appDocumentRepository.mongoCollection().createIndex(
      Indexes.ascending(AppRepositoryAdapter.DEVELOPER_ID_FIELD),
    )
    // app_data: speed up findAllByInstalledAppId
    appDataDocumentRepository.mongoCollection().createIndex(
      Indexes.ascending(AppDataRepositoryAdapter.INSTALLED_APP_ID_FIELD),
    )
    // app_data: speed up findAllByInstalledAppIdAndEntityType
    appDataDocumentRepository.mongoCollection().createIndex(
      Indexes.ascending(AppDataRepositoryAdapter.INSTALLED_APP_ID_FIELD, AppDataRepositoryAdapter.ENTITY_TYPE_FIELD),
    )
    // app_data: latest object of an entity (prefill "like last time")
    appDataDocumentRepository.mongoCollection().createIndex(
      Indexes.compoundIndex(
        Indexes.ascending(AppDataRepositoryAdapter.INSTALLED_APP_ID_FIELD, AppDataRepositoryAdapter.ENTITY_TYPE_FIELD),
        Indexes.descending(AppDataRepositoryAdapter.CREATED_AT_FIELD),
      ),
    )
    // app_data: data stamps per installation (count and latest change) for the report result cache, answered from the index
    appDataDocumentRepository.mongoCollection().createIndex(
      Indexes.ascending(AppDataRepositoryAdapter.INSTALLED_APP_ID_FIELD, AppDataRepositoryAdapter.LAST_CHANGED_AT_FIELD),
    )
    // app_app_version: speed up findAllByAppId
    appVersionDocumentRepository.mongoCollection().createIndex(
      Indexes.ascending(AppVersionRepositoryAdapter.APP_ID_FIELD),
    )
    // app_app_version: speed up findByAppIdAndVersionNumber
    appVersionDocumentRepository.mongoCollection().createIndex(
      Indexes.ascending(AppVersionRepositoryAdapter.APP_ID_FIELD, AppVersionRepositoryAdapter.VERSION_NUMBER_FIELD),
    )
    // installed_app: speed up findAllByUserId
    installedAppDocumentRepository.mongoCollection().createIndex(
      Indexes.ascending(InstalledAppRepositoryAdapter.USER_ID_FIELD),
    )
    // installed_app: speed up findByUserIdAndAppId
    installedAppDocumentRepository.mongoCollection().createIndex(
      Indexes.ascending(InstalledAppRepositoryAdapter.USER_ID_FIELD, InstalledAppRepositoryAdapter.APP_ID_FIELD),
    )
    // app_user: speed up findByUsername
    userDocumentRepository.mongoCollection().createIndex(
      Indexes.ascending(UserRepositoryAdapter.USERNAME_FIELD),
    )
    // import_job: speed up findHeadersByUserId
    importJobDocumentRepository.mongoCollection().createIndex(
      Indexes.ascending(ImportJobRepositoryAdapter.USER_ID_FIELD),
    )
    // import_job: speed up deleteAllLastChangedBefore
    importJobDocumentRepository.mongoCollection().createIndex(
      Indexes.ascending(ImportJobRepositoryAdapter.LAST_CHANGED_AT_FIELD),
    )
    // import_connection: speed up findAllByUserId
    importConnectionDocumentRepository.mongoCollection().createIndex(
      Indexes.ascending(ImportConnectionRepositoryAdapter.USER_ID_FIELD),
    )
    // api_token: authenticate looks tokens up by hash on every token request
    apiTokenDocumentRepository.mongoCollection().createIndex(
      Indexes.ascending(ApiTokenRepositoryAdapter.TOKEN_HASH_FIELD),
      IndexOptions().unique(true),
    )
    // api_token: speed up findAllByUserId
    apiTokenDocumentRepository.mongoCollection().createIndex(
      Indexes.ascending(ApiTokenRepositoryAdapter.USER_ID_FIELD),
    )
    logger.info { "MongoDB indexes ready." }
  }

  companion object : KLogging()
}
