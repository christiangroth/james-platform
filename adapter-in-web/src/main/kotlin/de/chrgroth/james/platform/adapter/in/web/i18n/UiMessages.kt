package de.chrgroth.james.platform.adapter.`in`.web.i18n

import io.quarkus.qute.i18n.Message
import io.quarkus.qute.i18n.MessageBundle

/**
 * Message bundle (Qute namespace `ui:`) for the light user layout (shell.html): navigation, capture sheet, start page, reports overview and more page.
 */
@MessageBundle("ui")
interface UiMessages {
  // navigation of the user layout (shell.html)

  @Message
  fun uiNavMain(): String

  @Message
  fun uiNavHome(): String

  @Message
  fun uiNavReports(): String

  @Message
  fun uiNavMore(): String

  @Message
  fun uiNavCapture(): String

  @Message
  fun uiNavApps(): String

  // capture picker, capture sheet and toasts

  @Message
  fun uiPickerTitle(): String

  @Message
  fun uiPickerSearch(): String

  @Message
  fun uiPickerEmpty(): String

  @Message
  fun uiPickerNoApps(): String

  @Message
  fun uiSheetClose(): String

  @Message
  fun uiSaved(): String

  @Message
  fun uiDeleted(): String

  @Message
  fun uiUndo(): String

  @Message
  fun uiCaptureEntity(entity: String): String

  // start page

  @Message
  fun uiHomeNoApps(): String

  @Message
  fun uiHomeToAppStore(): String

  // reports overview

  @Message
  fun uiReportsEmpty(): String

  // app page

  @Message
  fun uiAppEntries(): String

  @Message
  fun uiAppCapture(): String

  @Message
  fun uiAppMore(): String

  // more page

  @Message
  fun uiMoreAccount(): String

  @Message
  fun uiMoreProfile(): String

  @Message
  fun uiMoreNotifications(): String

  @Message
  fun uiMoreAppStore(): String

  @Message
  fun uiMoreTools(): String

  @Message
  fun uiMoreDisplay(): String

  @Message
  fun uiMoreDarkMode(): String

  @Message
  fun uiMoreLanguage(): String

  @Message
  fun uiMoreReleaseNotes(version: String): String

  // app colors (picked by the developer, shown in the navigation)

  @Message
  fun uiAppColorLabel(): String

  @Message
  fun uiAppColorRed(): String

  @Message
  fun uiAppColorOrange(): String

  @Message
  fun uiAppColorAmber(): String

  @Message
  fun uiAppColorOlive(): String

  @Message
  fun uiAppColorGreen(): String

  @Message
  fun uiAppColorTeal(): String

  @Message
  fun uiAppColorBlue(): String

  @Message
  fun uiAppColorIndigo(): String

  @Message
  fun uiAppColorPurple(): String

  @Message
  fun uiAppColorPink(): String
}
