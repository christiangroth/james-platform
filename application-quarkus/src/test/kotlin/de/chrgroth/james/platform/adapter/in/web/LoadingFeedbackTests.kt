package de.chrgroth.james.platform.adapter.`in`.web

import io.quarkus.test.junit.QuarkusTest
import io.quarkus.test.security.TestSecurity
import io.restassured.RestAssured.given
import org.hamcrest.CoreMatchers.containsString
import org.hamcrest.CoreMatchers.not
import org.junit.jupiter.api.Test

@QuarkusTest
@TestSecurity(user = "test-user-a", roles = ["USER"])
class LoadingFeedbackTests {

  @Test
  fun `loading script is delivered with bar, boot state and back-forward cache reset`() {
    given()
      .`when`()
      .get("/loading.js")
      .then()
      .statusCode(200)
      .body(containsString("window.JamesLoading = { start: start, done: done, track: track, ready: ready }"))
      .body(containsString("addEventListener('pageshow'"))
      .body(containsString("e.persisted"))
      .body(not(containsString("window.fetch =")))
  }

  @Test
  fun `stylesheet contains the loading styles and respects reduced motion`() {
    given()
      .`when`()
      .get("/shell.css")
      .then()
      .statusCode(200)
      .body(containsString(".load-bar.on"))
      .body(containsString(".boot-loader-mark"))
      .body(containsString("html[data-loading] body > main { opacity: 0; }"))
      .body(containsString(".load-bar::before, .boot-loader, .boot-loader-mark svg, .boot-loader-mark::after, body > main"))
  }

  @Test
  fun `server rendered pages load the script in the head without a boot loader`() {
    given()
      .`when`()
      .get("/ui/user/dashboard")
      .then()
      .statusCode(200)
      .body(containsString("""<script src="/loading.js?v="""))
      .body(not(containsString("data-loading")))
      .body(not(containsString("""data-testid="boot-loader"""")))
  }

  @Test
  fun `client rendered pages start in the boot state with loader and end it after rendering`() {
    given()
      .`when`()
      .get("/release-notes")
      .then()
      .statusCode(200)
      .body(containsString("data-boot data-loading>"))
      .body(containsString("""data-testid="boot-loader""""))
      .body(containsString("Wird geladen"))
      .body(containsString("JamesLoading.ready();"))
  }
}
