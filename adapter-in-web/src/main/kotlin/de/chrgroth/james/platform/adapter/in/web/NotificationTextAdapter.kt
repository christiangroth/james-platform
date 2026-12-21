package de.chrgroth.james.platform.adapter.`in`.web

import de.chrgroth.james.platform.adapter.`in`.web.i18n.Language
import de.chrgroth.james.platform.adapter.`in`.web.i18n.NotificationMessages
import de.chrgroth.james.platform.domain.model.notification.NotificationParams
import de.chrgroth.james.platform.domain.model.notification.NotificationText
import de.chrgroth.james.platform.domain.model.notification.NotificationType
import de.chrgroth.james.platform.domain.port.out.notification.NotificationTextPort
import io.quarkus.qute.i18n.Localized
import io.quarkus.qute.i18n.MessageBundles
import jakarta.enterprise.context.ApplicationScoped

/**
 * Renders notification texts from [NotificationMessages] like any other UI text. Lives next to the message bundles
 * although it implements an outbound port: the domain needs it to render push texts in the language of each device.
 */
@ApplicationScoped
class NotificationTextAdapter : NotificationTextPort {

  override fun render(type: NotificationType, params: Map<String, String>, language: String): NotificationText {
    val messages = bundle(language)
    return when (type) {
      NotificationType.PASSWORD_CHANGED_BY_ADMIN -> NotificationText(messages.notificationPasswordChangedByAdminTitle(), messages.notificationPasswordChangedByAdminBody())
      NotificationType.IMPORT_FAILED -> NotificationText(messages.notificationImportFailedTitle(params.value(NotificationParams.NAME)), importFailedBody(messages, params))
      NotificationType.IMPORT_COMPLETED -> NotificationText(messages.notificationImportCompletedTitle(params.value(NotificationParams.NAME)), importCompletedBody(messages, params))
      NotificationType.TEST -> NotificationText(messages.notificationTestTitle(), messages.notificationTestBody())
    }
  }

  private fun importFailedBody(messages: NotificationMessages, params: Map<String, String>): String {
    val missingPaths = params[NotificationParams.MISSING_PATHS] ?: return messages.notificationImportFailedBody(params.value(NotificationParams.ERROR_CODE))
    val more = params[NotificationParams.MORE_MISSING_PATHS]?.toIntOrNull() ?: 0
    return if (more > 0) messages.notificationImportSchemaDriftMoreBody(missingPaths, more.toString()) else messages.notificationImportSchemaDriftBody(missingPaths)
  }

  private fun importCompletedBody(messages: NotificationMessages, params: Map<String, String>): String {
    val saved = params.value(NotificationParams.SAVED)
    val discarded = params.value(NotificationParams.DISCARDED)
    val replaced = params[NotificationParams.REPLACED] ?: return messages.notificationImportCompletedBody(saved, discarded)
    return messages.notificationImportCompletedReplaceBody(saved, replaced, discarded)
  }

  private fun Map<String, String>.value(key: String): String = this[key].orEmpty()

  // unknown codes and the default language resolve to the default bundle; localized bundles exist per *_<code>.properties
  private fun bundle(language: String): NotificationMessages {
    val code = Language.entries.firstOrNull { it.code == language.trim() }?.code
    val localized = code?.let { runCatching { MessageBundles.get(NotificationMessages::class.java, Localized.Literal.of(it)) }.getOrNull() }
    return localized ?: MessageBundles.get(NotificationMessages::class.java)
  }
}
