package net.hordeslop.studio.ui.components

import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import net.hordeslop.studio.testing.createCleanComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.NavItemStyle
import net.hordeslop.studio.domain.NavLayoutMode
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.ui.activities.GalleryActivity
import net.hordeslop.studio.ui.activities.ImageGenActivity
import net.hordeslop.studio.ui.activities.MainActivity
import net.hordeslop.studio.ui.activities.SettingsActivity
import net.hordeslop.studio.ui.activities.UserActivity
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp-mdpi")
class BottomNavNavigationTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private fun navTabMatcher(label: String): SemanticsMatcher =
        SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and hasText(label)

    @Test
    fun bottomNavItemsHaveEqualWidthAndTouchClicksNavigateInSingleActivityMode() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        app.container.currentSettings.set(AppSettings(onboardingCompleted = true, useSeparateActivities = false))
        app.container.singleActivityDestination.value = ActivityDestination.MAIN

        composeTestRule.mainClock.autoAdvance = false
        try {
            var currentDest by mutableStateOf(ActivityDestination.MAIN)
            composeTestRule.setContent {
                HordecraftTheme {
                    Box(modifier = Modifier.width(400.dp).height(760.dp)) {
                        HordeModeScaffold(
                            currentDestination = currentDest,
                            settings = AppSettings(onboardingCompleted = true, useSeparateActivities = false),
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

            composeTestRule.mainClock.advanceTimeBy(200)
            composeTestRule.waitForIdle()

            // Verify every bottom nav tab is rendered with substantial equal width (~73px each on 400dp mdpi)
            val labels = listOf("Home", "Image", "Gallery", "Horde", "Settings")
            for (label in labels) {
                val node = composeTestRule.onNode(navTabMatcher(label))
                node.assertIsDisplayed()
                val bounds = node.fetchSemanticsNode().boundsInRoot
                assertTrue(
                    "Bottom nav tab '$label' should have non-collapsed width (was ${bounds.width})",
                    bounds.width >= 60f,
                )
            }

            // Verify touching every tab switches singleActivityDestination
            val targets = listOf(
                "Image" to ActivityDestination.IMAGE_GEN,
                "Gallery" to ActivityDestination.GALLERY,
                "Horde" to ActivityDestination.USER,
                "Settings" to ActivityDestination.SETTINGS,
                "Home" to ActivityDestination.MAIN,
            )
            for ((label, dest) in targets) {
                composeTestRule.onNode(navTabMatcher(label)).performTouchInput { click() }
                composeTestRule.mainClock.advanceTimeBy(200)
                composeTestRule.waitForIdle()
                assertEquals(
                    "Touching bottom nav '$label' should navigate to $dest",
                    dest,
                    app.container.singleActivityDestination.value,
                )
                composeTestRule.runOnIdle { currentDest = dest }
                composeTestRule.mainClock.advanceTimeBy(200)
                composeTestRule.waitForIdle()
            }
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun bottomNavTouchClicksLaunchTargetActivitiesInSeparateActivitiesMode() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        app.container.currentSettings.set(AppSettings(onboardingCompleted = true, useSeparateActivities = true))

        val launchedIntents = mutableListOf<Intent>()
        val recordingContext = object : ContextWrapper(app) {
            override fun startActivity(intent: Intent?) {
                if (intent != null) launchedIntents += intent
            }
        }

        composeTestRule.setContent {
            CompositionLocalProvider(LocalContext provides recordingContext) {
                HordecraftTheme {
                    Box(modifier = Modifier.width(400.dp).height(760.dp)) {
                        HordeModeScaffold(
                            currentDestination = ActivityDestination.IMAGE_GEN,
                            settings = AppSettings(onboardingCompleted = true, useSeparateActivities = true),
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
        }

        composeTestRule.waitForIdle()

        val targets = listOf(
            "Home" to MainActivity::class.java.name,
            "Gallery" to GalleryActivity::class.java.name,
            "Horde" to UserActivity::class.java.name,
            "Settings" to SettingsActivity::class.java.name,
        )
        for ((label, activityClassName) in targets) {
            composeTestRule.onNode(navTabMatcher(label)).performTouchInput { click() }
            composeTestRule.waitForIdle()
            val intent = launchedIntents.lastOrNull()
            assertEquals(
                "Expected started activity for '$label'",
                activityClassName,
                intent?.component?.className,
            )
        }
    }

    @Test
    fun bottomNavRespectsCustomDestinationsAndImagesOnlyStyle() {
        val customSettings = AppSettings(
            onboardingCompleted = true,
            useSeparateActivities = false,
            navDestinations = listOf(
                ActivityDestination.MAIN,
                ActivityDestination.MODELS,
                ActivityDestination.WORKERS,
                ActivityDestination.SETTINGS,
            ),
            navItemStyle = NavItemStyle.IMAGES_ONLY,
        )
        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(400.dp).height(760.dp)) {
                    HordeModeScaffold(
                        currentDestination = ActivityDestination.MAIN,
                        settings = customSettings,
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
        // Icon contentDescriptions stay accessible while visible text labels are omitted
        composeTestRule.onNodeWithContentDescription("Models").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Workers").assertIsDisplayed()
        // Visible text labels are omitted in IMAGES_ONLY mode
        assertTrue(composeTestRule.onAllNodesWithText("Models").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithText("Workers").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun bottomNavAndRailSupportTextOnlyStyleAndMoreThanFiveDestinations() {
        val allNine = listOf(
            ActivityDestination.MAIN,
            ActivityDestination.IMAGE_GEN,
            ActivityDestination.GALLERY,
            ActivityDestination.USER,
            ActivityDestination.SETTINGS,
            ActivityDestination.MODELS,
            ActivityDestination.STYLES,
            ActivityDestination.WORKERS,
            ActivityDestination.USER_LOOKUP,
        )
        val textOnlySettings = AppSettings(
            onboardingCompleted = true,
            useSeparateActivities = false,
            navLayout = NavLayoutMode.ADAPTIVE,
            navDestinations = allNine,
            navItemStyle = NavItemStyle.TEXT_ONLY,
        )
        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(840.dp).height(760.dp)) {
                    HordeModeScaffold(
                        currentDestination = ActivityDestination.SETTINGS,
                        settings = textOnlySettings,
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
        composeTestRule.onNodeWithText("Home").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Models").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("User Lookup").performScrollTo().assertIsDisplayed()
    }
}
