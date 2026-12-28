package de.chrgroth.james.platform.adapter.`in`.web

import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import org.hamcrest.CoreMatchers.containsString
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.security.MessageDigest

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

  @Test
  fun `manifest icons carry the content hash of the served file so clients reload them after a change`() {
    val manifest = given().`when`().get("/manifest.json").then().statusCode(200).extract().asString()
    val sources = Regex("\"src\": \"([^\"]+)\"").findAll(manifest).map { it.groupValues[1] }.toList()
    assertTrue(sources.isNotEmpty())
    sources.forEach { src ->
      val path = src.substringBefore("?v=")
      val hash = src.substringAfter("?v=", "")
      val bytes = given().`when`().get(path).then().statusCode(200).extract().asByteArray()
      val expected = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }.take(10)
      assertEquals(expected, hash, "manifest icon $path needs ?v=$expected")
    }
  }
}
