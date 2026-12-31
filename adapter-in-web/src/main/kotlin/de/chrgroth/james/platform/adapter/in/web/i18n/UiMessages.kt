package de.chrgroth.james.platform.adapter.`in`.web.i18n

import io.quarkus.qute.i18n.Message
import io.quarkus.qute.i18n.MessageBundle

/**
 * Message bundle (Qute namespace `ui:`) for the light user layout (shell.html): navigation, capture sheet, my day, reports overview and more page.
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

  @Message
  fun uiNavBack(target: String): String

  @Message
  fun uiNavContext(): String

  @Message
  fun uiStepOf(step: Int, count: Int): String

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
  fun uiLoading(): String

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

  // app icons (picked by the developer, overridable by the user per installation)

  @Message
  fun uiAppIconLabel(): String

  @Message
  fun uiAppIconGrid(): String

  @Message
  fun uiAppIconActivity(): String

  @Message
  fun uiAppIconSwim(): String

  @Message
  fun uiAppIconBike(): String

  @Message
  fun uiAppIconDumbbell(): String

  @Message
  fun uiAppIconScale(): String

  @Message
  fun uiAppIconHeart(): String

  @Message
  fun uiAppIconHealth(): String

  @Message
  fun uiAppIconJournal(): String

  @Message
  fun uiAppIconBook(): String

  @Message
  fun uiAppIconClock(): String

  @Message
  fun uiAppIconBriefcase(): String

  @Message
  fun uiAppIconCalendar(): String

  @Message
  fun uiAppIconCheck(): String

  @Message
  fun uiAppIconWallet(): String

  @Message
  fun uiAppIconTrend(): String

  @Message
  fun uiAppIconMoon(): String

  @Message
  fun uiAppIconSun(): String

  @Message
  fun uiAppIconFood(): String

  @Message
  fun uiAppIconCoffee(): String

  @Message
  fun uiAppIconWater(): String

  @Message
  fun uiAppIconHome(): String

  @Message
  fun uiAppIconCar(): String

  @Message
  fun uiAppIconPlant(): String

  @Message
  fun uiAppIconPaw(): String

  @Message
  fun uiAppIconMusic(): String

  @Message
  fun uiAppIconStar(): String

  @Message
  fun uiAppIconSmile(): String

  @Message
  fun uiAppIconPin(): String

  @Message
  fun uiAppIconBolt(): String

  @Message
  fun uiAppIconPeople(): String

  @Message
  fun uiAppIconCart(): String

  // app appearance (user override per installation)

  @Message
  fun uiAppAppearance(): String

  @Message
  fun uiAppAppearanceSave(): String

  @Message
  fun uiAppAppearanceReset(): String

  // my day (personal dashboard)

  @Message
  fun uiTodayCaptured(done: Int, total: Int): String

  @Message
  fun uiTodayCustomize(): String

  @Message
  fun uiTodayRegular(): String

  @Message
  fun uiTodayPinned(): String

  @Message
  fun uiTodayNotices(): String

  @Message
  fun uiTodayOpenToday(): String

  @Message
  fun uiTodayOpenWeek(): String

  @Message
  fun uiTodayTimesWeek(count: Int, times: Int): String

  @Message
  fun uiTodayMissingDay(day: String): String

  @Message
  fun uiTodayMissingWeek(day: String): String

  @Message
  fun uiTodayEdit(entity: String): String

  @Message
  fun uiTodayOpenReport(): String

  // customize my day

  @Message
  fun uiCustomizeTitle(): String

  @Message
  fun uiCustomizeAdd(): String

  @Message
  fun uiCustomizeEntity(): String

  @Message
  fun uiCustomizeRhythm(): String

  @Message
  fun uiCustomizeRemove(): String

  @Message
  fun uiRhythmDaily(): String

  @Message
  fun uiRhythmWeekdays(): String

  @Message
  fun uiRhythmWeekly(): String

  @Message
  fun uiRhythmTimes(n: String): String

  @Message
  fun uiPinAdd(): String

  @Message
  fun uiPinned(): String

  @Message
  fun uiObjectPathAriaLabel(): String
}
