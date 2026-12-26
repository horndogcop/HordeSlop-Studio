package net.hordeslop.studio.ui.screens

import androidx.activity.OnBackPressedDispatcherOwner
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import net.hordeslop.studio.domain.CivitaiPreview
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.components.HordeModalDialog
import net.hordeslop.studio.ui.components.LocalActivityRootWindowInsetsReader
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-mdpi")
class CivitaiDialogInsetsAndBackTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private fun samplePreviewTarget(): PreviewDetailTarget = PreviewDetailTarget(
        preview = CivitaiPreview(
            url = "https://example.invalid/preview.png",
            isMature = false,
            imageId = 101L,
            metaUnavailable = true,
        ),
        modelId = 42L,
        modelVersionId = 99L,
        assetName = "Sample Civitai LoRA",
        versionLabel = "v1.0",
        modelDescription = "Inset clearance test preview.",
    )

    private fun simulatedBarInsets(statusTopPx: Int, navBottomPx: Int): WindowInsetsCompat =
        WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, statusTopPx, 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, navBottomPx))
            .setInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars(), Insets.of(0, statusTopPx, 0, 0))
            .setInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, navBottomPx))
            .setVisible(WindowInsetsCompat.Type.statusBars(), true)
            .setVisible(WindowInsetsCompat.Type.navigationBars(), true)
            .build()

    private fun dispatchBackOnTopShowingDialog() {
        val dialog = ShadowDialog.getShownDialogs().lastOrNull { it.isShowing }
        assertNotNull("Expected an active showing Dialog window", dialog)
        composeTestRule.runOnUiThread {
            val owner = dialog as? OnBackPressedDispatcherOwner
            if (owner != null) {
                owner.onBackPressedDispatcher.onBackPressed()
            } else {
                @Suppress("DEPRECATION")
                dialog!!.onBackPressed()
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h780dp-mdpi")
    fun previewDetailClearsPhoneStatusAndThreeButtonNavbarWhenDialogInsetsAreZero() {
        val statusTopPx = with(composeTestRule.density) { 24.dp.roundToPx() }
        val navBottomPx = with(composeTestRule.density) { 48.dp.roundToPx() }
        val rootHeightPx = with(composeTestRule.density) { 780.dp.toPx() }
        val simulated = simulatedBarInsets(statusTopPx, navBottomPx)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivityRootWindowInsetsReader provides { simulated }) {
                HordecraftTheme {
                    CivitaiPreviewDetailDialog(
                        target = samplePreviewTarget(),
                        onOpenCivitaiUrl = {},
                        onDismiss = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val topBarBounds = composeTestRule
            .onNodeWithTag("preview_detail_topbar", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        val closeBounds = composeTestRule
            .onNodeWithTag("preview_detail_close_button", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        val contentBounds = composeTestRule
            .onNodeWithTag("preview_detail_content_column", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        assertTrue(
            "Preview detail top bar overlapped phone status bar: topBar=$topBarBounds close=$closeBounds statusTopPx=$statusTopPx",
            topBarBounds.top >= statusTopPx - 1f && closeBounds.top >= statusTopPx - 1f,
        )
        assertTrue(
            "Preview detail content overlapped phone 3-button navbar: content=$contentBounds rootHeight=$rootHeightPx navBottomPx=$navBottomPx",
            contentBounds.bottom <= rootHeightPx - navBottomPx + 1f,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h1000dp-mdpi")
    fun previewDetailClearsTabletStatusAndTaskbarWhenDialogInsetsAreZero() {
        val statusTopPx = with(composeTestRule.density) { 24.dp.roundToPx() }
        val navBottomPx = with(composeTestRule.density) { 72.dp.roundToPx() }
        val rootHeightPx = with(composeTestRule.density) { 1000.dp.toPx() }
        val simulated = simulatedBarInsets(statusTopPx, navBottomPx)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivityRootWindowInsetsReader provides { simulated }) {
                HordecraftTheme {
                    CivitaiPreviewDetailDialog(
                        target = samplePreviewTarget(),
                        onOpenCivitaiUrl = {},
                        onDismiss = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val dialogBounds = composeTestRule
            .onNodeWithTag("civitai_preview_detail_dialog", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        assertTrue(
            "Preview detail top overlapped tablet status bar: dialog=$dialogBounds statusTopPx=$statusTopPx",
            dialogBounds.top >= statusTopPx - 1f,
        )
        assertTrue(
            "Preview detail bottom overlapped tablet taskbar: dialog=$dialogBounds rootHeight=$rootHeightPx navBottomPx=$navBottomPx",
            dialogBounds.bottom <= rootHeightPx - navBottomPx + 1f,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h780dp-mdpi")
    fun webViewDialogClearsPhoneStatusAndThreeButtonNavbarWhenDialogInsetsAreZero() {
        assertWebViewClearsBars(
            statusBarDp = 24,
            navBarDp = 48,
            screenHeightDp = 780,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h1000dp-mdpi")
    fun webViewDialogClearsTabletStatusAndTaskbarWhenDialogInsetsAreZero() {
        assertWebViewClearsBars(
            statusBarDp = 24,
            navBarDp = 72,
            screenHeightDp = 1000,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h1000dp-mdpi")
    fun systemBackUnwindsCivitaiLayersOneByOneAndPreservesSearchState() {
        var searchQuery by mutableStateOf("anime style")
        var showSearch by mutableStateOf(true)
        var showLoraDetail by mutableStateOf(true)
        var showPreviewDetail by mutableStateOf(true)
        var showWebView by mutableStateOf(true)

        composeTestRule.setContent {
            HordecraftTheme {
                Text("Studio", modifier = Modifier.testTag("studio_root_marker"))
                if (showSearch) {
                    HordeModalDialog(
                        onDismiss = { showSearch = false },
                        header = { Text("Search: $searchQuery") },
                        footer = {},
                        modifier = Modifier.testTag("mock_civitai_search_dialog"),
                    ) {
                        Text("Results for $searchQuery")
                    }
                }
                if (showLoraDetail) {
                    HordeModalDialog(
                        onDismiss = { showLoraDetail = false },
                        header = { Text("LoRA Detail") },
                        footer = {},
                        modifier = Modifier.testTag("mock_lora_detail_dialog"),
                    ) {
                        Text("Details")
                    }
                }
                if (showPreviewDetail) {
                    CivitaiPreviewDetailDialog(
                        target = samplePreviewTarget(),
                        onOpenCivitaiUrl = {},
                        onDismiss = { showPreviewDetail = false },
                    )
                }
                if (showWebView) {
                    CivitaiWebViewDialog(
                        url = "https://civitai.com/models/42",
                        onApplyParsedMetadata = { _, _ -> },
                        onShowMessage = {},
                        onDismiss = { showWebView = false },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // 1. Back dismisses WebView -> Preview Detail
        dispatchBackOnTopShowingDialog()
        assertFalse(showWebView)
        assertTrue(showPreviewDetail)
        assertTrue(showLoraDetail)
        assertTrue(showSearch)
        assertEquals("anime style", searchQuery)

        // 2. Back dismisses Preview Detail -> LoRA Detail
        dispatchBackOnTopShowingDialog()
        assertFalse(showPreviewDetail)
        assertTrue(showLoraDetail)
        assertTrue(showSearch)

        // 3. Back dismisses LoRA Detail -> Search List (searchQuery preserved)
        dispatchBackOnTopShowingDialog()
        assertFalse(showLoraDetail)
        assertTrue(showSearch)
        assertEquals("anime style", searchQuery)

        // 4. Back dismisses Search List -> Studio
        dispatchBackOnTopShowingDialog()
        assertFalse(showSearch)
        composeTestRule.onNodeWithTag("studio_root_marker").assertIsDisplayed()
    }

    private fun assertWebViewClearsBars(
        statusBarDp: Int,
        navBarDp: Int,
        screenHeightDp: Int,
    ) {
        val statusTopPx = with(composeTestRule.density) { statusBarDp.dp.roundToPx() }
        val navBottomPx = with(composeTestRule.density) { navBarDp.dp.roundToPx() }
        val rootHeightPx = with(composeTestRule.density) { screenHeightDp.dp.toPx() }
        val simulated = simulatedBarInsets(statusTopPx, navBottomPx)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivityRootWindowInsetsReader provides { simulated }) {
                HordecraftTheme {
                    CivitaiWebViewDialog(
                        url = "https://civitai.com/models/42",
                        onApplyParsedMetadata = { _, _ -> },
                        onShowMessage = {},
                        onDismiss = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val closeBounds = composeTestRule
            .onNodeWithTag("civitai_webview_close_button", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        val paneBounds = composeTestRule
            .onNodeWithTag("civitai_webview_pane", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        assertTrue(
            "WebView close button overlapped status bar: close=$closeBounds statusTopPx=$statusTopPx",
            closeBounds.top >= statusTopPx - 1f,
        )
        assertTrue(
            "WebView pane bottom overlapped navbar/taskbar: pane=$paneBounds rootHeight=$rootHeightPx navBottomPx=$navBottomPx",
            paneBounds.bottom <= rootHeightPx - navBottomPx + 1f,
        )
    }
}
