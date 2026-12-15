package net.hordeslop.studio.ui

import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.AppContainer
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import net.hordeslop.studio.domain.AttachedLora
import net.hordeslop.studio.domain.AttachedTi
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.HordeJob
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.ParsedImageMetadata
import net.hordeslop.studio.domain.SettingsSectionKey
import net.hordeslop.studio.ui.screens.ImageMetadataViewerModal
import net.hordeslop.studio.ui.screens.SettingsScreen
import net.hordeslop.studio.ui.screens.SettingsTestTags
import net.hordeslop.studio.ui.screens.StudioScreen
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1000dp-h5000dp-mdpi")
class CollapsibleSectionsPersistenceTest {

    private val composeTestRule = createComposeRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain
        .outerRule(ComposeCleanupRule())
        .around(composeTestRule)

    private lateinit var app: HordecraftApp

    @Before
    fun setUp() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        app.container.settingsStore.setPersistCollapsedSections(true, CollapsibleSectionsState())
        app.container.updateCollapsibleSections { CollapsibleSectionsState() }
        app.container.currentSettings.set(app.container.settingsStore.settings.first())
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

    @Test
    fun sectionStatesShareAcrossViewModelsAndPersistWhenEnabled() = runBlocking {
        val vmStudio = MainViewModel(app)
        val vmSettings = MainViewModel(app)

        vmStudio.updateCollapsibleSections {
            it.copy(
                studioPromptCollapsed = true,
                studioModelsCollapsed = true,
                studioSamplingCollapsed = true,
                studioAdvancedCollapsed = false,
                studioPostProcessingCollapsed = false,
                studioHordeSettingsCollapsed = false,
                studioLorasCollapsed = false,
                studioInlineFavoritesCollapsed = false,
                studioQueueCollapsed = true,
                collapsedLoraIds = setOf("lora_1"),
                collapsedTiIds = setOf("ti_1"),
                galleryRawMetadataExpanded = true,
            )
        }
        vmSettings.toggleSettingsSection(SettingsSectionKey.AI_HORDE)
        vmSettings.toggleSettingsSection(SettingsSectionKey.LEGAL)

        val expected = CollapsibleSectionsState(
            studioPromptCollapsed = true,
            studioModelsCollapsed = true,
            studioSamplingCollapsed = true,
            studioAdvancedCollapsed = false,
            studioPostProcessingCollapsed = false,
            studioHordeSettingsCollapsed = false,
            studioLorasCollapsed = false,
            studioInlineFavoritesCollapsed = false,
            studioQueueCollapsed = true,
            collapsedLoraIds = setOf("lora_1"),
            collapsedTiIds = setOf("ti_1"),
            settingsAiHordeCollapsed = true,
            settingsLegalCollapsed = true,
            galleryRawMetadataExpanded = true,
        )
        assertEquals(expected, vmStudio.collapsibleSections.value)
        assertEquals(expected, vmSettings.collapsibleSections.value)

        // Wait for DataStore write and verify a fresh AppContainer (simulated app restart) restores it
        awaitCondition {
            app.container.settingsStore.settings.first().collapsibleSections == expected
        }

        val restartedContainer = AppContainer(app)
        awaitCondition {
            restartedContainer.collapsibleSections.value == expected
        }
        assertEquals(expected, restartedContainer.collapsibleSections.value)
    }

    @Test
    fun disablingPersistenceKeepsInMemoryStateAcrossScreensAndResetsOnRestart() = runBlocking {
        val vm1 = MainViewModel(app)
        val vm2 = MainViewModel(app)

        vm1.setPersistCollapsedSections(false)
        awaitCondition {
            !app.container.settingsStore.settings.first().persistCollapsedSections
        }

        vm1.updateCollapsibleSections {
            it.copy(
                studioPromptCollapsed = true,
                studioAdvancedCollapsed = false,
                settingsStorageCollapsed = true,
                galleryRawMetadataExpanded = true,
            )
        }

        // Still remembered across screens/ViewModels in memory
        assertTrue(vm2.collapsibleSections.value.studioPromptCollapsed)
        assertFalse(vm2.collapsibleSections.value.studioAdvancedCollapsed)
        assertTrue(vm2.collapsibleSections.value.settingsStorageCollapsed)
        assertTrue(vm2.collapsibleSections.value.galleryRawMetadataExpanded)

        // Fresh AppContainer (simulated app restart) restores defaults
        val restartedContainer = AppContainer(app)
        delay(100L)
        assertEquals(CollapsibleSectionsState(), restartedContainer.collapsibleSections.value)
        assertFalse(restartedContainer.settingsStore.settings.first().persistCollapsedSections)
    }

    @Test
    fun enablingPersistenceSavesCurrentInMemorySections() = runBlocking {
        val vm = MainViewModel(app)
        vm.setPersistCollapsedSections(false)
        awaitCondition {
            !app.container.settingsStore.settings.first().persistCollapsedSections
        }

        vm.updateCollapsibleSections {
            it.copy(
                studioModelsCollapsed = true,
                settingsNotificationsCollapsed = true,
            )
        }

        // Now turn persistence ON -> current in-memory state should be persisted immediately
        vm.setPersistCollapsedSections(true)
        awaitCondition {
            val s = app.container.settingsStore.settings.first()
            s.persistCollapsedSections &&
                s.collapsibleSections.studioModelsCollapsed &&
                s.collapsibleSections.settingsNotificationsCollapsed
        }

        val restartedContainer = AppContainer(app)
        awaitCondition {
            restartedContainer.collapsibleSections.value.studioModelsCollapsed &&
                restartedContainer.collapsibleSections.value.settingsNotificationsCollapsed
        }
    }

    @Test
    fun dataStoreBackupPreservesPersistCollapsedSectionsFlag() {
        val original = AppSettings(
            persistCollapsedSections = false,
            collapsibleSections = CollapsibleSectionsState(studioPromptCollapsed = true),
        )
        val bundle = DatabaseBackupCodec.buildBundle(
            promptHistory = emptyList(),
            modelDefaults = emptyList(),
            savedImages = emptyList(),
            activeJobs = emptyList(),
            settings = original,
        )
        val decoded = DatabaseBackupCodec.decodeJson(DatabaseBackupCodec.encodeJson(bundle))
        val merged = DatabaseBackupCodec.mergeSettings(decoded.appSettings!!, AppSettings())
        assertFalse(merged.persistCollapsedSections)
        // Collapsible section map itself remains device-bound
        assertEquals(CollapsibleSectionsState(), merged.collapsibleSections)
    }

    @Test
    fun composeScreensRememberCollapsedSectionsAcrossNavigationAndExposeSettingToggle() {
        val vmStudio = MainViewModel(app)
        val vmSettings = MainViewModel(app)
        var activeTab by mutableStateOf("studio")

        val sampleLora = AttachedLora(
            id = "lora_101",
            modelId = 101L,
            name = "TestLora",
            versionName = "v1.0",
            modelVersionId = 1010L,
        )
        val sampleTi = AttachedTi(
            id = "ti_202",
            modelId = 202L,
            modelVersionId = 2020L,
            name = "TestTi",
            versionLabel = "v1.0",
        )
        val sampleJob = HordeJob(
            id = "job_1",
            requestId = "req_1",
            prompt = "test",
            negativePrompt = "",
            models = listOf("Juggernaut XL"),
            status = JobStatus.QUEUED,
            waitTimeSeconds = 5,
            queuePosition = 1,
            finished = 0,
            processing = 0,
            total = 1,
            submittedPayloadJson = "{}",
        )
        val studioState = StudioUiState(
            loras = listOf(sampleLora),
            tis = listOf(sampleTi),
        )

        composeTestRule.setContent {
            val settings by vmSettings.settings.collectAsStateWithLifecycle()
            HordecraftTheme {
                if (activeTab == "studio") {
                    StudioScreen(
                        vm = vmStudio,
                        studio = studioState,
                        settings = settings,
                        history = emptyList(),
                        jobs = listOf(sampleJob),
                    )
                } else {
                    SettingsScreen(
                        vm = vmSettings,
                        settings = settings,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Studio: collapse Prompt, Sampling, Queue; expand Advanced & LoRAs; collapse specific LoRA & TI
        composeTestRule.onNodeWithTag("studio_header_prompt").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("studio_header_advanced").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("studio_header_loras").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("studio_lora_collapse_101").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("studio_ti_collapse_202").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("studio_header_queue").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Navigate away to Settings
        activeTab = "settings"
        composeTestRule.waitForIdle()

        // Toggle "Remember collapsed sections" and collapse AI Horde section
        composeTestRule.onNodeWithTag(SettingsTestTags.INTERFACE_PERSIST_SECTIONS_TOGGLE).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.INTERFACE_PERSIST_SECTIONS_TOGGLE).performClick()
        composeTestRule.onNodeWithTag(SettingsTestTags.HEADER_AI_HORDE).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTestTags.BODY_AI_HORDE).assertDoesNotExist()

        // Navigate back to Studio -> all Studio section states are preserved!
        activeTab = "studio"
        composeTestRule.waitForIdle()
        assertTrue(vmStudio.collapsibleSections.value.studioPromptCollapsed)
        assertFalse(vmStudio.collapsibleSections.value.studioAdvancedCollapsed)
        assertFalse(vmStudio.collapsibleSections.value.studioLorasCollapsed)
        assertTrue("lora_101" in vmStudio.collapsibleSections.value.collapsedLoraIds)
        assertTrue("ti_202" in vmStudio.collapsibleSections.value.collapsedTiIds)
        assertTrue(vmStudio.collapsibleSections.value.studioQueueCollapsed)
        // Advanced controls are still expanded
        composeTestRule.onNodeWithText("Allow NSFW").performScrollTo().assertIsDisplayed()

        // Navigate back to Settings -> AI Horde is still collapsed!
        activeTab = "settings"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTestTags.BODY_AI_HORDE).assertDoesNotExist()
    }

    @Test
    fun galleryMetadataModalRemembersRawExpandedStateThroughViewModel() {
        val vm = MainViewModel(app)
        var showModal by mutableStateOf(true)
        val metadata = ParsedImageMetadata(
            format = "WebP",
            generatorSource = "AI Horde",
            prompt = "test prompt",
            rawMetadataText = "{\"prompt\":\"test prompt\"}",
        )

        composeTestRule.setContent {
            val sections by vm.collapsibleSections.collectAsStateWithLifecycle()
            HordecraftTheme {
                if (showModal) {
                    ImageMetadataViewerModal(
                        uri = null,
                        metadata = metadata,
                        isLoading = false,
                        rawExpanded = sections.galleryRawMetadataExpanded,
                        onToggleRawExpanded = {
                            vm.updateCollapsibleSections {
                                it.copy(galleryRawMetadataExpanded = !it.galleryRawMetadataExpanded)
                            }
                        },
                        onUseInStudio = {},
                        onImportToGallery = { _, _ -> },
                        onCopyText = { _, _ -> },
                        onDismiss = { showModal = false },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("gallery_raw_metadata_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(vm.collapsibleSections.value.galleryRawMetadataExpanded)
        composeTestRule.onNodeWithText("Hide").assertIsDisplayed()

        // Close and reopen modal -> still expanded!
        showModal = false
        composeTestRule.waitForIdle()
        showModal = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Hide").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun removeLoraAndTiPruneCollapsedIds() {
        val vm = MainViewModel(app)
        vm.updateCollapsibleSections {
            it.copy(
                collapsedLoraIds = setOf("lora_a", "lora_b"),
                collapsedTiIds = setOf("ti_a", "ti_b"),
            )
        }
        vm.removeLora("lora_a")
        vm.removeTi("ti_b")
        assertEquals(setOf("lora_b"), vm.collapsibleSections.value.collapsedLoraIds)
        assertEquals(setOf("ti_a"), vm.collapsibleSections.value.collapsedTiIds)

        vm.resetAllParametersToDefaults()
        assertTrue(vm.collapsibleSections.value.collapsedLoraIds.isEmpty())
        assertTrue(vm.collapsibleSections.value.collapsedTiIds.isEmpty())
    }
}
