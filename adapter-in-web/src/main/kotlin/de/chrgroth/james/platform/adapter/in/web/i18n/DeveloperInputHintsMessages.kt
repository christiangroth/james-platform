package de.chrgroth.james.platform.adapter.`in`.web.i18n

import io.quarkus.qute.i18n.Message
import io.quarkus.qute.i18n.MessageBundle

/**
 * Texts of the input hints of a property (step, quick values, hero, prefill), in their own bundle because [DeveloperMessages] grows
 * towards the ~300 method limit of Quarkus Qute's generated message bundle resolver.
 */
@MessageBundle("developerInputHints")
interface DeveloperInputHintsMessages {

  @Message
  fun developerInputHintsLabel(): String

  @Message
  fun developerInputHintsStepLabel(): String

  @Message
  fun developerInputHintsQuickLabel(): String

  @Message
  fun developerInputHintsHeroLabel(): String

  @Message
  fun developerInputHintsPrefillLabel(): String

  @Message
  fun developerInputHintsSavedMessage(): String

  @Message
  fun developerInputHintsStepInvalidError(): String

  @Message
  fun developerInputHintsQuickInvalidError(): String
}
