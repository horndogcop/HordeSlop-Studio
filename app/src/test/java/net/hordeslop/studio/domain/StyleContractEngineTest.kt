package net.hordeslop.studio.domain

import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StyleContractEngineTest {
    @Test
    fun splitsOverTwentyImagesIntoChunksAndHandlesFanOut() {
        val spec = StudioSubmissionSpec(
            prompt = "lighthouse in mist",
            negativePrompt = "blurry",
            selectedModels = listOf("ModelA", "ModelB"),
            dispatchMode = MultiModelDispatchMode.FAN_OUT,
            activeStyle = null,
            seed = "",
            steps = 25,
            cfg = 7f,
            clipSkip = 1,
            width = 1024,
            height = 1024,
            sampler = "k_euler",
            scheduler = "karras",
            nsfw = false,
            censorNsfw = true,
            imageCount = 45,
            loras = emptyList(),
            tis = emptyList(),
        )
        val chunks = StyleContractEngine.buildSubmissionChunks(spec)
        // 45 splits into [20, 20, 5] across 2 models = 6 requests
        assertEquals(6, chunks.size)
        assertEquals(listOf(20, 20, 5, 20, 20, 5), chunks.map { it.count })
    }

    @Test
    fun styleSubmissionOmitsLockedAndUnchangedParameters() {
        val style = HordeStyle(
            id = "style-1",
            name = "Test Style",
            source = "Styles API",
            model = "Deliberate",
            steps = 30,
            cfg = 7.0f,
            sampler = "k_dpmpp_2m",
            scheduler = "karras",
            clipSkip = 1,
            lockedFields = setOf(StyleFieldLock.MODEL, StyleFieldLock.SAMPLER),
        )
        val spec = StudioSubmissionSpec(
            prompt = "test",
            negativePrompt = "",
            selectedModels = listOf("Deliberate"),
            dispatchMode = MultiModelDispatchMode.COMBINED,
            activeStyle = style,
            seed = "",
            steps = 30, // unchanged
            cfg = 8.5f, // changed & unlocked
            clipSkip = 1, // unchanged
            width = 512,
            height = 512,
            sampler = "k_dpmpp_2m", // locked
            scheduler = "karras", // unchanged
            nsfw = false,
            censorNsfw = true,
            imageCount = 1,
            loras = emptyList(),
            tis = emptyList(),
        )
        val payload = StyleContractEngine.buildSinglePayload(spec, listOf("Deliberate"), 1)
        assertFalse(payload.containsKey("models"))
        assertEquals("style-1", payload["style"]?.jsonPrimitive?.content)
        val params = payload["params"]!!.jsonObject
        assertFalse(params.containsKey("steps"))
        assertFalse(params.containsKey("sampler_name"))
        assertTrue(params.containsKey("cfg_scale"))
    }

    @Test
    fun loraApiTriggersUsePlainAllAndRandomWithoutStarsAndPlainTokensOnTurbo() {
        assertEquals("all", TemplatePrompts.resolveLoraApiTrigger(true, LoraTriggerMode.ALL, emptyList()))
        assertEquals("random", TemplatePrompts.resolveLoraApiTrigger(true, LoraTriggerMode.RANDOM, emptyList()))
        assertEquals("a, b", TemplatePrompts.resolveLoraApiTrigger(true, LoraTriggerMode.CUSTOM, listOf("a", "b")))
        assertNull(TemplatePrompts.resolveLoraApiTrigger(false, LoraTriggerMode.ALL, emptyList()))

        assertTrue(TemplatePrompts.shouldUsePlainTrigger(listOf("Anima XL"), "SDXL"))
        assertTrue(TemplatePrompts.shouldUsePlainTrigger(listOf("Juggernaut XL"), "Krea 2"))
        assertFalse(TemplatePrompts.shouldUsePlainTrigger(listOf("Deliberate"), "SD 1.5"))

        val turboTokens = TemplatePrompts.resolveLoraPromptInsertTokens(
            trainedWords = listOf("sharp focus"),
            mode = LoraTriggerMode.CUSTOM,
            selectedTriggers = listOf("sharp focus"),
            plainTrigger = true,
        )
        assertEquals(listOf("sharp focus"), turboTokens)

        val stdTokens = TemplatePrompts.resolveLoraPromptInsertTokens(
            trainedWords = listOf("sharp focus"),
            mode = LoraTriggerMode.CUSTOM,
            selectedTriggers = listOf("sharp focus"),
            plainTrigger = false,
        )
        assertEquals(listOf("(sharp focus:1.0)"), stdTokens)
    }

    @Test
    fun preservesUiLoraOrderAndEmbeddingModelId() {
        val l1 = AttachedLora("1", 10L, "First", "v1", 101L, useApiTrigger = true, triggerMode = LoraTriggerMode.ALL)
        val l2 = AttachedLora("2", 20L, "Second", "v2", 202L)
        val ti = AttachedTi("ti1", 7808L, 9208L, "EasyNegative", "v2", strength = 0.85f, injectTi = TiInjectMode.NEGPROMPT)
        val spec = StudioSubmissionSpec(
            prompt = "test",
            negativePrompt = "",
            selectedModels = listOf("Juggernaut XL"),
            dispatchMode = MultiModelDispatchMode.COMBINED,
            activeStyle = null,
            seed = "custom_seed_abc",
            steps = 25,
            cfg = 7f,
            clipSkip = 1,
            width = 1024,
            height = 1024,
            sampler = "k_euler",
            scheduler = "karras",
            nsfw = false,
            censorNsfw = true,
            imageCount = 1,
            loras = listOf(l1, l2),
            tis = listOf(ti),
        )
        val payload = StyleContractEngine.buildSinglePayload(spec, listOf("Juggernaut XL"), 1)
        val params = payload["params"]!!.jsonObject
        assertEquals("custom_seed_abc", params["seed"]?.jsonPrimitive?.content)
        val lorasJson = params["loras"]!!.jsonArray
        assertEquals("101", lorasJson[0].jsonObject["name"]?.jsonPrimitive?.content)
        assertEquals("all", lorasJson[0].jsonObject["inject_trigger"]?.jsonPrimitive?.content)
        assertEquals("202", lorasJson[1].jsonObject["name"]?.jsonPrimitive?.content)
        val tisJson = params["tis"]!!.jsonArray
        assertEquals("7808", tisJson[0].jsonObject["name"]?.jsonPrimitive?.content)
        assertEquals("negprompt", tisJson[0].jsonObject["inject_ti"]?.jsonPrimitive?.content)
    }

    @Test
    fun expandsRepoStylesClientSideWithoutServerStyleKey() {
        val repoStyle = HordeStyle(
            id = "krea2",
            name = "krea2",
            source = "AI-Horde-Styles",
            model = "Krea 2",
            promptTemplate = "analog photo of {p}",
            negativeTemplate = "{np}, lowres",
            steps = 20,
            cfg = 4.5f,
            sampler = "k_euler",
            scheduler = "simple",
            rawPromptTemplate = "analog photo of {p}###{np}, lowres",
        )
        val spec = StudioSubmissionSpec(
            prompt = "lighthouse",
            negativePrompt = "blurry",
            selectedModels = listOf("Krea 2"),
            dispatchMode = MultiModelDispatchMode.COMBINED,
            activeStyle = repoStyle,
            seed = "",
            steps = 20,
            cfg = 4.5f,
            clipSkip = 1,
            width = 1024,
            height = 1024,
            sampler = "k_euler",
            scheduler = "simple",
            nsfw = false,
            censorNsfw = true,
            imageCount = 1,
            loras = emptyList(),
            tis = emptyList(),
        )
        val payload = StyleContractEngine.buildSinglePayload(spec, listOf("Krea 2"), 1)
        assertFalse(payload.containsKey("style"))
        assertEquals("analog photo of lighthouse ### blurry, lowres", payload["prompt"]?.jsonPrimitive?.content)
        assertTrue(payload["params"]!!.jsonObject.containsKey("steps"))
    }

    @Test
    fun embeddingFiltersIncludePonyIllustriousNoobAiAndFullSamplerFallback() {
        val tiIds = HordeConstants.CIVITAI_TI_GROUPS.map { it.id }.toSet()
        assertTrue("pony" in tiIds)
        assertTrue("illustrious" in tiIds)
        assertTrue("noobai" in tiIds)

        val allSamplers = (HordeConstants.RECOMMENDED_SAMPLERS + HordeConstants.ADVANCED_SAMPLERS).distinct()
        assertTrue(allSamplers.size >= 40)
    }

    @Test
    fun multiStyleQueuesSeparateRequestPerStyle() {
        val s1 = HordeStyle(
            id = "s1",
            name = "Style One",
            source = "AI-Horde-Styles",
            promptTemplate = "watercolor painting of {p}",
            negativeTemplate = "{np}, signature",
            rawPromptTemplate = "watercolor painting of {p}###{np}, signature",
        )
        val s2 = HordeStyle(
            id = "s2",
            name = "Style Two",
            source = "AI-Horde-Styles",
            promptTemplate = "{p}, cinematic lighting",
            negativeTemplate = "{np}, extra limbs",
            rawPromptTemplate = "{p}, cinematic lighting###{np}, extra limbs",
        )
        val api1 = HordeStyle(
            id = "api-style-1",
            name = "API One",
            source = "Styles API",
            inApi = true,
            steps = 25,
        )
        val api2 = HordeStyle(
            id = "api-style-2",
            name = "API Two",
            source = "Styles API",
            inApi = true,
            steps = 35,
        )

        val clientSpec = StudioSubmissionSpec(
            prompt = "fox in forest",
            negativePrompt = "blurry",
            selectedModels = listOf("Deliberate"),
            dispatchMode = MultiModelDispatchMode.COMBINED,
            activeStyle = s1,
            activeStyles = listOf(s1, s2),
            seed = "",
            steps = 28,
            cfg = 7f,
            clipSkip = 1,
            width = 512,
            height = 512,
            sampler = "k_euler",
            scheduler = "normal",
            nsfw = false,
            censorNsfw = true,
            imageCount = 1,
            loras = emptyList(),
            tis = emptyList(),
        )
        val clientChunks = StyleContractEngine.buildSubmissionChunks(clientSpec)
        assertEquals(2, clientChunks.size)
        assertEquals("watercolor painting of fox in forest ### blurry, signature", clientChunks[0].payload["prompt"]?.jsonPrimitive?.content)
        assertEquals("fox in forest, cinematic lighting ### blurry, extra limbs", clientChunks[1].payload["prompt"]?.jsonPrimitive?.content)

        val apiChunks = StyleContractEngine.buildSubmissionChunks(
            clientSpec.copy(activeStyle = api1, activeStyles = listOf(api1, api2)),
        )
        assertEquals(2, apiChunks.size)
        assertEquals("api-style-1", apiChunks[0].payload["style"]?.jsonPrimitive?.content)
        assertEquals("api-style-2", apiChunks[1].payload["style"]?.jsonPrimitive?.content)
    }

    @Test
    fun preservesUncensoredSfwAndNormalizesConflictingNsfwFlags() {
        val baseSpec = StudioSubmissionSpec(
            prompt = "sunset portrait",
            negativePrompt = "",
            selectedModels = listOf("Deliberate"),
            dispatchMode = MultiModelDispatchMode.COMBINED,
            activeStyle = null,
            seed = "",
            steps = 20,
            cfg = 7f,
            clipSkip = 1,
            width = 512,
            height = 512,
            sampler = "k_euler",
            scheduler = "normal",
            nsfw = false,
            censorNsfw = false,
            imageCount = 1,
            loras = emptyList(),
            tis = emptyList(),
        )
        val uncensoredSfwPayload = StyleContractEngine.buildSinglePayload(baseSpec, listOf("Deliberate"), 1)
        assertEquals(false, uncensoredSfwPayload["nsfw"]?.jsonPrimitive?.booleanOrNull)
        assertEquals(false, uncensoredSfwPayload["censor_nsfw"]?.jsonPrimitive?.booleanOrNull)

        val censoredSfwPayload = StyleContractEngine.buildSinglePayload(
            baseSpec.copy(nsfw = false, censorNsfw = true),
            listOf("Deliberate"),
            1,
        )
        assertEquals(false, censoredSfwPayload["nsfw"]?.jsonPrimitive?.booleanOrNull)
        assertEquals(true, censoredSfwPayload["censor_nsfw"]?.jsonPrimitive?.booleanOrNull)

        val conflictingSpecPayload = StyleContractEngine.buildSinglePayload(
            baseSpec.copy(nsfw = true, censorNsfw = true),
            listOf("Deliberate"),
            1,
        )
        assertEquals(true, conflictingSpecPayload["nsfw"]?.jsonPrimitive?.booleanOrNull)
        assertEquals(false, conflictingSpecPayload["censor_nsfw"]?.jsonPrimitive?.booleanOrNull)

        val rawOmittedNsfw = buildJsonObject {
            put("prompt", "test")
            put("censor_nsfw", false)
        }
        val normalizedOmitted = StyleContractEngine.normalizeCensorNsfwPayload(rawOmittedNsfw)
        assertNull(normalizedOmitted["nsfw"])
        assertEquals(false, normalizedOmitted["censor_nsfw"]?.jsonPrimitive?.booleanOrNull)

        val rawFalseNsfw = buildJsonObject {
            put("prompt", "test")
            put("nsfw", false)
            put("censor_nsfw", false)
        }
        val normalizedFalse = StyleContractEngine.normalizeCensorNsfwPayload(rawFalseNsfw)
        assertEquals(false, normalizedFalse["nsfw"]?.jsonPrimitive?.booleanOrNull)
        assertEquals(false, normalizedFalse["censor_nsfw"]?.jsonPrimitive?.booleanOrNull)

        val rawCensored = buildJsonObject {
            put("prompt", "test")
            put("nsfw", false)
            put("censor_nsfw", true)
        }
        val preservedCensored = StyleContractEngine.normalizeCensorNsfwPayload(rawCensored)
        assertEquals(false, preservedCensored["nsfw"]?.jsonPrimitive?.booleanOrNull)
        assertEquals(true, preservedCensored["censor_nsfw"]?.jsonPrimitive?.booleanOrNull)

        val rawBothTrue = buildJsonObject {
            put("prompt", "test")
            put("nsfw", true)
            put("censor_nsfw", true)
        }
        val normalizedBothTrue = StyleContractEngine.normalizeCensorNsfwPayload(rawBothTrue)
        assertEquals(true, normalizedBothTrue["nsfw"]?.jsonPrimitive?.booleanOrNull)
        assertEquals(false, normalizedBothTrue["censor_nsfw"]?.jsonPrimitive?.booleanOrNull)
    }

    @Test
    fun normalizeSubmissionPayloadRemovesNegativePromptAndCombinesWithDelimiter() {
        val rawWithTopNeg = buildJsonObject {
            put("prompt", "sunlit meadow")
            put("negative_prompt", "blurry, watermark")
            put("censor_nsfw", false)
            put(
                "params",
                buildJsonObject {
                    put("steps", 25)
                    put("negative_prompt", "ignored_nested")
                },
            )
        }
        val normalized = StyleContractEngine.normalizeSubmissionPayload(rawWithTopNeg)
        assertEquals(null, normalized["negative_prompt"])
        assertEquals(null, normalized["params"]?.jsonObject?.get("negative_prompt"))
        assertEquals("sunlit meadow ### blurry, watermark", normalized["prompt"]?.jsonPrimitive?.contentOrNull)
        assertNull(normalized["nsfw"])

        val alreadyDelimited = buildJsonObject {
            put("prompt", "sunlit meadow ### existing negative")
            put("negative_prompt", "duplicate")
        }
        val normalizedDelimited = StyleContractEngine.normalizeSubmissionPayload(alreadyDelimited)
        assertEquals(null, normalizedDelimited["negative_prompt"])
        assertEquals("sunlit meadow ### existing negative", normalizedDelimited["prompt"]?.jsonPrimitive?.contentOrNull)
    }

    @Test
    fun resolveStyleSizeHandlesMultiStyleConflictsAndNoSizeStyles() {
        val styleA = HordeStyle(id = "a", name = "A", source = "Styles API", inApi = true, width = 512, height = 768)
        val styleB = HordeStyle(id = "b", name = "B", source = "Styles API", inApi = true, width = 768, height = 1024)
        val noSizeStyle = HordeStyle(id = "nosize", name = "NoSize", source = "AI-Horde-Styles", width = null, height = null)
        val rawPrompt = HordeStyle(id = "none", name = "Raw Prompt", source = "None")

        // Most recently selected style with valid dimensions wins
        val conflict = StyleContractEngine.resolveStyleSize(
            selectedStyles = listOf(styleA, styleB),
            sizeLockEnabled = false,
            manualWidth = 1024,
            manualHeight = 1024,
            hasManualWidthOverride = false,
            hasManualHeightOverride = false,
            multiStyleEnabled = true,
        )
        assertEquals(768, conflict.width)
        assertEquals(1024, conflict.height)
        assertEquals("b", conflict.winningStyleId)
        assertTrue(conflict.hasStyleSize)
        assertFalse(conflict.isLocked)
        assertEquals(0.90f, conflict.parameterAlpha, 0.001f)

        // Trailing no-size style does not erase earlier sized style
        val trailingNoSize = StyleContractEngine.resolveStyleSize(
            selectedStyles = listOf(styleA, noSizeStyle),
            sizeLockEnabled = false,
            manualWidth = 1024,
            manualHeight = 1024,
            hasManualWidthOverride = false,
            hasManualHeightOverride = false,
            multiStyleEnabled = true,
        )
        assertEquals(512, trailingNoSize.width)
        assertEquals(768, trailingNoSize.height)
        assertEquals("a", trailingNoSize.winningStyleId)

        // Deselecting B falls back deterministically to A
        val deselectedB = StyleContractEngine.resolveStyleSize(
            selectedStyles = listOf(styleA),
            sizeLockEnabled = false,
            manualWidth = 1024,
            manualHeight = 1024,
            hasManualWidthOverride = false,
            hasManualHeightOverride = false,
            multiStyleEnabled = true,
        )
        assertEquals(512, deselectedB.width)
        assertEquals(768, deselectedB.height)
        assertEquals(1.0f, deselectedB.parameterAlpha, 0.001f)

        // Styles without dimensions retain current size with normal opacity and unlocked state
        val noSize = StyleContractEngine.resolveStyleSize(
            selectedStyles = listOf(rawPrompt, noSizeStyle),
            sizeLockEnabled = true,
            manualWidth = 640,
            manualHeight = 896,
            hasManualWidthOverride = false,
            hasManualHeightOverride = false,
            multiStyleEnabled = true,
        )
        assertEquals(640, noSize.width)
        assertEquals(896, noSize.height)
        assertNull(noSize.winningStyleId)
        assertFalse(noSize.hasStyleSize)
        assertFalse(noSize.isLocked)
        assertEquals(1.0f, noSize.parameterAlpha, 0.001f)
    }

    @Test
    fun resolveStyleSizeAndSubmissionRespectLockAndManualOverridePrecedence() {
        val unlockedApiStyle = HordeStyle(
            id = "api-unlocked",
            name = "API Unlocked",
            source = "Styles API",
            inApi = true,
            width = 512,
            height = 768,
            lockedFields = emptySet(),
        )
        val policyLockedApiStyle = unlockedApiStyle.copy(
            id = "api-locked",
            name = "API Locked",
            lockedFields = setOf(StyleFieldLock.SIZE),
        )

        // Manual override preserved when lock is off
        val manualRes = StyleContractEngine.resolveStyleSize(
            selectedStyles = listOf(unlockedApiStyle),
            sizeLockEnabled = false,
            manualWidth = 640,
            manualHeight = 896,
            hasManualWidthOverride = true,
            hasManualHeightOverride = true,
        )
        assertEquals(640, manualRes.width)
        assertEquals(896, manualRes.height)
        assertTrue(manualRes.isManualOverride)
        assertTrue(manualRes.differsFromStyleSize)
        assertFalse(manualRes.isLocked)
        assertEquals(1.0f, manualRes.parameterAlpha, 0.001f)

        // Lock setting on overrides manual adjustment to style size
        val settingLockedRes = StyleContractEngine.resolveStyleSize(
            selectedStyles = listOf(unlockedApiStyle),
            sizeLockEnabled = true,
            manualWidth = 640,
            manualHeight = 896,
            hasManualWidthOverride = true,
            hasManualHeightOverride = true,
        )
        assertEquals(512, settingLockedRes.width)
        assertEquals(768, settingLockedRes.height)
        assertTrue(settingLockedRes.isLocked)
        assertTrue(settingLockedRes.isLockedBySetting)
        assertFalse(settingLockedRes.isLockedByStylePolicy)
        assertFalse(settingLockedRes.isManualOverride)

        // Style policy lock on overrides manual adjustment even when setting is off
        val policyLockedRes = StyleContractEngine.resolveStyleSize(
            selectedStyles = listOf(policyLockedApiStyle),
            sizeLockEnabled = false,
            manualWidth = 640,
            manualHeight = 896,
            hasManualWidthOverride = true,
            hasManualHeightOverride = true,
        )
        assertEquals(512, policyLockedRes.width)
        assertEquals(768, policyLockedRes.height)
        assertTrue(policyLockedRes.isLocked)
        assertFalse(policyLockedRes.isLockedBySetting)
        assertTrue(policyLockedRes.isLockedByStylePolicy)

        // Submission payloads follow the same size and lock resolution
        val baseSpec = StudioSubmissionSpec(
            prompt = "test",
            negativePrompt = "",
            selectedModels = listOf("Deliberate"),
            dispatchMode = MultiModelDispatchMode.COMBINED,
            activeStyle = unlockedApiStyle,
            seed = "",
            steps = 25,
            cfg = 7f,
            clipSkip = 1,
            width = 640,
            height = 896,
            sampler = "k_euler",
            scheduler = "normal",
            nsfw = false,
            censorNsfw = true,
            imageCount = 1,
            loras = emptyList(),
            tis = emptyList(),
            sizeLockEnabled = false,
            hasManualSizeOverride = true,
        )
        val unlockedChunk = StyleContractEngine.buildSubmissionChunks(baseSpec).single()
        assertEquals(640, unlockedChunk.width)
        assertEquals(896, unlockedChunk.height)
        val unlockedParams = unlockedChunk.payload["params"]!!.jsonObject
        assertEquals("640", unlockedParams["width"]?.jsonPrimitive?.content)
        assertEquals("896", unlockedParams["height"]?.jsonPrimitive?.content)

        val lockedBySettingChunk = StyleContractEngine.buildSubmissionChunks(
            baseSpec.copy(sizeLockEnabled = true),
        ).single()
        assertEquals(512, lockedBySettingChunk.width)
        assertEquals(768, lockedBySettingChunk.height)
        val lockedParams = lockedBySettingChunk.payload["params"]!!.jsonObject
        assertFalse(lockedParams.containsKey("width"))
        assertFalse(lockedParams.containsKey("height"))

        val lockedByPolicyChunk = StyleContractEngine.buildSubmissionChunks(
            baseSpec.copy(activeStyle = policyLockedApiStyle, activeStyles = listOf(policyLockedApiStyle)),
        ).single()
        assertEquals(512, lockedByPolicyChunk.width)
        assertEquals(768, lockedByPolicyChunk.height)
        assertFalse(lockedByPolicyChunk.payload["params"]!!.jsonObject.containsKey("width"))
    }

    @Test
    fun normalizesNsfwFlagsPreventingBothTrueWhileAllowingBothFalse() {
        assertEquals(false to true, StyleContractEngine.normalizeNsfwFlags(nsfw = false, censorNsfw = true))
        assertEquals(true to false, StyleContractEngine.normalizeNsfwFlags(nsfw = true, censorNsfw = false))
        assertEquals(true to false, StyleContractEngine.normalizeNsfwFlags(nsfw = true, censorNsfw = true))
        assertEquals(false to false, StyleContractEngine.normalizeNsfwFlags(nsfw = false, censorNsfw = false))

        listOf(false to true, true to false, true to true, false to false).forEach { (nsfw, censor) ->
            val (normNsfw, normCensor) = StyleContractEngine.normalizeNsfwFlags(nsfw, censor)
            assertFalse("Normalized flags must not both be enabled", normNsfw && normCensor)
            assertEquals(
                StyleContractEngine.resolveEffectiveNsfw(nsfw, censor),
                StyleContractEngine.resolveEffectiveNsfw(normNsfw, normCensor),
            )
        }
    }
}
