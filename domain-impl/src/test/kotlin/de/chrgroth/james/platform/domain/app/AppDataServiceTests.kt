package de.chrgroth.james.platform.domain.app

import de.chrgroth.james.platform.domain.model.app.PropertyInputHints
import de.chrgroth.james.platform.domain.error.AppDataConstraintViolationError
import de.chrgroth.james.platform.domain.error.AppDataError
import de.chrgroth.james.platform.domain.error.PathedConstraintViolation
import de.chrgroth.james.platform.domain.error.PropertyConstraintViolation
import de.chrgroth.james.platform.domain.model.app.AppData
import de.chrgroth.james.platform.domain.model.app.AppDataId
import de.chrgroth.james.platform.domain.model.app.AppId
import de.chrgroth.james.platform.domain.model.app.AppVersion
import de.chrgroth.james.platform.domain.model.app.AppVersionId
import de.chrgroth.james.platform.domain.model.app.AppVersionStatus
import de.chrgroth.james.platform.domain.model.app.DistanceGranularity
import de.chrgroth.james.platform.domain.model.app.EntityDefinition
import de.chrgroth.james.platform.domain.model.app.EntityDefinitionId
import de.chrgroth.james.platform.domain.model.app.InstalledApp
import de.chrgroth.james.platform.domain.model.app.InstalledAppId
import de.chrgroth.james.platform.domain.model.app.Property
import de.chrgroth.james.platform.domain.model.app.PropertyConstraint
import de.chrgroth.james.platform.domain.model.app.PropertyId
import de.chrgroth.james.platform.domain.model.app.PropertyType
import de.chrgroth.james.platform.domain.model.app.PropertyUnit
import de.chrgroth.james.platform.domain.model.app.UnitFamily
import de.chrgroth.james.platform.domain.model.app.VersionNumber
import de.chrgroth.james.platform.domain.model.app.decodeListValue
import de.chrgroth.james.platform.domain.model.app.decodeObjectValue
import de.chrgroth.james.platform.domain.port.`in`.app.PropertyConstraintPort
import de.chrgroth.james.platform.domain.port.out.app.AppDataRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.AppVersionRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.InstalledAppRepositoryPort
import io.mockk.every
import io.mockk.justRun
import de.chrgroth.james.platform.domain.port.`in`.app.ReportCacheWarmupPort
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant

class AppDataServiceTests {

  private val installedAppRepository: InstalledAppRepositoryPort = mockk()
  private val appVersionRepository: AppVersionRepositoryPort = mockk()
  private val appDataRepository: AppDataRepositoryPort = mockk()
  private val propertyConstraint: PropertyConstraintPort = mockk()
  private val aggregationInlineUpdate: AggregationInlineUpdateService = mockk(relaxed = true)
  private val reportCacheWarmup: ReportCacheWarmupPort = mockk(relaxed = true)
  private val service = AppDataService(installedAppRepository, appVersionRepository, appDataRepository, propertyConstraint, aggregationInlineUpdate, reportCacheWarmup)

  private val installedAppId = InstalledAppId("installed-app-1")
  private val appId = AppId("app-1")
  private val entityId = EntityDefinitionId("entity-1")
  private val prop1Id = PropertyId("prop-1")
  private val prop2Id = PropertyId("prop-2")
  private val userId = "user-1"

  private val prop1 = Property(id = prop1Id, name = "Field1", type = PropertyType.STRING, nullable = false, constraints = setOf(PropertyConstraint.UniqueKey))
  private val prop2 = Property(id = prop2Id, name = "Field2", type = PropertyType.LONG, nullable = true, constraints = setOf(PropertyConstraint.MinLong(10L)))
  private val entityDef = EntityDefinition(id = entityId, name = "TestEntity", properties = listOf(prop1, prop2))
  private val appVersion = AppVersion(
    id = AppVersionId("ver-1"),
    appId = appId,
    versionNumber = VersionNumber("1.0.0"),
    releaseNotes = "test",
    entityDefinitions = listOf(entityDef),
    reports = emptyList(),
    status = AppVersionStatus.PUBLISHED,
    createdAt = Instant.now(),
  )
  private val installedApp = InstalledApp(
    id = installedAppId,
    userId = userId,
    appId = appId,
    installedVersionNumber = VersionNumber("1.0.0"),
    installedAt = Instant.now(),
  )
  private val existingAppData = AppData(
    id = AppDataId("data-1"),
    userId = userId,
    installedAppId = installedAppId,
    appVersion = VersionNumber("1.0.0"),
    lastValidatedWithVersion = VersionNumber("1.0.0"),
    entityType = entityId,
    objectVersion = 1,
    createdAt = Instant.now(),
    lastChangedAt = Instant.now(),
    data = mapOf("prop-1" to "existing-value"),
  )

  // region prefillValues

  @Test
  fun `prefillValues takes the values of the latest object except unique, date, defaulted and opted-out properties`() {
    val distance = Property(id = PropertyId("p-distance"), name = "distanz", type = PropertyType.LONG)
    val style = Property(id = PropertyId("p-style"), name = "stil", type = PropertyType.STRING)
    val date = Property(id = PropertyId("p-date"), name = "datum", type = PropertyType.DATE)
    val note = Property(id = PropertyId("p-note"), name = "notiz", type = PropertyType.STRING, inputHints = PropertyInputHints(prefill = false))
    val place = Property(id = PropertyId("p-place"), name = "ort", type = PropertyType.STRING, smartDefault = "\"Bad\"")
    val entity = EntityDefinition(id = entityId, name = "Schwimmen", properties = listOf(prop1, distance, style, date, note, place))
    every { appDataRepository.findLatestByInstalledAppIdAndEntityType(installedAppId, entityId) } returns existingAppData.copy(
      data = mapOf("prop-1" to "key", "p-distance" to "1500", "p-style" to "Kraul", "p-date" to "2026-12-26", "p-note" to "x", "p-place" to "See"),
    )

    assertThat(service.prefillValues(installedApp, entity)).containsExactlyInAnyOrderEntriesOf(mapOf("p-distance" to "1500", "p-style" to "Kraul"))
  }

  @Test
  fun `prefillValues does not query when no property can be prefilled`() {
    val entity = EntityDefinition(id = entityId, name = "Tag", properties = listOf(prop1))

    assertThat(service.prefillValues(installedApp, entity)).isEmpty()
  }

  // endregion

  // region createAppData constraint violations

  @Test
  fun `createAppData returns AppDataConstraintViolationError with all violations when multiple properties fail`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersion
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns emptyList()
    every { propertyConstraint.checkValue(prop1, "duplicate", emptyList()) } returns listOf(PropertyConstraintViolation.UniqueKeyViolation)
    every { propertyConstraint.checkValue(prop2, null, emptyList()) } returns listOf(PropertyConstraintViolation.MinValueViolation(10L))
    every { propertyConstraint.checkValueWithPaths(prop1, "duplicate", emptyList()) } returns listOf(PathedConstraintViolation("Field1", PropertyConstraintViolation.UniqueKeyViolation))
    every { propertyConstraint.checkValueWithPaths(prop2, null, emptyList()) } returns listOf(PathedConstraintViolation("Field2", PropertyConstraintViolation.MinValueViolation(10L)))

    val data = mapOf("prop_${prop1Id.value}" to listOf("duplicate"))
    val result = service.createAppData(userId, installedAppId.value, entityId.value, data)

    assertThat(result.isLeft()).isTrue()
    val error = result.leftOrNull()
    assertThat(error).isInstanceOf(AppDataConstraintViolationError::class.java)
    val violationError = error as AppDataConstraintViolationError
    assertThat(violationError.code).isEqualTo(AppDataError.CONSTRAINT_VIOLATION.code)
    assertThat(violationError.propertyViolations).containsKey(prop1Id.value)
    assertThat(violationError.propertyViolations).containsKey(prop2Id.value)
    assertThat(violationError.propertyViolations[prop1Id.value]).containsExactly(PropertyConstraintViolation.UniqueKeyViolation)
    assertThat(violationError.propertyViolations[prop2Id.value]).containsExactly(PropertyConstraintViolation.MinValueViolation(10L))
    assertThat(violationError.pathedViolations).containsExactlyInAnyOrder(
      PathedConstraintViolation("Field1", PropertyConstraintViolation.UniqueKeyViolation),
      PathedConstraintViolation("Field2", PropertyConstraintViolation.MinValueViolation(10L)),
    )
  }

  @Test
  fun `createAppData checks each unique key property only against objects matching the other key properties (composite key)`() {
    val keyA = Property(id = PropertyId("key-a"), name = "KeyA", type = PropertyType.STRING, nullable = false, constraints = setOf(PropertyConstraint.UniqueKey))
    val keyB = Property(id = PropertyId("key-b"), name = "KeyB", type = PropertyType.STRING, nullable = false, constraints = setOf(PropertyConstraint.UniqueKey))
    val compositeEntity = EntityDefinition(id = entityId, name = "Composite", properties = listOf(keyA, keyB))
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersion.copy(entityDefinitions = listOf(compositeEntity))
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns listOf(
      existingAppData.copy(id = AppDataId("data-1"), data = mapOf("key-a" to "a", "key-b" to "x")),
      existingAppData.copy(id = AppDataId("data-2"), data = mapOf("key-a" to "b", "key-b" to "y")),
    )
    every { propertyConstraint.checkValue(any(), any(), any()) } returns emptyList()
    justRun { appDataRepository.save(any()) }

    val result = service.createAppData(userId, installedAppId.value, entityId.value, mapOf("prop_key-a" to listOf("a"), "prop_key-b" to listOf("y")))

    assertThat(result.isRight()).isTrue()
    verify { propertyConstraint.checkValue(keyA, "a", listOf("b")) }
    verify { propertyConstraint.checkValue(keyB, "y", listOf("x")) }
  }

  @Test
  fun `createAppData returns AppDataConstraintViolationError for single property violation`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersion
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns emptyList()
    every { propertyConstraint.checkValue(prop1, "dup", emptyList()) } returns listOf(PropertyConstraintViolation.UniqueKeyViolation)
    every { propertyConstraint.checkValue(prop2, null, emptyList()) } returns emptyList()
    every { propertyConstraint.checkValueWithPaths(prop1, "dup", emptyList()) } returns listOf(PathedConstraintViolation("Field1", PropertyConstraintViolation.UniqueKeyViolation))

    val data = mapOf("prop_${prop1Id.value}" to listOf("dup"))
    val result = service.createAppData(userId, installedAppId.value, entityId.value, data)

    assertThat(result.isLeft()).isTrue()
    val error = result.leftOrNull() as AppDataConstraintViolationError
    assertThat(error.propertyViolations).hasSize(1)
    assertThat(error.propertyViolations[prop1Id.value]).containsExactly(PropertyConstraintViolation.UniqueKeyViolation)
  }

  @Test
  fun `createAppData succeeds when no constraint violations`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersion
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns emptyList()
    every { propertyConstraint.checkValue(prop1, "value", emptyList()) } returns emptyList()
    every { propertyConstraint.checkValue(prop2, null, emptyList()) } returns emptyList()
    justRun { appDataRepository.save(any()) }

    val data = mapOf("prop_${prop1Id.value}" to listOf("value"))
    val result = service.createAppData(userId, installedAppId.value, entityId.value, data)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.appVersion).isEqualTo(installedApp.installedVersionNumber)
  }

  @Test
  fun `createAppData resolves a DRAFT-pinned test installation by id and still enforces constraints`() {
    val draftVersionId = AppVersionId("ver-draft")
    val draftVersion = appVersion.copy(id = draftVersionId, versionNumber = null, status = AppVersionStatus.DRAFT)
    val testInstalledApp = installedApp.copy(isTest = true, installedVersionId = draftVersionId, installedVersionNumber = VersionNumber("draft-ver-draft"))
    every { installedAppRepository.findById(installedAppId) } returns testInstalledApp
    every { appVersionRepository.findById(draftVersionId) } returns draftVersion
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns emptyList()
    every { propertyConstraint.checkValue(prop1, "duplicate", emptyList()) } returns listOf(PropertyConstraintViolation.UniqueKeyViolation)
    every { propertyConstraint.checkValue(prop2, null, emptyList()) } returns emptyList()
    every { propertyConstraint.checkValueWithPaths(prop1, "duplicate", emptyList()) } returns listOf(PathedConstraintViolation("Field1", PropertyConstraintViolation.UniqueKeyViolation))

    val data = mapOf("prop_${prop1Id.value}" to listOf("duplicate"))
    val result = service.createAppData(userId, installedAppId.value, entityId.value, data)

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isInstanceOf(AppDataConstraintViolationError::class.java)
    verify(exactly = 0) { appVersionRepository.findByAppIdAndVersionNumber(any(), any()) }
  }

  // endregion

  // region validateEntityData

  @Test
  fun `validateEntityData succeeds for already-stored-form data with no violations`() {
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns emptyList()
    every { propertyConstraint.checkValue(prop1, "value", emptyList()) } returns emptyList()
    every { propertyConstraint.checkValue(prop2, null, emptyList()) } returns emptyList()

    val result = service.validateEntityData(entityDef, mapOf(prop1Id.value to "value"), installedAppId.value)

    assertThat(result.isRight()).isTrue()
  }

  @Test
  fun `validateEntityData returns AppDataConstraintViolationError when a constraint fails`() {
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns emptyList()
    every { propertyConstraint.checkValue(prop1, "dup", emptyList()) } returns listOf(PropertyConstraintViolation.UniqueKeyViolation)
    every { propertyConstraint.checkValue(prop2, null, emptyList()) } returns emptyList()
    every { propertyConstraint.checkValueWithPaths(prop1, "dup", emptyList()) } returns listOf(PathedConstraintViolation("Field1", PropertyConstraintViolation.UniqueKeyViolation))

    val result = service.validateEntityData(entityDef, mapOf(prop1Id.value to "dup"), installedAppId.value)

    assertThat(result.isLeft()).isTrue()
    val error = result.leftOrNull() as AppDataConstraintViolationError
    assertThat(error.propertyViolations[prop1Id.value]).containsExactly(PropertyConstraintViolation.UniqueKeyViolation)
  }

  @Test
  fun `validateEntityData excludes the given data id from sibling uniqueness checks`() {
    val other = AppData(
      id = AppDataId("other-data"),
      userId = userId,
      installedAppId = installedAppId,
      appVersion = VersionNumber("1.0.0"),
      lastValidatedWithVersion = VersionNumber("1.0.0"),
      entityType = entityId,
      objectVersion = 1,
      createdAt = Instant.parse("2024-01-01T00:00:00Z"),
      lastChangedAt = Instant.parse("2024-01-01T00:00:00Z"),
      data = mapOf(prop1Id.value to "value"),
    )
    val self = other.copy(id = AppDataId("self-data"))
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns listOf(other, self)
    every { propertyConstraint.checkValue(prop1, "value", listOf("value")) } returns emptyList()
    every { propertyConstraint.checkValue(prop2, null, emptyList()) } returns emptyList()

    val result = service.validateEntityData(entityDef, mapOf(prop1Id.value to "value"), installedAppId.value, excludingDataId = "self-data")

    assertThat(result.isRight()).isTrue()
    verify { propertyConstraint.checkValue(prop1, "value", listOf("value")) }
  }

  // endregion

  // region updateAppData constraint violations

  @Test
  fun `updateAppData returns AppDataConstraintViolationError with all violations when multiple properties fail`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appDataRepository.findById(AppDataId("data-1")) } returns existingAppData
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersion
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns emptyList()
    every { propertyConstraint.checkValue(prop1, "dup", emptyList()) } returns listOf(PropertyConstraintViolation.UniqueKeyViolation)
    every { propertyConstraint.checkValue(prop2, null, emptyList()) } returns listOf(PropertyConstraintViolation.MinValueViolation(10L))
    every { propertyConstraint.checkValueWithPaths(prop1, "dup", emptyList()) } returns listOf(PathedConstraintViolation("Field1", PropertyConstraintViolation.UniqueKeyViolation))
    every { propertyConstraint.checkValueWithPaths(prop2, null, emptyList()) } returns listOf(PathedConstraintViolation("Field2", PropertyConstraintViolation.MinValueViolation(10L)))

    val data = mapOf("prop_${prop1Id.value}" to listOf("dup"))
    val result = service.updateAppData(userId, installedAppId.value, "data-1", data)

    assertThat(result.isLeft()).isTrue()
    val error = result.leftOrNull() as AppDataConstraintViolationError
    assertThat(error.propertyViolations).containsKey(prop1Id.value)
    assertThat(error.propertyViolations).containsKey(prop2Id.value)
    assertThat(error.pathedViolations).containsExactlyInAnyOrder(
      PathedConstraintViolation("Field1", PropertyConstraintViolation.UniqueKeyViolation),
      PathedConstraintViolation("Field2", PropertyConstraintViolation.MinValueViolation(10L)),
    )
  }

  @Test
  fun `updateAppData succeeds when no constraint violations`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appDataRepository.findById(AppDataId("data-1")) } returns existingAppData
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersion
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns emptyList()
    every { propertyConstraint.checkValue(prop1, "value", emptyList()) } returns emptyList()
    every { propertyConstraint.checkValue(prop2, null, emptyList()) } returns emptyList()
    justRun { appDataRepository.save(any()) }

    val data = mapOf("prop_${prop1Id.value}" to listOf("value"))
    val result = service.updateAppData(userId, installedAppId.value, "data-1", data)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.appVersion).isEqualTo(installedApp.installedVersionNumber)
  }

  @Test
  fun `updateAppData refreshes appVersion to the currently installed app version even when the object was created on an older version`() {
    val staleAppData = existingAppData.copy(appVersion = VersionNumber("0.9.0"))
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appDataRepository.findById(AppDataId("data-1")) } returns staleAppData
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersion
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns emptyList()
    every { propertyConstraint.checkValue(prop1, "value", emptyList()) } returns emptyList()
    every { propertyConstraint.checkValue(prop2, null, emptyList()) } returns emptyList()
    justRun { appDataRepository.save(any()) }

    val data = mapOf("prop_${prop1Id.value}" to listOf("value"))
    val result = service.updateAppData(userId, installedAppId.value, "data-1", data)

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()?.appVersion).isEqualTo(VersionNumber("1.0.0"))
  }

  // endregion

  // region deleteAppData reference checks

  private val refPropId = PropertyId("ref-prop")
  private val refEntityId = EntityDefinitionId("entity-2")
  private val refPropNullable = Property(id = refPropId, name = "RefField", type = PropertyType.REF, nullable = true)
  private val refPropNonNullable = Property(id = refPropId, name = "RefField", type = PropertyType.REF, nullable = false)
  private val refEntityDef = EntityDefinition(id = refEntityId, name = "RefEntity", properties = listOf(refPropNullable))
  private val appVersionWithRef = appVersion.copy(entityDefinitions = listOf(entityDef, refEntityDef))

  private val referencingData = AppData(
    id = AppDataId("data-2"),
    userId = userId,
    installedAppId = installedAppId,
    appVersion = VersionNumber("1.0.0"),
    lastValidatedWithVersion = VersionNumber("1.0.0"),
    entityType = refEntityId,
    objectVersion = 1,
    createdAt = Instant.now(),
    lastChangedAt = Instant.now(),
    data = mapOf(refPropId.value to "data-1"),
  )

  @Test
  fun `deleteAppData succeeds with no references`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appDataRepository.findById(AppDataId("data-1")) } returns existingAppData
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersion
    every { appDataRepository.findAllByInstalledAppId(installedAppId) } returns listOf(existingAppData)
    justRun { appDataRepository.delete(AppDataId("data-1")) }

    val result = service.deleteAppData(userId, installedAppId.value, "data-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).isEqualTo(0)
    verify(exactly = 0) { appDataRepository.save(any()) }
  }

  @Test
  fun `deleteAppData nulls out nullable references and returns count`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appDataRepository.findById(AppDataId("data-1")) } returns existingAppData
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersionWithRef
    every { appDataRepository.findAllByInstalledAppId(installedAppId) } returns listOf(existingAppData, referencingData)
    justRun { appDataRepository.save(any()) }
    justRun { appDataRepository.delete(AppDataId("data-1")) }

    val result = service.deleteAppData(userId, installedAppId.value, "data-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).isEqualTo(1)
    verify(exactly = 1) { appDataRepository.save(match { it.id.value == "data-2" && it.data[refPropId.value] == null }) }
    verify(exactly = 1) { appDataRepository.delete(AppDataId("data-1")) }
  }

  @Test
  fun `deleteAppData rejects deletion when referenced by non-nullable property`() {
    val nonNullableRefEntityDef = EntityDefinition(id = refEntityId, name = "RefEntity", properties = listOf(refPropNonNullable))
    val appVersionWithNonNullableRef = appVersion.copy(entityDefinitions = listOf(entityDef, nonNullableRefEntityDef))

    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appDataRepository.findById(AppDataId("data-1")) } returns existingAppData
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersionWithNonNullableRef
    every { appDataRepository.findAllByInstalledAppId(installedAppId) } returns listOf(existingAppData, referencingData)

    val result = service.deleteAppData(userId, installedAppId.value, "data-1")

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppDataError.REFERENCED_BY_NON_NULLABLE_PROPERTY)
    verify(exactly = 0) { appDataRepository.save(any()) }
    verify(exactly = 0) { appDataRepository.delete(any()) }
  }

  @Test
  fun `deleteAppData ignores REF properties that do not reference the deleted item`() {
    val otherData = referencingData.copy(data = mapOf(refPropId.value to "other-id"))
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appDataRepository.findById(AppDataId("data-1")) } returns existingAppData
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersionWithRef
    every { appDataRepository.findAllByInstalledAppId(installedAppId) } returns listOf(existingAppData, otherData)
    justRun { appDataRepository.delete(AppDataId("data-1")) }

    val result = service.deleteAppData(userId, installedAppId.value, "data-1")

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).isEqualTo(0)
    verify(exactly = 0) { appDataRepository.save(any()) }
  }

  // endregion

  // region createAppData reference validation

  private val refTargetPropId = PropertyId("ref-target-prop")
  private val refTargetProp = Property(id = refTargetPropId, name = "RefField", type = PropertyType.REF, nullable = true, targetEntityId = entityId)
  private val refTargetEntityDef = EntityDefinition(id = refEntityId, name = "RefEntity", properties = listOf(refTargetProp))
  private val appVersionWithRefTarget = appVersion.copy(entityDefinitions = listOf(entityDef, refTargetEntityDef))

  @Test
  fun `createAppData rejects REF value that does not point to an existing target instance`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersionWithRefTarget
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, refEntityId) } returns emptyList()
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns emptyList()
    every { propertyConstraint.checkValue(refTargetProp, "unknown-id", emptyList()) } returns emptyList()
    every { propertyConstraint.checkValueWithPaths(refTargetProp, "unknown-id", emptyList()) } returns emptyList()

    val data = mapOf("prop_${refTargetPropId.value}" to listOf("unknown-id"))
    val result = service.createAppData(userId, installedAppId.value, refEntityId.value, data)

    assertThat(result.isLeft()).isTrue()
    val error = result.leftOrNull() as AppDataConstraintViolationError
    assertThat(error.propertyViolations[refTargetPropId.value]).containsExactly(PropertyConstraintViolation.InvalidReferenceViolation)
  }

  @Test
  fun `createAppData accepts REF value pointing to an existing target instance`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersionWithRefTarget
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, refEntityId) } returns emptyList()
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns listOf(existingAppData)
    every { propertyConstraint.checkValue(refTargetProp, "data-1", emptyList()) } returns emptyList()
    justRun { appDataRepository.save(any()) }

    val data = mapOf("prop_${refTargetPropId.value}" to listOf("data-1"))
    val result = service.createAppData(userId, installedAppId.value, refEntityId.value, data)

    assertThat(result.isRight()).isTrue()
  }

  @Test
  fun `createAppData rejects REF value when property has no target entity configured`() {
    val unconfiguredRefEntityDef = EntityDefinition(id = refEntityId, name = "RefEntity", properties = listOf(refPropNullable))
    val versionWithUnconfiguredRef = appVersion.copy(entityDefinitions = listOf(entityDef, unconfiguredRefEntityDef))
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns versionWithUnconfiguredRef
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, refEntityId) } returns emptyList()
    every { propertyConstraint.checkValue(refPropNullable, "data-1", emptyList()) } returns emptyList()
    every { propertyConstraint.checkValueWithPaths(refPropNullable, "data-1", emptyList()) } returns emptyList()

    val data = mapOf("prop_${refPropId.value}" to listOf("data-1"))
    val result = service.createAppData(userId, installedAppId.value, refEntityId.value, data)

    assertThat(result.isLeft()).isTrue()
    val error = result.leftOrNull() as AppDataConstraintViolationError
    assertThat(error.propertyViolations[refPropId.value]).containsExactly(PropertyConstraintViolation.InvalidReferenceViolation)
  }

  // endregion

  // region Property Unit

  private val distanceUnit = PropertyUnit(
    family = UnitFamily.DISTANCE,
    storageGranularity = DistanceGranularity.METERS,
    defaultGranularity = DistanceGranularity.KILOMETERS,
  )
  private val distanceEntityId = EntityDefinitionId("entity-4")
  private val distancePropId = PropertyId("distance-prop")
  private val distanceProp = Property(id = distancePropId, name = "DistanceField", type = PropertyType.LONG, nullable = true, unit = distanceUnit)
  private val distanceEntityDef = EntityDefinition(id = distanceEntityId, name = "DistanceEntity", properties = listOf(distanceProp))
  private val appVersionWithDistance = appVersion.copy(entityDefinitions = listOf(entityDef, distanceEntityDef))

  @Test
  fun `createAppData rejects a unit value that does not match the accepted format`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersionWithDistance
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, distanceEntityId) } returns emptyList()
    every { propertyConstraint.checkValue(distanceProp, null, emptyList()) } returns emptyList()
    every { propertyConstraint.checkValueWithPaths(distanceProp, null, emptyList()) } returns emptyList()

    val data = mapOf("prop_${distancePropId.value}" to listOf("not-a-unit-value"))
    val result = service.createAppData(userId, installedAppId.value, distanceEntityId.value, data)

    assertThat(result.isLeft()).isTrue()
    val error = result.leftOrNull() as AppDataConstraintViolationError
    assertThat(error.propertyViolations[distancePropId.value]).containsExactly(PropertyConstraintViolation.InvalidUnitFormatViolation)
  }

  @Test
  fun `createAppData rejects a LONG unit value that does not convert to an integer in storage granularity`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersionWithDistance
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, distanceEntityId) } returns emptyList()
    every { propertyConstraint.checkValue(distanceProp, null, emptyList()) } returns emptyList()
    every { propertyConstraint.checkValueWithPaths(distanceProp, null, emptyList()) } returns emptyList()

    // 1cm converts to 0.01m, not an integer at storageGranularity = METERS
    val data = mapOf("prop_${distancePropId.value}" to listOf("1cm"))
    val result = service.createAppData(userId, installedAppId.value, distanceEntityId.value, data)

    assertThat(result.isLeft()).isTrue()
    val error = result.leftOrNull() as AppDataConstraintViolationError
    assertThat(error.propertyViolations[distancePropId.value]).containsExactly(PropertyConstraintViolation.NonIntegerUnitValueViolation)
  }

  @Test
  fun `createAppData converts a unit-suffixed text value into storage granularity before persisting`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersionWithDistance
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, distanceEntityId) } returns emptyList()
    every { propertyConstraint.checkValue(distanceProp, 15400L, emptyList()) } returns emptyList()
    val savedSlot = mutableListOf<AppData>()
    justRun { appDataRepository.save(capture(savedSlot)) }

    val data = mapOf("prop_${distancePropId.value}" to listOf("15km 400m"))
    val result = service.createAppData(userId, installedAppId.value, distanceEntityId.value, data)

    assertThat(result.isRight()).isTrue()
    assertThat(savedSlot.first().data[distancePropId.value]).isEqualTo("15400")
  }

  @Test
  fun `createAppData accepts a bare number already expressed in storage granularity`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersionWithDistance
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, distanceEntityId) } returns emptyList()
    every { propertyConstraint.checkValue(distanceProp, 15400L, emptyList()) } returns emptyList()
    val savedSlot = mutableListOf<AppData>()
    justRun { appDataRepository.save(capture(savedSlot)) }

    val data = mapOf("prop_${distancePropId.value}" to listOf("15400"))
    val result = service.createAppData(userId, installedAppId.value, distanceEntityId.value, data)

    assertThat(result.isRight()).isTrue()
    assertThat(savedSlot.first().data[distancePropId.value]).isEqualTo("15400")
  }

  // endregion

  // region getValueProposals

  @Test
  fun `getValueProposals returns empty list when no value proposals defined`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersion
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns listOf(existingAppData)

    val result = service.getValueProposals(userId, installedAppId.value, entityId.value, prop1Id.value, emptyMap())

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).isEmpty()
  }

  @Test
  fun `getValueProposals returns proposals sorted by frequency`() {
    val vpProp = prop1.copy(valueProposals = emptyList())
    val filterProp = prop2.copy(type = PropertyType.STRING)
    val propWithVp = vpProp.copy(valueProposals = listOf(filterProp.id.value))
    val entity = entityDef.copy(properties = listOf(propWithVp, filterProp))
    val version = appVersion.copy(entityDefinitions = listOf(entity))
    val data1 = existingAppData.copy(id = AppDataId("d1"), data = mapOf(prop1Id.value to "Alpha", prop2Id.value to "X"))
    val data2 = existingAppData.copy(id = AppDataId("d2"), data = mapOf(prop1Id.value to "Beta", prop2Id.value to "X"))
    val data3 = existingAppData.copy(id = AppDataId("d3"), data = mapOf(prop1Id.value to "Alpha", prop2Id.value to "X"))
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns version
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns listOf(data1, data2, data3)

    val result = service.getValueProposals(userId, installedAppId.value, entityId.value, prop1Id.value, mapOf(prop2Id.value to "X"))

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).containsExactly("Alpha", "Beta")
  }

  @Test
  fun `getValueProposals filters by current data values`() {
    val filterProp = prop2.copy(type = PropertyType.STRING)
    val propWithVp = prop1.copy(valueProposals = listOf(filterProp.id.value))
    val entity = entityDef.copy(properties = listOf(propWithVp, filterProp))
    val version = appVersion.copy(entityDefinitions = listOf(entity))
    val data1 = existingAppData.copy(id = AppDataId("d1"), data = mapOf(prop1Id.value to "Alpha", prop2Id.value to "X"))
    val data2 = existingAppData.copy(id = AppDataId("d2"), data = mapOf(prop1Id.value to "Beta", prop2Id.value to "Y"))
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns version
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns listOf(data1, data2)

    val result = service.getValueProposals(userId, installedAppId.value, entityId.value, prop1Id.value, mapOf(prop2Id.value to "X"))

    assertThat(result.isRight()).isTrue()
    assertThat(result.getOrNull()).containsExactly("Alpha")
  }

  @Test
  fun `getValueProposals fails when installed app not found`() {
    every { installedAppRepository.findById(installedAppId) } returns null

    val result = service.getValueProposals(userId, installedAppId.value, entityId.value, prop1Id.value, emptyMap())

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppDataError.INSTALLED_APP_NOT_FOUND)
  }

  @Test
  fun `getValueProposals fails when entity not found`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersion

    val result = service.getValueProposals(userId, installedAppId.value, "unknown-entity", prop1Id.value, emptyMap())

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppDataError.ENTITY_NOT_FOUND)
  }

  @Test
  fun `getValueProposals fails when property not found`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersion

    val result = service.getValueProposals(userId, installedAppId.value, entityId.value, "unknown-prop", emptyMap())

    assertThat(result.isLeft()).isTrue()
    assertThat(result.leftOrNull()).isEqualTo(AppDataError.PROPERTY_NOT_FOUND)
  }

  // endregion

  // region createAppData / updateAppData OBJECT property round-trip

  private val innerPropId = PropertyId("inner-1")
  private val innerProp = Property(id = innerPropId, name = "InnerField", type = PropertyType.STRING, nullable = true)
  private val nestedObjectPropId = PropertyId("nested-obj-1")
  private val nestedObjectProp = Property(id = nestedObjectPropId, name = "NestedObj", type = PropertyType.OBJECT, nullable = true, nestedProperties = listOf(innerProp))
  private val nestedScalarPropId = PropertyId("nested-scalar-1")
  private val nestedScalarProp = Property(id = nestedScalarPropId, name = "NestedScalar", type = PropertyType.LONG, nullable = true)
  private val objectPropId = PropertyId("obj-1")
  private val objectProp = Property(
    id = objectPropId,
    name = "ObjField",
    type = PropertyType.OBJECT,
    nullable = true,
    nestedProperties = listOf(nestedScalarProp, nestedObjectProp),
  )
  private val objectEntityId = EntityDefinitionId("entity-object")
  private val objectEntityDef = EntityDefinition(id = objectEntityId, name = "ObjectEntity", properties = listOf(objectProp))
  private val appVersionWithObject = appVersion.copy(entityDefinitions = listOf(objectEntityDef))

  @Test
  fun `createAppData round-trips an OBJECT property value with a nested OBJECT at depth 2`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersionWithObject
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, objectEntityId) } returns emptyList()
    every { propertyConstraint.checkValue(objectProp, any(), emptyList()) } returns emptyList()
    val savedSlot = mutableListOf<AppData>()
    justRun { appDataRepository.save(capture(savedSlot)) }

    val data = mapOf(
      "prop_${objectPropId.value}.${nestedScalarPropId.value}" to listOf("42"),
      "prop_${objectPropId.value}.${nestedObjectPropId.value}.${innerPropId.value}" to listOf("hello"),
    )
    val result = service.createAppData(userId, installedAppId.value, objectEntityId.value, data)

    assertThat(result.isRight()).isTrue()
    val storedValue = savedSlot.first().data[objectPropId.value]
    val decoded = decodeObjectValue(storedValue)
    assertThat(decoded[nestedScalarPropId.value]).isEqualTo("42")

    @Suppress("UNCHECKED_CAST")
    val decodedNestedObject = decoded[nestedObjectPropId.value] as Map<String, Any?>
    assertThat(decodedNestedObject[innerPropId.value]).isEqualTo("hello")
  }

  @Test
  fun `updateAppData round-trips an updated OBJECT property value`() {
    val existingObjectAppData = existingAppData.copy(entityType = objectEntityId, data = emptyMap())
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appDataRepository.findById(AppDataId("data-1")) } returns existingObjectAppData
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersionWithObject
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, objectEntityId) } returns emptyList()
    every { propertyConstraint.checkValue(objectProp, any(), emptyList()) } returns emptyList()
    val savedSlot = mutableListOf<AppData>()
    justRun { appDataRepository.save(capture(savedSlot)) }

    val data = mapOf(
      "prop_${objectPropId.value}.${nestedScalarPropId.value}" to listOf("100"),
      "prop_${objectPropId.value}.${nestedObjectPropId.value}.${innerPropId.value}" to listOf("updated"),
    )
    val result = service.updateAppData(userId, installedAppId.value, "data-1", data)

    assertThat(result.isRight()).isTrue()
    val storedValue = savedSlot.first().data[objectPropId.value]
    val decoded = decodeObjectValue(storedValue)
    assertThat(decoded[nestedScalarPropId.value]).isEqualTo("100")

    @Suppress("UNCHECKED_CAST")
    val decodedNestedObject = decoded[nestedObjectPropId.value] as Map<String, Any?>
    assertThat(decodedNestedObject[innerPropId.value]).isEqualTo("updated")
  }

  // endregion

  // region createAppData OBJECT property round-trip at depth 5

  private val deepLevel5PropId = PropertyId("deep-5")
  private val deepLevel5Prop = Property(id = deepLevel5PropId, name = "Level5", type = PropertyType.STRING, nullable = true)
  private val deepLevel4PropId = PropertyId("deep-4")
  private val deepLevel4Prop = Property(id = deepLevel4PropId, name = "Level4", type = PropertyType.OBJECT, nullable = true, nestedProperties = listOf(deepLevel5Prop))
  private val deepLevel3PropId = PropertyId("deep-3")
  private val deepLevel3Prop = Property(id = deepLevel3PropId, name = "Level3", type = PropertyType.OBJECT, nullable = true, nestedProperties = listOf(deepLevel4Prop))
  private val deepLevel2PropId = PropertyId("deep-2")
  private val deepLevel2Prop = Property(id = deepLevel2PropId, name = "Level2", type = PropertyType.OBJECT, nullable = true, nestedProperties = listOf(deepLevel3Prop))
  private val deepLevel1PropId = PropertyId("deep-1")
  private val deepLevel1Prop = Property(id = deepLevel1PropId, name = "Level1", type = PropertyType.OBJECT, nullable = true, nestedProperties = listOf(deepLevel2Prop))
  private val deepEntityId = EntityDefinitionId("entity-deep")
  private val deepEntityDef = EntityDefinition(id = deepEntityId, name = "DeepEntity", properties = listOf(deepLevel1Prop))
  private val appVersionWithDeepObject = appVersion.copy(entityDefinitions = listOf(deepEntityDef))

  @Test
  fun `createAppData round-trips an OBJECT property value nested five levels deep`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersionWithDeepObject
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, deepEntityId) } returns emptyList()
    every { propertyConstraint.checkValue(deepLevel1Prop, any(), emptyList()) } returns emptyList()
    val savedSlot = mutableListOf<AppData>()
    justRun { appDataRepository.save(capture(savedSlot)) }

    val deepKey = "prop_${deepLevel1PropId.value}.${deepLevel2PropId.value}.${deepLevel3PropId.value}.${deepLevel4PropId.value}.${deepLevel5PropId.value}"
    val data = mapOf(deepKey to listOf("deep-value"))

    val result = service.createAppData(userId, installedAppId.value, deepEntityId.value, data)

    assertThat(result.isRight()).isTrue()
    val storedValue = savedSlot.first().data[deepLevel1PropId.value]

    @Suppress("UNCHECKED_CAST")
    val level2 = decodeObjectValue(storedValue)[deepLevel2PropId.value] as Map<String, Any?>

    @Suppress("UNCHECKED_CAST")
    val level3 = level2[deepLevel3PropId.value] as Map<String, Any?>

    @Suppress("UNCHECKED_CAST")
    val level4 = level3[deepLevel4PropId.value] as Map<String, Any?>
    assertThat(level4[deepLevel5PropId.value]).isEqualTo("deep-value")
  }

  // endregion

  // region aggregation inline hook wiring

  @Test
  fun `createAppData invokes the aggregation inline hook with the resolved entity definition and saved app data`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersion
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns emptyList()
    every { propertyConstraint.checkValue(prop1, "value", emptyList()) } returns emptyList()
    every { propertyConstraint.checkValue(prop2, null, emptyList()) } returns emptyList()
    justRun { appDataRepository.save(any()) }

    val data = mapOf("prop_${prop1Id.value}" to listOf("value"))
    val result = service.createAppData(userId, installedAppId.value, entityId.value, data)

    assertThat(result.isRight()).isTrue()
    verify {
      aggregationInlineUpdate.onAppDataCreated(installedAppId, appVersion.entityDefinitions, entityDef, match { it.data[prop1Id.value] == "value" })
    }
    verify { reportCacheWarmup.scheduleRefresh(installedAppId) }
  }

  @Test
  fun `updateAppData invokes the aggregation inline hook with the old and new app data`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appDataRepository.findById(AppDataId("data-1")) } returns existingAppData
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersion
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns emptyList()
    every { propertyConstraint.checkValue(prop1, "value", emptyList()) } returns emptyList()
    every { propertyConstraint.checkValue(prop2, null, emptyList()) } returns emptyList()
    justRun { appDataRepository.save(any()) }

    val data = mapOf("prop_${prop1Id.value}" to listOf("value"))
    val result = service.updateAppData(userId, installedAppId.value, "data-1", data)

    assertThat(result.isRight()).isTrue()
    verify {
      aggregationInlineUpdate.onAppDataUpdated(
        installedAppId,
        appVersion.entityDefinitions,
        entityDef,
        existingAppData,
        match { it.data[prop1Id.value] == "value" },
      )
    }
  }

  @Test
  fun `deleteAppData invokes the aggregation inline hook for the deleted item`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appDataRepository.findById(AppDataId("data-1")) } returns existingAppData
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersion
    every { appDataRepository.findAllByInstalledAppId(installedAppId) } returns listOf(existingAppData)
    justRun { appDataRepository.delete(AppDataId("data-1")) }

    val result = service.deleteAppData(userId, installedAppId.value, "data-1")

    assertThat(result.isRight()).isTrue()
    verify { aggregationInlineUpdate.onAppDataDeleted(installedAppId, appVersion.entityDefinitions, entityDef, existingAppData) }
  }

  @Test
  fun `deleteAppData invokes the aggregation inline hook as an update for each nulled reference`() {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appDataRepository.findById(AppDataId("data-1")) } returns existingAppData
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersionWithRef
    every { appDataRepository.findAllByInstalledAppId(installedAppId) } returns listOf(existingAppData, referencingData)
    justRun { appDataRepository.save(any()) }
    justRun { appDataRepository.delete(AppDataId("data-1")) }

    val result = service.deleteAppData(userId, installedAppId.value, "data-1")

    assertThat(result.isRight()).isTrue()
    verify {
      aggregationInlineUpdate.onAppDataUpdated(
        installedAppId,
        appVersionWithRef.entityDefinitions,
        refEntityDef,
        referencingData,
        match { it.data[refPropId.value] == null },
      )
    }
  }

  // endregion

  // region configuration (ADR 0027)

  @Test
  fun `createAppData rejects a second configuration object`() {
    val configVersion = appVersion.copy(entityDefinitions = listOf(entityDef.copy(configuration = true)))
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns configVersion
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns listOf(existingAppData)

    val result = service.createAppData(userId, installedAppId.value, entityId.value, mapOf("prop_${prop1Id.value}" to listOf("other")))

    assertThat(result.leftOrNull()).isEqualTo(AppDataError.CONFIGURATION_ALREADY_EXISTS)
    verify(exactly = 0) { appDataRepository.save(any()) }
  }

  @Test
  fun `deleteAppData rejects deleting the configuration object`() {
    val configVersion = appVersion.copy(entityDefinitions = listOf(entityDef.copy(configuration = true)))
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appDataRepository.findById(AppDataId("data-1")) } returns existingAppData
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns configVersion

    val result = service.deleteAppData(userId, installedAppId.value, "data-1")

    assertThat(result.leftOrNull()).isEqualTo(AppDataError.CONFIGURATION_NOT_DELETABLE)
    verify(exactly = 0) { appDataRepository.delete(any()) }
  }

  // endregion

  // region createAppData LIST order

  @Test
  fun `createAppData stores a LIST of dates ascending and a LIST of texts in entry order`() {
    val holidays = Property(id = PropertyId("holidays"), name = "feiertage", type = PropertyType.LIST, listItemType = PropertyType.DATE)
    val tags = Property(id = PropertyId("tags"), name = "tags", type = PropertyType.LIST, listItemType = PropertyType.STRING)
    val entityId = EntityDefinitionId("entity-config")
    val entity = EntityDefinition(id = entityId, name = "Einstellungen", properties = listOf(holidays, tags))
    val saved = mutableListOf<AppData>()
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersion.copy(entityDefinitions = listOf(entity))
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, entityId) } returns emptyList()
    every { propertyConstraint.checkValue(any(), any(), any()) } returns emptyList()
    justRun { appDataRepository.save(capture(saved)) }

    val data = mapOf("prop_holidays" to listOf("2026-12-25", "2026-01-01", "", "2026-04-03"), "prop_tags" to listOf("b", "a"))
    val result = service.createAppData(userId, installedAppId.value, entityId.value, data)

    assertThat(result.isRight()).isTrue()
    assertThat(decodeListValue(saved.single().data["holidays"])).containsExactly("2026-01-01", "2026-04-03", "2026-12-25")
    assertThat(decodeListValue(saved.single().data["tags"])).containsExactly("b", "a")
  }

  // endregion

  // region createAppData LIST of OBJECTs

  private val laneLengthProp = Property(
    id = PropertyId("lane-length"),
    name = "bahnlänge",
    type = PropertyType.LONG,
    nullable = false,
    default = "25",
    unit = PropertyUnit(UnitFamily.DISTANCE, DistanceGranularity.METERS, DistanceGranularity.METERS),
  )
  private val lanesProp = Property(id = PropertyId("lanes"), name = "bahnen", type = PropertyType.LONG, nullable = false)
  private val sessionsProp = Property(
    id = PropertyId("sessions"),
    name = "sessions",
    type = PropertyType.LIST,
    listItemType = PropertyType.OBJECT,
    nullable = false,
    nestedProperties = listOf(laneLengthProp, lanesProp),
  )
  private val swimEntityId = EntityDefinitionId("entity-swim")
  private val swimEntity = EntityDefinition(id = swimEntityId, name = "Schwimmen", properties = listOf(sessionsProp))

  private fun givenSwimEntity(saved: MutableList<AppData>) {
    every { installedAppRepository.findById(installedAppId) } returns installedApp
    every { appVersionRepository.findByAppIdAndVersionNumber(appId, VersionNumber("1.0.0")) } returns appVersion.copy(entityDefinitions = listOf(swimEntity))
    every { appDataRepository.findAllByInstalledAppIdAndEntityType(installedAppId, swimEntityId) } returns emptyList()
    every { propertyConstraint.checkValue(sessionsProp, any(), emptyList()) } returns emptyList()
    justRun { appDataRepository.save(capture(saved)) }
  }

  @Test
  fun `createAppData stores a LIST of OBJECTs item by item, converting units and dropping blank items`() {
    val saved = mutableListOf<AppData>()
    givenSwimEntity(saved)

    val data = mapOf(
      "prop_sessions.lane-length" to listOf("25", "0km 50m", ""),
      "prop_sessions.lanes" to listOf("40", "20", ""),
    )
    val result = service.createAppData(userId, installedAppId.value, swimEntityId.value, data)

    assertThat(result.isRight()).isTrue()
    val items = decodeListValue(saved.single().data["sessions"]).map { decodeObjectValue(it) }
    assertThat(items).containsExactly(mapOf("lane-length" to "25", "lanes" to "40"), mapOf("lane-length" to "50", "lanes" to "20"))
    verify { propertyConstraint.checkValue(sessionsProp, listOf(mapOf("lane-length" to 25L, "lanes" to 40L), mapOf("lane-length" to 50L, "lanes" to 20L)), emptyList()) }
  }

  @Test
  fun `createAppData reports a missing required field of a LIST of OBJECTs item`() {
    val saved = mutableListOf<AppData>()
    givenSwimEntity(saved)
    every { propertyConstraint.checkValueWithPaths(sessionsProp, any(), emptyList()) } returns emptyList()

    val data = mapOf("prop_sessions.lane-length" to listOf("25"), "prop_sessions.lanes" to listOf(""))
    val result = service.createAppData(userId, installedAppId.value, swimEntityId.value, data)

    val error = result.leftOrNull() as AppDataConstraintViolationError
    assertThat(error.propertyViolations["sessions"]).containsExactly(PropertyConstraintViolation.RequiredValueViolation)
    assertThat(saved).isEmpty()
  }

  @Test
  fun `createAppData reports a required LIST of OBJECTs without items`() {
    val saved = mutableListOf<AppData>()
    givenSwimEntity(saved)
    every { propertyConstraint.checkValue(sessionsProp, null, emptyList()) } returns emptyList()
    every { propertyConstraint.checkValueWithPaths(sessionsProp, any(), emptyList()) } returns emptyList()

    val result = service.createAppData(userId, installedAppId.value, swimEntityId.value, mapOf("prop_sessions.lanes" to listOf("")))

    val error = result.leftOrNull() as AppDataConstraintViolationError
    assertThat(error.propertyViolations["sessions"]).containsExactly(PropertyConstraintViolation.RequiredValueViolation)
  }

  // endregion
}
