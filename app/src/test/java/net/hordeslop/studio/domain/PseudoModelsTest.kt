package net.hordeslop.studio.domain

import kotlin.random.Random
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import net.hordeslop.studio.data.repository.SubmissionQueueCoordinator
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.StudioUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PseudoModelsTest {
    private val sampleModels = listOf(
        HordeModel(
            name = "Deliberate",
            baseline = "SD 1.5",
            workers = 5,
            queued = 0,
            etaSeconds = 8,
            defaultSteps = 26,
            defaultSampler = "k_dpmpp_2m",
            defaultScheduler = "karras",
            defaultClipSkip = 1,
            suggestedMinSteps = 18,
            suggestedMaxSteps = 40,
            suggestedMinCfg = 4f,
            suggestedMaxCfg = 9f,
            suggestedWidth = 512,
            suggestedHeight = 768,
            modelStyle = "photorealistic",
        ),
        HordeModel(
            name = "MeinaMix",
            baseline = "SD 1.5",
            workers = 3,
            queued = 0,
            etaSeconds = 10,
            defaultSteps = 28,
            defaultSampler = "k_euler_a",
            defaultScheduler = "normal",
            defaultClipSkip = 2,
            suggestedMinSteps = 18,
            suggestedMaxSteps = 40,
            suggestedMinCfg = 5f,
            suggestedMaxCfg = 10f,
            suggestedWidth = 512,
            suggestedHeight = 512,
            modelStyle = "anime",
        ),
        HordeModel(
            name = "Juggernaut XL",
            baseline = "Standard SDXL",
            workers = 8,
            queued = 1,
            etaSeconds = 12,
            defaultSteps = 32,
            defaultSampler = "k_dpmpp_2s_a",
            defaultScheduler = "karras",
            defaultClipSkip = 1,
            suggestedMinSteps = 22,
            suggestedMaxSteps = 45,
            suggestedMinCfg = 3.5f,
            suggestedMaxCfg = 8.5f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
            modelStyle = "photorealistic",
        ),
        HordeModel(
            name = "stable_diffusion_2.1",
            baseline = "SD 2.x",
            workers = 4,
            queued = 0,
            etaSeconds = 9,
            defaultSteps = 28,
            defaultSampler = "k_euler",
            defaultScheduler = "normal",
            defaultClipSkip = 1,
            suggestedMinSteps = 18,
            suggestedMaxSteps = 40,
            suggestedMinCfg = 4f,
            suggestedMaxCfg = 9f,
            suggestedWidth = 768,
            suggestedHeight = 768,
        ),
        HordeModel(
            name = "CyberRealistic Pony",
            baseline = "Pony",
            workers = 2,
            queued = 0,
            etaSeconds = 14,
            defaultSteps = 30,
            defaultSampler = "k_euler_a",
            defaultScheduler = "karras",
            defaultClipSkip = 2,
            suggestedMinSteps = 20,
            suggestedMaxSteps = 40,
            suggestedMinCfg = 4f,
            suggestedMaxCfg = 8f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
        ),
        HordeModel(
            name = "Illustrious-XL",
            baseline = "Illustrious",
            workers = 6,
            queued = 0,
            etaSeconds = 11,
            defaultSteps = 28,
            defaultSampler = "k_euler",
            defaultScheduler = "normal",
            defaultClipSkip = 2,
            suggestedMinSteps = 18,
            suggestedMaxSteps = 40,
            suggestedMinCfg = 4f,
            suggestedMaxCfg = 8f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
            modelStyle = "anime",
        ),
        HordeModel(
            name = "Hassaku XL",
            baseline = "stable_diffusion_xl",
            workers = 5,
            queued = 0,
            etaSeconds = 11,
            defaultSteps = 28,
            defaultSampler = "k_euler",
            defaultScheduler = "normal",
            defaultClipSkip = 2,
            suggestedMinSteps = 18,
            suggestedMaxSteps = 40,
            suggestedMinCfg = 4f,
            suggestedMaxCfg = 8f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
        ),
        HordeModel(
            name = "Mistoon Anime",
            baseline = "stable_diffusion_xl",
            workers = 4,
            queued = 0,
            etaSeconds = 12,
            defaultSteps = 28,
            defaultSampler = "k_euler",
            defaultScheduler = "normal",
            defaultClipSkip = 2,
            suggestedMinSteps = 18,
            suggestedMaxSteps = 40,
            suggestedMinCfg = 4f,
            suggestedMaxCfg = 8f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
        ),
        HordeModel(
            name = "Flux.1 Schnell",
            baseline = "Flux.1",
            workers = 7,
            queued = 0,
            etaSeconds = 5,
            defaultSteps = 6,
            defaultSampler = "k_euler",
            defaultScheduler = "simple",
            defaultClipSkip = 1,
            suggestedMinSteps = 4,
            suggestedMaxSteps = 10,
            suggestedMinCfg = 1f,
            suggestedMaxCfg = 4f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
        ),
        HordeModel(
            name = "Z-Image-Turbo",
            baseline = "Z-Image Turbo",
            workers = 5,
            queued = 0,
            etaSeconds = 5,
            defaultSteps = 6,
            defaultSampler = "k_euler",
            defaultScheduler = "simple",
            defaultClipSkip = 1,
            suggestedMinSteps = 4,
            suggestedMaxSteps = 10,
            suggestedMinCfg = 1f,
            suggestedMaxCfg = 4f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
        ),
        HordeModel(
            name = "Qwen-Image",
            baseline = "Qwen-Image",
            workers = 3,
            queued = 0,
            etaSeconds = 10,
            defaultSteps = 30,
            defaultSampler = "k_euler",
            defaultScheduler = "normal",
            defaultClipSkip = 1,
            suggestedMinSteps = 18,
            suggestedMaxSteps = 45,
            suggestedMinCfg = 3.5f,
            suggestedMaxCfg = 9.5f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
        ),
        HordeModel(
            name = "Anima-Turbo-v1.1",
            baseline = "Anima",
            workers = 2,
            queued = 0,
            etaSeconds = 6,
            defaultSteps = 6,
            defaultSampler = "k_euler",
            defaultScheduler = "normal",
            defaultClipSkip = 1,
            suggestedMinSteps = 4,
            suggestedMaxSteps = 10,
            suggestedMinCfg = 1f,
            suggestedMaxCfg = 4f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
        ),
        HordeModel(
            name = "Krea2-Turbo_fp8",
            baseline = "Krea",
            workers = 2,
            queued = 0,
            etaSeconds = 6,
            defaultSteps = 6,
            defaultSampler = "k_euler",
            defaultScheduler = "normal",
            defaultClipSkip = 1,
            suggestedMinSteps = 4,
            suggestedMaxSteps = 10,
            suggestedMinCfg = 1f,
            suggestedMaxCfg = 4f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
        ),
        HordeModel(
            name = "Moss-Image-Base",
            baseline = "MOSS-Image",
            workers = 2,
            queued = 0,
            etaSeconds = 8,
            defaultSteps = 30,
            defaultSampler = "k_euler",
            defaultScheduler = "normal",
            defaultClipSkip = 1,
            suggestedMinSteps = 18,
            suggestedMaxSteps = 45,
            suggestedMinCfg = 3.5f,
            suggestedMaxCfg = 9.5f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
        ),
        HordeModel(
            name = "OfflineAnime15",
            baseline = "SD 1.5",
            workers = 0,
            queued = 0,
            etaSeconds = 0,
            defaultSteps = 25,
            defaultSampler = "k_euler",
            defaultScheduler = "normal",
            defaultClipSkip = 2,
            suggestedMinSteps = 15,
            suggestedMaxSteps = 35,
            suggestedMinCfg = 5f,
            suggestedMaxCfg = 9f,
            suggestedWidth = 512,
            suggestedHeight = 512,
            tags = listOf("anime", "illustration"),
        ),
    )

    private fun baseSpec(
        selectedModels: List<String>,
        imageCount: Int = 1,
    ): StudioSubmissionSpec = StudioSubmissionSpec(
        prompt = "a scenic mountain village at dawn",
        negativePrompt = "blurry, lowres",
        selectedModels = selectedModels,
        dispatchMode = MultiModelDispatchMode.COMBINED,
        activeStyle = null,
        activeStyles = emptyList(),
        seed = "42",
        steps = 40,
        cfg = 9.0f,
        clipSkip = 2,
        width = 768,
        height = 512,
        sampler = "k_heun",
        scheduler = "exponential",
        nsfw = false,
        censorNsfw = true,
        imageCount = imageCount,
        loras = listOf(
            AttachedLora(
                id = "lora-1",
                modelId = 100L,
                name = "TestLora",
                versionName = "v1",
                modelVersionId = 200L,
            ),
        ),
        tis = listOf(
            AttachedTi(
                id = "ti-1",
                modelId = 300L,
                modelVersionId = 301L,
                name = "TestTi",
                versionLabel = "v1",
                injectTi = TiInjectMode.NEGPROMPT,
            ),
        ),
        hiresFix = true,
        availableModels = sampleModels,
    )

    @Test
    fun letHordeDecideOmitsModelsKeyAndKeepsParametersUnlocked() {
        val spec = baseSpec(selectedModels = listOf(PseudoModel.LET_HORDE_DECIDE.displayName))
        val chunk = StyleContractEngine.buildSubmissionChunks(spec).single()
        assertFalse(chunk.payload.containsKey("models"))

        val params = chunk.payload["params"]!!.jsonObject
        assertEquals(40, params["steps"]?.jsonPrimitive?.intOrNull)
        assertEquals("k_heun", params["sampler_name"]?.jsonPrimitive?.content)

        val planned = SubmissionQueueCoordinator.planStudioSubmission(spec)
        assertEquals("Let Horde Decide", planned.jobs.single().modelsJoined)

        val state = StudioUiState(selectedModels = listOf(PseudoModel.LET_HORDE_DECIDE.displayName))
        assertEquals(PseudoModel.LET_HORDE_DECIDE, state.activePseudoModel)
        StyleFieldLock.entries.forEach { lock ->
            assertFalse(state.isFieldLocked(lock))
        }
    }

    @Test
    fun randomModelAndBaselinePseudoModelsApplyEditableDefaultsAndMpLock() {
        val initial = StudioUiState(
            models = sampleModels,
            selectedModels = listOf("Deliberate"),
            multiModelEnabled = false,
            dispatchMode = MultiModelDispatchMode.FAN_OUT,
            seed = "999",
            hiresFix = true,
            loras = listOf(
                AttachedLora(
                    id = "lora-1",
                    modelId = 100L,
                    name = "TestLora",
                    versionName = "v1",
                    modelVersionId = 200L,
                ),
            ),
            tis = listOf(
                AttachedTi(
                    id = "ti-1",
                    modelId = 300L,
                    modelVersionId = 301L,
                    name = "TestTi",
                    versionLabel = "v1",
                    injectTi = TiInjectMode.NEGPROMPT,
                ),
            ),
        )

        val randomApplied = MainViewModel.applyPseudoModelToState(initial, PseudoModel.RANDOM_MODEL)
        assertTrue(randomApplied.multiModelEnabled)
        assertEquals(MultiModelDispatchMode.COMBINED, randomApplied.dispatchMode)
        assertEquals(
            PseudoModels.resolveGroupModels(PseudoModel.RANDOM_MODEL, sampleModels),
            randomApplied.selectedModels,
        )
        assertFalse(randomApplied.selectedModels.contains("OfflineAnime15"))
        assertTrue(randomApplied.selectedModels.none { PseudoModels.isPseudoModelName(it) })
        assertEquals(30, randomApplied.steps)
        assertEquals(1024, randomApplied.width)
        assertEquals(1024, randomApplied.height)
        assertFalse(randomApplied.targetResolutionLocked)
        assertEquals(null, randomApplied.lockedTargetMp)
        assertEquals("999", randomApplied.seed)
        assertTrue(randomApplied.hiresFix)
        assertEquals(1, randomApplied.loras.size)
        assertEquals(1, randomApplied.tis.size)
        StyleFieldLock.entries.forEach { lock ->
            assertFalse(randomApplied.isFieldLocked(lock))
        }

        val sd15Applied = MainViewModel.applyPseudoModelToState(initial, PseudoModel.SD_15)
        assertTrue(sd15Applied.multiModelEnabled)
        assertEquals(MultiModelDispatchMode.COMBINED, sd15Applied.dispatchMode)
        assertEquals(listOf("Deliberate", "MeinaMix"), sd15Applied.selectedModels)
        assertEquals(28, sd15Applied.steps)
        assertEquals(512, sd15Applied.width)
        assertEquals(512, sd15Applied.height)
        assertEquals(1, sd15Applied.clipSkip)
        assertTrue(sd15Applied.targetResolutionLocked)
        assertEquals(0.25, sd15Applied.lockedTargetMp ?: 0.0, 0.0001)
        assertEquals("k_euler", sd15Applied.sampler)
        assertEquals("normal", sd15Applied.scheduler)

        val sd2Applied = MainViewModel.applyPseudoModelToState(initial, PseudoModel.SD_2X)
        assertEquals(listOf("stable_diffusion_2.1"), sd2Applied.selectedModels)
        assertEquals(768, sd2Applied.width)
        assertEquals(768, sd2Applied.height)
        assertTrue(sd2Applied.targetResolutionLocked)
        assertEquals(0.589824, sd2Applied.lockedTargetMp ?: 0.0, 0.0001)

        val illustriousApplied = MainViewModel.applyPseudoModelToState(initial, PseudoModel.ILLUSTRIOUS)
        assertEquals(listOf("Illustrious-XL", "Hassaku XL"), illustriousApplied.selectedModels)
        assertEquals(1024, illustriousApplied.width)
        assertEquals(1024, illustriousApplied.height)
        assertEquals(2, illustriousApplied.clipSkip)
        assertTrue(illustriousApplied.targetResolutionLocked)
        assertEquals(1.0, illustriousApplied.lockedTargetMp ?: 0.0, 0.0001)

        val noobApplied = MainViewModel.applyPseudoModelToState(initial, PseudoModel.NOOBAI)
        assertEquals(listOf("Mistoon Anime"), noobApplied.selectedModels)
        assertEquals(2, noobApplied.clipSkip)
        assertTrue(noobApplied.targetResolutionLocked)
        assertEquals(1.0, noobApplied.lockedTargetMp ?: 0.0, 0.0001)
    }

    @Test
    fun baselineGroupsMatchTrueBaselinesAndBuildSubmissionChunksPreservesUserEdits() {
        assertEquals(
            listOf("Deliberate", "MeinaMix"),
            PseudoModels.resolveGroupModels(PseudoModel.SD_15, sampleModels),
        )
        assertEquals(
            listOf("stable_diffusion_2.1"),
            PseudoModels.resolveGroupModels(PseudoModel.SD_2X, sampleModels),
        )
        assertEquals(
            listOf("Juggernaut XL"),
            PseudoModels.resolveGroupModels(PseudoModel.SDXL, sampleModels),
        )
        assertEquals(
            listOf("CyberRealistic Pony"),
            PseudoModels.resolveGroupModels(PseudoModel.PONY, sampleModels),
        )
        assertEquals(
            listOf("Illustrious-XL", "Hassaku XL"),
            PseudoModels.resolveGroupModels(PseudoModel.ILLUSTRIOUS, sampleModels),
        )
        assertEquals(
            listOf("Mistoon Anime"),
            PseudoModels.resolveGroupModels(PseudoModel.NOOBAI, sampleModels),
        )

        val resolvedSdxl = MainViewModel.applyPseudoModelToState(
            StudioUiState(models = sampleModels),
            PseudoModel.SDXL,
        )
        val userCustomizedSpec = baseSpec(
            selectedModels = resolvedSdxl.selectedModels,
        )
        val chunk = StyleContractEngine.buildSubmissionChunks(userCustomizedSpec).single()
        val sentModels = chunk.payload["models"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertEquals(listOf("Juggernaut XL"), sentModels)

        val params = chunk.payload["params"]!!.jsonObject
        assertEquals(40, params["steps"]?.jsonPrimitive?.intOrNull)
        assertEquals(9.0f, params["cfg_scale"]?.jsonPrimitive?.floatOrNull)
        assertEquals(2, params["clip_skip"]?.jsonPrimitive?.intOrNull)
        assertEquals(768, params["width"]?.jsonPrimitive?.intOrNull)
        assertEquals(512, params["height"]?.jsonPrimitive?.intOrNull)
        assertEquals("k_heun", params["sampler_name"]?.jsonPrimitive?.content)
        assertEquals("exponential", params["scheduler"]?.jsonPrimitive?.content)
        assertEquals("42", params["seed"]?.jsonPrimitive?.content)
        assertTrue(params["hires_fix"]?.jsonPrimitive?.content?.toBoolean() == true)
        assertTrue(params.containsKey("loras"))
        assertTrue(params.containsKey("tis"))

        // Legacy pseudo-model aliases resolve cleanly without overwriting user params/LoRAs/TIs
        val legacyChunk = StyleContractEngine.buildSubmissionChunks(
            baseSpec(selectedModels = listOf("SDXL Anime")),
        ).single()
        assertEquals(
            listOf("Juggernaut XL"),
            legacyChunk.payload["models"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
        val legacyParams = legacyChunk.payload["params"]!!.jsonObject
        assertEquals(40, legacyParams["steps"]?.jsonPrimitive?.intOrNull)
        assertEquals(768, legacyParams["width"]?.jsonPrimitive?.intOrNull)
        assertTrue(legacyParams.containsKey("loras"))
        assertTrue(legacyParams.containsKey("tis"))
    }

    @Test
    fun buildSubmissionChunksOmitsClipSkipForModelsThatDoNotSupportClipSkip() {
        val noClipModels = listOf(
            "Flux.1 Schnell",
            "Z-Image-Turbo",
            "Qwen-Image",
            "Anima-Turbo-v1.1",
            "Krea2-Turbo_fp8",
            "Moss-Image-Base",
        )
        for (modelName in noClipModels) {
            val chunk = StyleContractEngine.buildSubmissionChunks(
                baseSpec(selectedModels = listOf(modelName)),
            ).single()
            val params = chunk.payload["params"]!!.jsonObject
            assertFalse("Expected $modelName to omit clip_skip", params.containsKey("clip_skip"))
        }

        // Mixed selection with an SDXL model keeps clip_skip enabled
        val mixedChunk = StyleContractEngine.buildSubmissionChunks(
            baseSpec(selectedModels = listOf("Flux.1 Schnell", "Juggernaut XL")),
        ).single()
        assertEquals(
            2,
            mixedChunk.payload["params"]!!.jsonObject["clip_skip"]?.jsonPrimitive?.intOrNull,
        )
    }

    @Test
    fun pseudoModelsNeverLockAnyParameterFields() {
        for (pseudo in PseudoModel.entries) {
            assertTrue(PseudoModels.toStyle(pseudo).lockedFields.isEmpty())
            val state = StudioUiState(
                models = sampleModels,
                selectedModels = listOf(pseudo.displayName),
            )
            StyleFieldLock.entries.forEach { lock ->
                assertFalse(
                    "Expected $lock to remain unlocked for ${pseudo.displayName}",
                    state.isFieldLocked(lock),
                )
            }
        }
    }

    @Test
    fun pseudoModelsAreExcludedFromDefaultStylesAndLegacyPseudoStyleIdsResolveToNone() {
        val defaultState = StudioUiState()
        assertTrue(defaultState.styles.any { it.id == "none" })
        assertTrue(defaultState.styles.none { PseudoModels.isPseudoStyle(it) })

        val legacyState = StudioUiState(
            selectedStyleId = "pseudo_sd15_realistic",
            selectedStyleIds = listOf("pseudo_sd15_realistic"),
        )
        assertEquals("none", legacyState.activeStyle?.id)
        assertEquals(listOf("none"), legacyState.activeStyles.map { it.id })
        assertEquals(null, legacyState.activePseudoModel)
    }

    @Test
    fun cleanStyleTokenOrNullFiltersBlankNoneAndOptionalPseudoTokens() {
        assertNull((null as String?).cleanStyleTokenOrNull())
        assertNull("   ".cleanStyleTokenOrNull())
        assertNull(" NoNe ".cleanStyleTokenOrNull())
        assertEquals("cyberpunk", "  cyberpunk  ".cleanStyleTokenOrNull())

        assertEquals(PseudoModel.SDXL.styleId, PseudoModel.SDXL.styleId.cleanStyleTokenOrNull())
        assertNull(PseudoModel.SDXL.styleId.cleanStyleTokenOrNull(excludePseudo = true))
        assertNull("pseudo_sd15_realistic".cleanStyleTokenOrNull(excludePseudo = true))

        assertEquals(PseudoModel.SDXL.displayName, PseudoModel.SDXL.displayName.cleanStyleTokenOrNull(excludePseudo = true))
        assertNull(PseudoModel.SDXL.displayName.cleanStyleTokenOrNull(excludePseudoNames = true))
        assertEquals("Cyberpunk City", " Cyberpunk City ".cleanStyleTokenOrNull(excludePseudo = true, excludePseudoNames = true))
    }
}
