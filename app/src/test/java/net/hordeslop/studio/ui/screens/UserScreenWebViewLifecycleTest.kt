package net.hordeslop.studio.ui.screens

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.testing.FakeHordeApiService
import net.hordeslop.studio.testing.TestRepositoryHarness
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.StudioUiState
import net.hordeslop.studio.ui.components.AiHordeWebViewPane
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h800dp-mdpi")
class UserScreenWebViewLifecycleTest {

    @get:Rule
    val composeRule = createCleanComposeRule()

    private lateinit var app: HordecraftApp
    private lateinit var harness: TestRepositoryHarness
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.container.catalogsLoadedOnce = true
        app.container.sharedStudioState.value = StudioUiState()
        harness = TestRepositoryHarness(app = app, hordeApi = FakeHordeApiService())
        viewModel = MainViewModel(app, harness.repository)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @After
    fun tearDown() {
        app.container.sharedStudioState.value = StudioUiState()
        harness.close()
    }

    private fun findFirstWebView(root: View): WebView? {
        if (root is WebView) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                val found = findFirstWebView(root.getChildAt(i))
                if (found != null) return found
            }
        }
        return null
    }

    @Test
    fun userScreenLazilyCreatesAndPreservesWebViewAcrossTabSwitches() {
        var rootViewRef: View? = null
        composeRule.setContent {
            rootViewRef = LocalView.current.rootView
            HordecraftTheme {
                Box(modifier = Modifier.width(412.dp).height(800.dp)) {
                    UserScreen(
                        vm = viewModel,
                        studio = StudioUiState(),
                        settings = AppSettings(),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // WebView is not created until the aihorde.net tab is visited.
        composeRule.onNodeWithTag("horde_webview", useUnmergedTree = true).assertDoesNotExist()

        // Switch to aihorde.net tab and capture the WebView instance.
        composeRule.onNodeWithTag("user_tab_aihorde_web", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("horde_webview", useUnmergedTree = true).assertIsDisplayed()
        val firstWebView = rootViewRef?.let(::findFirstWebView)
        assertNotNull("Expected WebView instance to exist on aihorde.net tab", firstWebView)

        // Switch back to Horde & Live tab: WebView should be hidden, not destroyed.
        composeRule.onNodeWithTag("user_tab_horde_live", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("horde_webview", useUnmergedTree = true).assertIsNotDisplayed()
        assertEquals(View.GONE, firstWebView?.visibility)

        // Return to aihorde.net tab: exact same WebView instance is reused and visible.
        composeRule.onNodeWithTag("user_tab_aihorde_web", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("horde_webview", useUnmergedTree = true).assertIsDisplayed()
        val secondWebView = rootViewRef?.let(::findFirstWebView)
        assertSame("Expected same WebView instance after switching tabs", firstWebView, secondWebView)
        assertEquals(View.VISIBLE, secondWebView?.visibility)
    }

    @Test
    fun userScreenBackPressAtWebViewRootReturnsToHordeTab() {
        var dispatcher: OnBackPressedDispatcher? = null
        composeRule.setContent {
            dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            HordecraftTheme {
                Box(modifier = Modifier.width(412.dp).height(800.dp)) {
                    UserScreen(
                        vm = viewModel,
                        studio = StudioUiState(),
                        settings = AppSettings(),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("user_tab_aihorde_web", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("horde_webview", useUnmergedTree = true).assertIsDisplayed()

        composeRule.runOnIdle {
            dispatcher?.onBackPressed()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("horde_webview", useUnmergedTree = true).assertIsNotDisplayed()
    }

    @Test
    fun webViewPaneBackHandlerRespectsIsActiveFlag() {
        var isActive by mutableStateOf(true)
        var backAtRootCount by mutableIntStateOf(0)
        var outerBackCount by mutableIntStateOf(0)
        var dispatcher: OnBackPressedDispatcher? = null

        composeRule.setContent {
            dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            BackHandler(enabled = true) {
                outerBackCount++
            }
            HordecraftTheme {
                Box(modifier = Modifier.width(412.dp).height(800.dp)) {
                    AiHordeWebViewPane(
                        onApplyParsedMetadata = { _, _ -> },
                        onShowMessage = {},
                        isActive = isActive,
                        onBackAtRoot = { backAtRootCount++ },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle { dispatcher?.onBackPressed() }
        composeRule.waitForIdle()
        assertEquals(1, backAtRootCount)
        assertEquals(0, outerBackCount)

        composeRule.runOnIdle { isActive = false }
        composeRule.waitForIdle()
        composeRule.runOnIdle { dispatcher?.onBackPressed() }
        composeRule.waitForIdle()
        assertEquals(1, backAtRootCount)
        assertEquals(1, outerBackCount)
    }
}
