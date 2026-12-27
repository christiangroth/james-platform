package de.chrgroth.james.platform.adapter.`in`.web

import de.chrgroth.james.platform.domain.model.user.User
import de.chrgroth.james.platform.domain.model.user.UserId
import de.chrgroth.james.platform.domain.model.user.UserRole
import de.chrgroth.james.platform.domain.model.user.Username
import de.chrgroth.james.platform.domain.port.`in`.app.AppDataPort
import de.chrgroth.james.platform.domain.port.`in`.app.AppManagementPort
import de.chrgroth.james.platform.domain.port.`in`.app.AppVersionManagementPort
import de.chrgroth.james.platform.domain.port.`in`.app.UserAppStorePort
import de.chrgroth.james.platform.domain.port.`in`.dashboard.PersonalDashboardPort
import de.chrgroth.james.platform.domain.port.out.user.UserRepositoryPort
import io.quarkus.test.junit.QuarkusTest
import io.quarkus.test.security.TestSecurity
import io.restassured.RestAssured.given
import jakarta.inject.Inject
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.CoreMatchers.containsString
import org.hamcrest.CoreMatchers.equalTo
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID

/** "Mein Tag" (ADR 0030): regular captures with status, pinned stat panels and check notices on the start page, customizing via form posts. */
@QuarkusTest
@TestSecurity(user = PersonalDashboardPageTests.USERNAME, roles = ["USER", "DEVELOPER"])
class PersonalDashboardPageTests {

  @Inject lateinit var userRepository: UserRepositoryPort

  @Inject lateinit var appManagement: AppManagementPort

  @Inject lateinit var appVersionManagement: AppVersionManagementPort

  @Inject lateinit var userAppStore: UserAppStorePort

  @Inject lateinit var appData: AppDataPort

  @Inject lateinit var personalDashboard: PersonalDashboardPort

  private fun installApp(): Triple<String, String, String> {
    if (userRepository.findByUsername(Username(USERNAME)) == null) {
      userRepository.save(User(UserId(UUID.randomUUID().toString()), Username(USERNAME), "x", setOf(UserRole.USER, UserRole.DEVELOPER), Instant.now()))
    }
    val developerId = userRepository.findByUsername(Username(USERNAME))!!.id.value
    val appName = "Arbeit ${UUID.randomUUID()}"
    val appId = appManagement.createApp(appName, null, developerId).getOrNull()!!.id.value
    val versionId = appVersionManagement.createVersion(appId).getOrNull()!!.id.value
    val entityId = appVersionManagement.addEntity(appId, versionId, "Arbeitszeit").getOrNull()!!.entityDefinitions.single().id.value
    val version = appVersionManagement.addProperty(appId, versionId, entityId, "stunden", "DOUBLE", nullable = true).getOrNull()!!
    val propertyId = version.entityDefinitions.single().properties.single().id.value
    val reportId = appVersionManagement.addReport(
      appId, versionId, "Saldo",
      "queries:\n  alle: { entity: Arbeitszeit }\ntabs:\n  - name: A\n    rows:\n      - - { stat: Stunden, query: alle, field: stunden, reduce: sum }\n",
    ).getOrNull()!!.reports.single().id.value
    given().contentType("application/x-www-form-urlencoded").formParam("bumpType", "BUGFIX").formParam("releaseNotes", "x")
      .`when`().post("/ui/developer/apps/$appId/versions/publish").then().statusCode(200)
    given().`when`().post("/ui/user/app-store/apps/$appId/install").then().statusCode(200)
    val installedAppId = userAppStore.getInstalledApps(USERNAME).first { it.appName == appName }.installedAppId
    appData.createAppData(USERNAME, installedAppId, entityId, mapOf("prop_$propertyId" to listOf("8.5"))).getOrNull()!!
    return Triple(installedAppId, entityId, reportId)
  }

  @Test
  fun `a regular capture added on the customize page shows its status on my day`() {
    val (installedAppId, entityId, _) = installApp()

    given().contentType("application/x-www-form-urlencoded").formParam("entity", "$installedAppId|$entityId").formParam("rhythm", "TIMES_3")
      .redirects().follow(false)
      .`when`().post("/ui/user/dashboard/captures").then().statusCode(303)

    given().`when`().get("/ui/user/dashboard/customize").then().statusCode(200)
      .body(containsString("data-testid=\"customize-capture\""))
      .body(containsString("value=\"TIMES_3\" selected"))
    given().`when`().get("/ui/user/dashboard").then().statusCode(200)
      .body(containsString("data-testid=\"today-capture\""))
      .body(containsString("1 von 3 diese Woche"))
      .body(containsString("data-testid=\"apps-grid\""))
  }

  @Test
  fun `a stat panel pinned on the report page shows its value on my day`() {
    val (installedAppId, _, reportId) = installApp()

    given().contentType("application/x-www-form-urlencoded")
      .formParam("installedAppId", installedAppId).formParam("reportId", reportId).formParam("panelTitle", "Stunden").formParam("pinned", "true")
      .`when`().post("/ui/user/dashboard/pins").then().statusCode(200).body("pinned", equalTo(true))

    given().`when`().get("/ui/user/apps/$installedAppId/reports/$reportId").then().statusCode(200).body(containsString("[\"Stunden\"]"))
    given().`when`().get("/ui/user/dashboard").then().statusCode(200)
      .body(containsString("data-testid=\"today-pin\""))
      .body(containsString("8,5"))
  }

  @Test
  fun `installations of other users cannot be added`() {
    val (_, entityId, _) = installApp()

    assertThat(personalDashboard.addCapture(USERNAME, "foreign-installation", entityId, de.chrgroth.james.platform.domain.model.dashboard.CaptureRhythm.DAILY, 1).isLeft())
      .isTrue()
  }

  companion object {
    const val USERNAME = "test-my-day"
  }
}
