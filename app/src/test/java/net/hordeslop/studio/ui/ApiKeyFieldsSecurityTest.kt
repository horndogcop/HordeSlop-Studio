package net.hordeslop.studio.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.ui.components.HordeModeScaffold
import net.hordeslop.studio.ui.screens.SettingsComponents
import net.hordeslop.studio.ui.screens.SettingsFieldActionRow
import net.hordeslop.studio.ui.screens.SettingsTestTags
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h800dp-mdpi")
class ApiKeyFieldsSecurityTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun onboardingDialogApiKeyFieldSecurityFeatures() {
        var completedKey: String? = null
        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                    HordeModeScaffold(
                        currentDestination = ActivityDestination.IMAGE_GEN,
                        settings = AppSettings(onboardingCompleted = false),
                        userStats = UserStatsSummary(authMode = AuthMode.ANONYMOUS),
                        activeJobs = emptyList(),
                        queuePaused = false,
                        onDismissOnboarding = { completedKey = it },
                    ) {
                        Text("Body")
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // Verify input field, paste button, and visibility toggle are displayed
        composeTestRule.onNodeWithTag("onboarding_api_key_input", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_api_key_paste_button", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_api_key_visibility_toggle", useUnmergedTree = true).assertIsDisplayed()

        // Type key and toggle visibility
        composeTestRule.onNodeWithTag("onboarding_api_key_input", useUnmergedTree = true).performTextReplacement("horde-secret-123")
        composeTestRule.onNodeWithTag("onboarding_api_key_visibility_toggle", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()

        // Save key
        composeTestRule.onNodeWithText("Save Key").performClick()
        assertEquals("horde-secret-123", completedKey)
    }

    @Test
    fun settingsHordeAndCivitaiKeyFieldSecurityFeatures() {
        var savedHorde: String? = null
        var savedCivitai: String? = null

        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(400.dp).height(800.dp)) {
                    androidx.compose.foundation.layout.Column {
                        SettingsFieldActionRow(
                            value = "horde-key-val",
                            onValueChange = {},
                            actionLabel = "Save",
                            onAction = { savedHorde = "horde-key-val" },
                            placeholder = "Leave blank",
                            isSecret = true,
                            secretVisible = false,
                            onToggleSecretVisibility = {},
                            inputTestTag = SettingsTestTags.HORDE_KEY_INPUT,
                            buttonTestTag = "save_horde_api_key_button",
                        )
                        SettingsFieldActionRow(
                            value = "civitai-key-val",
                            onValueChange = {},
                            actionLabel = "Save",
                            onAction = { savedCivitai = "civitai-key-val" },
                            placeholder = "Civitai key",
                            isSecret = true,
                            secretVisible = false,
                            onToggleSecretVisibility = {},
                            inputTestTag = SettingsTestTags.CIVITAI_KEY_INPUT,
                            buttonTestTag = SettingsTestTags.SAVE_CIVITAI_KEY_BUTTON,
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // Verify Horde key input, paste button, visibility toggle
        composeTestRule.onNodeWithTag(SettingsTestTags.HORDE_KEY_INPUT, useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("${SettingsTestTags.HORDE_KEY_INPUT}_paste_button", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("${SettingsTestTags.HORDE_KEY_INPUT}_visibility_toggle", useUnmergedTree = true).assertIsDisplayed()

        // Verify Civitai key input, paste button, visibility toggle
        composeTestRule.onNodeWithTag(SettingsTestTags.CIVITAI_KEY_INPUT, useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("${SettingsTestTags.CIVITAI_KEY_INPUT}_paste_button", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("${SettingsTestTags.CIVITAI_KEY_INPUT}_visibility_toggle", useUnmergedTree = true).assertIsDisplayed()
    }
}
