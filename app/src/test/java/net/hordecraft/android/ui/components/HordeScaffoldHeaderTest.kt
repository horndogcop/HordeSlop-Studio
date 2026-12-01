package net.hordeslop.studio.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.BuildConfig
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h800dp-mdpi")
class HordeScaffoldHeaderTest {

    @get:Rule
    val composeTestRule = createComposeRule()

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
        composeTestRule
            .onNodeWithText("${BuildConfig.GIT_TAG} · ${BuildConfig.GIT_BRANCH}", useUnmergedTree = true)
            .assertIsDisplayed()

        val titleBounds = titleNode.fetchSemanticsNode().boundsInRoot
        val debugBounds = debugInfoNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Debug build metadata (${debugBounds.left}) should appear to the right of page title (${titleBounds.right})",
            titleBounds.right <= debugBounds.left + 1f,
        )
    }
}
