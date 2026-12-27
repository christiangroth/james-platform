package de.chrgroth.james.platform.adapter.`in`.web

import de.chrgroth.james.platform.domain.model.user.User
import de.chrgroth.james.platform.domain.model.user.UserId
import de.chrgroth.james.platform.domain.model.user.UserRole
import de.chrgroth.james.platform.domain.model.user.Username
import de.chrgroth.james.platform.domain.port.`in`.app.AppManagementPort
import de.chrgroth.james.platform.domain.port.`in`.app.AppVersionManagementPort
import de.chrgroth.james.platform.domain.port.`in`.app.UserAppStorePort
import de.chrgroth.james.platform.domain.port.out.user.UserRepositoryPort
import io.quarkus.test.junit.QuarkusTest
import io.quarkus.test.security.TestSecurity
import io.restassured.RestAssured.given
import jakarta.inject.Inject
import org.hamcrest.CoreMatchers.containsString
import org.hamcrest.CoreMatchers.not
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID

/** App color and icon: the developer's pick as the App default, the user's own pick per installation, shown in navigation, picker and pages. */
@QuarkusTest
@TestSecurity(user = AppAppearancePageTests.USERNAME, roles = ["USER", "DEVELOPER"])
class AppAppearancePageTests {

  @Inject lateinit var userRepository: UserRepositoryPort

  @Inject lateinit var appManagement: AppManagementPort

  @Inject lateinit var appVersionManagement: AppVersionManagementPort

  @Inject lateinit var userAppStore: UserAppStorePort

  /** Publishes and installs an App whose developer picked red and the book icon; returns App id and installation id. */
  private fun installApp(): Pair<String, String> {
    if (userRepository.findByUsername(Username(USERNAME)) == null) {
      userRepository.save(User(UserId(UUID.randomUUID().toString()), Username(USERNAME), "x", setOf(UserRole.USER, UserRole.DEVELOPER), Instant.now()))
    }
    val developerId = userRepository.findByUsername(Username(USERNAME))!!.id.value
    val appName = "Lesen ${UUID.randomUUID()}"
    val appId = appManagement.createApp(appName, null, developerId).getOrNull()!!.id.value
    val versionId = appVersionManagement.createVersion(appId).getOrNull()!!.id.value
    appVersionManagement.addEntity(appId, versionId, "Buch").getOrNull()!!
    given().contentType("application/x-www-form-urlencoded").formParam("bumpType", "BUGFIX").formParam("releaseNotes", "x")
      .`when`().post("/ui/developer/apps/$appId/versions/publish").then().statusCode(200)
    given().contentType("application/x-www-form-urlencoded").formParam("name", appName).formParam("color", "RED").formParam("icon", "BOOK")
      .`when`().post("/ui/developer/apps/$appId").then().statusCode(200).body(containsString("\"ok\":true"))
    given().`when`().post("/ui/user/app-store/apps/$appId/install").then().statusCode(200)
    return appId to userAppStore.getInstalledApps(USERNAME).first { it.appName == appName }.installedAppId
  }

  @Test
  fun `the developer's color and icon are shown in the navigation, on tiles and in the capture picker`() {
    val (appId, installedAppId) = installApp()

    given().`when`().get("/ui/developer/apps/$appId").then().statusCode(200)
      .body(containsString("data-testid=\"edit-app-icon-select\""))
      .body(containsString("data-app-icon=\"BOOK\""))
    given().`when`().get("/ui/user/dashboard").then().statusCode(200)
      .body(containsString("<symbol id=\"ai-BOOK\""))
      .body(containsString("href=\"/ui/user/apps/$installedAppId\" class=\"c-RED\""))
      .body(containsString("<use href=\"#ai-BOOK\"/>"))
    given().`when`().get("/ui/user/capture/options").then().statusCode(200)
      .body(containsString("\"color\":\"RED\",\"icon\":\"BOOK\""))
  }

  @Test
  fun `a user overrides color and icon of an installation and resets them to the App default`() {
    val (_, installedAppId) = installApp()

    given().`when`().get("/ui/user/apps/$installedAppId").then().statusCode(200)
      .body(containsString("href=\"/ui/user/apps/$installedAppId/appearance\""))
    given().`when`().get("/ui/user/apps/$installedAppId/appearance").then().statusCode(200)
      .body(containsString("value=\"BOOK\" checked"))
      .body(containsString("value=\"RED\" checked"))
      .body(containsString("<span class=\"vh\">Buch"))
      .body(not(containsString("data-testid=\"appearance-reset\"")))

    given().contentType("application/x-www-form-urlencoded").formParam("color", "TEAL").formParam("icon", "SWIM").redirects().follow(false)
      .`when`().post("/ui/user/apps/$installedAppId/appearance").then().statusCode(303)
    given().`when`().get("/ui/user/apps/$installedAppId").then().statusCode(200)
      .body(containsString("href=\"/ui/user/apps/$installedAppId\" class=\"c-TEAL\""))
      .body(containsString("<use href=\"#ai-SWIM\"/>"))
    given().`when`().get("/ui/user/apps/$installedAppId/appearance").then().statusCode(200)
      .body(containsString("value=\"SWIM\" checked"))
      .body(containsString("data-testid=\"appearance-reset\""))

    given().redirects().follow(false).`when`().post("/ui/user/apps/$installedAppId/appearance/reset").then().statusCode(303)
    given().`when`().get("/ui/user/reports").then().statusCode(200)
    given().`when`().get("/ui/user/apps/$installedAppId").then().statusCode(200)
      .body(containsString("href=\"/ui/user/apps/$installedAppId\" class=\"c-RED\""))
      .body(not(containsString("<use href=\"#ai-SWIM\"/>")))
  }

  @Test
  fun `installations of other users cannot be customized`() {
    given().contentType("application/x-www-form-urlencoded").formParam("color", "TEAL").redirects().follow(false)
      .`when`().post("/ui/user/apps/foreign-installation/appearance").then().statusCode(303).header("Location", containsString("/ui/user/dashboard"))
  }

  companion object {
    const val USERNAME = "test-app-appearance"
  }
}
