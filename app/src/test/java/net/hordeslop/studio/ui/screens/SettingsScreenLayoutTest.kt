package net.hordeslop.studio.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import net.hordeslop.studio.testing.createCleanComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import androidx.compose.ui.semantics.SemanticsActions
import net.hordeslop.studio.BuildConfig
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.AppStorageVolumeOption
import net.hordeslop.studio.data.local.AppStorageVolumes
import org.junit.Assert.assertNull
import net.hordeslop.studio.domain.BackgroundCollectorAutoMode
import net.hordeslop.studio.domain.CivitaiLinkOpenPreference
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.GalleryDeleteImagePreference
import net.hordeslop.studio.domain.GalleryNsfwDisplayMode
import net.hordeslop.studio.domain.ListDisplayMode
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.ModelBaselineKind
import net.hordeslop.studio.domain.ModelSelectionDispatchMode
import net.hordeslop.studio.domain.UserModelPreset
import net.hordeslop.studio.domain.NavItemStyle
import net.hordeslop.studio.domain.NavLayoutMode
import net.hordeslop.studio.domain.ShareMetadataPreference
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
@Config(sdk = [34], qualifiers = "w1000dp-h6500dp-mdpi")
class SettingsScreenLayoutTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private class RecordingCallbacks(
        initialSettings: AppSettings = AppSettings(),
        initialSections: CollapsibleSectionsState = CollapsibleSectionsState(),
    ) {
        var currentSettings by mutableStateOf(initialSettings)
        var currentSections by mutableStateOf(initialSections)
        var savedHordeKeys = mutableListOf<String>()
        var savedApiUrls = mutableListOf<String>()
        var savedCivitaiKeys = mutableListOf<String>()
        var savedRateLimits = mutableListOf<Int>()
        var savedMaxConcurrent = mutableListOf<Int>()
        var resetStylesCalls = 0
        var clearStylesCacheCalls = 0
        var moveExternalCalls = 0
        var exportCalls = 0
        var importCalls = 0
        var supportedLinksCalls = 0
        var openedUrls = mutableListOf<String>()

        val callbacks = SettingsCallbacks(
            clearToast = {},
            saveHordeApiKey = {
                savedHordeKeys += it
                currentSettings = currentSettings.copy(hordeApiKey = it)
            },
            saveApiBaseUrl = {
                savedApiUrls += it
                currentSettings = currentSettings.copy(apiBaseUrl = it)
            },
            setGlobalRateLimitSeconds = {
                savedRateLimits += it
                currentSettings = currentSettings.copy(globalRateLimitSeconds = it)
            },
            setMaxConcurrentRequests = {
                savedMaxConcurrent += it
                currentSettings = currentSettings.copy(maxConcurrentRequests = it)
            },
            setBackgroundCollectorAutoMode = {
                currentSettings = currentSettings.copy(backgroundCollectorAutoMode = it)
            },
            setNavLayout = { currentSettings = currentSettings.copy(navLayout = it) },
            setNavDestinations = { currentSettings = currentSettings.copy(navDestinations = it) },
            setNavItemStyle = { currentSettings = currentSettings.copy(navItemStyle = it) },
            setGenerateButtonPlacement = { currentSettings = currentSettings.copy(generateButtonPlacement = it) },
            setGalleryColumns = { currentSettings = currentSettings.copy(galleryColumns = it) },
            setShowModelPreviews = { currentSettings = currentSettings.copy(showModelPreviews = it) },
            setPinNonSdModels = { currentSettings = currentSettings.copy(pinNonSdModels = it) },
            setSkipGalleryModalToFullscreen = { currentSettings = currentSettings.copy(skipGalleryModalToFullscreen = it) },
            setShowGalleryPromptOverlay = { currentSettings = currentSettings.copy(showGalleryPromptOverlay = it) },
            setListDisplayMode = { mode ->
                currentSettings = currentSettings.copy(
                    listDisplayMode = mode,
                    galleryPagedMode = mode.isPaged,
                    workersPagedMode = mode.isPaged,
                )
            },
            setModelSelectionDispatchMode = { mode -> currentSettings = currentSettings.copy(modelSelectionDispatchMode = mode) },
            saveCategoryPreset = { kind ->
                currentSettings = currentSettings.copy(
                    categoryPresets = currentSettings.categoryPresets + (
                        kind to UserModelPreset(steps = 30, cfg = 7.0f, sampler = "k_euler", scheduler = "normal", clipSkip = 2, width = 1024, height = 1024)
                    ),
                )
            },
            resetCategoryPreset = { kind ->
                currentSettings = currentSettings.copy(categoryPresets = currentSettings.categoryPresets - kind)
            },
            deleteModelPreset = { name ->
                currentSettings = currentSettings.copy(modelPresets = currentSettings.modelPresets - name)
            },
            setGalleryPagedMode = { currentSettings = currentSettings.copy(galleryPagedMode = it) },
            setGalleryNsfwDisplayMode = { currentSettings = currentSettings.copy(galleryNsfwDisplayMode = it) },
            setAutoClearCompletedQueue = { currentSettings = currentSettings.copy(autoClearCompletedQueue = it) },
            setUseSeparateActivities = { currentSettings = currentSettings.copy(useSeparateActivities = it) },
            setShowRawRequestReview = { currentSettings = currentSettings.copy(showRawRequestReview = it) },
            setLockStyleSize = { currentSettings = currentSettings.copy(lockStyleSize = it) },
            setPersistCollapsedSections = { currentSettings = currentSettings.copy(persistCollapsedSections = it) },
            toggleSettingsSection = { key -> currentSections = currentSections.toggleSettingsSection(key) },
            setLauncherIcon = { currentSettings = currentSettings.copy(launcherIcon = it) },
            saveCivitaiApiKey = {
                savedCivitaiKeys += it
                currentSettings = currentSettings.copy(civitaiApiKey = it)
            },
            setCivitaiLinkPreference = {
                currentSettings = currentSettings.copy(civitaiLinkPreference = it)
            },
            saveStylesRepoUrls = { currentSettings = currentSettings.copy(stylesRepoUrls = it) },
            resetStylesRepoUrls = { resetStylesCalls++ },
            clearStylesCache = { clearStylesCacheCalls++ },
            setStorageDownloads = { currentSettings = currentSettings.copy(keepImagesInInternalStorage = false) },
            setStorageSafTree = { uri, label ->
                currentSettings = currentSettings.copy(safTreeUri = uri, safFolderLabel = label)
            },
            setKeepImagesInInternalStorage = { currentSettings = currentSettings.copy(keepImagesInInternalStorage = it) },
            setAppStorageLocation = { path, label ->
                currentSettings = currentSettings.copy(
                    keepImagesInInternalStorage = true,
                    appStorageVolumePath = path,
                    appStorageVolumeLabel = label,
                )
            },
            setPreventMediaIndexing = { currentSettings = currentSettings.copy(preventMediaIndexing = it) },
            setEmbedMetadataOnSave = { enabled ->
                val changed = currentSettings.embedMetadataOnSave != enabled
                currentSettings = currentSettings.copy(
                    embedMetadataOnSave = enabled,
                    shareMetadataPreference = if (changed) {
                        ShareMetadataPreference.ASK
                    } else {
                        currentSettings.shareMetadataPreference
                    },
                )
            },
            setShareMetadataPreference = { pref ->
                currentSettings = currentSettings.copy(shareMetadataPreference = pref)
            },
            setGalleryDeleteImagePreference = { pref ->
                currentSettings = currentSettings.copy(galleryDeleteImagePreference = pref)
            },
            setConfirmDeleteGalleryError = { enabled ->
                currentSettings = currentSettings.copy(confirmDeleteGalleryError = enabled)
            },
            moveAllInternalImagesToExternal = { moveExternalCalls++ },
            exportDatabase = { _: Uri, _: Boolean -> },
            importDatabase = { _: Uri, _: Boolean -> },
            setAiNoticeDismissed = { currentSettings = currentSettings.copy(aiNoticeDismissed = it) },
        )
    }

    private fun setSettingsContent(
        recorder: RecordingCallbacks,
        width: Dp,
        height: Dp = 900.dp,
        appStorageVolumeProvider: (() -> List<AppStorageVolumeOption>)? = null,
    ) {
        composeTestRule.setContent {
            HordecraftTheme {
                Box(
                    modifier = Modifier
                        .width(width)
                        .height(height),
                ) {
                    SettingsScreen(
                        settings = recorder.currentSettings,
                        callbacks = recorder.callbacks,
                        sections = recorder.currentSections,
                        onOpenSupportedLinks = { recorder.supportedLinksCalls++ },
                        onExportDatabase = { recorder.exportCalls++ },
                        onImportDatabase = { recorder.importCalls++ },
                        onOpenExternalUrl = { recorder.openedUrls += it },
                        appStorageVolumeProvider = appStorageVolumeProvider,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun settleCompose() {
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.waitForIdle()
    }

    private fun nodeForTag(tag: String): SemanticsNode =
        composeTestRule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()

    private fun assertStrictVerticalSectionOrder(sectionTags: List<String>) {
        val bounds = sectionTags.map { tag ->
            tag to nodeForTag(tag).boundsInRoot
        }
        bounds.forEach { (tag, rect) ->
            assertTrue(
                "Expected $tag to have non-empty unclipped bounds (was $rect)",
                rect.width > 0f && rect.height > 0f,
            )
        }
        for (i in 0 until bounds.lastIndex) {
            val (upperTag, upper) = bounds[i]
            val (lowerTag, lower) = bounds[i + 1]
            assertTrue(
                "Expected $upperTag (bottom=${upper.bottom}) to appear strictly above $lowerTag (top=${lower.top})",
                upper.bottom <= lower.top + 1f,
            )
            assertTrue(
                "Expected consistent left edge between $upperTag (${upper.left}) and $lowerTag (${lower.left})",
                abs(upper.left - lower.left) <= 2f,
            )
            assertTrue(
                "Expected consistent right edge between $upperTag (${upper.right}) and $lowerTag (${lower.right})",
                abs(upper.right - lower.right) <= 2f,
            )
        }
    }

    private val expectedSectionOrder = listOf(
        SettingsTestTags.SECTION_AI_HORDE,
        SettingsTestTags.SECTION_INTERFACE,
        SettingsTestTags.SECTION_CIVITAI,
        SettingsTestTags.SECTION_STYLES_REPOS,
        SettingsTestTags.SECTION_STORAGE,
        SettingsTestTags.SECTION_DATABASE,
        SettingsTestTags.SECTION_NOTIFICATIONS,
        SettingsTestTags.SECTION_LEGAL,
    )

    @Test
    fun sectionOrderMatchesSpecificationOnCompactWidthAndAiNoticePlacement() {
        val compactRecorder = RecordingCallbacks(AppSettings(aiNoticeDismissed = false))
        setSettingsContent(compactRecorder, width = 360.dp, height = 6500.dp)

        assertStrictVerticalSectionOrder(expectedSectionOrder)

        val noticeBounds = nodeForTag(SettingsTestTags.AI_NOTICE_CARD).boundsInRoot
        val aiHordeBounds = nodeForTag(SettingsTestTags.SECTION_AI_HORDE).boundsInRoot
        assertTrue(
            "Undismissed AI notice should appear above AI Horde section",
            noticeBounds.bottom <= aiHordeBounds.top + 1f,
        )

        // Dismiss AI notice -> moves below Licenses & Privacy without changing section order
        composeTestRule.onNodeWithTag(SettingsTestTags.AI_NOTICE_DISMISS_BUTTON).performClick()
        composeTestRule.waitForIdle()

        assertStrictVerticalSectionOrder(expectedSectionOrder)
        val bottomNoticeBounds = nodeForTag(SettingsTestTags.AI_NOTICE_CARD).boundsInRoot
        val legalBounds = nodeForTag(SettingsTestTags.SECTION_LEGAL).boundsInRoot
        assertTrue(
            "Dismissed AI notice (top=${bottomNoticeBounds.top}) should move below Licenses & Privacy (bottom=${legalBounds.bottom})",
            legalBounds.bottom <= bottomNoticeBounds.top + 1f,
        )
    }

    @Test
    fun wideWidthPreservesSectionOrderAndNotificationsSecondToLast() {
        val wideRecorder = RecordingCallbacks(AppSettings(aiNoticeDismissed = false))
        setSettingsContent(wideRecorder, width = 840.dp, height = 6000.dp)

        assertStrictVerticalSectionOrder(expectedSectionOrder)

        val notificationsBounds = nodeForTag(SettingsTestTags.SECTION_NOTIFICATIONS).boundsInRoot
        val legalBounds = nodeForTag(SettingsTestTags.SECTION_LEGAL).boundsInRoot
        assertTrue(
            "Notifications must remain second-to-last above Licenses & Privacy",
            notificationsBounds.bottom <= legalBounds.top + 1f,
        )
    }

    @Test
    fun allSectionsCollapseAndExpandIndependently() {
        val recorder = RecordingCallbacks()
        setSettingsContent(recorder, width = 412.dp, height = 900.dp)

        val sectionPairs = listOf(
            SettingsTestTags.HEADER_AI_HORDE to SettingsTestTags.BODY_AI_HORDE,
            SettingsTestTags.HEADER_INTERFACE to SettingsTestTags.BODY_INTERFACE,
            SettingsTestTags.HEADER_CIVITAI to SettingsTestTags.BODY_CIVITAI,
            SettingsTestTags.HEADER_STYLES_REPOS to SettingsTestTags.BODY_STYLES_REPOS,
            SettingsTestTags.HEADER_STORAGE to SettingsTestTags.BODY_STORAGE,
            SettingsTestTags.HEADER_DATABASE to SettingsTestTags.BODY_DATABASE,
            SettingsTestTags.HEADER_NOTIFICATIONS to SettingsTestTags.BODY_NOTIFICATIONS,
            SettingsTestTags.HEADER_LEGAL to SettingsTestTags.BODY_LEGAL,
        )

        sectionPairs.forEach { (_, bodyTag) ->
            composeTestRule.onNodeWithTag(bodyTag).performScrollTo().assertIsDisplayed()
        }

        sectionPairs.forEach { (headerTag, bodyTag) ->
            composeTestRule.onNodeWithTag(headerTag).performScrollTo().performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag(bodyTag).assertDoesNotExist()
            sectionPairs.filter { it.second != bodyTag }.forEach { (_, otherBodyTag) ->
                composeTestRule.onNodeWithTag(otherBodyTag).performScrollTo()
                assertTrue(
                    "Collapsing $headerTag must not collapse $otherBodyTag",
                    composeTestRule.onAllNodes(hasTestTag(otherBodyTag)).fetchSemanticsNodes().isNotEmpty(),
                )
            }

            composeTestRule.onNodeWithTag(headerTag).performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(bodyTag).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun collapsedStatePersistsAcrossStateRestoration() {
        composeTestRule.mainClock.autoAdvance = false
        try {
            val restorationTester = StateRestorationTester(composeTestRule)
            val recorder = RecordingCallbacks()
            restorationTester.setContent {
                HordecraftTheme {
                    Box(modifier = Modifier.width(412.dp).height(5000.dp)) {
                        SettingsScreen(
                            settings = recorder.currentSettings,
                            callbacks = recorder.callbacks,
                            sections = recorder.currentSections,
                        )
                    }
                }
            }
            composeTestRule.mainClock.advanceTimeBy(200)
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag(SettingsTestTags.HEADER_AI_HORDE).performScrollTo()
            composeTestRule.onNodeWithTag(SettingsTestTags.HEADER_AI_HORDE).performClick()
            composeTestRule.mainClock.advanceTimeBy(200)
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag(SettingsTestTags.HEADER_NOTIFICATIONS).performScrollTo()
            composeTestRule.onNodeWithTag(SettingsTestTags.HEADER_NOTIFICATIONS).performClick()
            composeTestRule.mainClock.advanceTimeBy(200)
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag(SettingsTestTags.HEADER_LEGAL).performScrollTo()
            composeTestRule.onNodeWithTag(SettingsTestTags.HEADER_LEGAL).performClick()
            composeTestRule.mainClock.advanceTimeBy(200)
            composeTestRule.waitForIdle()

            restorationTester.emulateSavedInstanceStateRestore()

            composeTestRule.mainClock.advanceTimeBy(200)
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag(SettingsTestTags.BODY_AI_HORDE).assertDoesNotExist()
            composeTestRule.onNodeWithTag(SettingsTestTags.BODY_NOTIFICATIONS).assertDoesNotExist()
            composeTestRule.onNodeWithTag(SettingsTestTags.BODY_LEGAL).assertDoesNotExist()
            composeTestRule.onNodeWithTag(SettingsTestTags.BODY_INTERFACE).performScrollTo().assertIsDisplayed()
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun compactLayoutUsesSingleColumnAndAlignedBoundsWithoutClipping() {
        val recorder = RecordingCallbacks()
        setSettingsContent(recorder, width = 360.dp, height = 4450.dp)

        val keyBounds = nodeForTag(SettingsTestTags.HORDE_KEY_CARD).boundsInRoot
        val maxConcurrentBounds = nodeForTag(SettingsTestTags.HORDE_MAX_CONCURRENT_CARD).boundsInRoot
        val collectorBounds = nodeForTag(SettingsTestTags.HORDE_BACKGROUND_COLLECTOR_CARD).boundsInRoot
        val linksBounds = nodeForTag(SettingsTestTags.OPEN_SUPPORTED_LINKS_ROW).boundsInRoot

        assertTrue("Compact API Key card must stack above Max Concurrent card", keyBounds.bottom <= maxConcurrentBounds.top + 1f)
        assertTrue("Compact Max Concurrent card must stack above Background Collector", maxConcurrentBounds.bottom <= collectorBounds.top + 1f)
        assertTrue("Compact Background Collector card must stack above Supported Links", collectorBounds.bottom <= linksBounds.top + 1f)
        assertTrue("Compact Max Concurrent card shares left edge with key card", abs(keyBounds.left - maxConcurrentBounds.left) <= 2f)
        assertTrue("Compact Max Concurrent card shares right edge with key card", abs(keyBounds.right - maxConcurrentBounds.right) <= 2f)
        assertTrue("Compact Background Collector card shares left edge with key card", abs(keyBounds.left - collectorBounds.left) <= 2f)
        assertTrue("Compact Background Collector card shares right edge with key card", abs(keyBounds.right - collectorBounds.right) <= 2f)
        assertTrue("Compact links row shares left edge with key card", abs(keyBounds.left - linksBounds.left) <= 2f)
        assertTrue("Compact links row shares right edge with key card", abs(keyBounds.right - linksBounds.right) <= 2f)

        composeTestRule.onNodeWithTag(SettingsTestTags.INTERFACE_TOGGLES_GRID).assertDoesNotExist()

        val ossBounds = nodeForTag(SettingsTestTags.OPEN_OSS_LICENSES_ROW).boundsInRoot
        val privacyBounds = nodeForTag(SettingsTestTags.OPEN_PRIVACY_LEGAL_ROW).boundsInRoot
        assertTrue("Compact legal cards must stack vertically", ossBounds.bottom <= privacyBounds.top + 1f)
        assertTrue("Compact legal cards share aligned bounds", abs(ossBounds.left - privacyBounds.left) <= 2f && abs(ossBounds.right - privacyBounds.right) <= 2f)
    }

    @Test
    fun wideLayoutUsesMultiColumnAndKeepsRelatedControlsTogether() {
        val recorder = RecordingCallbacks()
        setSettingsContent(recorder, width = 840.dp, height = 5000.dp)

        // Row 1: API Key beside Max Concurrent Requests
        val keyCard = nodeForTag(SettingsTestTags.HORDE_KEY_CARD).boundsInRoot
        val maxConcurrentCard = nodeForTag(SettingsTestTags.HORDE_MAX_CONCURRENT_CARD).boundsInRoot
        assertTrue("Wide layout places API Key and Max Concurrent side-by-side", abs(keyCard.top - maxConcurrentCard.top) <= 2f)
        assertTrue("API Key column ends before Max Concurrent column", keyCard.right < maxConcurrentCard.left)

        // Text field + Save button remain paired in the same row inside API Key card
        val keyInput = nodeForTag("horde_api_key_input").boundsInRoot
        val saveKeyBtn = nodeForTag("save_horde_api_key_button").boundsInRoot
        assertTrue("Save button stays beside API Key field", saveKeyBtn.left >= keyInput.right)
        assertTrue("API Key field + Save button stay inside card", keyInput.left >= keyCard.left && saveKeyBtn.right <= keyCard.right)

        // Server address trigger and shared key header button stay inside API Key card
        val serverTrigger = nodeForTag(SettingsTestTags.HORDE_SERVER_ADDRESS_TRIGGER).boundsInRoot
        assertTrue("Server trigger stays inside API Key card", serverTrigger.left >= keyCard.left && serverTrigger.right <= keyCard.right)
        val sharedKeyHeaderBtn = nodeForTag(SettingsTestTags.API_KEY_SHARED_KEY_BUTTON).boundsInRoot
        assertTrue("Shared key header button stays inside API Key card", sharedKeyHeaderBtn.left >= keyCard.left && sharedKeyHeaderBtn.right <= keyCard.right)

        // Max Concurrent Requests groups label/value/slider/input inside Row 1 Column 2
        val maxConcurrentLabel = nodeForTag(SettingsTestTags.HORDE_MAX_CONCURRENT_LABEL).boundsInRoot
        val maxConcurrentValue = nodeForTag(SettingsTestTags.HORDE_MAX_CONCURRENT_VALUE).boundsInRoot
        val maxConcurrentSlider = nodeForTag(SettingsTestTags.HORDE_MAX_CONCURRENT_SLIDER).boundsInRoot
        val maxConcurrentInput = nodeForTag(SettingsTestTags.HORDE_MAX_CONCURRENT_INPUT).boundsInRoot
        assertTrue(
            "Max Concurrent label, value, slider, and numeric input remain grouped within the same column",
            maxConcurrentLabel.left >= maxConcurrentCard.left &&
                maxConcurrentValue.right <= maxConcurrentCard.right &&
                maxConcurrentSlider.left >= maxConcurrentCard.left &&
                maxConcurrentSlider.right < maxConcurrentInput.left &&
                maxConcurrentInput.right <= maxConcurrentCard.right,
        )

        // Row 2: Background Collector beside Open Supported Links below Row 1
        val collectorCard = nodeForTag(SettingsTestTags.HORDE_BACKGROUND_COLLECTOR_CARD).boundsInRoot
        val linksCard = nodeForTag(SettingsTestTags.OPEN_SUPPORTED_LINKS_ROW).boundsInRoot
        assertTrue("Row 2 sits below Row 1", collectorCard.top >= keyCard.bottom - 2f && collectorCard.top >= maxConcurrentCard.bottom - 2f)
        assertTrue("Wide layout places Background Collector beside Supported Links", abs(collectorCard.top - linksCard.top) <= 2f)
        assertTrue("Background Collector column ends before Supported Links column", collectorCard.right < linksCard.left)

        // Interface & Controls multi-column grids render in left-to-right reading order
        composeTestRule.onNodeWithTag(SettingsTestTags.INTERFACE_SELECTORS_GRID).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.INTERFACE_TOGGLES_GRID).assertIsDisplayed()

        val appIconBounds = nodeForTag(SettingsTestTags.APP_ICON_ROW).boundsInRoot
        val navCardBounds = nodeForTag(SettingsTestTags.INTERFACE_NAV_CARD).boundsInRoot
        assertTrue("App Icon and Navigation align in first row", abs(appIconBounds.top - navCardBounds.top) <= 2f)
        assertTrue("App Icon appears to the left of Navigation", appIconBounds.right < navCardBounds.left)

        // Civitai field + Save stay together and align with section insets
        val civitaiCard = nodeForTag(SettingsTestTags.CIVITAI_KEY_CARD).boundsInRoot
        val civitaiInput = nodeForTag(SettingsTestTags.CIVITAI_KEY_INPUT).boundsInRoot
        val civitaiBtn = nodeForTag(SettingsTestTags.SAVE_CIVITAI_KEY_BUTTON).boundsInRoot
        assertTrue("Civitai Save button stays beside Civitai input", civitaiBtn.left >= civitaiInput.right)
        assertTrue("Civitai card left aligns with AI Horde card left", abs(civitaiCard.left - keyCard.left) <= 2f)

        // Notifications and Licenses & Privacy use multi-column layout on wide screens
        composeTestRule.onNodeWithTag(SettingsTestTags.NOTIFICATIONS_GRID).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.LEGAL_GRID).performScrollTo().assertIsDisplayed()
        val ossBounds = nodeForTag(SettingsTestTags.OPEN_OSS_LICENSES_ROW).boundsInRoot
        val privacyBounds = nodeForTag(SettingsTestTags.OPEN_PRIVACY_LEGAL_ROW).boundsInRoot
        assertTrue("Legal action cards sit side-by-side on wide width", abs(ossBounds.top - privacyBounds.top) <= 2f)
        assertTrue("Open Source Licenses appears left of Privacy & Legal", ossBounds.right < privacyBounds.left)
    }

    @Test
    fun existingSettingsControlsRemainFunctional() {
        val recorder = RecordingCallbacks()
        setSettingsContent(recorder, width = 412.dp)

        // Save Horde API key
        composeTestRule.onNodeWithTag("horde_api_key_input").performTextReplacement("my-secret-horde-key")
        composeTestRule.onNodeWithTag("save_horde_api_key_button").performClick()
        assertEquals(listOf("my-secret-horde-key"), recorder.savedHordeKeys)

        // Expand server address editor and apply custom URL
        composeTestRule.onNodeWithTag(SettingsTestTags.HORDE_SERVER_ADDRESS_TRIGGER).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("server_url_input").performTextReplacement("https://custom.horde.test/api/v2/")
        composeTestRule.onNodeWithTag("apply_server_url_button").performClick()
        assertEquals(listOf("https://custom.horde.test/api/v2/"), recorder.savedApiUrls)

        // Reset server URL to default
        composeTestRule.onNodeWithTag(SettingsTestTags.HORDE_SERVER_RESET_BUTTON).performClick()
        composeTestRule.waitForIdle()
        assertEquals(
            listOf("https://custom.horde.test/api/v2/", "https://aihorde.net/api/v2/"),
            recorder.savedApiUrls,
        )

        // Max Concurrent Requests defaults to 30 (no Unlimited option), snaps slider to multiples of 5, and accepts any 1..30 in input field
        composeTestRule.onNodeWithTag(SettingsTestTags.HORDE_MAX_CONCURRENT_VALUE)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Unlimited").assertDoesNotExist()
        composeTestRule.onNodeWithText("30 requests").assertIsDisplayed()
        val setProgress = composeTestRule.onNodeWithTag(SettingsTestTags.HORDE_MAX_CONCURRENT_SLIDER)
            .performScrollTo()
            .fetchSemanticsNode()
            .config[SemanticsActions.SetProgress]
            .action
        assertTrue(setProgress != null)
        // 12f snaps to nearest multiple of 5 (10)
        assertEquals(true, setProgress?.invoke(12f))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("10 requests").assertIsDisplayed()

        // Direct numeric input accepts arbitrary integer 1..30 without snapping to 5s
        composeTestRule.onNodeWithTag(SettingsTestTags.HORDE_MAX_CONCURRENT_INPUT)
            .performScrollTo()
            .performTextReplacement("17")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("17 requests").assertIsDisplayed()
        assertEquals(17, recorder.currentSettings.maxConcurrentRequests)

        // Out-of-range numeric input clamps to 30
        composeTestRule.onNodeWithTag(SettingsTestTags.HORDE_MAX_CONCURRENT_INPUT)
            .performTextReplacement("99")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("30 requests").assertIsDisplayed()
        assertEquals(30, recorder.currentSettings.maxConcurrentRequests)

        // Background collector auto-start tri-state selector
        assertEquals(BackgroundCollectorAutoMode.NO, recorder.currentSettings.backgroundCollectorAutoMode)
        composeTestRule.onNodeWithTag(SettingsTestTags.HORDE_BACKGROUND_COLLECTOR_CARD).performScrollTo()
        composeTestRule.onNodeWithText("Yes").performScrollTo().performClick()
        assertEquals(BackgroundCollectorAutoMode.YES, recorder.currentSettings.backgroundCollectorAutoMode)
        composeTestRule.onNodeWithText("Last State").performScrollTo().performClick()
        assertEquals(BackgroundCollectorAutoMode.REMEMBER_LAST, recorder.currentSettings.backgroundCollectorAutoMode)
        composeTestRule.onNodeWithText("No").performScrollTo().performClick()
        assertEquals(BackgroundCollectorAutoMode.NO, recorder.currentSettings.backgroundCollectorAutoMode)

        // Toggle Model previews preference
        composeTestRule.onNodeWithText("Model previews").performScrollTo().performClick()
        assertEquals(false, recorder.currentSettings.showModelPreviews)

        // Toggle Lock style size preference
        composeTestRule.onNodeWithText("Lock style size").performScrollTo().performClick()
        assertEquals(true, recorder.currentSettings.lockStyleSize)

        // Toggle Remember collapsed sections preference
        assertEquals(true, recorder.currentSettings.persistCollapsedSections)
        composeTestRule.onNodeWithTag(SettingsTestTags.INTERFACE_PERSIST_SECTIONS_TOGGLE).performScrollTo().performClick()
        assertEquals(false, recorder.currentSettings.persistCollapsedSections)

        // Select 1 gallery column and verify square chip dimensions
        (1..6).forEach { count ->
            composeTestRule
                .onNodeWithTag("gallery_columns_chip_$count", useUnmergedTree = true)
                .performScrollTo()
            val node = nodeForTag("gallery_columns_chip_$count")
            assertTrue(
                "Gallery column chip $count layout size should be square (was ${node.size.width}x${node.size.height})",
                abs(node.size.width - node.size.height) <= 2,
            )
            val bounds = node.boundsInRoot
            assertTrue(
                "Gallery column chip $count should be square (was ${bounds.width}x${bounds.height})",
                abs(bounds.width - bounds.height) <= 2f,
            )
        }
        composeTestRule.onNodeWithText("1").performScrollTo().performClick()
        assertEquals(1, recorder.currentSettings.galleryColumns)

        // Gallery delete confirmation preference
        composeTestRule.onNodeWithTag(SettingsTestTags.INTERFACE_GALLERY_DELETE_CARD).performScrollTo()
        composeTestRule.onNodeWithTag(SettingsTestTags.galleryDeleteChip(GalleryDeleteImagePreference.REMOVE_ONLY))
            .performScrollTo()
            .performClick()
        assertEquals(GalleryDeleteImagePreference.REMOVE_ONLY, recorder.currentSettings.galleryDeleteImagePreference)
        composeTestRule.onNodeWithTag(SettingsTestTags.galleryDeleteChip(GalleryDeleteImagePreference.ASK))
            .performScrollTo()
            .performClick()
        assertEquals(GalleryDeleteImagePreference.ASK, recorder.currentSettings.galleryDeleteImagePreference)

        // Failed-result delete confirmation toggle
        composeTestRule.onNodeWithTag(SettingsTestTags.INTERFACE_CONFIRM_DELETE_ERROR_TOGGLE)
            .performScrollTo()
            .performClick()
        assertEquals(false, recorder.currentSettings.confirmDeleteGalleryError)
        composeTestRule.onNodeWithTag(SettingsTestTags.INTERFACE_CONFIRM_DELETE_ERROR_TOGGLE)
            .performScrollTo()
            .performClick()
        assertEquals(true, recorder.currentSettings.confirmDeleteGalleryError)

        // Save Civitai API key
        composeTestRule.onNodeWithTag(SettingsTestTags.CIVITAI_KEY_INPUT).performScrollTo().performTextReplacement("civ-123")
        composeTestRule.onNodeWithTag(SettingsTestTags.SAVE_CIVITAI_KEY_BUTTON).performClick()
        assertEquals(listOf("civ-123"), recorder.savedCivitaiKeys)

        // Civitai link opening preference
        composeTestRule.onNodeWithTag(SettingsTestTags.CIVITAI_LINK_PREF_CARD).performScrollTo()
        composeTestRule.onNodeWithText(CivitaiLinkOpenPreference.WEBVIEW.label).performScrollTo().performClick()
        assertEquals(CivitaiLinkOpenPreference.WEBVIEW, recorder.currentSettings.civitaiLinkPreference)
        composeTestRule.onNodeWithText(CivitaiLinkOpenPreference.BROWSER.label).performScrollTo().performClick()
        assertEquals(CivitaiLinkOpenPreference.BROWSER, recorder.currentSettings.civitaiLinkPreference)

        // Reset Styles Repos
        composeTestRule.onNodeWithTag(SettingsTestTags.STYLES_RESET_BUTTON).performScrollTo().performClick()
        assertEquals(1, recorder.resetStylesCalls)

        // Clear Styles Cache
        composeTestRule.onNodeWithTag(SettingsTestTags.CLEAR_STYLES_CACHE_BUTTON).performScrollTo().performClick()
        assertEquals(1, recorder.clearStylesCacheCalls)

        // Storage actions
        composeTestRule.onNodeWithTag(SettingsTestTags.STORAGE_HIDE_MEDIA_TOGGLE).performScrollTo().performClick()
        assertEquals(true, recorder.currentSettings.preventMediaIndexing)
        composeTestRule.onNodeWithTag(SettingsTestTags.STORAGE_MOVE_EXTERNAL_BUTTON).performScrollTo().performClick()
        assertEquals(1, recorder.moveExternalCalls)

        composeTestRule.onNodeWithTag(SettingsTestTags.STORAGE_SHARE_METADATA_CARD).performScrollTo()
        composeTestRule.onNodeWithText(ShareMetadataPreference.ALWAYS_STRIP.label).performScrollTo().performClick()
        assertEquals(ShareMetadataPreference.ALWAYS_STRIP, recorder.currentSettings.shareMetadataPreference)

        composeTestRule.onNodeWithTag(SettingsTestTags.STORAGE_EMBED_METADATA_TOGGLE).performScrollTo().performClick()
        assertEquals(false, recorder.currentSettings.embedMetadataOnSave)
        assertEquals(ShareMetadataPreference.ASK, recorder.currentSettings.shareMetadataPreference)

        // Database actions
        composeTestRule.onNodeWithTag(SettingsTestTags.DB_EXPORT_BUTTON).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(SettingsTestTags.DB_IMPORT_BUTTON).performScrollTo().performClick()
        assertEquals(1, recorder.exportCalls)
        assertEquals(1, recorder.importCalls)

        // Legal modal opens cleanly
        composeTestRule.onNodeWithTag(SettingsTestTags.OPEN_OSS_LICENSES_ROW).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Jetpack Compose & Material 3").assertIsDisplayed()
        composeTestRule.onNodeWithText("Close").performClick()
    }

    @Test
    fun aiNoticeDisplaysUpdatedModelListWithProviders() {
        val recorder = RecordingCallbacks(AppSettings(aiNoticeDismissed = false))
        setSettingsContent(recorder, width = 412.dp, height = 1000.dp)

        composeTestRule.onNodeWithTag(SettingsTestTags.AI_NOTICE_CARD).assertIsDisplayed()
        composeTestRule.onNodeWithText("via Google AI Studio", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Grok (via grok.com)", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Claude (via duck.ai)", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("models/gemini-4-hydrogen", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText(BuildConfig.AI_ATTRIBUTION_MODEL, substring = true).assertIsDisplayed()
    }

    @Test
    fun appIconDialogDisplaysAllCustomIconsAndSelectsChoice() {
        val recorder = RecordingCallbacks()
        setSettingsContent(recorder, width = 412.dp, height = 1000.dp)

        composeTestRule.onNodeWithTag(SettingsTestTags.APP_ICON_ROW).performScrollTo().performClick()
        composeTestRule.waitForIdle()

        net.hordeslop.studio.domain.LauncherIconChoice.entries.forEach { choice ->
            composeTestRule
                .onNodeWithTag("launcher_icon_option_${choice.storageKey}")
                .performScrollTo()
                .assertIsDisplayed()
        }

        composeTestRule
            .onNodeWithTag("launcher_icon_option_${net.hordeslop.studio.domain.LauncherIconChoice.CRYSTAL_ORB.storageKey}")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(net.hordeslop.studio.domain.LauncherIconChoice.CRYSTAL_ORB, recorder.currentSettings.launcherIcon)
    }

    @Test
    fun responsiveActionButtonPairsStackVerticallyOnNarrowWidth() {
        val narrowRecorder = RecordingCallbacks()
        setSettingsContent(narrowRecorder, width = 360.dp, height = 5500.dp)

        // Styles Repo: Add Repo stacks above Reset on narrow width
        val narrowReset = nodeForTag(SettingsTestTags.STYLES_RESET_BUTTON).boundsInRoot
        val narrowAdd = nodeForTag(SettingsTestTags.STYLES_ADD_BUTTON).boundsInRoot
        assertTrue("Narrow width stacks Add Repo above Reset", narrowAdd.bottom <= narrowReset.top + 1f)
        assertTrue("Narrow Styles buttons share aligned edges", abs(narrowAdd.left - narrowReset.left) <= 2f && abs(narrowAdd.right - narrowReset.right) <= 2f)

        // Storage: Downloads stacks above Internal on narrow width
        val narrowDownloads = nodeForTag(SettingsTestTags.STORAGE_DOWNLOADS_BUTTON).boundsInRoot
        val narrowInternal = nodeForTag(SettingsTestTags.STORAGE_INTERNAL_BUTTON).boundsInRoot
        assertTrue("Narrow width stacks Downloads above Internal", narrowDownloads.bottom <= narrowInternal.top + 1f)
        assertTrue("Narrow Storage buttons share aligned edges", abs(narrowDownloads.left - narrowInternal.left) <= 2f && abs(narrowDownloads.right - narrowInternal.right) <= 2f)

        // Database: Export stacks above Import on narrow width
        val narrowExport = nodeForTag(SettingsTestTags.DB_EXPORT_BUTTON).boundsInRoot
        val narrowImport = nodeForTag(SettingsTestTags.DB_IMPORT_BUTTON).boundsInRoot
        assertTrue("Narrow width stacks Export above Import", narrowExport.bottom <= narrowImport.top + 1f)
        assertTrue("Narrow Database buttons share aligned edges", abs(narrowExport.left - narrowImport.left) <= 2f && abs(narrowExport.right - narrowImport.right) <= 2f)
    }

    @Test
    fun responsiveActionButtonPairsAlignInRowOnWideWidth() {
        val wideRecorder = RecordingCallbacks()
        setSettingsContent(wideRecorder, width = 840.dp, height = 4200.dp)

        // Styles Repo: Reset sits left of Add Repo on wide width
        val wideReset = nodeForTag(SettingsTestTags.STYLES_RESET_BUTTON).boundsInRoot
        val wideAdd = nodeForTag(SettingsTestTags.STYLES_ADD_BUTTON).boundsInRoot
        assertTrue("Wide width aligns Reset and Add Repo top edges", abs(wideReset.top - wideAdd.top) <= 2f)
        assertTrue("Wide width places Reset left of Add Repo", wideReset.right < wideAdd.left)

        // Storage: Downloads sits left of Internal on wide width
        val wideDownloads = nodeForTag(SettingsTestTags.STORAGE_DOWNLOADS_BUTTON).boundsInRoot
        val wideInternal = nodeForTag(SettingsTestTags.STORAGE_INTERNAL_BUTTON).boundsInRoot
        assertTrue("Wide width aligns Downloads and Internal top edges", abs(wideDownloads.top - wideInternal.top) <= 2f)
        assertTrue("Wide width places Downloads left of Internal", wideDownloads.right < wideInternal.left)

        // Database: Export sits left of Import on wide width
        val wideExport = nodeForTag(SettingsTestTags.DB_EXPORT_BUTTON).boundsInRoot
        val wideImport = nodeForTag(SettingsTestTags.DB_IMPORT_BUTTON).boundsInRoot
        assertTrue("Wide width aligns Export and Import top edges", abs(wideExport.top - wideImport.top) <= 2f)
        assertTrue("Wide width places Export left of Import", wideExport.right < wideImport.left)
    }

    @Test
    fun galleryNsfwSelectorDefaultsToBlurAndUpdatesPreference() {
        val recorder = RecordingCallbacks()
        setSettingsContent(recorder, width = 412.dp, height = 1200.dp)

        assertEquals(GalleryNsfwDisplayMode.BLUR, recorder.currentSettings.galleryNsfwDisplayMode)
        composeTestRule.onNodeWithTag(SettingsTestTags.INTERFACE_GALLERY_NSFW_CARD)
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag(SettingsTestTags.galleryNsfwChip(GalleryNsfwDisplayMode.SHOW_ALL))
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(GalleryNsfwDisplayMode.SHOW_ALL, recorder.currentSettings.galleryNsfwDisplayMode)

        composeTestRule.onNodeWithTag(SettingsTestTags.galleryNsfwChip(GalleryNsfwDisplayMode.HIDE))
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(GalleryNsfwDisplayMode.HIDE, recorder.currentSettings.galleryNsfwDisplayMode)

        composeTestRule.onNodeWithTag(SettingsTestTags.galleryNsfwChip(GalleryNsfwDisplayMode.BLUR))
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(GalleryNsfwDisplayMode.BLUR, recorder.currentSettings.galleryNsfwDisplayMode)
    }

    @Test
    fun pinNonSdModelsToggleUpdatesPreference() {
        val recorder = RecordingCallbacks()
        setSettingsContent(recorder, width = 412.dp, height = 1200.dp)

        assertEquals(false, recorder.currentSettings.pinNonSdModels)
        composeTestRule.onNodeWithTag(SettingsTestTags.INTERFACE_PIN_NON_SD_TOGGLE)
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(true, recorder.currentSettings.pinNonSdModels)
    }

    @Test
    fun serverEditIconIsCompactNextToHostAndCollapsedByDefault() {
        val recorder = RecordingCallbacks()
        setSettingsContent(recorder, width = 840.dp, height = 4200.dp)

        // Editor stays collapsed until tapped
        composeTestRule.onNodeWithTag(SettingsTestTags.HORDE_SERVER_SECTION).assertDoesNotExist()

        val keyCard = nodeForTag(SettingsTestTags.HORDE_KEY_CARD).boundsInRoot
        val trigger = nodeForTag(SettingsTestTags.HORDE_SERVER_ADDRESS_TRIGGER).boundsInRoot
        val sharedKeyBtn = nodeForTag(SettingsTestTags.API_KEY_SHARED_KEY_BUTTON).boundsInRoot
        val minTouchPx = with(composeTestRule.density) { SettingsLayoutSpec.MinTouchTarget.toPx() }

        assertTrue("Trigger meets minimum accessible touch target height", trigger.height >= minTouchPx - 1f)
        assertTrue("Trigger meets minimum accessible touch target width", trigger.width >= minTouchPx - 1f)
        assertTrue("Shared key button meets minimum accessible touch target height", sharedKeyBtn.height >= minTouchPx - 1f)
        assertTrue("Shared key button meets minimum accessible touch target width", sharedKeyBtn.width >= minTouchPx - 1f)

        // Header buttons stay inside API Key card and shared key button is beside server trigger
        assertTrue("Server trigger stays inside API Key card", trigger.right <= keyCard.right && trigger.left >= keyCard.left)
        assertTrue("Shared key button is to the left of server trigger", sharedKeyBtn.right <= trigger.left + 1f)
        assertTrue("Shared key button stays inside API Key card", sharedKeyBtn.left >= keyCard.left)

        val editIconBounds = composeTestRule.onNodeWithContentDescription(
            "Edit server address",
            useUnmergedTree = true,
        ).fetchSemanticsNode().boundsInRoot
        assertTrue("Edit icon is displayed", editIconBounds.width > 0f)

        // Tapping opens editor and updates icon description
        composeTestRule.onNodeWithTag(SettingsTestTags.HORDE_SERVER_ADDRESS_TRIGGER, useUnmergedTree = true)
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTestTags.HORDE_SERVER_SECTION).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(
            "Close server address editor",
            useUnmergedTree = true,
        ).assertIsDisplayed()

        // Tapping again collapses editor
        composeTestRule.onNodeWithTag(SettingsTestTags.HORDE_SERVER_ADDRESS_TRIGGER, useUnmergedTree = true)
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTestTags.HORDE_SERVER_SECTION).assertDoesNotExist()

        // Shared key button opens dialog
        composeTestRule.onNodeWithTag(SettingsTestTags.API_KEY_SHARED_KEY_BUTTON, useUnmergedTree = true)
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTestTags.SHARED_KEY_DIALOG).assertIsDisplayed()
    }

    @Test
    fun listDisplaySelectorUpdatesUnifiedPreference() {
        val recorder = RecordingCallbacks(
            initialSettings = AppSettings(listDisplayMode = ListDisplayMode.SCROLL),
        )
        setSettingsContent(recorder, width = 840.dp, height = 4200.dp)

        composeTestRule.onNodeWithTag(SettingsTestTags.INTERFACE_LIST_DISPLAY_CARD)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.listDisplayChip(ListDisplayMode.PAGED))
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(ListDisplayMode.PAGED, recorder.currentSettings.listDisplayMode)
        assertTrue(recorder.currentSettings.galleryPagedMode)
        assertTrue(recorder.currentSettings.workersPagedMode)
    }

    @Test
    fun modelSelectionDispatchSelectorUpdatesSetting() {
        val recorder = RecordingCallbacks(
            initialSettings = AppSettings(modelSelectionDispatchMode = ModelSelectionDispatchMode.HORDE_CHOSEN),
        )
        setSettingsContent(recorder, width = 840.dp, height = 4200.dp)

        composeTestRule.onNodeWithTag(SettingsTestTags.MODEL_SELECTION_DISPATCH_CARD)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.modelSelectionChip(ModelSelectionDispatchMode.APP_CHOSEN))
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(ModelSelectionDispatchMode.APP_CHOSEN, recorder.currentSettings.modelSelectionDispatchMode)
    }

    @Test
    fun navigationCardShowsRenamedLabelsAndEnablesCustomizeOnlyForBottomAndAdaptive() {
        val recorder = RecordingCallbacks(
            initialSettings = AppSettings(navLayout = NavLayoutMode.BOTTOM),
        )
        setSettingsContent(recorder, width = 840.dp, height = 4200.dp)

        composeTestRule.onNodeWithTag(SettingsTestTags.INTERFACE_NAV_CARD)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Bottom").assertIsDisplayed()
        composeTestRule.onNodeWithText("Drawer").assertIsDisplayed()
        composeTestRule.onNodeWithText("Adaptive").assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.INTERFACE_NAV_CUSTOMIZE_BUTTON)
            .assertIsEnabled()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(SettingsTestTags.NAV_CUSTOMIZE_DIALOG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.navItemStyleChip(NavItemStyle.TEXT_ONLY))
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag(SettingsTestTags.navDestinationToggle(ActivityDestination.MODELS))
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(NavItemStyle.TEXT_ONLY, recorder.currentSettings.navItemStyle)
        assertTrue(ActivityDestination.MODELS in recorder.currentSettings.navDestinations)

        composeTestRule.onNodeWithTag(SettingsTestTags.NAV_CUSTOMIZE_RESET_BUTTON).performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavItemStyle.IMAGES_AND_TEXT, recorder.currentSettings.navItemStyle)
        assertFalse(ActivityDestination.MODELS in recorder.currentSettings.navDestinations)

        composeTestRule.onNodeWithTag(SettingsTestTags.navDestinationToggle(ActivityDestination.MAIN))
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertFalse(ActivityDestination.MAIN in recorder.currentSettings.navDestinations)
        composeTestRule.onNodeWithTag(SettingsTestTags.navDestinationToggle(ActivityDestination.SETTINGS))
            .performScrollTo()
            .assertIsNotEnabled()

        composeTestRule.onNodeWithTag(SettingsTestTags.NAV_CUSTOMIZE_DONE_BUTTON).performClick()
        composeTestRule.onNodeWithText("Drawer").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTestTags.INTERFACE_NAV_CUSTOMIZE_BUTTON)
            .assertIsNotEnabled()
    }

    @Test
    fun categoryAndModelPresetsModalSavesResetsAndRemovesPresets() {
        val recorder = RecordingCallbacks(
            initialSettings = AppSettings(
                modelPresets = mapOf(
                    "Pony Diffusion V6 XL" to UserModelPreset(
                        steps = 32,
                        cfg = 6.0f,
                        sampler = "k_euler_a",
                        scheduler = "karras",
                        clipSkip = 2,
                        width = 832,
                        height = 1216,
                    ),
                ),
            ),
        )
        setSettingsContent(recorder, width = 840.dp, height = 4200.dp)

        composeTestRule.onNodeWithTag(SettingsTestTags.MODEL_CATEGORY_PRESETS_ROW)
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(SettingsTestTags.MODEL_CATEGORY_PRESETS_DIALOG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.categoryPresetSaveButton(ModelBaselineKind.PONY))
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertTrue(recorder.currentSettings.categoryPresets.containsKey(ModelBaselineKind.PONY))

        composeTestRule.onNodeWithTag(SettingsTestTags.categoryPresetResetButton(ModelBaselineKind.PONY))
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertFalse(recorder.currentSettings.categoryPresets.containsKey(ModelBaselineKind.PONY))

        composeTestRule.onNodeWithTag(SettingsTestTags.modelPresetDeleteButton("Pony Diffusion V6 XL"))
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertFalse(recorder.currentSettings.modelPresets.containsKey("Pony Diffusion V6 XL"))
    }

    @Test
    fun appStorageButtonOpensConfirmationModalWithoutImmediateMutation() {
        val recorder = RecordingCallbacks()
        setSettingsContent(
            recorder = recorder,
            width = 412.dp,
            height = 1000.dp,
            appStorageVolumeProvider = { emptyList() },
        )

        composeTestRule.onNodeWithText("Use Internal Storage").assertDoesNotExist()
        composeTestRule.onNodeWithTag(SettingsTestTags.STORAGE_INTERNAL_BUTTON)
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        assertFalse(recorder.currentSettings.keepImagesInInternalStorage)
        composeTestRule.onNodeWithTag(SettingsTestTags.APP_STORAGE_DIALOG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.APP_STORAGE_WARNING_CARD)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("uninstall", substring = true, ignoreCase = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.APP_STORAGE_VOLUME_SELECTOR).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SettingsTestTags.APP_STORAGE_FALLBACK_WARNING)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.APP_STORAGE_CLOUD_TIP)
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag(SettingsTestTags.APP_STORAGE_ROUND_SYNC_LINK)
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag(SettingsTestTags.APP_STORAGE_RSAF_LINK)
            .performScrollTo()
            .performClick()
        assertEquals(
            listOf(AppStorageVolumes.ROUND_SYNC_URL, AppStorageVolumes.RSAF_URL),
            recorder.openedUrls,
        )

        composeTestRule.onNodeWithTag(SettingsTestTags.APP_STORAGE_CANCEL_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTestTags.APP_STORAGE_DIALOG).assertDoesNotExist()
        assertFalse(recorder.currentSettings.keepImagesInInternalStorage)

        composeTestRule.onNodeWithTag(SettingsTestTags.STORAGE_INTERNAL_BUTTON)
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTestTags.APP_STORAGE_CONFIRM_BUTTON).performClick()
        composeTestRule.waitForIdle()

        assertTrue(recorder.currentSettings.keepImagesInInternalStorage)
        assertNull(recorder.currentSettings.appStorageVolumePath)
        composeTestRule.onNodeWithText("Saving to: Internal App Storage", substring = false)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun appStorageDialogShowsRemovableVolumeSelectorAndNoticeWhenMounted() {
        val sdPath = "/storage/1234-5678/Android/data/net.hordeslop.studio/files"
        val recorder = RecordingCallbacks()
        setSettingsContent(
            recorder = recorder,
            width = 412.dp,
            height = 1000.dp,
            appStorageVolumeProvider = {
                listOf(
                    AppStorageVolumeOption(
                        volumePath = sdPath,
                        label = "SanDisk SD",
                        description = sdPath,
                        isRemovable = true,
                    ),
                )
            },
        )

        composeTestRule.onNodeWithTag(SettingsTestTags.STORAGE_INTERNAL_BUTTON)
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(SettingsTestTags.APP_STORAGE_VOLUME_SELECTOR)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.APP_STORAGE_VOLUME_INTERNAL)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.APP_STORAGE_REMOVABLE_NOTICE)
            .assertDoesNotExist()

        composeTestRule.onNodeWithTag(SettingsTestTags.appStorageRemovableVolumeOption(0))
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(SettingsTestTags.APP_STORAGE_REMOVABLE_NOTICE)
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag(SettingsTestTags.APP_STORAGE_CONFIRM_BUTTON).performClick()
        composeTestRule.waitForIdle()

        assertTrue(recorder.currentSettings.keepImagesInInternalStorage)
        assertEquals(sdPath, recorder.currentSettings.appStorageVolumePath)
        assertEquals("SanDisk SD", recorder.currentSettings.appStorageVolumeLabel)
        composeTestRule.onNodeWithText("Saving to: App Storage (SanDisk SD)", substring = false)
            .performScrollTo()
            .assertIsDisplayed()
    }
}
