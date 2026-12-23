package net.hordeslop.studio.ui.screens

import android.Manifest
import android.app.Application
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1000dp-h6500dp-mdpi")
class SettingsNewsNotificationsUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private val appContext: Application
        get() = ApplicationProvider.getApplicationContext()

    private fun testCallbacks(
        onNewsEnabledChange: (Boolean) -> Unit,
    ): SettingsCallbacks = SettingsCallbacks(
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
        exportDatabase = { _: Uri, _: Boolean -> },
        importDatabase = { _: Uri, _: Boolean -> },
        setAiNoticeDismissed = {},
        setNewsNotificationsEnabled = onNewsEnabledChange,
    )

    private fun fakeRegistryOwner(
        onPermissionLaunch: (String) -> Boolean,
        requestedPermissions: MutableList<String>,
    ): ActivityResultRegistryOwner = object : ActivityResultRegistryOwner {
        override val activityResultRegistry: ActivityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                if (input is String) {
                    requestedPermissions += input
                    @Suppress("UNCHECKED_CAST")
                    dispatchResult(requestCode, onPermissionLaunch(input) as O)
                }
            }
        }
    }

    @Test
    fun newsUpdatesToggleDefaultsOffNeverAutoPromptsAndKeepsOffWhenDenied() {
        val shadowApp = shadowOf(appContext)
        shadowApp.denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val requested = mutableListOf<String>()
        val toggleCalls = mutableListOf<Boolean>()
        var currentSettings by mutableStateOf(AppSettings())

        val owner = fakeRegistryOwner(
            onPermissionLaunch = { false },
            requestedPermissions = requested,
        )

        composeTestRule.setContent {
            HordecraftTheme {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                    SettingsScreen(
                        settings = currentSettings,
                        sections = CollapsibleSectionsState(settingsNotificationsCollapsed = false),
                        callbacks = testCallbacks { enabled ->
                            toggleCalls += enabled
                            currentSettings = currentSettings.copy(newsNotificationsEnabled = enabled)
                        },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        assertTrue("Must never auto-prompt for notification permission", requested.isEmpty())
        val toggleNode = composeTestRule.onNodeWithTag(SettingsTestTags.NOTIFICATIONS_NEWS_TOGGLE)
        toggleNode.assertIsDisplayed()
        toggleNode.assertIsOff()

        val semantics = toggleNode.fetchSemanticsNode()
        assertTrue(
            "Touch target height must be >= 48.dp",
            semantics.layoutInfo.height >= with(composeTestRule.density) { 48.dp.toPx() },
        )
        val contentDesc = semantics.config.getOrNull(SemanticsProperties.ContentDescription)
        assertTrue(
            "Toggle must provide a meaningful contentDescription",
            contentDesc != null && contentDesc.any { it.contains("News Updates") },
        )

        toggleNode.performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf(Manifest.permission.POST_NOTIFICATIONS), requested)
        assertFalse(currentSettings.newsNotificationsEnabled)
        assertFalse(toggleCalls.contains(true))
        toggleNode.assertIsOff()
        composeTestRule.onNodeWithTag(SettingsTestTags.NOTIFICATIONS_NEWS_STATUS).assertIsDisplayed()
    }

    @Test
    fun newsUpdatesToggleRequestsPermissionOnTapAndTogglesCleanlyWhenGranted() {
        val shadowApp = shadowOf(appContext)
        shadowApp.denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val requested = mutableListOf<String>()
        val toggleCalls = mutableListOf<Boolean>()
        var currentSettings by mutableStateOf(AppSettings())

        val owner = fakeRegistryOwner(
            onPermissionLaunch = { permission ->
                shadowApp.grantPermissions(permission)
                true
            },
            requestedPermissions = requested,
        )

        composeTestRule.setContent {
            HordecraftTheme {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                    SettingsScreen(
                        settings = currentSettings,
                        sections = CollapsibleSectionsState(settingsNotificationsCollapsed = false),
                        callbacks = testCallbacks { enabled ->
                            toggleCalls += enabled
                            currentSettings = currentSettings.copy(newsNotificationsEnabled = enabled)
                        },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(requested.isEmpty())
        val toggleNode = composeTestRule.onNodeWithTag(SettingsTestTags.NOTIFICATIONS_NEWS_TOGGLE)
        toggleNode.performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf(Manifest.permission.POST_NOTIFICATIONS), requested)
        assertTrue(currentSettings.newsNotificationsEnabled)
        toggleNode.assertIsOn()

        toggleNode.performClick()
        composeTestRule.waitForIdle()

        assertFalse(currentSettings.newsNotificationsEnabled)
        toggleNode.assertIsOff()
        assertEquals(listOf(true, false), toggleCalls)
    }
}
