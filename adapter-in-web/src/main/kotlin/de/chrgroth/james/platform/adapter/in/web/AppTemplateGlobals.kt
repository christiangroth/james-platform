package de.chrgroth.james.platform.adapter.`in`.web

import de.chrgroth.james.platform.adapter.`in`.web.i18n.Language
import de.chrgroth.james.platform.domain.model.user.UserRole
import de.chrgroth.james.platform.domain.model.user.Username
import de.chrgroth.james.platform.domain.port.`in`.notification.UserNotificationPort
import io.quarkus.qute.EngineBuilder
import io.quarkus.security.identity.SecurityIdentity
import io.vertx.ext.web.RoutingContext
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.event.Observes
import jakarta.inject.Inject
import org.eclipse.microprofile.config.inject.ConfigProperty

@ApplicationScoped
@Suppress("Unused")
class AppTemplateGlobals {

  @field:ConfigProperty(name = "quarkus.application.version")
  lateinit var version: String

  @field:ConfigProperty(name = "grafana.cloud.stack-url", defaultValue = "")
  lateinit var grafanaCloudStackUrl: String

  @Inject
  private lateinit var securityIdentity: SecurityIdentity

  @Inject
  private lateinit var routingContext: RoutingContext

  @Inject
  private lateinit var notifications: UserNotificationPort

  private val assetVersion: String = System.currentTimeMillis().toString()

  fun onEngineBuilder(@Observes builder: EngineBuilder) {
    builder.addTemplateInstanceInitializer { instance ->
      instance.data("appBuildVersion", version)
      instance.data("assetVersion", assetVersion)
      instance.data("grafanaCloudStackUrl", grafanaCloudStackUrl)
      val isAdmin = runCatching { securityIdentity.roles?.contains(UserRole.ADMIN.name) ?: false }.getOrDefault(false)
      instance.data("isAdmin", isAdmin)
      val isDeveloper = runCatching { securityIdentity.roles?.contains(UserRole.DEVELOPER.name) ?: false }.getOrDefault(false)
      instance.data("isDeveloper", isDeveloper)
      val isMonitoring = runCatching { securityIdentity.roles?.contains(UserRole.MONITORING.name) ?: false }.getOrDefault(false)
      instance.data("isMonitoring", isMonitoring)
      val isDataImport = runCatching { securityIdentity.roles?.contains(UserRole.DATA_IMPORT.name) ?: false }.getOrDefault(false)
      instance.data("isDataImport", isDataImport)
      // navbar bell; computed data is only evaluated when a template references it, anonymous pages count 0
      instance.computedData("unreadNotificationCount") {
        runCatching { if (securityIdentity.isAnonymous) 0L else notifications.countUnread(Username(securityIdentity.principal.name)) }.getOrDefault(0L)
      }
      val language = currentLanguage()
      instance.setLocale(language.locale)
      instance.data("currentLanguage", language.code)
    }
  }

  /** UI language of the current request (cookie `lang`, default German). */
  fun currentLanguage(): Language {
    val cookieValue = runCatching { routingContext.request().getCookie(Language.COOKIE_NAME)?.value }.getOrNull()
    return Language.fromCode(cookieValue)
  }
}
