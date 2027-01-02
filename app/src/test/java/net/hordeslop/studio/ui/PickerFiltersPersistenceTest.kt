package net.hordeslop.studio.ui

import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import net.hordeslop.studio.testing.createCleanComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.AppContainer
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.domain.HordeJson
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.ModelsPickerFilterState
import net.hordeslop.studio.domain.MultiModelDispatchMode
import net.hordeslop.studio.domain.PseudoModels
import net.hordeslop.studio.domain.StylesPickerFilterState
import net.hordeslop.studio.ui.screens.ModelPickerDialog
import net.hordeslop.studio.ui.screens.StylesPickerDialog
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class PickerFiltersPersistenceTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private lateinit var app: HordecraftApp

    @Before
    fun setUp() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        app.container.settingsStore.setStylesPickerFilter(StylesPickerFilterState())
        app.container.settingsStore.setModelsPickerFilter(ModelsPickerFilterState())
        app.container.updateStylesPickerFilter { StylesPickerFilterState() }
        app.container.updateModelsPickerFilter { ModelsPickerFilterState() }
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

    private fun sampleStyles(): List<HordeStyle> = listOf(
        HordeStyle(id = "none", name = "Raw Prompt", source = "None"),
        HordeStyle(
            id = "api_cinematic",
            name = "Cinematic Film",
            source = "Styles API",
            categories = listOf("Photorealistic"),
            inApi = true,
        ),
        HordeStyle(
            id = "repo_anime",
            name = "Manga Ink",
            source = "Styles repo",
            categories = listOf("Anime"),
            inRepo = true,
        ),
    ) + PseudoModels.allAsStyles()

    private fun sampleModels(): List<HordeModel> = listOf(
        HordeModel(
            name = "Juggernaut XL",
            baseline = "SDXL",
            workers = 12,
            queued = 1,
            etaSeconds = 8,
            defaultSteps = 30,
            defaultSampler = "k_euler",
            defaultScheduler = "normal",
            defaultClipSkip = 1,
            suggestedMinSteps = 20,
            suggestedMaxSteps = 45,
            suggestedMinCfg = 4f,
            suggestedMaxCfg = 9f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
            modelStyle = "realistic",
        ),
        HordeModel(
            name = "Flux.1 Schnell",
            baseline = "Flux.1",
            workers = 6,
            queued = 0,
            etaSeconds = 5,
            defaultSteps = 4,
            defaultSampler = "k_euler",
            defaultScheduler = "simple",
            defaultClipSkip = 1,
            suggestedMinSteps = 4,
            suggestedMaxSteps = 8,
            suggestedMinCfg = 1f,
            suggestedMaxCfg = 2f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
            modelStyle = "generalist",
        ),
    )

    @Test
    fun noFilterDefaultMatchesAllSourcesCheckedAndSupportsOneTapFiltering() {
        val styles = sampleStyles()
        val defaultFilter = StylesPickerFilterState()
        val allCheckedFilter = StylesPickerFilterState(
            filterApi = true,
            filterRepo = true,
        )
        assertFalse(defaultFilter.hasActiveFilters)
        assertEquals(defaultFilter.filterStyles(styles), allCheckedFilter.filterStyles(styles))
        assertTrue(defaultFilter.filterStyles(styles).none { PseudoModels.isPseudoStyle(it) })
        assertTrue(allCheckedFilter.filterStyles(styles).none { PseudoModels.isPseudoStyle(it) })
        assertFalse(StylesPickerFilterState.availableCategories(styles).contains(PseudoModels.STYLE_CATEGORY))

        val models = sampleModels()
        val defaultModelsFilter = ModelsPickerFilterState()
        assertFalse(defaultModelsFilter.hasActiveFilters)
        assertEquals(models, defaultModelsFilter.filterModels(models))
        assertTrue(defaultModelsFilter.filterPseudoModels().isEmpty())
        assertFalse(
            ModelsPickerFilterState.availableCategories(models, includePseudo = false)
                .contains(PseudoModels.STYLE_CATEGORY),
        )

        val withPseudoChecked = ModelsPickerFilterState(filterPseudo = true)
        assertTrue(withPseudoChecked.hasActiveFilters)
        // Regular models remain visible even when Pseudo-models is checked
        assertEquals(models, withPseudoChecked.filterModels(models))
        assertTrue(withPseudoChecked.filterPseudoModels().isNotEmpty())
        assertTrue(
            ModelsPickerFilterState.availableCategories(models, includePseudo = true)
                .contains(PseudoModels.STYLE_CATEGORY),
        )

        val legacyModelsFilter = HordeJson.app.decodeFromString<ModelsPickerFilterState>(
            """{"query":"flux","filterModels":true,"filterPseudo":true,"selectedCategory":"All","twoColumns":true}""",
        )
        assertEquals(
            ModelsPickerFilterState(query = "flux", filterPseudo = true, twoColumns = true),
            legacyModelsFilter,
        )
        val legacyStylesFilter = HordeJson.app.decodeFromString<StylesPickerFilterState>(
            """{"query":"cine","filterApi":true,"filterRepo":false,"filterPseudo":true,"selectedCategory":"All","twoColumns":false}""",
        )
        assertEquals(
            StylesPickerFilterState(query = "cine", filterApi = true),
            legacyStylesFilter,
        )
    }

    @Test
    fun pickerFiltersAndTwoColumnsPersistAcrossViewModelsAndAppRestart() = runBlocking {
        val vm1 = MainViewModel(app)
        val vm2 = MainViewModel(app)

        val expectedStyles = StylesPickerFilterState(
            query = "cinematic",
            filterApi = true,
            filterRepo = false,
            selectedCategory = "Photorealistic",
            twoColumns = true,
        )
        val expectedModels = ModelsPickerFilterState(
            query = "flux",
            filterPseudo = true,
            selectedCategory = "Flux.1",
            twoColumns = true,
        )

        vm1.updateStylesPickerFilter { expectedStyles }
        vm1.updateModelsPickerFilter { expectedModels }

        assertEquals(expectedStyles, vm2.stylesPickerFilter.value)
        assertEquals(expectedModels, vm2.modelsPickerFilter.value)

        awaitCondition {
            val saved = app.container.settingsStore.settings.first()
            saved.stylesPickerFilter == expectedStyles && saved.modelsPickerFilter == expectedModels
        }

        AppContainer(app).use { restarted ->
            awaitCondition {
                restarted.stylesPickerFilter.value == expectedStyles &&
                    restarted.modelsPickerFilter.value == expectedModels
            }
        }

        // Reset filters keeps twoColumns preference intact
        val resetStyles = expectedStyles.resetFilters()
        assertEquals("", resetStyles.query)
        assertFalse(resetStyles.filterApi)
        assertFalse(resetStyles.filterRepo)
        assertEquals("All", resetStyles.selectedCategory)
        assertTrue(resetStyles.twoColumns)
    }

    @Test
    fun stylesPickerSupportsSearchClearResetAlignedDropdownPersistenceAndTwoColumnsWithTabletMargins() {
        val vm = MainViewModel(app)
        var showDialog by mutableStateOf(true)
        val styles = sampleStyles()

        composeTestRule.setContent {
            val filter by vm.stylesPickerFilter.collectAsStateWithLifecycle()
            HordecraftTheme {
                if (showDialog) {
                    StylesPickerDialog(
                        styles = styles,
                        selectedStyleIds = listOf("none"),
                        multiStyleEnabled = false,
                        onToggleMultiStyle = {},
                        onSelect = {},
                        onDismiss = { showDialog = false },
                        filterState = filter,
                        onFilterStateChange = { next -> vm.updateStylesPickerFilter { next } },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Default: no source boxes checked, reset disabled, 1 column grid
        composeTestRule.onNodeWithTag("styles_filter_api_checkbox").assertIsDisplayed()
        composeTestRule.onNodeWithTag("styles_reset_filters_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("styles_picker_grid_1col").assertIsDisplayed()
        composeTestRule.onNodeWithTag("styles_columns_dropdown").assertIsDisplayed()

        // Category dropdown is vertically aligned with filter checkboxes in FlowRow
        val checkboxBounds = composeTestRule.onNodeWithTag("styles_filter_api_checkbox").fetchSemanticsNode().boundsInRoot
        val dropdownBounds = composeTestRule.onNodeWithTag("styles_category_dropdown").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected styles category dropdown centerY (${dropdownBounds.center.y}) near checkbox centerY (${checkboxBounds.center.y})",
            abs(dropdownBounds.center.y - checkboxBounds.center.y) <= 12f,
        )

        // Filter via API checkbox + search + category dropdown
        composeTestRule.onNodeWithTag("styles_filter_api_checkbox").performClick()
        composeTestRule.onNodeWithTag("styles_search_input").performTextInput("Cinematic")
        composeTestRule.onNodeWithTag("styles_category_dropdown").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("styles_category_dropdown_item_Photorealistic").performClick()
        composeTestRule.waitForIdle()

        assertTrue(vm.stylesPickerFilter.value.filterApi)
        assertEquals("Cinematic", vm.stylesPickerFilter.value.query)
        assertEquals("Photorealistic", vm.stylesPickerFilter.value.selectedCategory)
        composeTestRule.onNodeWithText("Cinematic Film").assertIsDisplayed()

        // Trailing X clears search text while keeping API + category filters
        composeTestRule.onNodeWithTag("styles_search_clear_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals("", vm.stylesPickerFilter.value.query)
        assertTrue(vm.stylesPickerFilter.value.filterApi)
        assertEquals("Photorealistic", vm.stylesPickerFilter.value.selectedCategory)

        // Enable 2 columns on tablet -> minimal side margins & generous top/bottom dismissal room
        composeTestRule.onNodeWithTag("styles_columns_dropdown").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("styles_columns_dropdown_item_2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Cols: 2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("styles_picker_grid_2col").assertIsDisplayed()

        val dialogBounds = composeTestRule.onNodeWithTag("styles_picker_dialog").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected minimal side margins in 2-col mode (width >= 95% of 800dp = 760), was ${dialogBounds.width}",
            dialogBounds.width >= 760f,
        )
        assertTrue(
            "Expected generous top/bottom tablet margins (height <= 80% of 1280dp = 1024), was ${dialogBounds.height}",
            dialogBounds.height <= 1024f,
        )

        // Close and reopen -> remembers API, Category, and 2 columns
        showDialog = false
        composeTestRule.waitForIdle()
        showDialog = true
        composeTestRule.waitForIdle()

        assertTrue(vm.stylesPickerFilter.value.filterApi)
        assertEquals("Photorealistic", vm.stylesPickerFilter.value.selectedCategory)
        composeTestRule.onNodeWithTag("styles_picker_grid_2col").assertIsDisplayed()
        composeTestRule.onNodeWithTag("styles_category_dropdown")
            .assertTextEquals("Photorealistic")
            .assertIsDisplayed()

        // Reset button clears filters while keeping 2-column layout
        composeTestRule.onNodeWithTag("styles_reset_filters_button").performClick()
        composeTestRule.waitForIdle()
        assertFalse(vm.stylesPickerFilter.value.hasActiveFilters)
        assertTrue(vm.stylesPickerFilter.value.twoColumns)
        composeTestRule.onNodeWithTag("styles_picker_grid_2col").assertIsDisplayed()
    }

    @Test
    fun modelsPickerSupportsSearchClearResetCategoryTwoColumnsAndReopenPersistence() {
        val vm = MainViewModel(app)
        var showDialog by mutableStateOf(true)
        val models = sampleModels()

        composeTestRule.setContent {
            val filter by vm.modelsPickerFilter.collectAsStateWithLifecycle()
            HordecraftTheme {
                if (showDialog) {
                    ModelPickerDialog(
                        models = models,
                        selectedModels = listOf("Juggernaut XL"),
                        multiModelEnabled = false,
                        dispatchMode = MultiModelDispatchMode.COMBINED,
                        showModelPreviews = false,
                        currentSteps = 30,
                        currentSampler = "k_euler",
                        currentScheduler = "normal",
                        currentClipSkip = 1,
                        onToggleMultiModel = {},
                        onToggleModel = {},
                        onChangeDispatchMode = {},
                        onTogglePreviews = {},
                        onSaveDefaults = {},
                        onResetDefaults = {},
                        onApplyModel = {},
                        onDismiss = { showDialog = false },
                        filterState = filter,
                        onFilterStateChange = { next -> vm.updateModelsPickerFilter { next } },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("models_filter_pseudo_checkbox").assertIsDisplayed().assertIsOff()
        composeTestRule.onNodeWithTag("models_category_dropdown").assertIsDisplayed()
        composeTestRule.onNodeWithTag("models_columns_dropdown").assertIsDisplayed()
        composeTestRule.onNodeWithTag("models_reset_filters_button").assertIsNotEnabled()

        val checkboxBounds = composeTestRule.onNodeWithTag("models_filter_pseudo_checkbox").fetchSemanticsNode().boundsInRoot
        val dropdownBounds = composeTestRule.onNodeWithTag("models_category_dropdown").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected models category dropdown centerY (${dropdownBounds.center.y}) near checkbox centerY (${checkboxBounds.center.y})",
            abs(dropdownBounds.center.y - checkboxBounds.center.y) <= 12f,
        )

        composeTestRule.onNodeWithTag("models_filter_pseudo_checkbox").performClick()
        composeTestRule.waitForIdle()
        // Regular models remain visible alongside pseudo-models when Pseudo-models is checked
        composeTestRule.onNodeWithText("Select Models (10)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Let Horde Decide").assertIsDisplayed()
        composeTestRule.onNodeWithTag("models_picker_grid_1col").performScrollToNode(hasText("Flux.1 Schnell"))
        composeTestRule.onNodeWithText("Flux.1 Schnell").assertIsDisplayed()
        composeTestRule.onNodeWithTag("models_search_input").performTextInput("Flux")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Flux.1 Schnell").assertIsDisplayed()
        composeTestRule.onNodeWithTag("models_search_clear_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("", vm.modelsPickerFilter.value.query)

        composeTestRule.onNodeWithTag("models_category_dropdown").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("models_category_dropdown_item_${PseudoModels.STYLE_CATEGORY}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("models_category_dropdown_item_SDXL").performClick()
        composeTestRule.onNodeWithTag("models_columns_dropdown").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("models_columns_dropdown_item_2").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Cols: 2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("models_picker_grid_2col").assertIsDisplayed()
        composeTestRule.onNodeWithText("Juggernaut XL").assertIsDisplayed()

        val dialogBounds = composeTestRule.onNodeWithTag("model_picker_dialog").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected minimal side margins in 2-col models modal (width >= 760), was ${dialogBounds.width}",
            dialogBounds.width >= 760f,
        )
        assertTrue(
            "Expected generous top/bottom tablet margins in models modal (height <= 1024), was ${dialogBounds.height}",
            dialogBounds.height <= 1024f,
        )

        // Close and reopen -> remembers filter + 2 columns
        showDialog = false
        composeTestRule.waitForIdle()
        showDialog = true
        composeTestRule.waitForIdle()
        assertTrue(vm.modelsPickerFilter.value.filterPseudo)
        assertEquals("SDXL", vm.modelsPickerFilter.value.selectedCategory)
        composeTestRule.onNodeWithTag("models_picker_grid_2col").assertIsDisplayed()

        // Reset preserves twoColumns
        composeTestRule.onNodeWithTag("models_reset_filters_button").performClick()
        composeTestRule.waitForIdle()
        assertFalse(vm.modelsPickerFilter.value.hasActiveFilters)
        assertTrue(vm.modelsPickerFilter.value.twoColumns)
    }
}
