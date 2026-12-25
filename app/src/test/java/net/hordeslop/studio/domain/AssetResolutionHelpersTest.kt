package net.hordeslop.studio.domain

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetResolutionHelpersTest {

    @Test
    fun loraVersionResolverHandlesIdPrecedenceMatchingAndVersionLabels() {
        assertEquals(42L, LoraVersionResolver.parsePositiveLongOrNull("42"))
        assertNull(LoraVersionResolver.parsePositiveLongOrNull("0"))
        assertNull(LoraVersionResolver.parsePositiveLongOrNull("abc"))
        assertTrue(LoraVersionResolver.isPlaceholderName("  "))
        assertTrue(LoraVersionResolver.isPlaceholderName("12345"))
        assertFalse(LoraVersionResolver.isPlaceholderName("Detail Tweaker"))

        assertTrue(LoraVersionResolver.shouldUseModelId(null, false, false, 10L))
        assertTrue(LoraVersionResolver.shouldUseModelId(true, null, false, null))
        assertTrue(LoraVersionResolver.shouldUseModelId(null, null, true, 10L))
        assertFalse(LoraVersionResolver.shouldUseModelId(null, true, true, 10L))

        val v2 = CivitaiVersion(id = 200L, name = "v2.0", baseModel = "SDXL 1.0")
        val lora = AttachedLora(
            id = "l1",
            modelId = 10L,
            name = "Detail Tweaker",
            versionName = "v100",
            modelVersionId = 100L,
            versions = listOf(v2),
        )
        assertEquals(
            lora,
            LoraVersionResolver.findMatchingLora(listOf(lora), false, 0L, 200L),
        )
        assertEquals(
            lora,
            LoraVersionResolver.findMatchingLora(listOf(lora), true, 10L, 0L),
        )
        assertEquals(
            lora,
            LoraVersionResolver.findMatchingLora(listOf(lora), false, 0L, 0L, fallbackName = "detail tweaker"),
        )
        assertEquals(
            "Model ID",
            LoraVersionResolver.resolveVersionName(true, 100L, "v2.0", "v100", "fb", "def"),
        )
        assertEquals(
            "fb",
            LoraVersionResolver.resolveVersionName(false, 100L, null, "v100", "fb", "def"),
        )
        assertEquals(
            "def",
            LoraVersionResolver.resolveVersionName(false, 100L, null, "v100", "   ", "def"),
        )
    }

    @Test
    fun parseTiSpecsFromArrayExtractsValidEntriesAndDefaultsStrength() {
        val array = buildJsonArray {
            add(JsonPrimitive("ignored"))
            add(buildJsonObject { put("name", "  ") })
            add(buildJsonObject { put("name", "bad-hands") })
            add(
                buildJsonObject {
                    put("name", "1234")
                    put("strength", 0.6f)
                    put("inject_ti", "prompt")
                },
            )
        }
        val specs = LoraVersionResolver.parseTiSpecsFromArray(array)
        assertEquals(2, specs.size)
        assertEquals(ParsedTiSpec("bad-hands", 1.0f, null), specs[0])
        assertEquals(ParsedTiSpec("1234", 0.6f, "prompt"), specs[1])
    }

    @Test
    fun assetPreviewUpdaterReplacesMatchingPreviewsAtTopAndVersionLevels() {
        val target = CivitaiPreview(url = "https://image.civitai.com/x/11111111-1111-1111-1111-111111111111/width=450/a.jpeg", isMature = false)
        val other = CivitaiPreview(url = "https://image.civitai.com/x/22222222-2222-2222-2222-222222222222/width=450/b.jpeg", isMature = false)
        val replacement = target.copy(metaUnavailable = true)

        val lora = AttachedLora(
            id = "l1",
            modelId = 1L,
            name = "Test",
            versionName = "v1",
            modelVersionId = 2L,
            previews = listOf(target, other),
            versions = listOf(CivitaiVersion(id = 2L, name = "v1", baseModel = "SDXL 1.0", previews = listOf(target))),
        )
        val updatedLora = AssetPreviewUpdater.updateLora(lora, target, replacement)
        assertTrue(updatedLora.previews[0].metaUnavailable)
        assertFalse(updatedLora.previews[1].metaUnavailable)
        assertTrue(updatedLora.versions[0].previews[0].metaUnavailable)

        val ti = AttachedTi(
            id = "t1",
            modelId = 3L,
            modelVersionId = 4L,
            name = "TI",
            versionLabel = "v1",
            previews = listOf(target),
            versions = listOf(CivitaiVersion(id = 4L, name = "v1", baseModel = "SD 1.5", previews = listOf(target, other))),
        )
        val updatedTi = AssetPreviewUpdater.updateTi(ti, target, replacement)
        assertTrue(updatedTi.previews[0].metaUnavailable)
        assertTrue(updatedTi.versions[0].previews[0].metaUnavailable)
        assertFalse(updatedTi.versions[0].previews[1].metaUnavailable)
    }

    @Test
    fun hordeManagementPolicyValidatesTeamNameAndInfoLengths() {
        assertNotNull(HordeManagementPolicy.validateTeamName("ab"))
        assertNull(HordeManagementPolicy.validateTeamName("abc"))
        assertNotNull(HordeManagementPolicy.validateTeamName("a".repeat(101)))
        assertNotNull(HordeManagementPolicy.validateTeamInfo("hi"))
        assertNull(HordeManagementPolicy.validateTeamInfo("valid info"))
        assertNotNull(HordeManagementPolicy.validateTeamInfo("a".repeat(1001)))
    }
}
