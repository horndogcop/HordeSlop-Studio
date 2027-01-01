package net.hordeslop.studio.domain

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import net.hordeslop.studio.data.remote.HordeStyleDto
import net.hordeslop.studio.data.remote.ModelReferenceRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelStyleBrowserTest {

    private fun image(
        id: String,
        model: String,
        styleId: String? = null,
        styleName: String? = null,
        prompt: String = "portrait",
        isFavorite: Boolean = false,
        apiNsfw: Boolean = false,
        createdAtMillis: Long = 1000L,
    ): SavedImage = SavedImage(
        id = id,
        requestId = "req-$id",
        generationId = "gen-$id",
        fileUri = "content://media/$id.webp",
        prompt = prompt,
        negativePrompt = "",
        model = model,
        seed = "42",
        steps = 25,
        cfg = 7.0f,
        clipSkip = 1,
        sampler = "k_euler",
        scheduler = "normal",
        width = 1024,
        height = 1024,
        destinationLabel = "Downloads",
        isFavorite = isFavorite,
        partialFromCancel = false,
        requestJson = "{}",
        statusMetadataJson = "{}",
        createdAtMillis = createdAtMillis,
        styleId = styleId,
        styleName = styleName,
        apiNsfw = apiNsfw,
    )

    private val apiStyle = HordeStyle(
        id = "cinematic_api_1",
        name = "Cinematic Realism",
        source = "Styles API",
        creator = "artist123",
        model = "Juggernaut XL",
        categories = listOf("Photorealistic"),
        inApi = true,
        inRepo = false,
    )

    private val repoStyleSameName = HordeStyle(
        id = "repo_cinematic_1",
        name = "Cinematic Realism",
        source = "Styles repo",
        categories = listOf("Cinematic"),
        inApi = false,
        inRepo = true,
    )

    private val dualStyle = HordeStyle(
        id = "dual_1",
        name = "Dual Noir",
        source = "Styles API",
        creator = "noirMaker",
        categories = listOf("Noir"),
        inApi = true,
        inRepo = true,
    )

    private val modelExact = HordeModel(
        name = "Cinematic Realism",
        baseline = "Standard SDXL",
        workers = 10,
        tags = listOf("photo"),
    )

    private val modelSub = HordeModel(
        name = "Cinematic Realism Turbo",
        baseline = "Standard SDXL",
        workers = 5,
    )

    @Test
    fun typedIdentitiesPreventDisplayNameCollisionsAcrossSources() {
        val entries = ModelStyleBrowserEngine.buildCatalogEntries(
            models = listOf(modelExact),
            styles = listOf(apiStyle, repoStyleSameName),
            includeRawPrompt = false,
            includePseudo = true,
        )
        val keys = entries.map { it.identity.stableKey }
        assertEquals("Expected all identity keys to be unique", keys.size, keys.toSet().size)
        assertTrue("style:api:cinematic_api_1" in keys)
        assertTrue("style:repo:repo_cinematic_1" in keys)
        assertTrue("model:cinematic realism" in keys)
    }

    @Test
    fun formatStyleSourceLabelFollowsExactIssue71Spec() {
        assertEquals("API — Cinematic Realism (artist123)", ModelStyleBrowserEngine.formatStyleSourceLabel(apiStyle))
        assertEquals("Repo", ModelStyleBrowserEngine.formatStyleSourceLabel(repoStyleSameName))
        assertEquals(
            "API — Cinematic Realism",
            ModelStyleBrowserEngine.formatStyleSourceLabel(apiStyle.copy(creator = null)),
        )
        assertEquals(
            "API — Dual Noir (noirMaker) · Repo",
            ModelStyleBrowserEngine.formatStyleSourceLabel(dualStyle),
        )
    }

    @Test
    fun deterministicRankingPrefersExactStyleThenExactModelThenSubstring() {
        val styleSub = HordeStyle(
            id = "sub_style",
            name = "Cinematic Realism Pro",
            source = "Styles repo",
            inRepo = true,
        )
        val entries = ModelStyleBrowserEngine.buildCatalogEntries(
            models = listOf(modelSub, modelExact),
            styles = listOf(styleSub, repoStyleSameName, apiStyle),
            includeRawPrompt = false,
            includePseudo = false,
        )
        val ranked = ModelStyleBrowserEngine.filterAndRankEntries(
            entries = entries,
            query = "Cinematic Realism",
        )
        val tiers = ranked.map { ModelStyleBrowserEngine.matchRankTier(it, "Cinematic Realism") }
        assertEquals(listOf(0, 0, 1, 2, 2), tiers)
        assertTrue(ranked[0] is BrowserEntry.StyleEntry)
        assertTrue(ranked[1] is BrowserEntry.StyleEntry)
        assertTrue(ranked[2] is BrowserEntry.ModelEntry)
        assertEquals("Cinematic Realism", ranked[2].displayName)
    }

    @Test
    fun sourceFiltersTreatNoneAsAllAndHonorEverySourceCombination() {
        val entries = ModelStyleBrowserEngine.buildCatalogEntries(
            models = listOf(modelExact),
            styles = listOf(apiStyle, repoStyleSameName, dualStyle),
            includeRawPrompt = false,
            includePseudo = true,
        )
        val allNone = ModelStyleBrowserEngine.filterAndRankEntries(entries, query = "", selectedSources = emptySet())
        val allExplicit = ModelStyleBrowserEngine.filterAndRankEntries(
            entries,
            query = "",
            selectedSources = BrowserSourceType.entries.toSet(),
        )
        assertEquals(allExplicit.map { it.identity.stableKey }, allNone.map { it.identity.stableKey })

        val allSources = BrowserSourceType.entries
        val totalCombinations = 1 shl allSources.size
        assertEquals(16, totalCombinations)
        for (mask in 0 until totalCombinations) {
            val subset = buildSet {
                allSources.forEachIndexed { bit, source ->
                    if ((mask and (1 shl bit)) != 0) add(source)
                }
            }
            val effectiveSubset = if (subset.isEmpty()) allSources.toSet() else subset
            val expectedKeys = entries
                .filter { entry -> entry.sourceTypes.any { it in effectiveSubset } }
                .map { it.identity.stableKey }
            val actualKeys = ModelStyleBrowserEngine.filterAndRankEntries(
                entries = entries,
                query = "",
                selectedSources = subset,
            ).map { it.identity.stableKey }
            assertEquals("Mismatch for source subset $subset", expectedKeys, actualKeys)
        }

        // MODEL_OVERRIDE host ignores style sources and only yields model/pseudo entries.
        val overrideFiltered = ModelStyleBrowserEngine.filterAndRankEntries(
            entries = entries,
            query = "",
            selectedSources = emptySet(),
            hostContext = BrowserHostContext.MODEL_OVERRIDE,
        )
        assertTrue(overrideFiltered.none { it is BrowserEntry.StyleEntry })
        assertTrue(overrideFiltered.any { it is BrowserEntry.ModelEntry })
    }

    @Test
    fun emptyWhitespaceAndCaseQueriesRespectCategoryAndExactMatchRanking() {
        val styleSub = HordeStyle(
            id = "sub_style",
            name = "Cinematic Realism Pro",
            source = "Styles repo",
            categories = listOf("Photorealistic"),
            inRepo = true,
        )
        val entries = ModelStyleBrowserEngine.buildCatalogEntries(
            models = listOf(modelSub, modelExact),
            styles = listOf(styleSub, repoStyleSameName, apiStyle),
            includeRawPrompt = false,
            includePseudo = true,
        )
        val blankResults = ModelStyleBrowserEngine.filterAndRankEntries(entries, query = "")
        val whitespaceResults = ModelStyleBrowserEngine.filterAndRankEntries(entries, query = "   \t  ")
        assertEquals(blankResults.map { it.identity.stableKey }, whitespaceResults.map { it.identity.stableKey })

        val mixedCaseRanked = ModelStyleBrowserEngine.filterAndRankEntries(
            entries = entries,
            query = "  cInEmAtIc rEaLiSm  ",
        )
        val tiers = mixedCaseRanked.map { ModelStyleBrowserEngine.matchRankTier(it, "Cinematic Realism") }
        assertEquals(listOf(0, 0, 1, 2, 2), tiers)

        // Category + source filters compose cleanly with exact-name ranking
        val photoRanked = ModelStyleBrowserEngine.filterAndRankEntries(
            entries = entries,
            query = "  CINEMATIC REALISM ",
            selectedCategory = "Photorealistic",
        )
        assertEquals(listOf(apiStyle.id, styleSub.id), photoRanked.map { (it as BrowserEntry.StyleEntry).style.id })
    }

    @Test
    fun conditionalMultiSelectMatchesActiveResultFamilyOnlyInImageGenPicker() {
        assertEquals(
            MultiSelectMode.MULTI_MODEL,
            ModelStyleBrowserEngine.multiSelectModeFor(BrowserResultFamily.MODELS, BrowserHostContext.IMAGE_GEN_PICKER),
        )
        assertEquals(
            MultiSelectMode.MULTI_STYLE,
            ModelStyleBrowserEngine.multiSelectModeFor(BrowserResultFamily.STYLES, BrowserHostContext.IMAGE_GEN_PICKER),
        )
        assertEquals(
            MultiSelectMode.NONE,
            ModelStyleBrowserEngine.multiSelectModeFor(BrowserResultFamily.MIXED, BrowserHostContext.IMAGE_GEN_PICKER),
        )
        assertEquals(
            MultiSelectMode.NONE,
            ModelStyleBrowserEngine.multiSelectModeFor(BrowserResultFamily.MODELS, BrowserHostContext.FULL_PAGE),
        )
        assertEquals(
            MultiSelectMode.NONE,
            ModelStyleBrowserEngine.multiSelectModeFor(BrowserResultFamily.STYLES, BrowserHostContext.FULL_PAGE),
        )
        assertEquals(
            MultiSelectMode.NONE,
            ModelStyleBrowserEngine.multiSelectModeFor(BrowserResultFamily.MODELS, BrowserHostContext.MODEL_OVERRIDE),
        )
    }

    @Test
    fun modelOverrideCompatibilityAllowsRepoAndUnlockedApiButBlocksFixedOrUnsupportedApi() {
        assertEquals(
            ModelOverrideCompatibility.ALLOWED,
            ModelStyleBrowserEngine.styleModelOverrideCompatibility(repoStyleSameName),
        )
        assertEquals(
            ModelOverrideCompatibility.ALLOWED,
            ModelStyleBrowserEngine.styleModelOverrideCompatibility(null),
        )
        assertEquals(
            ModelOverrideCompatibility.LOCKED_BY_API_STYLE,
            ModelStyleBrowserEngine.styleModelOverrideCompatibility(
                apiStyle.copy(lockedFields = setOf(StyleFieldLock.MODEL)),
            ),
        )
        assertEquals(
            ModelOverrideCompatibility.UNSUPPORTED_API_STYLE,
            ModelStyleBrowserEngine.styleModelOverrideCompatibility(
                apiStyle.copy(inRepo = false, lockedFields = emptySet(), model = "Juggernaut XL"),
            ),
        )
        assertEquals(
            ModelOverrideCompatibility.ALLOWED,
            ModelStyleBrowserEngine.styleModelOverrideCompatibility(
                apiStyle.copy(inRepo = false, lockedFields = setOf(StyleFieldLock.STEPS), model = "Juggernaut XL"),
            ),
        )
        assertEquals(
            ModelOverrideCompatibility.ALLOWED,
            ModelStyleBrowserEngine.styleModelOverrideCompatibility(dualStyle),
        )
    }

    @Test
    fun galleryIdentityFilteringUsesActualResultModelAndExactSourceScopedStyleId() {
        val imgModelA = image(
            id = "a",
            model = "Juggernaut XL",
            styleId = "cinematic_api_1",
            styleName = "Cinematic Realism",
            prompt = "Let Horde Decide",
        )
        val imgModelB = image(
            id = "b",
            model = "Deliberate",
            styleId = "repo_cinematic_1",
            styleName = "Cinematic Realism",
            prompt = "Juggernaut XL artist123 cinematic_api_1",
        )
        val imgNoStyle = image(
            id = "c",
            model = "Deliberate",
            styleId = null,
            styleName = "Cinematic Realism",
        )
        val all = listOf(imgModelA, imgModelB, imgNoStyle)

        val pendingRandomJob = HordeJob(
            id = "job1",
            requestId = "srv1",
            prompt = "portrait",
            negativePrompt = "",
            models = listOf("Juggernaut XL", "Deliberate"),
            status = JobStatus.QUEUED,
            waitTimeSeconds = 10,
            queuePosition = 1,
            finished = 0,
            processing = 0,
            total = 1,
            submittedPayloadJson = "{}",
            createdAtMillis = 2000L,
        )

        val modelFilter = GalleryIdentityFilter.forModel("Juggernaut XL")
        val filteredByModel = GalleryPaginationEngine.filterCompleted(
            images = all,
            searchQuery = "",
            favoritesOnly = false,
            filterState = GalleryFilterState(),
            identityFilter = modelFilter,
        )
        assertEquals(listOf("a"), filteredByModel.map { it.id })
        // Pending/random jobs must not masquerade as actual producing model results
        assertTrue(
            GalleryPaginationEngine.filterJobs(
                jobs = listOf(pendingRandomJob),
                searchQuery = "",
                favoritesOnly = false,
                filterState = GalleryFilterState(),
                identityFilter = modelFilter,
            ).isEmpty(),
        )

        val styleFilter = GalleryIdentityFilter.forStyle(apiStyle)
        val filteredByStyle = GalleryPaginationEngine.filterCompleted(
            images = all,
            searchQuery = "",
            favoritesOnly = false,
            filterState = GalleryFilterState(),
            identityFilter = styleFilter,
        )
        // Must NOT match imgModelB (different repo ID with same name & prompt substring) or imgNoStyle
        assertEquals(listOf("a"), filteredByStyle.map { it.id })

        // Clear and replace preserve compatible gallery filters
        val prefs = GalleryFilterPreferences(
            searchQuery = "portrait",
            favoritesOnly = true,
            nsfwDisplayModeKey = GalleryNsfwDisplayMode.BLUR.storageKey,
        ).withModelIdentityFilter("Juggernaut XL")
        assertTrue(prefs.hasIdentityFilter)
        val replaced = prefs.withStyleIdentityFilter(repoStyleSameName)
        assertEquals("portrait", replaced.searchQuery)
        assertTrue(replaced.favoritesOnly)
        assertEquals(GalleryNsfwDisplayMode.BLUR, replaced.nsfwDisplayModeOverride)
        assertEquals(GalleryIdentityFilter.forStyle(repoStyleSameName), replaced.identityFilter)
        val cleared = replaced.clearIdentityFilter()
        assertNull(cleared.identityFilter)
        assertTrue(cleared.favoritesOnly)
        assertEquals("portrait", cleared.searchQuery)
    }

    @Test
    fun filterPreferencesJsonDecodeIsBackwardCompatibleWithLegacyPayloads() {
        val json = Json { ignoreUnknownKeys = true }
        val legacyGallery = json.decodeFromString<GalleryFilterPreferences>(
            """{"searchQuery":"cat","favoritesOnly":true,"nsfwDisplayModeKey":"blur"}""",
        )
        assertEquals("cat", legacyGallery.searchQuery)
        assertTrue(legacyGallery.favoritesOnly)
        assertNull(legacyGallery.identityFilter)

        val roundTrip = json.decodeFromString<GalleryFilterPreferences>(
            json.encodeToString(legacyGallery.withStyleIdentityFilter(apiStyle)),
        )
        assertEquals(GalleryIdentityFilter.forStyle(apiStyle), roundTrip.identityFilter)

        val legacyModels = json.decodeFromString<ModelsPickerFilterState>(
            """{"query":"flux","filterPseudo":false,"selectedCategory":"All","twoColumns":true}""",
        )
        assertEquals(BrowserPresentation.COMPACT, legacyModels.effectivePresentation())
        assertEquals(2, legacyModels.effectiveColumns())
        assertFalse(legacyModels.resetFilters().presentationKey != legacyModels.presentationKey)
    }

    @Test
    fun pickerFilterRankingPutsExactNameMatchesBeforeSubstrings() {
        val exactStyle = repoStyleSameName.copy(id = "exact_repo", name = "Noir")
        val prefixStyle = apiStyle.copy(id = "sub_api", name = "Noir Cinema")
        val stylesFilter = StylesPickerFilterState(query = "  noir ")
        val rankedStyles = stylesFilter.filterStyles(listOf(prefixStyle, exactStyle))
        assertEquals(listOf("exact_repo", "sub_api"), rankedStyles.map { it.id })

        val subModel = modelSub.copy(name = "Flux Noir Pro")
        val exactModel = modelExact.copy(name = "Noir")
        val modelsFilter = ModelsPickerFilterState(query = " NOIR ")
        val rankedModels = modelsFilter.filterModels(listOf(subModel, exactModel))
        assertEquals(listOf("Noir", "Flux Noir Pro"), rankedModels.map { it.name })
    }

    @Test
    fun apiStyleParameterPolicyGovernsModelOverrideCompatibility() {
        val json = Json { ignoreUnknownKeys = true }
        val allowAllPolicy = json.parseToJsonElement("""{"override":"all"}""").jsonObject
        val allowModelsListed = json.parseToJsonElement(
            """{"override":"listed","overridable":["models","steps"]}""",
        ).jsonObject
        val lockModelsListed = json.parseToJsonElement(
            """{"override":"listed","overridable":["steps"]}""",
        ).jsonObject
        val denyAllPolicy = json.parseToJsonElement("""{"override":"none"}""").jsonObject

        val allowAllStyle = ModelReferenceRepository.mapApiStyle(
            HordeStyleDto(id = "s-all", name = "OpenStyle", models = listOf("Deliberate"), parameterPolicy = allowAllPolicy),
        )
        val allowListedStyle = ModelReferenceRepository.mapApiStyle(
            HordeStyleDto(id = "s-listed", name = "ListedOpen", models = listOf("Deliberate"), parameterPolicy = allowModelsListed),
        )
        val lockedListedStyle = ModelReferenceRepository.mapApiStyle(
            HordeStyleDto(id = "s-locked", name = "LockedListed", models = listOf("Deliberate"), parameterPolicy = lockModelsListed),
        )
        val denyAllStyle = ModelReferenceRepository.mapApiStyle(
            HordeStyleDto(id = "s-none", name = "LockedNone", models = listOf("Deliberate"), parameterPolicy = denyAllPolicy),
        )
        val noPolicyPinnedStyle = ModelReferenceRepository.mapApiStyle(
            HordeStyleDto(id = "s-null", name = "NoPolicyPinned", models = listOf("Deliberate"), parameterPolicy = null),
        )

        assertEquals(ModelOverrideCompatibility.ALLOWED, ModelStyleBrowserEngine.styleModelOverrideCompatibility(allowAllStyle))
        assertEquals(ModelOverrideCompatibility.ALLOWED, ModelStyleBrowserEngine.styleModelOverrideCompatibility(allowListedStyle))
        assertEquals(ModelOverrideCompatibility.LOCKED_BY_API_STYLE, ModelStyleBrowserEngine.styleModelOverrideCompatibility(lockedListedStyle))
        assertEquals(ModelOverrideCompatibility.UNSUPPORTED_API_STYLE, ModelStyleBrowserEngine.styleModelOverrideCompatibility(denyAllStyle))
        assertEquals(ModelOverrideCompatibility.UNSUPPORTED_API_STYLE, ModelStyleBrowserEngine.styleModelOverrideCompatibility(noPolicyPinnedStyle))
    }

    @Test
    fun galleryIdentityFilteringHandlesMultiModelRandomRequestsAndSourcePrefixedStyleIds() {
        val multiRequestedProducingB = image(
            id = "multi-b",
            model = "Deliberate",
            styleId = "api:shared-id",
            styleName = "SharedStyle",
        ).copy(requestJson = """{"models":["Juggernaut XL","Deliberate"]}""")
        val randomRequestedProducingA = image(
            id = "rand-a",
            model = "Juggernaut XL",
            styleId = "repo:shared-id",
            styleName = "SharedStyle",
        ).copy(requestJson = """{"prompt":"portrait"}""")

        val byModelA = GalleryPaginationEngine.filterCompleted(
            images = listOf(multiRequestedProducingB, randomRequestedProducingA),
            searchQuery = "",
            favoritesOnly = false,
            filterState = GalleryFilterState(),
            identityFilter = GalleryIdentityFilter.forModel("Juggernaut XL"),
        )
        assertEquals(listOf("rand-a"), byModelA.map { it.id })

        val apiSharedStyle = apiStyle.copy(id = "shared-id", name = "SharedStyle")
        val repoSharedStyle = repoStyleSameName.copy(id = "shared-id", name = "SharedStyle")
        val byApiShared = GalleryPaginationEngine.filterCompleted(
            images = listOf(multiRequestedProducingB, randomRequestedProducingA),
            searchQuery = "",
            favoritesOnly = false,
            filterState = GalleryFilterState(),
            identityFilter = GalleryIdentityFilter.forStyle(apiSharedStyle),
        )
        assertEquals(listOf("multi-b"), byApiShared.map { it.id })

        val byRepoShared = GalleryPaginationEngine.filterCompleted(
            images = listOf(multiRequestedProducingB, randomRequestedProducingA),
            searchQuery = "",
            favoritesOnly = false,
            filterState = GalleryFilterState(),
            identityFilter = GalleryIdentityFilter.forStyle(repoSharedStyle),
        )
        assertEquals(listOf("rand-a"), byRepoShared.map { it.id })
    }
}
