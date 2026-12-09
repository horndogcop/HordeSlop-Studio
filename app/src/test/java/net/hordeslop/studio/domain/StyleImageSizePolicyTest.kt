package net.hordeslop.studio.domain

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import net.hordeslop.studio.data.local.CachedStyleDto
import net.hordeslop.studio.data.remote.ModelReferenceRepository
import net.hordeslop.studio.ui.StudioUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StyleImageSizePolicyTest {

    @Test
    fun dimensionLockPolicyEnumValuesAndAlphas() {
        val styleNoSize = HordeStyle(
            id = "style-no-size",
            name = "No Size",
            source = "Styles API",
            inApi = true,
        )
        val resUnset = StyleContractEngine.resolveStyleSize(
            selectedStyles = listOf(styleNoSize),
            sizeLockEnabled = false,
            manualWidth = 512,
            manualHeight = 512,
        )
        assertEquals(DimensionLockPolicy.UNSET, resUnset.widthPolicy)
        assertEquals(DimensionLockPolicy.UNSET, resUnset.heightPolicy)
        assertEquals(1.0f, resUnset.widthAlpha, 0.001f)
        assertEquals(1.0f, resUnset.heightAlpha, 0.001f)
        assertFalse(resUnset.isWidthLocked)
        assertFalse(resUnset.isHeightLocked)
        assertFalse(resUnset.isLocked)
        assertFalse(resUnset.isAnyLocked)

        val styleSoft = HordeStyle(
            id = "style-soft",
            name = "Soft Sized",
            source = "Styles API",
            inApi = true,
            width = 512,
            height = 768,
        )
        val resSoft = StyleContractEngine.resolveStyleSize(
            selectedStyles = listOf(styleSoft),
            sizeLockEnabled = false,
            manualWidth = 512,
            manualHeight = 768,
            hasManualWidthOverride = false,
            hasManualHeightOverride = false,
        )
        assertEquals(DimensionLockPolicy.SOFT_LOCKED, resSoft.widthPolicy)
        assertEquals(DimensionLockPolicy.SOFT_LOCKED, resSoft.heightPolicy)
        assertEquals(0.85f, resSoft.widthAlpha, 0.001f)
        assertEquals(0.85f, resSoft.heightAlpha, 0.001f)
        assertFalse(resSoft.isWidthLocked)
        assertFalse(resSoft.isHeightLocked)

        val styleHardW = HordeStyle(
            id = "style-hard-w",
            name = "Hard W",
            source = "Styles API",
            inApi = true,
            width = 512,
            height = 768,
            lockedFields = setOf(StyleFieldLock.WIDTH),
        )
        val resHardW = StyleContractEngine.resolveStyleSize(
            selectedStyles = listOf(styleHardW),
            sizeLockEnabled = false,
            manualWidth = 640,
            manualHeight = 896,
            hasManualWidthOverride = true,
            hasManualHeightOverride = true,
        )
        assertEquals(DimensionLockPolicy.HARD_LOCKED, resHardW.widthPolicy)
        assertEquals(DimensionLockPolicy.SOFT_LOCKED, resHardW.heightPolicy)
        assertEquals(0.75f, resHardW.widthAlpha, 0.001f)
        assertEquals(0.85f, resHardW.heightAlpha, 0.001f)
        assertTrue(resHardW.isWidthLocked)
        assertFalse(resHardW.isHeightLocked)
        assertFalse(resHardW.isLocked)
        assertTrue(resHardW.isAnyLocked)
        // Hard-locked width reverts to style width; soft-locked height keeps manual override
        assertEquals(512, resHardW.width)
        assertEquals(896, resHardW.height)
    }

    @Test
    fun independentDimensionPolicyResolution() {
        // Style providing only width
        val styleOnlyWidth = HordeStyle(
            id = "style-only-w",
            name = "Only Width",
            source = "Styles API",
            inApi = true,
            width = 768,
            height = null,
        )
        val resOnlyW = StyleContractEngine.resolveStyleSize(
            selectedStyles = listOf(styleOnlyWidth),
            sizeLockEnabled = false,
            manualWidth = 512,
            manualHeight = 640,
            hasManualWidthOverride = false,
            hasManualHeightOverride = false,
        )
        assertEquals(DimensionLockPolicy.SOFT_LOCKED, resOnlyW.widthPolicy)
        assertEquals(DimensionLockPolicy.UNSET, resOnlyW.heightPolicy)
        assertEquals(768, resOnlyW.width)
        assertEquals(640, resOnlyW.height)
        assertTrue(resOnlyW.hasStyleWidth)
        assertFalse(resOnlyW.hasStyleHeight)

        // Style providing only height
        val styleOnlyHeight = HordeStyle(
            id = "style-only-h",
            name = "Only Height",
            source = "Styles API",
            inApi = true,
            width = null,
            height = 1024,
        )
        val resOnlyH = StyleContractEngine.resolveStyleSize(
            selectedStyles = listOf(styleOnlyHeight),
            sizeLockEnabled = false,
            manualWidth = 512,
            manualHeight = 640,
            hasManualWidthOverride = false,
            hasManualHeightOverride = false,
        )
        assertEquals(DimensionLockPolicy.UNSET, resOnlyH.widthPolicy)
        assertEquals(DimensionLockPolicy.SOFT_LOCKED, resOnlyH.heightPolicy)
        assertEquals(512, resOnlyH.width)
        assertEquals(1024, resOnlyH.height)

        // Lock setting only hard-locks dimensions actually provided by the style
        val resOnlyWWithSetting = StyleContractEngine.resolveStyleSize(
            selectedStyles = listOf(styleOnlyWidth),
            sizeLockEnabled = true,
            manualWidth = 512,
            manualHeight = 640,
            hasManualWidthOverride = false,
            hasManualHeightOverride = false,
        )
        assertEquals(DimensionLockPolicy.HARD_LOCKED, resOnlyWWithSetting.widthPolicy)
        assertEquals(DimensionLockPolicy.UNSET, resOnlyWWithSetting.heightPolicy)
        assertTrue(resOnlyWWithSetting.isWidthLocked)
        assertFalse(resOnlyWWithSetting.isHeightLocked)
        assertFalse(resOnlyWWithSetting.isLocked)
        assertTrue(resOnlyWWithSetting.isAnyLocked)

        // Legacy SIZE lock field locks both width and height
        @Suppress("DEPRECATION")
        val styleLegacySizeLock = HordeStyle(
            id = "legacy-size",
            name = "Legacy Size",
            source = "Styles API",
            inApi = true,
            width = 512,
            height = 512,
            lockedFields = setOf(StyleFieldLock.SIZE),
        )
        val resLegacy = StyleContractEngine.resolveStyleSize(
            selectedStyles = listOf(styleLegacySizeLock),
            sizeLockEnabled = false,
            manualWidth = 640,
            manualHeight = 640,
            hasManualWidthOverride = true,
            hasManualHeightOverride = true,
        )
        assertEquals(DimensionLockPolicy.HARD_LOCKED, resLegacy.widthPolicy)
        assertEquals(DimensionLockPolicy.HARD_LOCKED, resLegacy.heightPolicy)
        assertTrue(resLegacy.isWidthLocked)
        assertTrue(resLegacy.isHeightLocked)
        assertTrue(resLegacy.isLocked)
    }

    @Test
    fun singleAxisPreservationMath() {
        // computeHeightForLockedWidthAndRatio
        assertEquals(512, SizeMathEngine.computeHeightForLockedWidthAndRatio(512, 1, 1))
        assertEquals(768, SizeMathEngine.computeHeightForLockedWidthAndRatio(512, 2, 3))
        assertEquals(640, SizeMathEngine.computeHeightForLockedWidthAndRatio(512, 4, 5))

        // computeWidthForLockedHeightAndRatio
        assertEquals(768, SizeMathEngine.computeWidthForLockedHeightAndRatio(768, 1, 1))
        assertEquals(512, SizeMathEngine.computeWidthForLockedHeightAndRatio(768, 2, 3))
        assertEquals(1024, SizeMathEngine.computeWidthForLockedHeightAndRatio(512, 2, 1))

        // computeHeightForLockedWidthAndMp (megapixels target)
        // 1024w with 1.0 MP target: 1_000_000 / 1024 = 976.56 -> snapTo64(976.56) = 960 or 1024
        val hFromMp = SizeMathEngine.computeHeightForLockedWidthAndMp(1024, 1.0)
        assertEquals(0, hFromMp % 64)
        assertTrue(hFromMp in 896..1024)

        // computeWidthForLockedHeightAndMp
        val wFromMp = SizeMathEngine.computeWidthForLockedHeightAndMp(1024, 1.0)
        assertEquals(0, wFromMp % 64)
        assertTrue(wFromMp in 896..1024)
    }

    @Test
    fun independentManualOverridesPreservation() {
        val style = HordeStyle(
            id = "soft-style",
            name = "Soft Style",
            source = "Styles API",
            inApi = true,
            width = 512,
            height = 768,
        )

        // Override only width
        val resWOnly = StyleContractEngine.resolveStyleSize(
            selectedStyles = listOf(style),
            sizeLockEnabled = false,
            manualWidth = 640,
            manualHeight = 9999, // Should NOT be used since hasManualHeightOverride is false
            hasManualWidthOverride = true,
            hasManualHeightOverride = false,
        )
        assertEquals(640, resWOnly.width)
        assertEquals(768, resWOnly.height)
        assertTrue(resWOnly.isWidthManualOverride)
        assertFalse(resWOnly.isHeightManualOverride)
        assertTrue(resWOnly.differsFromStyleWidth)
        assertFalse(resWOnly.differsFromStyleHeight)

        // Override only height
        val resHOnly = StyleContractEngine.resolveStyleSize(
            selectedStyles = listOf(style),
            sizeLockEnabled = false,
            manualWidth = 9999, // Should NOT be used since hasManualWidthOverride is false
            manualHeight = 896,
            hasManualWidthOverride = false,
            hasManualHeightOverride = true,
        )
        assertEquals(512, resHOnly.width)
        assertEquals(896, resHOnly.height)
        assertFalse(resHOnly.isWidthManualOverride)
        assertTrue(resHOnly.isHeightManualOverride)
        assertFalse(resHOnly.differsFromStyleWidth)
        assertTrue(resHOnly.differsFromStyleHeight)
    }

    @Test
    fun switchingStylesPreservesUnlockedOrUnspecifiedDimensions() {
        val styleWithDimensions = HordeStyle(
            id = "s-full",
            name = "Full Sized",
            source = "Styles API",
            width = 512,
            height = 768,
        )
        val styleOnlyWidth = HordeStyle(
            id = "s-only-w",
            name = "Only Width",
            source = "Styles API",
            width = 1024,
            height = null,
        )

        val stateFull = StudioUiState(
            styles = listOf(styleWithDimensions, styleOnlyWidth),
            selectedStyleId = "s-full",
            selectedStyleIds = listOf("s-full"),
            manualWidth = 512,
            manualHeight = 768,
            hasManualWidthOverride = false,
            hasManualHeightOverride = false,
        ).withResolvedStyleSize()

        assertEquals(512, stateFull.width)
        assertEquals(768, stateFull.height)

        // Switch to style that only specifies width: height from previous state is retained
        val stateSwitched = stateFull.copy(
            selectedStyleId = "s-only-w",
            selectedStyleIds = listOf("s-only-w"),
            hasManualWidthOverride = false,
            hasManualHeightOverride = false,
        ).withResolvedStyleSize(previousState = stateFull)

        assertEquals(1024, stateSwitched.width)
        assertEquals(768, stateSwitched.height)
    }

    @Test
    fun submissionPayloadFiltersDimensionsIndependently() {
        val styleLockedW = HordeStyle(
            id = "api-locked-w",
            name = "Locked Width Only",
            source = "Styles API",
            inApi = true,
            width = 512,
            height = 768,
            lockedFields = setOf(StyleFieldLock.WIDTH),
        )

        val specUnlockedH = StudioSubmissionSpec(
            prompt = "cat",
            negativePrompt = "",
            selectedModels = listOf("Deliberate"),
            dispatchMode = MultiModelDispatchMode.COMBINED,
            activeStyle = styleLockedW,
            activeStyles = listOf(styleLockedW),
            seed = "",
            steps = 25,
            cfg = 7f,
            clipSkip = 1,
            width = 512,
            height = 896, // Modified from 768
            sampler = "k_euler",
            scheduler = "normal",
            nsfw = false,
            censorNsfw = true,
            imageCount = 1,
            loras = emptyList(),
            tis = emptyList(),
            sizeLockEnabled = false,
            hasManualWidthOverride = false,
            hasManualHeightOverride = true,
        )

        val chunkUnlockedH = StyleContractEngine.buildSubmissionChunks(specUnlockedH).single()
        val paramsUnlockedH = chunkUnlockedH.payload["params"]!!.jsonObject
        // Width is locked and matches API style -> omit from payload params
        assertFalse(paramsUnlockedH.containsKey("width"))
        // Height was modified by user -> must be included in payload params
        assertEquals("896", paramsUnlockedH["height"]?.jsonPrimitive?.content)

        // Opposite case: Height locked, width modified
        val styleLockedH = HordeStyle(
            id = "api-locked-h",
            name = "Locked Height Only",
            source = "Styles API",
            inApi = true,
            width = 512,
            height = 768,
            lockedFields = setOf(StyleFieldLock.HEIGHT),
        )
        val specUnlockedW = specUnlockedH.copy(
            activeStyle = styleLockedH,
            activeStyles = listOf(styleLockedH),
            width = 640, // Modified
            height = 768, // Matches locked style height
            hasManualWidthOverride = true,
            hasManualHeightOverride = false,
        )
        val chunkUnlockedW = StyleContractEngine.buildSubmissionChunks(specUnlockedW).single()
        val paramsUnlockedW = chunkUnlockedW.payload["params"]!!.jsonObject
        assertEquals("640", paramsUnlockedW["width"]?.jsonPrimitive?.content)
        assertFalse(paramsUnlockedW.containsKey("height"))

        // Repo styles are client-expanded and must always include both width and height
        val repoStyle = styleLockedW.copy(
            id = "repo-style",
            inApi = false,
            source = "Styles Repo",
        )
        val specRepo = specUnlockedH.copy(
            activeStyle = repoStyle,
            activeStyles = listOf(repoStyle),
        )
        val chunkRepo = StyleContractEngine.buildSubmissionChunks(specRepo).single()
        val paramsRepo = chunkRepo.payload["params"]!!.jsonObject
        assertTrue(paramsRepo.containsKey("width"))
        assertTrue(paramsRepo.containsKey("height"))
    }

    @Test
    fun cachedStyleDeserializationPreservesLocks() {
        val dtoWithLegacySize = CachedStyleDto(
            id = "cached-legacy",
            name = "Cached Legacy",
            source = "Styles API",
            width = 512,
            height = 768,
            lockedFields = listOf("SIZE"),
            inApi = true,
        )
        val restored = dtoWithLegacySize.toHordeStyle()
        assertTrue(StyleFieldLock.WIDTH in restored.lockedFields)
        assertTrue(StyleFieldLock.HEIGHT in restored.lockedFields)
        @Suppress("DEPRECATION")
        assertTrue(StyleFieldLock.SIZE in restored.lockedFields)

        val dtoWithExplicitWidth = CachedStyleDto(
            id = "cached-w",
            name = "Cached W",
            source = "Styles API",
            width = 512,
            height = 768,
            lockedFields = listOf("WIDTH"),
            inApi = true,
        )
        val restoredW = dtoWithExplicitWidth.toHordeStyle()
        assertTrue(StyleFieldLock.WIDTH in restoredW.lockedFields)
        assertFalse(StyleFieldLock.HEIGHT in restoredW.lockedFields)

        // ModelReferenceRepository.resolveLockedFields: listed override with only height overridable locks width
        val policyHeightOverridable = buildJsonObject {
            put("override", "listed")
            put("overridable", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("height")) })
        }
        val resolvedLocks = ModelReferenceRepository.resolveLockedFields(
            parameterPolicy = policyHeightOverridable,
            hasModels = false,
            hasWidth = true,
            hasHeight = true,
        )
        assertTrue(StyleFieldLock.WIDTH in resolvedLocks)
        assertFalse(StyleFieldLock.HEIGHT in resolvedLocks)
        @Suppress("DEPRECATION")
        assertFalse(StyleFieldLock.SIZE in resolvedLocks)

        // Listed override with width-only dimensions on style locks only width
        val policyEmptyOverridable = buildJsonObject {
            put("override", "listed")
            put("overridable", buildJsonArray {})
        }
        val resolvedWidthOnlyLocks = ModelReferenceRepository.resolveLockedFields(
            parameterPolicy = policyEmptyOverridable,
            hasModels = false,
            hasWidth = true,
            hasHeight = false,
        )
        assertTrue(StyleFieldLock.WIDTH in resolvedWidthOnlyLocks)
        assertFalse(StyleFieldLock.HEIGHT in resolvedWidthOnlyLocks)
        @Suppress("DEPRECATION")
        assertFalse(StyleFieldLock.SIZE in resolvedWidthOnlyLocks)
    }

    @Test
    fun studioUiStatePerDimensionLockedStatus() {
        val styleOnlyWidthLocked = HordeStyle(
            id = "w-locked",
            name = "W Locked",
            source = "Styles API",
            width = 512,
            height = 768,
            lockedFields = setOf(StyleFieldLock.WIDTH),
        )
        val state = StudioUiState(
            styles = listOf(styleOnlyWidthLocked),
            selectedStyleId = "w-locked",
            selectedStyleIds = listOf("w-locked"),
            manualWidth = 512,
            manualHeight = 768,
        ).withResolvedStyleSize()

        assertTrue(state.isFieldLocked(StyleFieldLock.WIDTH))
        assertFalse(state.isFieldLocked(StyleFieldLock.HEIGHT))
        assertFalse(state.isFieldLocked(StyleFieldLock.SIZE))

        val res = state.resolveSize()
        assertTrue(res.isWidthLocked)
        assertFalse(res.isHeightLocked)
        assertTrue(res.isAnyLocked)
        assertFalse(res.isLocked)
    }
}
