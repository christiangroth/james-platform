package de.chrgroth.james.platform.adapter.`in`.web

import io.quarkus.test.junit.QuarkusTest
import io.quarkus.test.security.TestSecurity
import io.restassured.RestAssured.given
import org.hamcrest.CoreMatchers.containsString
import org.hamcrest.CoreMatchers.not
import org.junit.jupiter.api.Test

@QuarkusTest
class TechnicalPageTests {

  @Test
  @TestSecurity(user = "test-admin", roles = ["ADMIN"])
  fun `admin sees the users row and no back link`() {
    given()
      .`when`()
      .get("/ui/technical")
      .then()
      .statusCode(200)
      .body(containsString("""data-testid="page-title""""))
      .body(containsString("""data-testid="user-count-tile""""))
      .body(containsString("""href="/ui/admin/users""""))
      .body(containsString("""data-testid="health-link""""))
      .body(containsString("""data-testid="config-link""""))
      .body(containsString("""data-testid="logs-ui-link""""))
      .body(containsString("""data-testid="mongodb-viewer-link""""))
      .body(containsString("""data-testid="mongodb-atlas-link""""))
      .body(containsString("""data-testid="docs-link""""))
      .body(not(containsString("""data-testid="back-link"""")))
  }

  @Test
  @TestSecurity(user = "test-monitoring", roles = ["MONITORING"])
  fun `monitoring user sees no users row and goes back to mehr`() {
    given()
      .`when`()
      .get("/ui/technical")
      .then()
      .statusCode(200)
      .body(containsString("""data-testid="health-link""""))
      .body(not(containsString("""data-testid="user-count-tile"""")))
      .body(containsString("""data-testid="back-link""""))
      .body(containsString("""href="/ui/user/more""""))
  }

  @Test
  @TestSecurity(user = "test-user", roles = ["USER"])
  fun `plain user cannot open the technical page`() {
    given()
      .`when`()
      .get("/ui/technical")
      .then()
      .statusCode(403)
  }

  @Test
  @TestSecurity(user = "test-monitoring", roles = ["MONITORING"])
  fun `more page of monitoring users links to the technical page`() {
    given()
      .`when`()
      .get("/ui/user/more")
      .then()
      .statusCode(200)
      .body(containsString("""data-testid="more-technical-link""""))
      .body(containsString("""href="/ui/technical""""))
  }

  @Test
  @TestSecurity(user = "test-user", roles = ["USER"])
  fun `more page of plain users has no technical link`() {
    given()
      .`when`()
      .get("/ui/user/more")
      .then()
      .statusCode(200)
      .body(not(containsString("""data-testid="more-technical-link"""")))
  }

  @Test
  @TestSecurity(user = "test-admin", roles = ["ADMIN"])
  fun `more page of admins is reachable but has no app store and the technical tab`() {
    given()
      .`when`()
      .get("/ui/user/more")
      .then()
      .statusCode(200)
      .body(not(containsString("""data-testid="more-app-store-link"""")))
      .body(not(containsString("""data-testid="more-technical-link"""")))
      .body(containsString("""data-testid="nav-technical""""))
  }

  @Test
  @TestSecurity(user = "test-admin", roles = ["ADMIN"])
  fun `admins stay blocked from the reports page`() {
    given()
      .`when`()
      .get("/ui/user/reports")
      .then()
      .statusCode(403)
  }
}
