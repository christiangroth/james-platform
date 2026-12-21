package de.chrgroth.james.platform.domain.port.out.notification

import de.chrgroth.james.platform.domain.model.notification.NotificationText
import de.chrgroth.james.platform.domain.model.notification.NotificationType

/**
 * Renders the localized title and body of a notification from the message bundle, like any other UI text. Implemented
 * next to the message bundles in `adapter-in-web`; used for the inbox (request language) and for push (device language).
 */
interface NotificationTextPort {
  /** [language] is a UI language code such as `en`; unknown or blank codes fall back to the default language. */
  fun render(type: NotificationType, params: Map<String, String>, language: String): NotificationText
}
