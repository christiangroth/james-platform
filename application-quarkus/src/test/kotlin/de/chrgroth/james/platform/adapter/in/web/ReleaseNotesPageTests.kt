package de.chrgroth.james.platform.adapter.`in`.web

import io.quarkus.test.junit.QuarkusTest
import io.quarkus.test.security.TestSecurity
import io.restassured.RestAssured.given
import org.hamcrest.CoreMatchers.containsString
import org.hamcrest.CoreMatchers.not
import org.junit.jupiter.api.Test

@QuarkusTest
@TestSecurity(user = "test-user-a")
class ReleaseNotesPageTests {

  @Test
  fun `release notes page is available and displays heading`() {
    given()
      .`when`()
      .get("/release-notes")
      .then()
      .statusCode(200)
      .contentType(containsString("text/html"))
      .body(containsString("Release Notes"))
  }

  @Test
  fun `release notes page renders an accordion group per minor version`() {
    given()
      .`when`()
      .get("/release-notes")
      .then()
      .statusCode(200)
      .body(containsString("""data-testid="release-notes-group""""))
      .body(containsString("""data-testid="release-notes-entry""""))
      .body(containsString("0.66.x"))
  }

  @Test
  fun `release notes accordion groups expand and collapse independently`() {
    given()
      .`when`()
      .get("/release-notes")
      .then()
      .statusCode(200)
      .body(not(containsString("data-bs-parent")))
  }

  @Test
  fun `release notes page uses marked to render section content client side`() {
    given()
      .`when`()
      .get("/release-notes")
      .then()
      .statusCode(200)
      .body(containsString("release-notes-raw"))
      .body(containsString("marked.parse("))
      .body(containsString("marked.umd.js"))
  }

  @Test
  fun `release notes page displays new features and bugfixes section headings`() {
    given()
      .`when`()
      .get("/release-notes")
      .then()
      .statusCode(200)
      .body(containsString("Neue Funktionen"))
      .body(containsString("Bugfixes / Chore"))
  }

  @Test
  fun `release notes page goes back to mehr`() {
    given()
      .`when`()
      .get("/release-notes")
      .then()
      .statusCode(200)
      .body(containsString("""data-testid="back-link""""))
      .body(containsString("""href="/ui/user/more""""))
      .body(containsString("""data-testid="page-title""""))
  }

  @Test
  @TestSecurity(user = "test-admin", roles = ["ADMIN"])
  fun `release notes page is available for admins and goes back to mehr`() {
    given()
      .`when`()
      .get("/release-notes")
      .then()
      .statusCode(200)
      .body(containsString("""href="/ui/user/more""""))
      .body(containsString("""data-testid="nav-technical""""))
  }
}
