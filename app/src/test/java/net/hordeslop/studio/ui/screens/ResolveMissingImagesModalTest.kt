package net.hordeslop.studio.ui.screens

import android.net.Uri
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.storage.ImageRelinkOutcome
import net.hordeslop.studio.data.storage.ImageRelinkProgress
import net.hordeslop.studio.data.storage.ImageRelinkSummary
import net.hordeslop.studio.data.storage.PermissionRequiredTarget
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-mdpi")
class ResolveMissingImagesModalTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private fun noOpCallbacks(): SettingsCallbacks = SettingsCallbacks(
        clearToast = {},
        saveHordeApiKey = {},
        saveApiBaseUrl = {},
        setNavLayout = {},
        setGenerateButtonPlacement = {},
        setGalleryColumns = {},
        setShowModelPreviews = {},
        setSkipGalleryModalToFullscreen = {},
        setShowGalleryPromptOverlay = {},
        setGalleryPagedMode = {},
        setAutoClearCompletedQueue = {},
        setUseSeparateActivities = {},
        setShowRawRequestReview = {},
        setLauncherIcon = {},
        saveCivitaiApiKey = {},
        saveStylesRepoUrls = {},
        resetStylesRepoUrls = {},
        setStorageDownloads = {},
        setStorageSafTree = { _, _ -> },
        setKeepImagesInInternalStorage = {},
        setPreventMediaIndexing = {},
        moveAllInternalImagesToExternal = {},
        exportDatabase = { _, _ -> },
        importDatabase = { _, _ -> },
        setAiNoticeDismissed = {},
    )

    @Test
    fun modalDefaultsCheckboxOffPrefixHordeslopAndSubmitsUpdatedOptions() {
        val capturedScans = mutableListOf<Triple<Uri?, String, Boolean>>()

        composeTestRule.setContent {
            HordecraftTheme {
                ResolveMissingImagesModal(
                    state = ImageRelinkUiState(),
                    selectedFolderUri = null,
                    selectedFolderLabel = null,
                    onPickFolder = {},
                    onClearFolder = {},
                    onStartScan = { uri, _, prefix, importUntracked ->
                        capturedScans += Triple(uri, prefix, importUntracked)
                    },
                    onCancelScan = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.MODAL).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.PICK_FOLDER_BUTTON)
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.PREFIX_INPUT)
            .performScrollTo()
            .assertTextContains("hordeslop_")
        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.PREFIX_NOTE, useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("hordeslop_share_*", substring = true)
        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.IMPORT_UNTRACKED_CHECKBOX)
            .performScrollTo()
            .assertIsOff()
        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.SCAN_BUTTON)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, capturedScans.size)
        assertEquals(Triple<Uri?, String, Boolean>(null, "hordeslop_", false), capturedScans[0])

        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.PREFIX_INPUT)
            .performScrollTo()
            .performTextReplacement("custom_")
        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.IMPORT_UNTRACKED_CHECKBOX_ROW)
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.IMPORT_UNTRACKED_CHECKBOX)
            .assertIsOn()
        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.SCAN_BUTTON).performClick()
        composeTestRule.waitForIdle()

        assertEquals(2, capturedScans.size)
        assertEquals(Triple<Uri?, String, Boolean>(null, "custom_", true), capturedScans[1])
    }

    @Test
    fun scanningStateShowsProgressAndCancelInvokesCallback() {
        var cancelClicked = false

        composeTestRule.setContent {
            HordecraftTheme {
                ResolveMissingImagesModal(
                    state = ImageRelinkUiState(
                        isScanning = true,
                        progress = ImageRelinkProgress(
                            totalCandidates = 10,
                            scannedCount = 4,
                            relinkedCount = 2,
                            importedCount = 1,
                            skippedCount = 1,
                            currentFileName = "hordeslop_test_4.webp",
                        ),
                    ),
                    selectedFolderUri = null,
                    selectedFolderLabel = null,
                    onPickFolder = {},
                    onClearFolder = {},
                    onStartScan = { _, _, _, _ -> },
                    onCancelScan = { cancelClicked = true },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.PROGRESS_CARD)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.PROGRESS_BAR)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNode(
            hasText("Scanning 4 / 10", substring = true) and hasAnyAncestor(hasTestTag(ResolveMissingImagesTestTags.PROGRESS_CARD)),
        ).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.SCAN_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.CANCEL_BUTTON)
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertTrue(cancelClicked)
    }

    @Test
    fun permissionPromptAndCompletionSummaryRenderAndGrantTriggersFolderPicker() {
        var pickFolderClicked = false
        val summary = ImageRelinkSummary(
            scannedCount = 12,
            relinkedCount = 5,
            importedCount = 2,
            skippedCount = 4,
            errorCount = 1,
            stillMissingCount = 3,
            permissionRequiredTargets = listOf(
                PermissionRequiredTarget("Downloads/HordeSlop Studio"),
            ),
        )
        val outcome = ImageRelinkOutcome.NeedsDirectoryPermission(
            missingTargets = summary.permissionRequiredTargets,
            summary = summary,
        )

        composeTestRule.setContent {
            HordecraftTheme {
                ResolveMissingImagesModal(
                    state = ImageRelinkUiState(
                        isScanning = false,
                        lastOutcome = outcome,
                        permissionPromptMessage = "Grant folder access to scan Downloads/HordeSlop Studio.",
                        lastTriggerWasImport = true,
                    ),
                    selectedFolderUri = null,
                    selectedFolderLabel = null,
                    onPickFolder = { pickFolderClicked = true },
                    onClearFolder = {},
                    onStartScan = { _, _, _, _ -> },
                    onCancelScan = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.PERMISSION_PROMPT)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.GRANT_PERMISSION_BUTTON)
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(pickFolderClicked)

        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.SUMMARY_CARD)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNode(
            hasText("Last scan summary (after import)") and hasAnyAncestor(hasTestTag(ResolveMissingImagesTestTags.SUMMARY_CARD)),
        ).assertIsDisplayed()
        composeTestRule.onNode(
            hasText("5") and hasAnyAncestor(hasTestTag(ResolveMissingImagesTestTags.SUMMARY_CARD)),
        ).assertIsDisplayed()
        composeTestRule.onNode(
            hasText("Errors: 1 file(s)", substring = true) and hasAnyAncestor(hasTestTag(ResolveMissingImagesTestTags.SUMMARY_CARD)),
        ).assertIsDisplayed()
    }

    @Test
    fun settingsScreenDisplaysResolveButtonAndPermissionNoteAndOpensModal() {
        composeTestRule.setContent {
            HordecraftTheme {
                SettingsScreen(
                    settings = AppSettings(),
                    callbacks = noOpCallbacks(),
                    relinkUiState = ImageRelinkUiState(
                        permissionPromptMessage = "Grant folder access in Storage Settings → Resolve missing images.",
                    ),
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(SettingsTestTags.STORAGE_RELINK_PERMISSION_NOTE)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.STORAGE_RESOLVE_MISSING_BUTTON)
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.MODAL).assertIsDisplayed()
    }

    @Test
    fun grantFolderAccessPassesOptionsWithoutCallingPickFolderAndZeroMissingHidesPrompt() {
        var pickFolderCalls = 0
        val grantCalls = mutableListOf<Pair<String, Boolean>>()
        val zeroMissingOutcome = ImageRelinkOutcome.NeedsDirectoryPermission(
            missingTargets = listOf(PermissionRequiredTarget("Downloads/HordeSlop Studio")),
            summary = ImageRelinkSummary(
                scannedCount = 4,
                relinkedCount = 2,
                importedCount = 0,
                skippedCount = 2,
                errorCount = 0,
                stillMissingCount = 0,
                permissionRequiredTargets = listOf(PermissionRequiredTarget("Downloads/HordeSlop Studio")),
            ),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                ResolveMissingImagesModal(
                    state = ImageRelinkUiState(
                        isScanning = false,
                        lastOutcome = zeroMissingOutcome,
                        permissionPromptMessage = buildImageRelinkPermissionMessage(zeroMissingOutcome),
                    ),
                    selectedFolderUri = null,
                    selectedFolderLabel = null,
                    onPickFolder = { pickFolderCalls++ },
                    onClearFolder = {},
                    onStartScan = { _, _, _, _ -> },
                    onCancelScan = {},
                    onDismiss = {},
                    onGrantFolderAccess = { prefix, importUntracked ->
                        grantCalls += prefix to importUntracked
                    },
                )
            }
        }
        composeTestRule.waitForIdle()

        // No stale folder-access card when zero images are missing
        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.PERMISSION_PROMPT).assertDoesNotExist()
        // Normal folder picker button calls onPickFolder, not onGrantFolderAccess
        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.PICK_FOLDER_BUTTON)
            .performScrollTo()
            .performClick()
        assertEquals(1, pickFolderCalls)
        assertTrue(grantCalls.isEmpty())
    }

    @Test
    fun grantFolderAccessInvokesGrantCallbackWithCurrentOptions() {
        var pickFolderCalled = false
        val grantCalls = mutableListOf<Pair<String, Boolean>>()
        val missingOutcome = ImageRelinkOutcome.NeedsDirectoryPermission(
            missingTargets = listOf(PermissionRequiredTarget("Downloads/HordeSlop Studio")),
            summary = ImageRelinkSummary(
                scannedCount = 4,
                relinkedCount = 1,
                importedCount = 0,
                skippedCount = 1,
                errorCount = 0,
                stillMissingCount = 2,
                permissionRequiredTargets = listOf(PermissionRequiredTarget("Downloads/HordeSlop Studio")),
            ),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                ResolveMissingImagesModal(
                    state = ImageRelinkUiState(
                        isScanning = false,
                        lastOutcome = missingOutcome,
                        permissionPromptMessage = buildImageRelinkPermissionMessage(missingOutcome),
                    ),
                    selectedFolderUri = null,
                    selectedFolderLabel = null,
                    onPickFolder = { pickFolderCalled = true },
                    onClearFolder = {},
                    onStartScan = { _, _, _, _ -> },
                    onCancelScan = {},
                    onDismiss = {},
                    onGrantFolderAccess = { prefix, importUntracked ->
                        grantCalls += prefix to importUntracked
                    },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.PREFIX_INPUT)
            .performScrollTo()
            .performTextReplacement("backup_")
        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.IMPORT_UNTRACKED_CHECKBOX_ROW)
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag(ResolveMissingImagesTestTags.GRANT_PERMISSION_BUTTON)
            .performScrollTo()
            .performClick()

        assertFalse(pickFolderCalled)
        assertEquals(listOf("backup_" to true), grantCalls)
    }

    @Test
    fun permissionAndToastHelpersGateStalePromptAndPreserveImportSummary() {
        val targets = listOf(PermissionRequiredTarget("Downloads/HordeSlop Studio"))
        val zeroMissing = ImageRelinkOutcome.NeedsDirectoryPermission(
            missingTargets = targets,
            summary = ImageRelinkSummary(
                scannedCount = 5,
                relinkedCount = 3,
                importedCount = 0,
                skippedCount = 2,
                errorCount = 0,
                stillMissingCount = 0,
                permissionRequiredTargets = targets,
            ),
        )
        assertNull(buildImageRelinkPermissionMessage(zeroMissing))
        assertNull(
            buildImageRelinkToastMessage(
                outcome = zeroMissing,
                permissionMessage = buildImageRelinkPermissionMessage(zeroMissing),
                fromImport = true,
                importSummaryPrefix = "Imported 2 prompts, 3 images, 0 model defaults",
            )?.takeIf { it.contains("Grant folder access") },
        )

        val stillMissing = ImageRelinkOutcome.NeedsDirectoryPermission(
            missingTargets = targets,
            summary = ImageRelinkSummary(
                scannedCount = 5,
                relinkedCount = 1,
                importedCount = 0,
                skippedCount = 2,
                errorCount = 0,
                stillMissingCount = 2,
                permissionRequiredTargets = targets,
            ),
        )
        val permMsg = buildImageRelinkPermissionMessage(stillMissing)
        assertNotNull(permMsg)
        assertTrue(permMsg!!.contains("Downloads/HordeSlop Studio"))

        val combinedImportToast = buildImageRelinkToastMessage(
            outcome = stillMissing,
            permissionMessage = permMsg,
            fromImport = true,
            importSummaryPrefix = "Imported 2 prompts, 3 images, 0 model defaults",
        )
        assertNotNull(combinedImportToast)
        assertTrue(combinedImportToast!!.startsWith("Imported 2 prompts, 3 images, 0 model defaults • "))
        assertTrue(combinedImportToast.contains("Relinked 1, 2 still missing."))

        val cleanImport = ImageRelinkOutcome.Completed(
            summary = ImageRelinkSummary(
                scannedCount = 0,
                relinkedCount = 0,
                importedCount = 0,
                skippedCount = 0,
                errorCount = 0,
                stillMissingCount = 0,
            ),
        )
        assertNull(
            buildImageRelinkToastMessage(
                outcome = cleanImport,
                permissionMessage = null,
                fromImport = true,
                importSummaryPrefix = "Imported 2 prompts, 3 images, 0 model defaults",
            ),
        )

        val manualToast = buildImageRelinkToastMessage(
            outcome = cleanImport,
            permissionMessage = null,
            fromImport = false,
            importSummaryPrefix = null,
        )
        assertEquals("Scan complete: 0 relinked, 0 imported, 0 skipped, 0 missing", manualToast)
    }
}
