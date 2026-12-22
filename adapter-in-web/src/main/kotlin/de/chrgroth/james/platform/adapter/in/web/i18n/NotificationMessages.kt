package de.chrgroth.james.platform.adapter.`in`.web.i18n

import io.quarkus.qute.i18n.Message
import io.quarkus.qute.i18n.MessageBundle

/**
 * Message bundle (Qute namespace `notification:`) for ui/notifications.html, the navbar bell and `NotificationsResource`.
 */
@MessageBundle("notification")
interface NotificationMessages {

  @Message
  fun notificationTitle(): String

  @Message
  fun notificationTabInbox(): String

  @Message
  fun notificationTabPush(): String

  @Message
  fun notificationMarkAllRead(): String

  @Message
  fun notificationEmpty(): String

  @Message
  fun notificationUnreadLabel(): String

  @Message
  fun notificationRequestFailedPrefix(): String

  @Message
  fun notificationNotFoundError(): String

  @Message
  fun notificationRetentionHint(): String

  @Message
  fun notificationPushHeading(): String

  @Message
  fun notificationPushDeviceDescription(): String

  @Message
  fun notificationPushUnsupported(): String

  @Message
  fun notificationPushDenied(): String

  @Message
  fun notificationPushEnableButton(): String

  @Message
  fun notificationPushDisableButton(): String

  @Message
  fun notificationPushEnabledStatus(): String

  @Message
  fun notificationPushDisabledStatus(): String

  @Message
  fun notificationPushEnabledSuccess(): String

  @Message
  fun notificationPushDisabledSuccess(): String

  @Message
  fun notificationPushTestButton(): String

  @Message
  fun notificationPushTestResult(delivered: Int, devices: Int): String

  @Message
  fun notificationPushTestNoDevices(): String

  @Message
  fun notificationPushTypesHeading(): String

  @Message
  fun notificationPushTypesDescription(): String

  @Message
  fun notificationPushSettingSaved(): String

  @Message
  fun notificationPushDevicesHeading(): String

  @Message
  fun notificationPushDevicesEmpty(): String

  @Message
  fun notificationPushThisDeviceBadge(): String

  @Message
  fun notificationPushInvalidSubscriptionError(): String

  @Message
  fun notificationPushNotConfigurableError(): String

  @Message
  fun notificationPushKeysUnavailableError(): String

  @Message
  fun notificationUserNotFoundError(): String

  @Message
  fun notificationTypePasswordChangedByAdmin(): String

  @Message
  fun notificationTypeImportFailed(): String

  @Message
  fun notificationTypeImportCompleted(): String

  @Message
  fun notificationTypeTest(): String

  @Message
  fun notificationBellLabel(): String

  // Title and body per NotificationType, rendered by NotificationTextAdapter. Placeholders come from the notification's
  // params (see NotificationParams), e.g. `notificationImportFailedTitle=Import fehlgeschlagen: {name}`.

  @Message
  fun notificationPasswordChangedByAdminTitle(): String

  @Message
  fun notificationPasswordChangedByAdminBody(): String

  @Message
  fun notificationImportFailedTitle(name: String): String

  @Message
  fun notificationImportFailedBody(errorCode: String): String

  @Message
  fun notificationImportSchemaDriftBody(missingPaths: String): String

  @Message
  fun notificationImportSchemaDriftMoreBody(missingPaths: String, more: String): String

  @Message
  fun notificationImportCompletedTitle(name: String): String

  @Message
  fun notificationImportCompletedBody(saved: String, discarded: String): String

  @Message
  fun notificationImportCompletedReplaceBody(saved: String, replaced: String, discarded: String): String

  @Message
  fun notificationTestTitle(): String

  @Message
  fun notificationTestBody(): String
}
