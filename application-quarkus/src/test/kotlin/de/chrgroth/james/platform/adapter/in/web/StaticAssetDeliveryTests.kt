package de.chrgroth.james.platform.adapter.`in`.web

import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import io.restassured.config.DecoderConfig
import io.restassured.config.RestAssuredConfig
import org.hamcrest.CoreMatchers.containsString
import org.hamcrest.CoreMatchers.equalTo
import org.junit.jupiter.api.Test

@QuarkusTest
class StaticAssetDeliveryTests {

  @Test
  fun `text assets are delivered gzip compressed when the client accepts it`() {
    listOf("/webjars/bootstrap/css/bootstrap.min.css", "/theme-utils.js").forEach { asset ->
      given()
        .config(RestAssuredConfig.config().decoderConfig(DecoderConfig.decoderConfig().noContentDecoders()))
        .header("Accept-Encoding", "gzip")
        .`when`()
        .get(asset)
        .then()
        .statusCode(200)
        .header("Content-Encoding", equalTo("gzip"))
    }
  }

  @Test
  fun `service worker caches static assets and leaves pages to the network`() {
    given()
      .`when`()
      .get("/sw.js")
      .then()
      .statusCode(200)
      .body(containsString("addEventListener('fetch'"))
      .body(containsString("caches.open(ASSET_CACHE)"))
  }
}
