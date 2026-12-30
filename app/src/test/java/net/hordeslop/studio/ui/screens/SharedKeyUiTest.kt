package net.hordeslop.studio.ui.screens

import android.net.Uri
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.ActiveSharedKeyStatus
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.JobAuthSource
import net.hordeslop.studio.domain.SharedKeyLimitViolation
import net.hordeslop.studio.domain.SharedKeyMetadata
import net.hordeslop.studio.domain.SharedKeyNotice
import net.hordeslop.studio.domain.SharedKeyNoticeType
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.components.HordeModeScaffold
import net.hordeslop.studio.ui.components.SharedKeyNoticeModal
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
@Config(sdk = [34], qualifiers = "w1000dp-h2400dp-mdpi")
class SharedKeyUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private fun settingsCallbacks(
        onEnabledChange: (Boolean) -> Unit = {},
        onAutoOverflowChange: (Boolean) -> Unit = {},
        onClear: () -> Unit = {},
        onEnableEmbedded: () -> Unit = {},
    ): SettingsCallbacks = SettingsCallbacks(
        clearToast = {},
        saveHordeApiKey = {},
        saveApiBaseUrl = {},
        setSharedKeyEnabled = onEnabledChange,
        setSharedKeyAutoOverflow = onAutoOverflowChange,
        clearUserSharedKey = onClear,
        enableEmbeddedSharedKey = onEnableEmbedded,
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
        exportDatabase = { _: Uri, _: Boolean -> },
        importDatabase = { _: Uri, _: Boolean -> },
        setAiNoticeDismissed = {},
    )

    @Test
    fun settingsSharedKeyButtonOpensWriteOnlyDialogAndTogglesWork() {
        var enabledSeen: Boolean? = null
        var overflowSeen: Boolean? = null
        var cleared = false

        val status = ActiveSharedKeyStatus(
            hasUserSharedKey = true,
            activeSource = JobAuthSource.SHARED_KEY,
            enabled = true,
            autoOverflow = false,
            isOfficialEndpoint = true,
            metadata = SharedKeyMetadata(
                name = "Guild Key",
                username = "alice",
                remainingKudos = 2500,
                totalKudos = 3000,
                maxImagePixels = 1024L * 1024L,
                maxImageSteps = 40,
            ),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                SettingsScreen(
                    settings = AppSettings(onboardingCompleted = true, notificationPromptShown = true),
                    callbacks = settingsCallbacks(
                        onEnabledChange = { enabledSeen = it },
                        onAutoOverflowChange = { overflowSeen = it },
                        onClear = { cleared = true },
                    ),
                    sharedKeyStatus = status,
                )
            }
        }

        composeTestRule.onNodeWithText("Shared Key", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Manage", useUnmergedTree = true).assertIsDisplayed()
        val btn = composeTestRule.onNodeWithTag(SettingsTestTags.SHARED_KEY_BUTTON)
        btn.assertIsDisplayed()
        val bounds = btn.getUnclippedBoundsInRoot()
        assertTrue(bounds.right - bounds.left >= 48.dp)
        assertTrue(bounds.bottom - bounds.top >= 48.dp)

        btn.performClick()
        composeTestRule.onNodeWithTag(SettingsTestTags.SHARED_KEY_DIALOG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.SHARED_KEY_INPUT).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.SHARED_KEY_ENABLED_TOGGLE).assertIsOn()
        composeTestRule.onNodeWithTag(SettingsTestTags.SHARED_KEY_AUTO_OVERFLOW_TOGGLE).assertIsOff()

        composeTestRule.onNodeWithTag(SettingsTestTags.SHARED_KEY_ENABLED_TOGGLE).performClick()
        assertEquals(false, enabledSeen)
        composeTestRule.onNodeWithTag(SettingsTestTags.SHARED_KEY_AUTO_OVERFLOW_TOGGLE).performClick()
        assertEquals(true, overflowSeen)
        composeTestRule.onNodeWithTag(SettingsTestTags.SHARED_KEY_CLEAR_BUTTON).performClick()
        assertTrue(cleared)
    }

    @Test
    fun sharedKeyStatusCardDisplaysSectionsInRequiredOrder() {
        val meta = SharedKeyMetadata(
            name = "Community Key",
            username = "bob",
            remainingKudos = -1L,
            totalKudos = -1L,
            maxImagePixels = 1024L * 1024L,
            maxImageSteps = 50,
            maxTextTokens = 2048,
        )
        composeTestRule.setContent {
            HordecraftTheme {
                SharedKeyStatusCard(metadata = meta)
            }
        }

        composeTestRule.onNodeWithTag("user_shared_key_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("user_shared_key_name").assertTextEquals("Community Key")
        composeTestRule.onNodeWithTag("user_shared_key_owner").assertTextEquals("Owner: bob")
        composeTestRule.onNodeWithTag("user_shared_key_kudos").assertTextEquals("Remaining kudos: Unlimited")

        val nameTop = composeTestRule.onNodeWithTag("user_shared_key_name").getUnclippedBoundsInRoot().top
        val ownerTop = composeTestRule.onNodeWithTag("user_shared_key_owner").getUnclippedBoundsInRoot().top
        val kudosTop = composeTestRule.onNodeWithTag("user_shared_key_kudos").getUnclippedBoundsInRoot().top
        val limitsTop = composeTestRule.onNodeWithTag("user_shared_key_limits").getUnclippedBoundsInRoot().top
        assertTrue(nameTop < ownerTop)
        assertTrue(ownerTop < kudosTop)
        assertTrue(kudosTop < limitsTop)
    }

    @Test
    fun studioLimitBannerShowsSwitchToPersonalAction() {
        var switched = false
        composeTestRule.setContent {
            HordecraftTheme {
                SharedKeyLimitWarningBanner(
                    violation = SharedKeyLimitViolation(listOf("60 steps exceeds limit 40")),
                    autoOverflowEnabled = false,
                    onSwitchToPersonalKey = { switched = true },
                )
            }
        }
        composeTestRule.onNodeWithTag("studio_shared_key_limit_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("60 steps exceeds limit 40", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_shared_key_switch_button").performClick()
        assertTrue(switched)
    }

    @Test
    fun noticeModalDismissesAndRespectsOnboardingGating() {
        var dismissed = false
        val notice = SharedKeyNotice(
            type = SharedKeyNoticeType.EXPIRING_WITHIN_24H,
            title = "Shared key expiring soon",
            message = "Expires in 6h.",
            dismissalKey = "expiring_24h|Guild|2026-12-24",
        )
        composeTestRule.setContent {
            HordecraftTheme {
                SharedKeyNoticeModal(notice = notice, onDismiss = { dismissed = true })
            }
        }
        composeTestRule.onNodeWithTag("shared_key_notice_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("shared_key_notice_dismiss_button").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun scaffoldDefersSharedKeyNoticeUntilOnboardingCompletes() {
        val notice = SharedKeyNotice(
            type = SharedKeyNoticeType.EXPIRED,
            title = "Shared key expired",
            message = "Your shared key has expired.",
            dismissalKey = "expired|Guild|",
        )
        var dismissed = false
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
                    sharedKeyNotice = notice,
                    onDismissSharedKeyNotice = { dismissed = true },
                ) {
                    Text("Body")
                }
            }
        }
        composeTestRule.onNodeWithTag("shared_key_notice_dialog").assertDoesNotExist()
        assertFalse(dismissed)
    }

    @Test
    fun settingsSharedKeyDialogAllowsEnablingDeclinedIncludedKey() {
        var enabledEmbedded = false
        val status = ActiveSharedKeyStatus(
            hasUserSharedKey = false,
            activeSource = JobAuthSource.USER,
            hasBundledEmbeddedKey = true,
            embeddedOptedIn = false,
            isOfficialEndpoint = true,
        )
        composeTestRule.setContent {
            HordecraftTheme {
                SettingsScreen(
                    settings = AppSettings(onboardingCompleted = true, notificationPromptShown = true),
                    callbacks = settingsCallbacks(onEnableEmbedded = { enabledEmbedded = true }),
                    sharedKeyStatus = status,
                )
            }
        }

        composeTestRule.onNodeWithText("Enter", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.SHARED_KEY_BUTTON).performClick()
        composeTestRule.onNodeWithTag(SettingsTestTags.SHARED_KEY_USE_EMBEDDED_BUTTON)
            .assertIsDisplayed()
            .performClick()
        assertTrue(enabledEmbedded)
    }

    @Test
    fun generationSharedKeyEntryCardOpensConfigureDialogAndMeetsTouchTarget() {
        var clicked = false
        composeTestRule.setContent {
            HordecraftTheme {
                GenerationSharedKeyEntryCard(
                    status = ActiveSharedKeyStatus(isOfficialEndpoint = true),
                    onOpenConfigure = { clicked = true },
                )
            }
        }
        val btn = composeTestRule.onNodeWithTag("user_enter_shared_key_button")
        btn.assertIsDisplayed()
        val bounds = btn.getUnclippedBoundsInRoot()
        assertTrue(bounds.bottom - bounds.top >= 48.dp)
        btn.performClick()
        assertTrue(clicked)
    }

    @Test
    fun sharedKeyStatusCardOwnerLinkTriggersLookupWhenUserIdPresent() {
        var inspectedOwner: String? = null
        val meta = SharedKeyMetadata(
            name = "Sponsor Key",
            username = "sponsor#777",
            remainingKudos = 1000L,
            totalKudos = 2000L,
        )

        composeTestRule.setContent {
            HordecraftTheme {
                SharedKeyStatusCard(
                    metadata = meta,
                    onInspectOwner = { inspectedOwner = it },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("user_shared_key_owner")
            .assertIsDisplayed()
            .performClick()
        assertEquals("sponsor#777", inspectedOwner)
    }

    @Test
    fun sharedKeySettingsDialogOwnerLinkTriggersLookupWhenUserIdPresent() {
        var inspectedOwner: String? = null
        val status = ActiveSharedKeyStatus(
            hasUserSharedKey = true,
            activeSource = JobAuthSource.SHARED_KEY,
            enabled = true,
            isOfficialEndpoint = true,
            metadata = SharedKeyMetadata(
                name = "Sponsor Key",
                username = "sponsor#777",
                remainingKudos = 1000L,
                totalKudos = 2000L,
            ),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                SharedKeySettingsDialog(
                    status = status,
                    onSaveKey = { _, onDone -> onDone() },
                    onClearKey = {},
                    onSetEnabled = {},
                    onSetAutoOverflow = {},
                    onRefresh = {},
                    onInspectOwner = { inspectedOwner = it },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("shared_key_dialog_owner_lookup_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertEquals("sponsor#777", inspectedOwner)
    }
}
