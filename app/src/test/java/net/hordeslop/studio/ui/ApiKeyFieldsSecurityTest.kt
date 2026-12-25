package net.hordeslop.studio.ui

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.AutofillTree
import androidx.compose.ui.autofill.AutofillType
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import net.hordeslop.studio.testing.createCleanComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.ui.components.FirstRunOnboardingApiKeyField
import net.hordeslop.studio.ui.components.FirstRunOnboardingDialog
import net.hordeslop.studio.ui.screens.SettingsCallbacks
import net.hordeslop.studio.ui.screens.SettingsScreen
import net.hordeslop.studio.ui.screens.SettingsTestTags
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1000dp-h4500dp-mdpi")
class ApiKeyFieldsSecurityTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private fun testCallbacks(
        onSaveHordeKey: (String) -> Unit = {},
        onSaveCivitaiKey: (String) -> Unit = {},
    ): SettingsCallbacks = SettingsCallbacks(
        clearToast = {},
        saveHordeApiKey = onSaveHordeKey,
        saveApiBaseUrl = {},
        setGlobalRateLimitSeconds = {},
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
        saveCivitaiApiKey = onSaveCivitaiKey,
        saveStylesRepoUrls = {},
        resetStylesRepoUrls = {},
        setStorageDownloads = {},
        setStorageSafTree = { _, _ -> },
        setKeepImagesInInternalStorage = {},
        setPreventMediaIndexing = {},
        moveAllInternalImagesToExternal = {},
        exportDatabase = { _: Uri, _: Boolean -> },
        importDatabase = { _: Uri, _: Boolean -> },
        setAiNoticeDismissed = {},
    )

    @Test
    fun onboardingDialogApiKeyFieldSupportsMaskToggleAndPasswordSemantics() {
        var completedKey: String? = null

        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(400.dp).height(800.dp)) {
                    FirstRunOnboardingDialog(onComplete = { completedKey = it })
                }
            }
        }
        composeTestRule.waitForIdle()

        val inputNode = composeTestRule.onNodeWithTag("onboarding_api_key_input", useUnmergedTree = true)
        inputNode.assertIsDisplayed()
        inputNode.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))

        // Masked by default
        composeTestRule.onNodeWithContentDescription("Show API Key", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Hide API Key", useUnmergedTree = true).assertDoesNotExist()

        // Toggle visibility on and off
        composeTestRule.onNodeWithTag("onboarding_api_key_visibility_toggle", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Hide API Key", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("onboarding_api_key_visibility_toggle", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Show API Key", useUnmergedTree = true).assertIsDisplayed()

        // Confirm skip works when empty
        composeTestRule.onNodeWithText("Skip").performClick()
        composeTestRule.waitForIdle()
        assertEquals("0000000000", completedKey)
    }

    @Test
    fun onboardingApiKeyFieldRegistersPasswordAutofillAndFillsTrimmedKey() {
        var keyDraft by mutableStateOf("")
        lateinit var autofillTree: AutofillTree

        composeTestRule.setContent {
            autofillTree = LocalAutofillTree.current
            HordecraftTheme {
                Box(modifier = Modifier.width(400.dp).height(300.dp)) {
                    FirstRunOnboardingApiKeyField(
                        keyDraft = keyDraft,
                        onKeyChange = { keyDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.runOnIdle {
            val passwordNodes = autofillTree.children.values.filter { AutofillType.Password in it.autofillTypes }
            assertTrue("Expected onboarding password autofill node", passwordNodes.isNotEmpty())
            passwordNodes.last().onFill?.invoke("  autofilled-horde-key-456 ")
        }
        composeTestRule.waitForIdle()
        assertEquals("autofilled-horde-key-456", keyDraft)
    }

    @Test
    fun onboardingPasteButtonSavesTrimmedClipboardKey() {
        var completedKey: String? = null
        lateinit var clipboard: ClipboardManager

        composeTestRule.setContent {
            clipboard = LocalClipboardManager.current
            HordecraftTheme {
                Box(modifier = Modifier.width(400.dp).height(800.dp)) {
                    FirstRunOnboardingDialog(onComplete = { completedKey = it })
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.runOnIdle {
            clipboard.setText(AnnotatedString("  pasted-horde-key-789 \n"))
        }
        composeTestRule.onNodeWithTag("onboarding_api_key_paste_button", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Save Key").performClick()
        composeTestRule.waitForIdle()
        assertEquals("pasted-horde-key-789", completedKey)
    }

    @Test
    fun settingsApiKeyFieldsSupportMaskTogglePasteAndPasswordAutofill() {
        val savedHordeKeys = mutableListOf<String>()
        val savedCivitaiKeys = mutableListOf<String>()
        lateinit var clipboard: ClipboardManager
        lateinit var autofillTree: AutofillTree

        composeTestRule.setContent {
            clipboard = LocalClipboardManager.current
            autofillTree = LocalAutofillTree.current
            HordecraftTheme {
                Box(modifier = Modifier.width(400.dp).height(4500.dp)) {
                    SettingsScreen(
                        settings = AppSettings(),
                        callbacks = testCallbacks(
                            onSaveHordeKey = { savedHordeKeys += it },
                            onSaveCivitaiKey = { savedCivitaiKeys += it },
                        ),
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // AI Horde API Key field: password semantics, masked by default, paste + toggle + autofill
        val hordeInput = composeTestRule.onNodeWithTag(SettingsTestTags.HORDE_KEY_INPUT, useUnmergedTree = true)
        hordeInput.performScrollTo().assertIsDisplayed()
        hordeInput.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))

        composeTestRule.onNodeWithContentDescription("Show API Key", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.HORDE_KEY_VISIBILITY_TOGGLE, useUnmergedTree = true)
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Hide API Key", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.runOnIdle {
            clipboard.setText(AnnotatedString("  horde-clipboard-key  "))
        }
        composeTestRule.onNodeWithTag(SettingsTestTags.HORDE_KEY_PASTE_BUTTON, useUnmergedTree = true)
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("save_horde_api_key_button").performScrollTo().performClick()
        assertEquals(listOf("horde-clipboard-key"), savedHordeKeys)

        // Non-secret Server URL field must NOT have password semantics or paste/visibility buttons
        composeTestRule.onNodeWithTag(SettingsTestTags.HORDE_SERVER_ADDRESS_TRIGGER, useUnmergedTree = true)
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        val serverUrlField = composeTestRule.onNodeWithTag("server_url_input", useUnmergedTree = true)
        serverUrlField.assert(!SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
        val serverUrlDescendants = buildList<SemanticsNode> {
            val queue = ArrayDeque(serverUrlField.fetchSemanticsNode().children)
            while (queue.isNotEmpty()) {
                val child = queue.removeFirst()
                add(child)
                queue.addAll(child.children)
            }
        }
        assertFalse(
            "Server URL field must not render trailing icon buttons such as paste or secret visibility",
            serverUrlDescendants.any { child ->
                child.config.getOrNull(SemanticsProperties.Role) == Role.Button ||
                    child.config.getOrNull(SemanticsProperties.ContentDescription)
                        ?.any { desc -> desc.contains("Paste", ignoreCase = true) || desc.contains("API Key", ignoreCase = true) } == true
            },
        )

        // Civitai API Key field: password semantics, masked by default, paste + toggle + autofill
        val civitaiInput = composeTestRule.onNodeWithTag(SettingsTestTags.CIVITAI_KEY_INPUT, useUnmergedTree = true)
        civitaiInput.performScrollTo().assertIsDisplayed()
        civitaiInput.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))

        composeTestRule.onNodeWithContentDescription("Show Civitai API Key", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.CIVITAI_KEY_VISIBILITY_TOGGLE, useUnmergedTree = true)
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Hide Civitai API Key", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.runOnIdle {
            clipboard.setText(AnnotatedString("  civitai-clipboard-key  "))
        }
        composeTestRule.onNodeWithTag(SettingsTestTags.CIVITAI_KEY_PASTE_BUTTON, useUnmergedTree = true)
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTestTags.SAVE_CIVITAI_KEY_BUTTON).performScrollTo().performClick()
        assertEquals(listOf("civitai-clipboard-key"), savedCivitaiKeys)

        // Verify password autofill nodes registered for both Horde and Civitai fields (sorted top-to-bottom)
        composeTestRule.runOnIdle {
            val passwordNodes = autofillTree.children.values
                .filter { AutofillType.Password in it.autofillTypes }
                .sortedBy { it.boundingBox?.top ?: Float.MAX_VALUE }
            assertEquals(2, passwordNodes.size)
            passwordNodes[0].onFill?.invoke("  autofilled-horde-from-pm  ")
            passwordNodes[1].onFill?.invoke("  autofilled-civitai-from-pm  ")
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("save_horde_api_key_button").performScrollTo().performClick()
        assertEquals("autofilled-horde-from-pm", savedHordeKeys.last())
        composeTestRule.onNodeWithTag(SettingsTestTags.SAVE_CIVITAI_KEY_BUTTON).performScrollTo().performClick()
        assertEquals("autofilled-civitai-from-pm", savedCivitaiKeys.last())
    }
}
