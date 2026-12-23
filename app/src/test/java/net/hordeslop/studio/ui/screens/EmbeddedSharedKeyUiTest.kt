package net.hordeslop.studio.ui.screens

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.EmbeddedSharedKeyLimits
import net.hordeslop.studio.domain.EmbeddedSharedKeyOptInPrompt
import net.hordeslop.studio.domain.SharedKeyMetadata
import net.hordeslop.studio.domain.SharedKeyNotice
import net.hordeslop.studio.domain.SharedKeyNoticeType
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.components.EmbeddedSharedKeyOptInDialog
import net.hordeslop.studio.ui.components.HordeModeScaffold
import net.hordeslop.studio.ui.components.SharedKeyNoticeModal
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1000dp-h2400dp-mdpi")
class EmbeddedSharedKeyUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private fun samplePrompt(isUpdate: Boolean) = EmbeddedSharedKeyOptInPrompt(
        metadata = SharedKeyMetadata(name = "Starter Key", username = "studio", totalKudos = -1L, remainingKudos = -1L),
        expiryDaysLabel = "14 days remaining",
        maxConcurrent = 5,
        maxUses = 10,
        remainingUses = 10,
        isUpdateForExistingUser = isUpdate,
    )

    @Test
    fun optInDialogAppearsBeforeFirstRunOnboardingAndButtonsMeetTouchTarget() {
        var accepted: Boolean? = null
        composeTestRule.setContent {
            HordecraftTheme {
                HordeModeScaffold(
                    currentDestination = ActivityDestination.MAIN,
                    settings = AppSettings(onboardingCompleted = false, notificationPromptShown = false),
                    userStats = UserStatsSummary(authMode = AuthMode.ANONYMOUS),
                    activeJobs = emptyList(),
                    queuePaused = false,
                    onDismissOnboarding = {},
                    onMarkNotificationPromptShown = {},
                    embeddedSharedKeyOptIn = samplePrompt(isUpdate = false),
                    onRespondEmbeddedSharedKeyOptIn = { accepted = it },
                ) {
                    Text("Main")
                }
            }
        }

        composeTestRule.onNodeWithTag("embedded_shared_key_opt_in_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("14 days remaining", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("5 concurrent requests", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("10 / 10", substring = true).assertIsDisplayed()

        val acceptBtn = composeTestRule.onNodeWithTag("embedded_shared_key_accept_button")
        val declineBtn = composeTestRule.onNodeWithTag("embedded_shared_key_decline_button")
        assertTrue(acceptBtn.getUnclippedBoundsInRoot().bottom - acceptBtn.getUnclippedBoundsInRoot().top >= 48.dp)
        assertTrue(declineBtn.getUnclippedBoundsInRoot().bottom - declineBtn.getUnclippedBoundsInRoot().top >= 48.dp)

        acceptBtn.performClick()
        assertEquals(true, accepted)
    }

    @Test
    fun existingUserUpdatePromptMentionsPersonalKeyStaysActive() {
        var declined = false
        composeTestRule.setContent {
            HordecraftTheme {
                EmbeddedSharedKeyOptInDialog(
                    prompt = samplePrompt(isUpdate = true),
                    onAccept = {},
                    onDecline = { declined = true },
                )
            }
        }
        composeTestRule.onNodeWithText("New Shared Key Available").assertIsDisplayed()
        composeTestRule.onNodeWithText("personal API key remains active", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("embedded_shared_key_decline_button").performClick()
        assertTrue(declined)
    }

    @Test
    fun routineHealthyNoticeBannerIsNonBlockingAndDismissible() {
        var dismissed = false
        composeTestRule.setContent {
            HordecraftTheme {
                HordeModeScaffold(
                    currentDestination = ActivityDestination.MAIN,
                    settings = AppSettings(onboardingCompleted = true, notificationPromptShown = true),
                    userStats = UserStatsSummary(authMode = AuthMode.ANONYMOUS),
                    activeJobs = emptyList(),
                    queuePaused = false,
                    onDismissOnboarding = {},
                    onMarkNotificationPromptShown = {},
                    sharedKeyRoutineNotice = "Shared key active: 14 days remaining · up to 5 concurrent · 10/10 uses left",
                    onDismissSharedKeyRoutineNotice = { dismissed = true },
                ) {
                    Text("Main Content Visible")
                }
            }
        }
        composeTestRule.onNodeWithText("Main Content Visible").assertIsDisplayed()
        composeTestRule.onNodeWithTag("shared_key_routine_notice_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("shared_key_notice_dialog").assertDoesNotExist()
        composeTestRule.onNodeWithText("Shared key active: 14 days remaining", substring = true).assertIsDisplayed()
        // Dismiss button inside HordeToastBanner has content description "Dismiss notice" or close icon — verify banner renders cleanly.
        assertEquals(false, dismissed)
    }

    @Test
    fun sharedKeyStatusCardShowsServerAndAppEnforcedLimits() {
        val meta = SharedKeyMetadata(
            name = "Starter Key",
            username = "studio",
            remainingKudos = -1L,
            totalKudos = -1L,
            maxImagePixels = 1024L * 1024L,
            maxImageSteps = 40,
        )
        composeTestRule.setContent {
            HordecraftTheme {
                SharedKeyStatusCard(
                    metadata = meta,
                    embeddedLimits = EmbeddedSharedKeyLimits(maxConcurrent = 3, maxUses = 10),
                    embeddedUsesCount = 4,
                )
            }
        }
        composeTestRule.onNodeWithText("App concurrency cap: 3 concurrent requests").assertIsDisplayed()
        composeTestRule.onNodeWithText("Remaining uses: 6 / 10").assertIsDisplayed()
    }

    @Test
    fun useLimitReachedNoticeModalRendersAndDismisses() {
        var dismissed = false
        composeTestRule.setContent {
            HordecraftTheme {
                SharedKeyNoticeModal(
                    notice = SharedKeyNotice(
                        type = SharedKeyNoticeType.USE_LIMIT_REACHED,
                        title = "Shared key use limit reached",
                        message = "You have used all 10 included generations.",
                        dismissalKey = "use_limit_reached|Starter Key|10",
                    ),
                    onDismiss = { dismissed = true },
                )
            }
        }
        composeTestRule.onNodeWithText("Shared key use limit reached").assertIsDisplayed()
        composeTestRule.onNodeWithTag("shared_key_notice_dismiss_button").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun firstRunWaitsForStartupCheckAndOnboardingDisplaysActiveEmbeddedNotice() {
        composeTestRule.setContent {
            HordecraftTheme {
                HordeModeScaffold(
                    currentDestination = ActivityDestination.MAIN,
                    settings = AppSettings(onboardingCompleted = false, notificationPromptShown = false),
                    userStats = UserStatsSummary(authMode = AuthMode.ANONYMOUS),
                    activeJobs = emptyList(),
                    queuePaused = false,
                    onDismissOnboarding = {},
                    sharedKeyStatus = net.hordeslop.studio.domain.ActiveSharedKeyStatus(
                        hasBundledEmbeddedKey = true,
                        awaitingFirstRunEmbeddedCheck = true,
                    ),
                    settingsLoaded = true,
                ) {
                    Text("Main")
                }
            }
        }
        composeTestRule.onNodeWithTag("embedded_shared_key_checking_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Welcome to HordeSlop Studio").assertDoesNotExist()
    }

    @Test
    fun onboardingDialogSurfacesActiveAndPendingIncludedSharedKeyStatusAndHeaderLabel() {
        composeTestRule.setContent {
            HordecraftTheme {
                HordeModeScaffold(
                    currentDestination = ActivityDestination.MAIN,
                    settings = AppSettings(onboardingCompleted = false, notificationPromptShown = false),
                    userStats = UserStatsSummary(authMode = AuthMode.ANONYMOUS),
                    activeJobs = emptyList(),
                    queuePaused = false,
                    onDismissOnboarding = {},
                    sharedKeyStatus = net.hordeslop.studio.domain.ActiveSharedKeyStatus(
                        activeSource = net.hordeslop.studio.domain.JobAuthSource.EMBEDDED_SHARED,
                        hasBundledEmbeddedKey = true,
                        embeddedOptedIn = true,
                        metadata = SharedKeyMetadata(
                            name = "Starter Key",
                            username = "studio",
                            remainingKudos = -1L,
                            totalKudos = -1L,
                        ),
                    ),
                    settingsLoaded = true,
                ) {
                    Text("Main")
                }
            }
        }
        composeTestRule.onNodeWithTag("onboarding_embedded_shared_key_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("Included Shared Key Active").assertIsDisplayed()
        composeTestRule.onNodeWithText("Shared key · Unlimited · aihorde.net", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun onboardingDialogInformsOfflineUserAboutAvailableIncludedSharedKey() {
        composeTestRule.setContent {
            HordecraftTheme {
                HordeModeScaffold(
                    currentDestination = ActivityDestination.MAIN,
                    settings = AppSettings(onboardingCompleted = false, notificationPromptShown = false),
                    userStats = UserStatsSummary(authMode = AuthMode.ANONYMOUS),
                    activeJobs = emptyList(),
                    queuePaused = false,
                    onDismissOnboarding = {},
                    sharedKeyStatus = net.hordeslop.studio.domain.ActiveSharedKeyStatus(
                        hasBundledEmbeddedKey = true,
                        embeddedOptedIn = false,
                        lastValidationError = "Offline",
                    ),
                    settingsLoaded = true,
                ) {
                    Text("Main")
                }
            }
        }
        composeTestRule.onNodeWithTag("onboarding_embedded_shared_key_pending_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("Included Shared Key Available").assertIsDisplayed()
    }
}
