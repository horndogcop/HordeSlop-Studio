package net.hordeslop.studio.ui.screens

import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.AppContainer
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.SavedImageEntity
import net.hordeslop.studio.domain.GalleryFilterPreferences
import net.hordeslop.studio.domain.GalleryFilterState
import net.hordeslop.studio.domain.GalleryNsfwDisplayMode
import net.hordeslop.studio.domain.GalleryStatusCategory
import net.hordeslop.studio.domain.HordeJob
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h1280dp-mdpi")
class GalleryFilterPersistenceTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private lateinit var app: HordecraftApp

    @Before
    fun setUp() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        app.container.settingsStore.setGalleryFilter(GalleryFilterPreferences())
        app.container.settingsStore.setGalleryNsfwDisplayMode(GalleryNsfwDisplayMode.BLUR)
        app.container.updateGalleryFilter { GalleryFilterPreferences() }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private suspend fun awaitCondition(timeoutMs: Long = 3_000L, predicate: suspend () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            delay(20L)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Condition was not met within ${timeoutMs}ms", predicate())
    }

    private fun sampleEntity(
        id: String,
        prompt: String,
        requestId: String = "req-$id",
        isFavorite: Boolean = false,
        apiNsfw: Boolean = false,
        createdAtMillis: Long = 1_000L,
    ): SavedImageEntity = SavedImageEntity(
        id = id,
        requestId = requestId,
        generationId = "gen-$id",
        fileUri = "",
        prompt = prompt,
        negativePrompt = "",
        model = "Juggernaut XL",
        seed = "12345",
        steps = 25,
        cfg = 7.0f,
        clipSkip = 1,
        sampler = "k_euler",
        scheduler = "normal",
        width = 512,
        height = 512,
        destinationLabel = "App Storage/images",
        isFavorite = isFavorite,
        partialFromCancel = false,
        requestJson = "{}",
        statusMetadataJson = "{}",
        createdAtMillis = createdAtMillis,
        apiNsfw = apiNsfw,
    )

    private fun sampleErrorJob(
        id: String = "job-err-1",
        requestId: String = "req-err-1",
        prompt: String = "failed dragon",
    ): HordeJob = HordeJob(
        id = id,
        requestId = requestId,
        prompt = prompt,
        negativePrompt = "",
        models = listOf("Juggernaut XL"),
        status = JobStatus.FAILED,
        waitTimeSeconds = 0,
        queuePosition = 0,
        finished = 0,
        processing = 0,
        total = 1,
        submittedPayloadJson = "{}",
        errorMessage = "Censored NSFW",
        createdAtMillis = 5_000L,
    )

    @Test
    fun galleryFilterPreferencesDecodeSafeSanitizesLegacyUnknownAndCorruptedValues() {
        val defaults = GalleryFilterPreferences()
        assertEquals("", defaults.searchQuery)
        assertFalse(defaults.favoritesOnly)
        assertTrue(defaults.filterState.isDefault)
        assertEquals(setOf(GalleryStatusCategory.COMPLETE_GENERATIONS), defaults.filterState.selectedCategories)
        assertNull(defaults.nsfwDisplayModeOverride)

        val valid = GalleryFilterPreferences(
            searchQuery = "forest",
            favoritesOnly = true,
            filterState = GalleryFilterState(
                selectedCategories = setOf(
                    GalleryStatusCategory.ERRORS,
                    GalleryStatusCategory.LOCALLY_QUEUED,
                ),
            ),
            nsfwDisplayModeKey = GalleryNsfwDisplayMode.HIDE.storageKey,
        )
        val roundTripped = GalleryFilterPreferences.decodeSafe(
            net.hordeslop.studio.domain.HordeJson.app.encodeToString(
                GalleryFilterPreferences.serializer(),
                valid,
            ),
        )
        assertEquals(valid, roundTripped)
        assertEquals(GalleryNsfwDisplayMode.HIDE, roundTripped.nsfwDisplayModeOverride)

        val withUnknownNsfw = GalleryFilterPreferences.decodeSafe(
            """{"searchQuery":"castle","favoritesOnly":true,"filterState":{"selectedCategories":["ERRORS","UNKNOWN_FUTURE"]},"nsfwDisplayModeKey":"future_mode"}""",
        )
        assertEquals("castle", withUnknownNsfw.searchQuery)
        assertTrue(withUnknownNsfw.favoritesOnly)
        assertEquals(setOf(GalleryStatusCategory.ERRORS), withUnknownNsfw.filterState.selectedCategories)
        assertNull(withUnknownNsfw.nsfwDisplayModeOverride)

        val allInvalidCategories = GalleryFilterPreferences.decodeSafe(
            """{"filterState":{"selectedCategories":["LEGACY_REMOVED"]}}""",
        )
        assertEquals(
            setOf(GalleryStatusCategory.COMPLETE_GENERATIONS),
            allInvalidCategories.filterState.selectedCategories,
        )

        val explicitEmptyCategories = GalleryFilterPreferences.decodeSafe(
            """{"filterState":{"selectedCategories":[]}}""",
        )
        assertEquals(emptySet<GalleryStatusCategory>(), explicitEmptyCategories.filterState.selectedCategories)

        assertEquals(defaults, GalleryFilterPreferences.decodeSafe("not valid json"))
        assertEquals(defaults, GalleryFilterPreferences.decodeSafe("   "))

        val withCompletedRestored = GalleryFilterPreferences(
            searchQuery = "old",
            filterState = GalleryFilterState(selectedCategories = setOf(GalleryStatusCategory.ERRORS)),
        ).ensureCompleteGenerationsVisible("req-99")
        assertEquals("req-99", withCompletedRestored.searchQuery)
        assertTrue(withCompletedRestored.filterState.includesCompleteGenerations)
        assertTrue(GalleryStatusCategory.ERRORS in withCompletedRestored.filterState.selectedCategories)
    }

    @Test
    fun galleryFilterStatePersistsAcrossViewModelsAndAppRestart() = runBlocking {
        val vm1 = MainViewModel(app)
        val vm2 = MainViewModel(app)

        val expected = GalleryFilterPreferences(
            searchQuery = "dragon",
            favoritesOnly = true,
            filterState = GalleryFilterState(
                selectedCategories = setOf(
                    GalleryStatusCategory.ERRORS,
                    GalleryStatusCategory.SENT_TO_SERVER,
                    GalleryStatusCategory.COMPLETE_GENERATIONS,
                ),
            ),
            nsfwDisplayModeKey = GalleryNsfwDisplayMode.SHOW_ALL.storageKey,
        )

        vm1.updateGalleryFilter { expected }

        assertEquals(expected, vm2.galleryFilter.value)

        awaitCondition {
            app.container.settingsStore.settings.first().galleryFilter == expected
        }

        AppContainer(app).use { restarted ->
            awaitCondition {
                restarted.galleryFilter.value == expected
            }
        }

        // Changing Settings default NSFW mode clears any Gallery NSFW toggle override
        vm1.setGalleryNsfwDisplayMode(GalleryNsfwDisplayMode.HIDE)
        assertNull(vm1.galleryFilter.value.nsfwDisplayModeOverride)
        awaitCondition {
            app.container.settingsStore.settings.first().galleryNsfwDisplayMode == GalleryNsfwDisplayMode.HIDE &&
                app.container.settingsStore.settings.first().galleryFilter.nsfwDisplayModeKey == null
        }
    }

    @Test
    fun galleryScreenPersistsFiltersFavoritesSearchAndNsfwAcrossRecompositionAndRestart() {
        val dao = app.container.database.savedImageDao()
        val favId = "img_fav_409"
        val normalId = "img_norm_409"
        val errJob = sampleErrorJob()

        runBlocking {
            dao.upsert(
                sampleEntity(
                    id = favId,
                    prompt = "nebula starlight",
                    requestId = "req-nebula",
                    isFavorite = true,
                    createdAtMillis = 2_000L,
                ),
            )
            dao.upsert(
                sampleEntity(
                    id = normalId,
                    prompt = "plain stone",
                    requestId = "req-stone",
                    isFavorite = false,
                    createdAtMillis = 1_000L,
                ),
            )
        }

        val vm = MainViewModel(app)
        var showGallery by mutableStateOf(true)
        var pendingSearch by mutableStateOf<String?>(null)

        try {
            composeTestRule.setContent {
                val savedImages by vm.savedImages.collectAsStateWithLifecycle()
                val settings by vm.settings.collectAsStateWithLifecycle()
                HordecraftTheme {
                    if (showGallery) {
                        GalleryScreen(
                            vm = vm,
                            images = savedImages,
                            settings = settings,
                            toastMessage = null,
                            pendingSearchQuery = pendingSearch,
                            jobs = listOf(errJob),
                        )
                    }
                }
            }

            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                composeTestRule
                    .onAllNodes(hasTestTag("gallery_grid_card_$favId"), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }

            // Default state: Complete generations selected, Blur NSFW
            assertTrue(vm.galleryFilter.value.filterState.isDefault)
            composeTestRule.onNodeWithTag(GalleryNsfwTags.GALLERY_TOGGLE)
                .assertTextContains(GalleryNsfwDisplayMode.BLUR.label)

            // Enable Errors category inside filter dropdown
            composeTestRule.onNodeWithTag("gallery_filter_button").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("Errors").performClick()
            composeTestRule.waitForIdle()
            assertTrue(GalleryStatusCategory.ERRORS in vm.galleryFilter.value.filterState.selectedCategories)

            // Simulate leaving and returning to GalleryScreen -> dropdown closes, Errors filter stays active
            showGallery = false
            composeTestRule.waitForIdle()
            showGallery = true
            composeTestRule.waitForIdle()

            // Toggle Favorites, NSFW mode -> Hide NSFW, and search query
            composeTestRule.onNodeWithTag("gallery_favorites_button").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(GalleryNsfwTags.GALLERY_TOGGLE).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("gallery_search_input").performTextInput("nebula")
            composeTestRule.waitForIdle()

            assertTrue(GalleryStatusCategory.ERRORS in vm.galleryFilter.value.filterState.selectedCategories)
            assertTrue(vm.galleryFilter.value.favoritesOnly)
            assertEquals("nebula", vm.galleryFilter.value.searchQuery)
            assertEquals(GalleryNsfwDisplayMode.HIDE, vm.galleryFilter.value.nsfwDisplayModeOverride)

            // Simulate navigating away from GalleryScreen again and returning
            showGallery = false
            composeTestRule.waitForIdle()
            showGallery = true
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag(GalleryNsfwTags.GALLERY_TOGGLE)
                .assertTextContains(GalleryNsfwDisplayMode.HIDE.label)
            composeTestRule.onNodeWithTag("gallery_grid_card_$favId", useUnmergedTree = true)
                .assertIsDisplayed()
            composeTestRule.onNodeWithTag("gallery_grid_card_$normalId", useUnmergedTree = true)
                .assertDoesNotExist()

            // Verify persisted in DataStore and survives simulated cold restart via fresh AppContainer
            runBlocking {
                awaitCondition {
                    val saved = app.container.settingsStore.settings.first().galleryFilter
                    saved.searchQuery == "nebula" &&
                        saved.favoritesOnly &&
                        GalleryStatusCategory.ERRORS in saved.filterState.selectedCategories &&
                        saved.nsfwDisplayModeOverride == GalleryNsfwDisplayMode.HIDE
                }
            }

            // Programmatic pendingSearchQuery updates searchQuery and ensures COMPLETE_GENERATIONS is enabled
            vm.updateGalleryFilter {
                it.copy(
                    favoritesOnly = false,
                    filterState = GalleryFilterState(selectedCategories = setOf(GalleryStatusCategory.ERRORS)),
                )
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("gallery_grid_card_$normalId", useUnmergedTree = true)
                .assertDoesNotExist()

            pendingSearch = "req-stone"
            composeTestRule.waitForIdle()
            assertEquals("req-stone", vm.galleryFilter.value.searchQuery)
            assertTrue(vm.galleryFilter.value.filterState.includesCompleteGenerations)
            assertTrue(GalleryStatusCategory.ERRORS in vm.galleryFilter.value.filterState.selectedCategories)
            composeTestRule.onNodeWithTag("gallery_grid_card_$normalId", useUnmergedTree = true)
                .assertIsDisplayed()
        } finally {
            runBlocking {
                dao.deleteById(favId)
                dao.deleteById(normalId)
                shadowOf(Looper.getMainLooper()).idle()
            }
        }
    }
}
