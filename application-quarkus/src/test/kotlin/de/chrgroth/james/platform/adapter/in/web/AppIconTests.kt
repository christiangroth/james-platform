package de.chrgroth.james.platform.adapter.`in`.web

import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import org.hamcrest.CoreMatchers.containsString
import org.junit.jupiter.api.Test

@QuarkusTest
class AppIconTests {

  @Test
  fun `web app manifest and home screen icons are publicly available without authentication`() {
    given()
      .`when`()
      .get("/manifest.json")
      .then()
      .statusCode(200)
      .contentType(containsString("json"))
    listOf("/apple-touch-icon.png", "/icon-192.png", "/icon-512.png").forEach { icon ->
      given()
        .`when`()
        .get(icon)
        .then()
        .statusCode(200)
        .contentType(containsString("image/png"))
    }
  }
}
