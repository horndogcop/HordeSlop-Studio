package net.hordeslop.studio.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import kotlin.math.abs
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.BrowserPresentation
import net.hordeslop.studio.domain.GalleryIdentityFilter
import net.hordeslop.studio.domain.GalleryNsfwDisplayMode
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.ModelOverrideCompatibility
import net.hordeslop.studio.domain.ModelStyleBrowserEngine
import net.hordeslop.studio.domain.ModelsPickerFilterState
import net.hordeslop.studio.domain.MultiModelDispatchMode
import net.hordeslop.studio.domain.PseudoModel
import net.hordeslop.studio.domain.StyleFieldLock
import net.hordeslop.studio.domain.StylesPickerFilterState
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1000dp-h5000dp-mdpi")
class ModelStyleBrowserUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private val shortModel = HordeModel(
        name = "Short",
        baseline = "Standard SDXL",
        workers = 14,
        homepage = "https://example.com/short-model",
        previewImageUrls = listOf("https://example.com/short.webp"),
    )

    private val wrappingModel = HordeModel(
        name = "Very Long Wrapping Model Title Name That Spans Two Lines Easily",
        baseline = "Standard SDXL",
        workers = 3,
        homepage = "",
    )

    private val apiStyle = HordeStyle(
        id = "api_style_1",
        name = "Cinematic Realism",
        source = "Styles API",
        creator = "artist123",
        model = "Short",
        steps = 32,
        cfg = 6.5f,
        sampler = "k_dpmpp_2m",
        scheduler = "karras",
        width = 896,
        height = 1152,
        lockedFields = setOf(StyleFieldLock.STEPS, StyleFieldLock.CFG),
        categories = listOf("Photo"),
        inApi = true,
        modelOverrideSupported = true,
        previewImageUrl = "https://example.com/style.webp",
        previewImageUrls = listOf("https://example.com/style.webp"),
    )

    private val repoStyle = HordeStyle(
        id = "repo_style_1",
        name = "Watercolor Sketch",
        source = "Styles repo",
        categories = listOf("Painting"),
        inRepo = true,
        repositoryUrl = "https://raw.githubusercontent.com/horndogcop/AI-Horde-Styles/other/styles.json",
    )

    @Test
    fun fullPageModelBrowserSupportsUseFilterGalleryUniformCompactHeightAndIndependentColumns() {
        var usedModel: String? = null
        var filteredModel: String? = null
        val initialFilter = ModelsPickerFilterState(
            presentationKey = BrowserPresentation.COMPACT.storageKey,
            preferredColumns = 2,
            twoColumns = true,
        )
        assertEquals(4, ModelStyleBrowserEngine.maxColumnsForWidth(1020f))
        assertEquals(4, ModelStyleBrowserEngine.clampColumns(4, 1020f))

        composeTestRule.setContent {
            var currentFilter by remember { mutableStateOf(initialFilter) }
            HordecraftTheme {
                Box(modifier = Modifier.width(820.dp).height(1100.dp)) {
                    ModelBrowserContent(
                        models = listOf(shortModel, wrappingModel),
                        selectable = false,
                        filterState = currentFilter,
                        onFilterStateChange = { currentFilter = it },
                        onUseModel = { usedModel = it.name },
                        onFilterGalleryModel = { filteredModel = it.name },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // View and Cols dropdowns meet >=48dp touch target
        val viewBounds = composeTestRule.onNodeWithTag("models_view_dropdown").fetchSemanticsNode().boundsInRoot
        val colsBounds = composeTestRule.onNodeWithTag("models_columns_dropdown").fetchSemanticsNode().boundsInRoot
        assertTrue("Expected View dropdown >= 48, was ${viewBounds.height}", viewBounds.height >= 48f)
        assertTrue("Expected Cols dropdown >= 48, was ${colsBounds.height}", colsBounds.height >= 48f)

        // Compact cards have uniform height regardless of 1-line vs 2-line wrapping title
        val shortBounds = composeTestRule.onNodeWithTag("model_card_Short").fetchSemanticsNode().boundsInRoot
        val wrapBounds = composeTestRule.onNodeWithTag("model_card_${wrappingModel.name}").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected uniform compact tile height, got ${shortBounds.height} vs ${wrapBounds.height}",
            abs(shortBounds.height - wrapBounds.height) <= 1f,
        )

        // Worker metadata and Use / Filter gallery actions exist and meet >=48dp touch target
        composeTestRule.onNodeWithTag("model_worker_badge_Short", useUnmergedTree = true).assertIsDisplayed()
        val useBounds = composeTestRule.onNodeWithTag("model_use_button_Short").fetchSemanticsNode().boundsInRoot
        val filterBounds = composeTestRule.onNodeWithTag("model_filter_gallery_button_Short").fetchSemanticsNode().boundsInRoot
        assertTrue("Expected Use button >= 48, was ${useBounds.height}", useBounds.height >= 48f)
        assertTrue("Expected Filter gallery button >= 48, was ${filterBounds.height}", filterBounds.height >= 48f)

        composeTestRule.onNodeWithTag("model_use_button_Short").performClick()
        assertEquals("Short", usedModel)
        composeTestRule.onNodeWithTag("model_filter_gallery_button_Short").performClick()
        assertEquals("Short", filteredModel)

        // Switch to a different supported column count independently while staying in Compact view
        composeTestRule.onNodeWithTag("models_columns_dropdown").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("models_columns_dropdown_item_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("models_picker_grid_1col").assertIsDisplayed()
    }

    @Test
    fun largePresentationBoundsControlsInsideCardOpensEnlargedPreviewAndModelHomepage() {
        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(800.dp).height(900.dp)) {
                    ModelBrowserContent(
                        models = listOf(shortModel, wrappingModel),
                        selectable = false,
                        filterState = ModelsPickerFilterState(
                            presentationKey = BrowserPresentation.LARGE.storageKey,
                            preferredColumns = 1,
                        ),
                        onUseModel = {},
                        onFilterGalleryModel = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Both preview and action buttons are strictly bounded inside the single card container
        val cardBounds = composeTestRule.onNodeWithTag("model_card_Short").fetchSemanticsNode().boundsInRoot
        val previewBounds = composeTestRule.onNodeWithTag("model_large_preview_Short").fetchSemanticsNode().boundsInRoot
        val useBounds = composeTestRule.onNodeWithTag("model_use_button_Short").fetchSemanticsNode().boundsInRoot
        assertTrue(previewBounds.top >= cardBounds.top - 1f && previewBounds.bottom <= cardBounds.bottom + 1f)
        assertTrue(useBounds.top >= cardBounds.top - 1f && useBounds.bottom <= cardBounds.bottom + 1f)

        // Clicking preview opens EnlargedPreviewDialog and returns preserving browser state
        composeTestRule.onNodeWithTag("model_large_preview_Short").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("enlarged_preview_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("enlarged_preview_close_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_card_Short").assertIsDisplayed()

        // Model with real homepage shows homepage row in ModelInfoDialog; model without omits it
        composeTestRule.onNodeWithTag("model_name_button_Short").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_info_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("model_info_homepage_row").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("https://example.com/short-model").assertIsDisplayed()
        composeTestRule.onNodeWithTag("model_info_close_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("model_name_button_${wrappingModel.name}").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_info_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("model_info_homepage_row").assertDoesNotExist()
        composeTestRule.onNodeWithTag("model_info_close_button").performClick()
    }

    @Test
    fun modelPickerDialogShowsConfirmInMultiModelAndRespectsOverrideCompatibility() {
        val toggled = mutableListOf<String>()
        composeTestRule.setContent {
            HordecraftTheme {
                ModelPickerDialog(
                    models = listOf(shortModel),
                    selectedModels = listOf("Short"),
                    multiModelEnabled = true,
                    dispatchMode = MultiModelDispatchMode.COMBINED,
                    showModelPreviews = false,
                    currentSteps = 25,
                    currentSampler = "k_euler",
                    currentScheduler = "normal",
                    currentClipSkip = 1,
                    onToggleMultiModel = {},
                    onToggleModel = { toggled += it },
                    onChangeDispatchMode = {},
                    onSaveDefaults = {},
                    onResetDefaults = {},
                    onApplyModel = {},
                    onDismiss = {},
                    isModelOverride = true,
                    modelOverrideCompatibility = ModelOverrideCompatibility.LOCKED_BY_API_STYLE,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Confirm").assertIsDisplayed()
        composeTestRule.onNodeWithTag("model_picker_override_blocked_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("model_filter_gallery_button_Short").assertDoesNotExist()
        composeTestRule.onNodeWithTag("model_card_Short").performClick()
        composeTestRule.waitForIdle()
        assertTrue("Expected locked API style to block model replacement", toggled.isEmpty())

        // Pseudo-model inspect button exists alongside selection control without changing selection
        composeTestRule.onNodeWithTag("models_filter_pseudo_checkbox").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pseudo_model_info_button_${PseudoModel.LET_HORDE_DECIDE.styleId}").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pseudo_model_info_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pseudo_model_info_close_button").performClick()
        assertTrue(toggled.isEmpty())
    }

    @Test
    fun fullPageAndModalStylesBrowserExposesActionsAndRepositoryAliases() {
        var usedStyleId: String? = null
        var appliedStyleId: String? = null
        var filteredStyleId: String? = null

        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(820.dp).height(900.dp)) {
                    StylesBrowserContent(
                        styles = listOf(apiStyle, repoStyle),
                        selectable = false,
                        onUseStyle = { usedStyleId = it.id },
                        onApplyStyleSettings = { appliedStyleId = it.id },
                        onFilterGalleryStyle = { filteredStyleId = it.id },
                        repositoryNameForStyle = { style ->
                            if (style.inRepo) "Fork B" else null
                        },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Short · Photo").assertIsDisplayed()
        composeTestRule.onNodeWithText("Fork B · Painting").assertIsDisplayed()
        composeTestRule.onNodeWithTag("style_use_button_api_style_1").performClick()
        composeTestRule.onNodeWithTag("style_apply_settings_button_api_style_1").performClick()
        composeTestRule.onNodeWithTag("style_filter_gallery_button_api_style_1").performClick()
        assertEquals("api_style_1", usedStyleId)
        assertEquals("api_style_1", appliedStyleId)
        assertEquals("api_style_1", filteredStyleId)

        composeTestRule.onNodeWithTag("style_name_button_api_style_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("style_info_dialog").assertIsDisplayed()
        composeTestRule.onNode(
            hasAnyAncestor(hasTestTag("style_info_dialog")) and hasTextExactly("Cinematic Realism"),
        ).assertIsDisplayed()
        composeTestRule.onNode(
            hasAnyAncestor(hasTestTag("style_info_dialog")) and hasTextExactly("Styles API"),
        ).assertDoesNotExist()
        composeTestRule.onNodeWithTag("style_info_close_button").performClick()
        composeTestRule.onNodeWithTag("style_name_button_repo_style_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(
            hasAnyAncestor(hasTestTag("style_info_dialog")) and hasTextExactly("Fork B"),
        ).assertIsDisplayed()
        composeTestRule.onNode(
            hasAnyAncestor(hasTestTag("style_info_dialog")) and hasTextExactly("Styles repo"),
        ).assertDoesNotExist()
    }

    @Test
    fun stylesPickerDialogSupportsApplySettingsConfirmAndNoFilterGallery() {
        var appliedStyleId: String? = null
        var selectedStyleId: String? = null

        composeTestRule.setContent {
            HordecraftTheme {
                StylesPickerDialog(
                    styles = listOf(apiStyle, repoStyle),
                    selectedStyleIds = listOf("none"),
                    multiStyleEnabled = true,
                    onToggleMultiStyle = {},
                    onSelect = { selectedStyleId = it.id },
                    onDismiss = {},
                    onApplyStyleSettings = { appliedStyleId = it.id },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Confirm").assertIsDisplayed()
        composeTestRule.onNodeWithTag("style_filter_gallery_button_api_style_1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("style_use_button_api_style_1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("style_apply_settings_button_api_style_1").performClick()
        composeTestRule.waitForIdle()
        assertEquals("api_style_1", appliedStyleId)
        assertEquals(null, selectedStyleId)
    }

    @Test
    fun useModelOnlyAndApplyStyleSettingsPreserveDraftAndEditability() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val vm = MainViewModel(app)
        vm.updatePrompt("keep my prompt")
        vm.updateSteps(37)
        vm.updateCfg(8.5f)
        vm.selectStyle(repoStyle)
        val initialStyleId = vm.studio.value.selectedStyleId

        // Overriding a repo style with useModelOnly preserves draft prompt, params, and active style
        vm.useModelOnly(shortModel)
        val afterOverride = vm.studio.value
        assertEquals(listOf("Short"), afterOverride.selectedModels)
        assertEquals("keep my prompt", afterOverride.prompt)
        assertEquals(37, afterOverride.steps)
        assertEquals(8.5f, afterOverride.cfg)
        assertEquals(initialStyleId, afterOverride.selectedStyleId)

        // Applying style settings without activation keeps current style and leaves copied fields unlocked
        vm.applyStyleSettingsWithoutActivation(apiStyle)
        val afterCopy = vm.studio.value
        assertEquals(initialStyleId, afterCopy.selectedStyleId)
        assertEquals(32, afterCopy.steps)
        assertEquals(6.5f, afterCopy.cfg)
        assertEquals("k_dpmpp_2m", afterCopy.sampler)
        assertEquals("karras", afterCopy.scheduler)
        assertEquals(896, afterCopy.manualWidth)
        assertEquals(1152, afterCopy.manualHeight)
        assertFalse(afterCopy.isFieldLocked(StyleFieldLock.STEPS))
        assertFalse(afterCopy.isFieldLocked(StyleFieldLock.CFG))

        // Locked/unsupported API style blocks model replacement via ModelsScreen
        val lockedStyle = apiStyle.copy(id = "locked_api", lockedFields = setOf(StyleFieldLock.MODEL))
        vm.selectStyle(lockedStyle)
        composeTestRule.setContent {
            val studioState by vm.studio.collectAsStateWithLifecycle()
            HordecraftTheme {
                ModelsScreen(
                    vm = vm,
                    studio = studioState.copy(models = listOf(shortModel, wrappingModel)),
                    settings = AppSettings(),
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_picker_override_blocked_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("model_use_button_Short").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("model_filter_gallery_button_Short").assertIsEnabled()
    }

    @Test
    fun galleryScreenShowsIdentityFilterChipWithClearControl() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val vm = MainViewModel(app)
        vm.filterGalleryByModel("Short")

        composeTestRule.setContent {
            HordecraftTheme {
                GalleryScreen(
                    vm = vm,
                    images = emptyList(),
                    settings = AppSettings(),
                    toastMessage = null,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("gallery_identity_filter_chip").assertIsDisplayed()
        composeTestRule.onNodeWithText("Model: Short").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_identity_filter_replace_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_identity_filter_clear_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(vm.galleryFilter.value.identityFilter == null)
        composeTestRule.onNodeWithTag("gallery_identity_filter_chip").assertDoesNotExist()
    }

    @Test
    fun narrowWidthAndLargeFontScaleKeepHeaderControlsAndBoundedLargeCardAccessible() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 1.4f)) {
                HordecraftTheme {
                    Box(modifier = Modifier.width(360.dp).height(960.dp)) {
                        ModelBrowserContent(
                            models = listOf(wrappingModel),
                            selectable = false,
                            filterState = ModelsPickerFilterState(
                                presentationKey = BrowserPresentation.LARGE.storageKey,
                                preferredColumns = 3,
                            ),
                            onUseModel = {},
                            onFilterGalleryModel = {},
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // Columns dropdown hides cleanly when narrow width limits grid to 1 column
        composeTestRule.onNodeWithTag("models_columns_dropdown").assertDoesNotExist()
        composeTestRule.onNodeWithTag("models_picker_grid_1col").assertIsDisplayed()

        // Header controls (View dropdown) and card actions meet >=48dp at narrow width & 1.4x fontScale
        val viewBounds = composeTestRule.onNodeWithTag("models_view_dropdown").fetchSemanticsNode().boundsInRoot
        val nameBounds = composeTestRule.onNodeWithTag("model_name_button_${wrappingModel.name}").fetchSemanticsNode().boundsInRoot
        val useBounds = composeTestRule.onNodeWithTag("model_use_button_${wrappingModel.name}").fetchSemanticsNode().boundsInRoot
        val filterBounds = composeTestRule.onNodeWithTag("model_filter_gallery_button_${wrappingModel.name}").fetchSemanticsNode().boundsInRoot
        val cardBounds = composeTestRule.onNodeWithTag("model_card_${wrappingModel.name}").fetchSemanticsNode().boundsInRoot

        assertTrue("Expected View dropdown >= 48dp, was ${viewBounds.height}", viewBounds.height >= 48f)
        assertTrue("Expected name/info button >= 48dp, was ${nameBounds.height}", nameBounds.height >= 48f)
        assertTrue("Expected Use button >= 48dp, was ${useBounds.height}", useBounds.height >= 48f)
        assertTrue("Expected Filter gallery >= 48dp, was ${filterBounds.height}", filterBounds.height >= 48f)

        // All card content stays strictly bounded inside the Large card (including empty-preview placeholder)
        assertTrue(nameBounds.top >= cardBounds.top - 1f && useBounds.bottom <= cardBounds.bottom + 1f)
        assertTrue(filterBounds.right <= cardBounds.right + 1f)
        composeTestRule.onNodeWithTag("model_worker_badge_${wrappingModel.name}", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun metadataSupportedApiStyleOverridePreservesDraftWhileUnsupportedBlocksAndPseudoRemainsEditable() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val vm = MainViewModel(app)
        vm.updatePrompt("keep draft across api override")
        vm.updateSteps(39)
        vm.updateCfg(8.0f)

        // Model override preserves the active API style; style activation governs its parameters.
        val supportedApi = apiStyle.copy(id = "supported_api_override", model = "Short", modelOverrideSupported = true)
        vm.selectStyle(supportedApi)
        vm.useModelOnly(wrappingModel)
        val afterSupported = vm.studio.value
        assertEquals(listOf(wrappingModel.name), afterSupported.selectedModels)
        assertEquals("supported_api_override", afterSupported.selectedStyleId)
        assertEquals("keep draft across api override", afterSupported.prompt)
        assertEquals(32, afterSupported.steps)
        assertEquals(6.5f, afterSupported.cfg)

        // Unsupported API style (pinned model with no metadata permitting override) blocks silent model replacement
        val unsupportedApi = apiStyle.copy(
            id = "unsupported_api_override",
            model = "Short",
            lockedFields = emptySet(),
            modelOverrideSupported = null,
            inRepo = false,
        )
        vm.selectStyle(unsupportedApi)
        val beforeBlockedModels = vm.studio.value.selectedModels
        vm.useModelOnly(wrappingModel)
        assertEquals(beforeBlockedModels, vm.studio.value.selectedModels)

        // Pseudo-model selection and editability remain intact when compatible
        vm.selectStyle(repoStyle)
        vm.toggleModelSelection(PseudoModel.LET_HORDE_DECIDE.displayName)
        assertEquals(listOf(PseudoModel.LET_HORDE_DECIDE.displayName), vm.studio.value.selectedModels)
        assertEquals(repoStyle.id, vm.studio.value.selectedStyleId)
        vm.updateSteps(41)
        assertEquals(41, vm.studio.value.steps)
    }

    @Test
    fun galleryFilterReplacePreservesDraftAndCompatibleGalleryFilters() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val vm = MainViewModel(app)
        vm.updatePrompt("draft stays intact")
        vm.updateSteps(36)
        vm.selectStyle(repoStyle)
        vm.updateGalleryFilter {
            it.copy(favoritesOnly = true).withNsfwDisplayMode(GalleryNsfwDisplayMode.HIDE)
        }

        // Apply style filter, then replace with model filter without losing draft or compatible filters
        vm.filterGalleryByStyle(apiStyle)
        assertTrue(vm.galleryFilter.value.identityFilter is GalleryIdentityFilter.Style)
        vm.filterGalleryByModel("Short")
        val replacedFilter = vm.galleryFilter.value
        assertEquals(GalleryIdentityFilter.forModel("Short"), replacedFilter.identityFilter)
        assertTrue(replacedFilter.favoritesOnly)
        assertEquals(GalleryNsfwDisplayMode.HIDE, replacedFilter.nsfwDisplayModeOverride)

        val studioAfterReplace = vm.studio.value
        assertEquals("draft stays intact", studioAfterReplace.prompt)
        assertEquals(36, studioAfterReplace.steps)
        assertEquals(repoStyle.id, studioAfterReplace.selectedStyleId)

        composeTestRule.setContent {
            HordecraftTheme {
                GalleryScreen(
                    vm = vm,
                    images = emptyList(),
                    settings = AppSettings(),
                    toastMessage = null,
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gallery_identity_filter_chip").assertIsDisplayed()
        composeTestRule.onNodeWithText("Model: Short").assertIsDisplayed()
        val replaceBounds = composeTestRule.onNodeWithTag("gallery_identity_filter_replace_button")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val clearBounds = composeTestRule.onNodeWithTag("gallery_identity_filter_clear_button")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertTrue(replaceBounds.height >= 48f)
        assertTrue(clearBounds.height >= 48f)
    }

    @Test
    fun browserInfoAndEnlargedPreviewPreserveSearchAndMultiSelectCheckboxes() {
        var currentFilter = ModelsPickerFilterState(
            query = "Short",
            presentationKey = BrowserPresentation.LARGE.storageKey,
        )
        val selected = mutableListOf("Short")
        composeTestRule.setContent {
            HordecraftTheme {
                ModelPickerDialog(
                    models = listOf(shortModel, wrappingModel),
                    selectedModels = selected,
                    multiModelEnabled = true,
                    dispatchMode = MultiModelDispatchMode.COMBINED,
                    showModelPreviews = true,
                    currentSteps = 25,
                    currentSampler = "k_euler",
                    currentScheduler = "normal",
                    currentClipSkip = 1,
                    onToggleMultiModel = {},
                    onToggleModel = { name ->
                        if (name in selected) selected.remove(name) else selected.add(name)
                    },
                    onChangeDispatchMode = {},
                    onSaveDefaults = {},
                    onResetDefaults = {},
                    onApplyModel = {},
                    onDismiss = {},
                    filterState = currentFilter,
                    onFilterStateChange = { currentFilter = it },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("model_select_control_Short").assertIsOn()
        composeTestRule.onNodeWithTag("model_large_preview_Short").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("enlarged_preview_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("enlarged_preview_close_button").performClick()
        composeTestRule.waitForIdle()

        // Search query, presentation mode, and multi-select checkbox remain preserved
        assertEquals("Short", currentFilter.query)
        assertEquals(BrowserPresentation.LARGE, currentFilter.effectivePresentation())
        composeTestRule.onNodeWithTag("model_select_control_Short").assertIsOn()
        composeTestRule.onNodeWithTag("model_card_${wrappingModel.name}").assertDoesNotExist()
    }
}
