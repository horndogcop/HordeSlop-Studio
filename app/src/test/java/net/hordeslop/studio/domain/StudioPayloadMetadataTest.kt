package net.hordeslop.studio.domain

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.JsonNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioPayloadMetadataTest {

    @Test
    fun parseHordeLoraSpecsRespectsDefaultStrengthAndCorrelatesByRequestNameVersionIdAndModelId() {
        val root = buildJsonObject {
            put(
                "params",
                buildJsonObject {
                    put(
                        "loras",
                        buildJsonArray {
                            add(
                                buildJsonObject {
                                    put("name", "req-alpha")
                                    put("inject_trigger", "  spark  ")
                                    put("inject_trigger_target", "   ")
                                },
                            )
                            add(
                                buildJsonObject {
                                    put("name", "222")
                                    put("strength", 0.6f)
                                    put("is_version", true)
                                },
                            )
                            add(
                                buildJsonObject {
                                    put("name", "333")
                                    put("model", 0.8f)
                                    put("clip", 0.5f)
                                },
                            )
                        },
                    )
                },
            )
            put(
                "studio_loras",
                buildJsonArray {
                    add(JsonPrimitive("malformed-entry"))
                    add(
                        buildJsonObject {
                            put("model_id", 333L)
                            put("name", "Model Fallback")
                            put("use_model_id", true)
                        },
                    )
                    add(
                        buildJsonObject {
                            put("request_name", "req-alpha")
                            put("name", "Alpha LoRA")
                            put("version_name", "v1")
                            put("model_id", 10L)
                            put("model_version_id", 100L)
                            put("base_model", "SDXL 1.0")
                            put(
                                "trained_words",
                                buildJsonArray {
                                    add(JsonPrimitive("  glow  "))
                                    add(JsonPrimitive("   "))
                                },
                            )
                        },
                    )
                    add(
                        buildJsonObject {
                            put("model_version_id", 222L)
                            put("name", "Version Fallback")
                        },
                    )
                },
            )
        }

        val extractorSpecs = StudioPayloadMetadata.parseHordeLoraSpecs(root, defaultStrength = 1.0f)
        assertEquals(3, extractorSpecs.size)
        assertEquals(1.0f, extractorSpecs[0].strengthModel, 0.0001f)
        assertEquals(1.0f, extractorSpecs[0].strengthClip, 0.0001f)
        assertEquals("spark", extractorSpecs[0].injectTrigger)
        assertNull(extractorSpecs[0].injectTriggerTarget)
        assertEquals("Alpha LoRA", extractorSpecs[0].displayName)
        assertEquals("v1", extractorSpecs[0].versionName)
        assertEquals(10L, extractorSpecs[0].modelId)
        assertEquals(100L, extractorSpecs[0].modelVersionId)
        assertEquals("SDXL 1.0", extractorSpecs[0].baseModel)
        assertEquals(listOf("glow"), extractorSpecs[0].trainedWords)

        assertEquals(0.6f, extractorSpecs[1].strengthModel, 0.0001f)
        assertEquals(0.6f, extractorSpecs[1].strengthClip, 0.0001f)
        assertEquals(true, extractorSpecs[1].isVersion)
        assertEquals("Version Fallback", extractorSpecs[1].displayName)

        assertEquals(0.8f, extractorSpecs[2].strengthModel, 0.0001f)
        assertEquals(0.5f, extractorSpecs[2].strengthClip, 0.0001f)
        assertEquals(true, extractorSpecs[2].useModelId)
        assertEquals("Model Fallback", extractorSpecs[2].displayName)

        val viewModelSpecs = StudioPayloadMetadata.parseHordeLoraSpecs(root, defaultStrength = 0.75f)
        assertEquals(0.75f, viewModelSpecs[0].strengthModel, 0.0001f)
        assertEquals(0.75f, viewModelSpecs[0].strengthClip, 0.0001f)
    }

    @Test
    fun provenanceAndExternalStatusHandleStudioFieldsGeneratorAndJsonNull() {
        val nullFields = buildJsonObject {
            put("studio_style", JsonNull)
            put("studio_loras", JsonNull)
        }
        assertFalse(StudioPayloadMetadata.hasStudioProvenance(nullFields))
        assertFalse(StudioPayloadMetadata.resolveExternalStatus(nullFields))

        val external = buildJsonObject { put("generator", "ArtBot") }
        assertFalse(StudioPayloadMetadata.hasStudioProvenance(external))
        assertTrue(StudioPayloadMetadata.resolveExternalStatus(external))

        val studioGen = buildJsonObject { put("generator", " hordeslop studio ") }
        assertTrue(StudioPayloadMetadata.isStudioGenerator(" hordeslop studio "))
        assertTrue(StudioPayloadMetadata.hasStudioProvenance(studioGen))
        assertFalse(StudioPayloadMetadata.resolveExternalStatus(studioGen))

        val studioStyleWithExternalGen = buildJsonObject {
            put("generator", "ArtBot")
            put("studio_style", buildJsonObject { put("id", "cyber") })
        }
        assertTrue(StudioPayloadMetadata.hasStudioProvenance(studioStyleWithExternalGen))
        assertFalse(StudioPayloadMetadata.resolveExternalStatus(studioStyleWithExternalGen))

        val studioLorasOnly = buildJsonObject {
            put("studio_loras", buildJsonArray {})
        }
        assertTrue(StudioPayloadMetadata.hasStudioProvenance(studioLorasOnly))
        assertFalse(StudioPayloadMetadata.resolveExternalStatus(studioLorasOnly))
    }

    @Test
    fun metadataFieldsAndDeclaredProvenanceRejectBlankAndMalformedEntries() {
        val blankGenerator = buildJsonObject { put("generator", "   ") }
        assertFalse(StudioPayloadMetadata.hasStudioMetadataFields(blankGenerator))
        assertFalse(StudioPayloadMetadata.hasDeclaredProvenance(blankGenerator))

        val malformedFields = buildJsonObject {
            put("studio_style", "not-an-object")
            put("studio_loras", "not-an-array")
        }
        assertFalse(StudioPayloadMetadata.hasStudioMetadataFields(malformedFields))
        assertFalse(StudioPayloadMetadata.hasDeclaredProvenance(malformedFields))

        val externalGeneratorOnly = buildJsonObject { put("generator", "ArtBot") }
        assertFalse(StudioPayloadMetadata.hasStudioMetadataFields(externalGeneratorOnly))
        assertTrue(StudioPayloadMetadata.hasDeclaredProvenance(externalGeneratorOnly))

        val studioStyleObject = buildJsonObject {
            put("studio_style", buildJsonObject { put("id", "anime") })
        }
        assertTrue(StudioPayloadMetadata.hasStudioMetadataFields(studioStyleObject))
        assertTrue(StudioPayloadMetadata.hasDeclaredProvenance(studioStyleObject))

        val studioLorasArray = buildJsonObject {
            put("studio_loras", buildJsonArray {})
        }
        assertTrue(StudioPayloadMetadata.hasStudioMetadataFields(studioLorasArray))
        assertTrue(StudioPayloadMetadata.hasDeclaredProvenance(studioLorasArray))
    }
}
