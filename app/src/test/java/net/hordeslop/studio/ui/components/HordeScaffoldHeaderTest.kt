package net.hordeslop.studio.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import net.hordeslop.studio.testing.createCleanComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.BuildConfig
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1000dp-h4500dp-mdpi")
class HordeScaffoldHeaderTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    @Test
    fun debugBuildDisplaysRightAlignedBuildMetadataInPageHeader() {
        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                    HordeModeScaffold(
                        currentDestination = ActivityDestination.IMAGE_GEN,
                        settings = AppSettings(onboardingCompleted = true),
                        userStats = UserStatsSummary(authMode = AuthMode.ANONYMOUS),
                        activeJobs = emptyList(),
                        queuePaused = false,
                        onDismissOnboarding = {},
                    ) {
                        Text("Body")
                    }
                }
            }
        }

        composeTestRule.waitForIdle()

        val titleNode = composeTestRule.onNodeWithTag("header_title_column", useUnmergedTree = true)
        val debugInfoNode = composeTestRule.onNodeWithTag("debug_build_header_info", useUnmergedTree = true)
        titleNode.assertIsDisplayed()
        debugInfoNode.assertIsDisplayed()

        composeTestRule
            .onNodeWithText("v${BuildConfig.VERSION_NAME} · ${BuildConfig.GIT_COMMIT}", useUnmergedTree = true)
            .assertIsDisplayed()
        val expectedBranchLine = if (BuildConfig.VERSION_CODENAME.isNotBlank()) {
            "${BuildConfig.VERSION_CODENAME} · ${BuildConfig.GIT_BRANCH}"
        } else {
            BuildConfig.GIT_BRANCH
        }
        composeTestRule
            .onNodeWithText(expectedBranchLine, useUnmergedTree = true)
            .assertIsDisplayed()

        val titleBounds = titleNode.fetchSemanticsNode().boundsInRoot
        val debugBounds = debugInfoNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Debug build metadata (${debugBounds.left}) should appear to the right of page title (${titleBounds.right})",
            titleBounds.right <= debugBounds.left + 1f,
        )
    }

    @Test
    fun firstRunOnboardingDialogOmitsModelListAndPreservesApiKeyFlow() {
        val submittedKeys = mutableListOf<String>()

        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                    HordeModeScaffold(
                        currentDestination = ActivityDestination.IMAGE_GEN,
                        settings = AppSettings(onboardingCompleted = false),
                        userStats = UserStatsSummary(authMode = AuthMode.ANONYMOUS),
                        activeJobs = emptyList(),
                        queuePaused = false,
                        onDismissOnboarding = { submittedKeys += it },
                    ) {
                        Text("Body")
                    }
                }
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Welcome to HordeSlop Studio").assertIsDisplayed()
        composeTestRule.onNodeWithText("All code in HordeSlop Studio is 100% vibeslopped by AI.").assertIsDisplayed()
        composeTestRule.onNodeWithText("models/gemini-4-hydrogen", substring = true, ignoreCase = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Google AI Studio", substring = true, ignoreCase = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("grok", substring = true, ignoreCase = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("claude", substring = true, ignoreCase = true).assertDoesNotExist()

        composeTestRule.onNodeWithText("Continue").performClick()
        assertEquals(listOf(HordeConstants.ANONYMOUS_KEY), submittedKeys)

        composeTestRule.onNodeWithText("Skip").performClick()
        assertEquals(listOf(HordeConstants.ANONYMOUS_KEY, HordeConstants.ANONYMOUS_KEY), submittedKeys)

        composeTestRule.onNodeWithText("AI Horde API Key").performTextInput("  my-secret-key  ")
        composeTestRule.onNodeWithText("Personal API key.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Save Key").performClick()
        assertEquals(
            listOf(HordeConstants.ANONYMOUS_KEY, HordeConstants.ANONYMOUS_KEY, "my-secret-key"),
            submittedKeys,
        )
    }
}
