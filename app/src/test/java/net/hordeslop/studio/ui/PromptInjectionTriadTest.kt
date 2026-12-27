package net.hordeslop.studio.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.screens.PromptInjectionTriad
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PromptInjectionTriadTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    @Test
    fun togglesApiModeAndDispatchesPromptVsNegActions() {
        var apiActive by mutableStateOf(false)
        var target by mutableStateOf("prompt")
        val events = mutableListOf<String>()

        composeTestRule.setContent {
            HordecraftTheme {
                PromptInjectionTriad(
                    apiActive = apiActive,
                    promptSelected = apiActive && target == "prompt",
                    negSelected = apiActive && target == "neg",
                    onToggleApi = { apiActive = !apiActive },
                    onSelectPrompt = {
                        if (apiActive) target = "prompt" else events.add("insert_prompt")
                    },
                    onSelectNeg = {
                        if (apiActive) target = "neg" else events.add("insert_neg")
                    },
                )
            }
        }

        composeTestRule.onNodeWithText("+ Prompt").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithText("+ Neg").assertIsDisplayed().performClick()
        assertEquals(listOf("insert_prompt", "insert_neg"), events)

        composeTestRule.onNodeWithText("API").performClick()
        composeTestRule.onNodeWithText("Prompt").assertIsDisplayed()
        composeTestRule.onNodeWithText("Neg").assertIsDisplayed().performClick()
        assertEquals("neg", target)
        assertEquals(listOf("insert_prompt", "insert_neg"), events)
    }
}
