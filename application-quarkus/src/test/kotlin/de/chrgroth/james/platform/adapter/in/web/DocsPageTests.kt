package de.chrgroth.james.platform.adapter.`in`.web

import io.quarkus.test.junit.QuarkusTest
import io.quarkus.test.security.TestSecurity
import io.restassured.RestAssured.given
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.CoreMatchers.containsString
import org.junit.jupiter.api.Test

@QuarkusTest
@TestSecurity(user = "test-user-a")
class DocsPageTests {

  @Test
  fun `docs arc42 page is available and renders markdown content`() {
    given()
      .`when`()
      .get("/docs/arc42/arc42.md")
      .then()
      .statusCode(200)
      .contentType(containsString("text/html"))
      .body(containsString("docs-rendered"))
      .body(containsString("james-platform"))
  }

  @Test
  fun `docs arc42 page contains raw markdown in textarea and rendering script`() {
    val body = given()
      .`when`()
      .get("/docs/arc42/arc42.md")
      .then()
      .statusCode(200)
      .extract()
      .body()
      .asString()

    assertMarkdownRenderingPipeline(body, "Introduction and Goals")
    assertThat(body).contains("james-platform")
    assertThat(body).contains("# james-platform")
  }

  @Test
  fun `docs adr detail page renders a specific adr`() {
    given()
      .`when`()
      .get("/docs/adr/0001-using-arc42-as-project-documentation.md")
      .then()
      .statusCode(200)
      .contentType(containsString("text/html"))
      .body(containsString("docs-rendered"))
  }

  @Test
  fun `docs adr detail page contains raw markdown in textarea and rendering script`() {
    val body = given()
      .`when`()
      .get("/docs/adr/0001-using-arc42-as-project-documentation.md")
      .then()
      .statusCode(200)
      .extract()
      .body()
      .asString()

    assertMarkdownRenderingPipeline(body, "Context and Problem Statement")
    assertThat(body).contains("Using arc42 as Project Documentation")
  }

  @Test
  fun `docs adr detail page returns not found for invalid filename`() {
    given()
      .`when`()
      .get("/docs/adr/not-an-md-file.txt")
      .then()
      .statusCode(404)
  }

  @Test
  fun `docs releasenotes page is available and renders markdown content`() {
    given()
      .`when`()
      .get("/docs/releasenotes/RELEASENOTES.md")
      .then()
      .statusCode(200)
      .contentType(containsString("text/html"))
      .body(containsString("docs-rendered"))
  }

  @Test
  fun `docs releasenotes page contains raw markdown in textarea and rendering script`() {
    val body = given()
      .`when`()
      .get("/docs/releasenotes/RELEASENOTES.md")
      .then()
      .statusCode(200)
      .extract()
      .body()
      .asString()

    assertThat(body).contains("""id="docs-raw"""")
    assertThat(body).contains("marked.parse(")
    assertThat(body.indexOf("marked.umd.js")).isLessThan(body.indexOf("marked.parse("))
  }

  @Test
  fun `docs arc42 page shows a back link to Technik`() {
    given()
      .`when`()
      .get("/docs/arc42/arc42.md")
      .then()
      .statusCode(200)
      .body(containsString("""<a href="/ui/technical" class="back" data-testid="back-link""""))
      .body(containsString("james-platform"))
  }

  @Test
  fun `other docs go back to the arc42 doc`() {
    given()
      .`when`()
      .get("/docs/coding-guidelines/role-architect.md")
      .then()
      .statusCode(200)
      .body(containsString("""<a href="/docs/arc42/arc42.md" class="back" data-testid="back-link""""))
  }

  private fun assertMarkdownRenderingPipeline(body: String, expectedMarkdownContent: String) {
    assertThat(body).contains("""id="docs-raw"""")
    assertThat(body).contains(expectedMarkdownContent)
    assertThat(body).contains("marked.parse(")
    assertThat(body.indexOf("marked.umd.js")).isLessThan(body.indexOf("marked.parse("))
  }
}