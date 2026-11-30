package de.chrgroth.james.platform.domain.imports

import de.chrgroth.james.platform.domain.model.app.EntityDefinitionId
import de.chrgroth.james.platform.domain.model.app.PropertyId
import de.chrgroth.james.platform.domain.model.imports.FieldMapping
import de.chrgroth.james.platform.domain.model.imports.FilterMode
import de.chrgroth.james.platform.domain.model.imports.FilterOperator
import de.chrgroth.james.platform.domain.model.imports.FilterRule
import de.chrgroth.james.platform.domain.model.imports.ImportConnectionId
import de.chrgroth.james.platform.domain.model.imports.ImportDefinition
import de.chrgroth.james.platform.domain.model.imports.ImportDefinitionId
import de.chrgroth.james.platform.domain.model.imports.Mapping
import de.chrgroth.james.platform.domain.model.imports.ReferenceLookup
import de.chrgroth.james.platform.domain.model.imports.ReferenceLookupCriterion
import de.chrgroth.james.platform.domain.model.imports.SchemaProperty
import de.chrgroth.james.platform.domain.model.imports.SchemaPropertyType
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant

class SchemaDriftTests {

  private fun property(path: String, type: SchemaPropertyType = SchemaPropertyType.STRING) =
    SchemaProperty(path = path, typeCounts = mapOf(type to 1), mandatory = true)

  private fun definition(baseline: List<SchemaProperty>) = ImportDefinition(
    id = ImportDefinitionId("def-1"),
    userId = "user-1",
    connectionId = ImportConnectionId("conn-1"),
    name = "Definition",
    targetEntityDefinitionId = EntityDefinitionId("entity-1"),
    filterRules = listOf(FilterRule(FilterMode.INCLUDE, "status", FilterOperator.IS_NOT_NULL)),
    mapping = Mapping(
      listOf(
        FieldMapping(PropertyId("p-1"), sourcePath = "name"),
        FieldMapping(PropertyId("p-2"), fallbackValue = "x"),
        FieldMapping(PropertyId("p-3"), referenceLookup = ReferenceLookup(listOf(ReferenceLookupCriterion(PropertyId("r-1"), "category")))),
      ),
    ),
    lastKnownSchema = baseline,
    createdAt = Instant.EPOCH,
    lastChangedAt = Instant.EPOCH,
  )

  private val fullBaseline = listOf(property("name"), property("status"), property("category"), property("unused"))

  @Test
  fun `used source paths cover mapping source paths, reference lookup criteria and filter rules`() {
    assertThat(SchemaDrift.usedSourcePaths(definition(emptyList()))).containsExactlyInAnyOrder("name", "category", "status")
  }

  @Test
  fun `no drift when the schema is unchanged apart from per-run statistics`() {
    val current = fullBaseline.map { it.copy(typeCounts = mapOf(SchemaPropertyType.STRING to 7), mandatory = false) }

    assertThat(SchemaDrift.missingPaths(definition(fullBaseline), current)).isEmpty()
  }

  @Test
  fun `no drift when the source gained an additional field`() {
    assertThat(SchemaDrift.missingPaths(definition(fullBaseline), fullBaseline + property("values.habit_reading"))).isEmpty()
  }

  @Test
  fun `no drift when only an unused field disappeared`() {
    assertThat(SchemaDrift.missingPaths(definition(fullBaseline), fullBaseline.filter { it.path != "unused" })).isEmpty()
  }

  @Test
  fun `no drift when a used field was already absent from the baseline`() {
    val baseline = fullBaseline.filter { it.path != "category" }

    assertThat(SchemaDrift.missingPaths(definition(baseline), baseline)).isEmpty()
  }

  @Test
  fun `no drift when a used field changed its type`() {
    val current = fullBaseline.map { if (it.path == "name") property("name", SchemaPropertyType.LONG) else it }

    assertThat(SchemaDrift.missingPaths(definition(fullBaseline), current)).isEmpty()
  }

  @Test
  fun `drift reports every missing used path sorted, whether mapped, looked up or filtered`() {
    assertThat(SchemaDrift.missingPaths(definition(fullBaseline), listOf(property("unused")))).containsExactly("category", "name", "status")
  }
}
