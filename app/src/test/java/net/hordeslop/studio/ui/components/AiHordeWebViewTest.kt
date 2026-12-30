package net.hordeslop.studio.ui.components

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import net.hordeslop.studio.testing.createCleanComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.ui.screens.SettingsCallbacks
import net.hordeslop.studio.ui.screens.SettingsScreen
import net.hordeslop.studio.ui.screens.SettingsTestTags
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1000dp-h4500dp-mdpi")
class AiHordeWebViewTest {

    @get:Rule
    val composeRule = createCleanComposeRule()

    @org.junit.Before
    fun clearProviderCache() {
        runCatching {
            val cacheField = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache")
            cacheField.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            (cacheField.get(null) as? MutableMap<String, Any>)?.clear()
        }
    }

    @Test
    fun testDomainValidatorAllowsOnlyHordeAndHaidraDomains() {
        assertTrue(AiHordeDomainValidator.isAllowedHordeDomain("https://aihorde.net"))
        assertTrue(AiHordeDomainValidator.isAllowedHordeDomain("https://aihorde.net/"))
        assertTrue(AiHordeDomainValidator.isAllowedHordeDomain("https://aihorde.net/register"))
        assertTrue(AiHordeDomainValidator.isAllowedHordeDomain("https://sub.aihorde.net/path?q=1"))
        assertTrue(AiHordeDomainValidator.isAllowedHordeDomain("https://haidra.net"))
        assertTrue(AiHordeDomainValidator.isAllowedHordeDomain("https://api.haidra.net/api/v2"))
        assertTrue(AiHordeDomainValidator.isAllowedHordeDomain("http://aihorde.net"))

        assertFalse(AiHordeDomainValidator.isAllowedHordeDomain("https://google.com"))
        assertFalse(AiHordeDomainValidator.isAllowedHordeDomain("https://civitai.com"))
        assertFalse(AiHordeDomainValidator.isAllowedHordeDomain("https://discord.gg"))
        assertFalse(AiHordeDomainValidator.isAllowedHordeDomain("https://fakeaihorde.net"))
        assertFalse(AiHordeDomainValidator.isAllowedHordeDomain("https://aihorde.net.attacker.org"))
        assertFalse(AiHordeDomainValidator.isAllowedHordeDomain("https://haidra.net.attacker.org"))
        assertFalse(AiHordeDomainValidator.isAllowedHordeDomain(""))
        assertFalse(AiHordeDomainValidator.isAllowedHordeDomain("   "))
        assertFalse(AiHordeDomainValidator.isAllowedHordeDomain("invalid-uri"))
    }

    @Test
    fun testDomainValidatorAllowsHttpsCloudflareChallengeDomainsForNavigation() {
        assertTrue(AiHordeDomainValidator.isAllowedChallengeDomain("https://challenges.cloudflare.com/turnstile/v0/api.js"))
        assertTrue(AiHordeDomainValidator.isAllowedChallengeDomain("https://sub.challenges.cloudflare.com/"))
        assertTrue(AiHordeDomainValidator.isAllowedChallengeDomain("https://cloudflareinsights.com/"))
        assertTrue(AiHordeDomainValidator.isAllowedChallengeDomain("https://static.cloudflareinsights.com/beacon.min.js"))

        assertTrue(AiHordeDomainValidator.isAllowedInAppNavigationUrl("https://aihorde.net/"))
        assertTrue(AiHordeDomainValidator.isAllowedInAppNavigationUrl("https://challenges.cloudflare.com/"))
        assertTrue(AiHordeDomainValidator.isAllowedInAppNavigationUrl("https://static.cloudflareinsights.com/beacon.min.js"))

        assertFalse(AiHordeDomainValidator.isAllowedChallengeDomain("http://challenges.cloudflare.com/"))
        assertFalse(AiHordeDomainValidator.isAllowedChallengeDomain("https://challenges.cloudflare.com.attacker.org/"))
        assertFalse(AiHordeDomainValidator.isAllowedChallengeDomain("https://evil-challenges.cloudflare.com/"))
        assertFalse(AiHordeDomainValidator.isAllowedChallengeDomain("https://cloudflareinsights.com.attacker.org/"))
        assertFalse(AiHordeDomainValidator.isAllowedChallengeDomain("https://discord.gg/"))
        assertFalse(AiHordeDomainValidator.isAllowedInAppNavigationUrl("https://discord.gg/"))
        assertFalse(AiHordeDomainValidator.isAllowedInAppNavigationUrl("https://google.com/"))
    }

    @Test
    fun testConfigureWebViewCookiesEnablesFirstAndThirdPartyCookies() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(false)
        val webView = WebView(context)

        configureWebViewCookies(webView)
        assertTrue(cookieManager.acceptCookie())

        // Robolectric's ShadowCookieManager does not track per-WebView third-party cookie state,
        // so also verify both CookieManager calls are invoked with true.
        var acceptFirstParty: Boolean? = null
        var acceptThirdParty: Boolean? = null
        var thirdPartyView: WebView? = null
        configureWebViewCookies(
            webView = webView,
            onSetAcceptCookie = { acceptFirstParty = it },
            onSetAcceptThirdPartyCookies = { view, accept ->
                thirdPartyView = view
                acceptThirdParty = accept
            },
        )
        assertEquals(true, acceptFirstParty)
        assertEquals(true, acceptThirdParty)
        assertEquals(webView, thirdPartyView)
    }

    @Test
    @Suppress("DEPRECATION")
    fun testConfigureWebViewSettingsEnablesStorageAndKeepsHardeningFlags() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val webView = WebView(context)

        configureWebViewSettings(webView.settings)

        assertTrue(webView.settings.javaScriptEnabled)
        assertTrue(webView.settings.domStorageEnabled)
        assertTrue(webView.settings.databaseEnabled)
        assertFalse(webView.settings.allowFileAccess)
        assertFalse(webView.settings.allowContentAccess)
        assertEquals(WebSettings.MIXED_CONTENT_NEVER_ALLOW, webView.settings.mixedContentMode)
        assertFalse(webView.settings.supportMultipleWindows())
    }

    @Test
    fun testScriptInjectorBuildsValidLocalStorageScript() {
        val script = AiHordeScriptInjector.buildLocalStorageApiKeyScript("0000000000")
        assertTrue(script.contains("var apiKeyValue = \"0000000000\";"))
        assertTrue(script.contains("window.localStorage.setItem('remember_api_key', 'true');"))
        assertTrue(script.contains("window.localStorage.setItem('api_key', JSON.stringify(apiKeyValue));"))
        assertTrue(script.contains("window.localStorage.setItem('apiKey', apiKeyValue);"))

        val scriptWithSpecialChars = AiHordeScriptInjector.buildLocalStorageApiKeyScript("key\"with\\special")
        assertTrue(scriptWithSpecialChars.contains("var apiKeyValue = "))
        assertTrue(scriptWithSpecialChars.contains("window.localStorage.setItem('remember_api_key', 'true');"))
        assertTrue(scriptWithSpecialChars.contains("window.localStorage.setItem('api_key', JSON.stringify(apiKeyValue));"))
        assertTrue(scriptWithSpecialChars.contains("window.localStorage.setItem('apiKey', apiKeyValue);"))
        assertTrue(scriptWithSpecialChars.contains("key\\\"with\\\\special"))

        assertTrue(AiHordeScriptInjector.BRIDGE_POLYFILL_SCRIPT.contains("navigator.clipboard.writeText"))
        assertTrue(AiHordeScriptInjector.BRIDGE_POLYFILL_SCRIPT.contains("navigator.clipboard.write"))
        assertTrue(AiHordeScriptInjector.BRIDGE_POLYFILL_SCRIPT.contains("window.AndroidBridge.copyToClipboard"))
        assertTrue(AiHordeScriptInjector.BRIDGE_POLYFILL_SCRIPT.contains("window.AndroidBridge.copyImage"))
        assertTrue(AiHordeScriptInjector.BRIDGE_POLYFILL_SCRIPT.contains("navigator.share"))
        assertTrue(AiHordeScriptInjector.BRIDGE_POLYFILL_SCRIPT.contains("window.AndroidBridge.shareData"))
        assertTrue(AiHordeScriptInjector.BRIDGE_POLYFILL_SCRIPT.contains("window.AndroidBridge.shareDataWithFile"))

        val blobScript = AiHordeScriptInjector.buildBlobDownloadScript("blob:https://aihorde.net/123", "art.png", "image/png")
        assertTrue(blobScript.contains(org.json.JSONObject.quote("blob:https://aihorde.net/123")))
        assertTrue(blobScript.contains("window.AndroidBridge.downloadImage"))
    }

    @Test
    fun testDownloadHelperDecodesDataUriCorrectly() {
        val sampleDataUri = "data:image/webp;base64,UklGRh4AAABXRUJQVlA4TBEAAAAvAAAAAAfQ//73v/+BiOh/AAA="
        val decoded = AiHordeDownloadHelper.decodeDataUri(sampleDataUri)
        assertNotNull(decoded)
        assertEquals("image/webp", decoded?.mimeType)
        assertEquals("webp", decoded?.extension)
        assertTrue((decoded?.bytes?.size ?: 0) > 0)
    }

    @Test
    fun testAndroidWebBridgeCopiesToClipboard() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var toastMessage: String? = null
        val bridge = AndroidWebBridge(context) { toastMessage = it }

        bridge.copyToClipboard("test-clipboard-content")
        shadowOf(context.mainLooper).idle()

        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        assertEquals("test-clipboard-content", cm.primaryClip?.getItemAt(0)?.text?.toString())
        assertEquals("Copied to clipboard", toastMessage)
    }

    @Test
    fun testAndroidWebBridgeCopiesImageDataUriToClipboard() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var toastMessage: String? = null
        val bridge = AndroidWebBridge(context) { toastMessage = it }

        bridge.copyImage("data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=")
        shadowOf(context.mainLooper).idle()

        assertEquals("Copied image to clipboard", toastMessage)
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        assertNotNull(cm.primaryClip?.getItemAt(0)?.uri)
    }

    @Test
    fun testAndroidWebBridgeSharesDataIntent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = AndroidWebBridge(context) {}

        bridge.shareData("Sample Title", "Check this prompt out", "https://aihorde.net")
        shadowOf(context.mainLooper).idle()

        val nextStartedActivity = shadowOf(context as android.app.Application).nextStartedActivity
        assertNotNull(nextStartedActivity)
        assertEquals(Intent.ACTION_CHOOSER, nextStartedActivity.action)

        val targetIntent = nextStartedActivity.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        assertNotNull(targetIntent)
        assertEquals(Intent.ACTION_SEND, targetIntent?.action)
        assertEquals("Sample Title", targetIntent?.getStringExtra(Intent.EXTRA_SUBJECT))
        assertTrue(targetIntent?.getStringExtra(Intent.EXTRA_TEXT)?.contains("Check this prompt out") == true)
        assertTrue(targetIntent?.getStringExtra(Intent.EXTRA_TEXT)?.contains("https://aihorde.net") == true)
    }

    @Test
    fun testAndroidWebBridgeSharesFileIntent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = AndroidWebBridge(context) {}

        bridge.shareDataWithFile(
            title = "Generated Art",
            text = "Prompt",
            url = null,
            dataUrl = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=",
            filename = "art.png",
            mimeType = "image/png",
        )
        shadowOf(context.mainLooper).idle()

        val nextStartedActivity = shadowOf(context as android.app.Application).nextStartedActivity
        assertNotNull(nextStartedActivity)
        assertEquals(Intent.ACTION_CHOOSER, nextStartedActivity.action)

        val targetIntent = nextStartedActivity.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        assertNotNull(targetIntent)
        assertEquals(Intent.ACTION_SEND, targetIntent?.action)
        assertEquals("image/png", targetIntent?.type)
        assertNotNull(targetIntent?.getParcelableExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java))
    }

    @Test
    fun testFirstRunOnboardingDialogOpensAndDismissesAiHordeWebViewDialog() {
        composeRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                    HordeModeScaffold(
                        currentDestination = ActivityDestination.IMAGE_GEN,
                        settings = AppSettings(onboardingCompleted = false),
                        userStats = UserStatsSummary(authMode = AuthMode.ANONYMOUS),
                        activeJobs = emptyList(),
                        queuePaused = false,
                        onDismissOnboarding = {},
                    ) {
                        // content
                    }
                }
            }
        }

        composeRule.waitForIdle()

        // Button to open aihorde.net in onboarding should be displayed
        val openButton = composeRule.onNodeWithTag("onboarding_open_aihorde_button", useUnmergedTree = true)
        openButton.assertIsDisplayed()
        openButton.performClick()

        composeRule.waitForIdle()

        // Fullscreen WebView dialog should appear
        val dialog = composeRule.onNodeWithTag("aihorde_webview_dialog", useUnmergedTree = true)
        dialog.assertIsDisplayed()

        // Open in browser button should be displayed at top of dialog
        composeRule.onNodeWithTag("dialog_open_in_browser_button", useUnmergedTree = true).assertIsDisplayed()

        // Close button should dismiss the dialog
        val closeButton = composeRule.onNodeWithTag("dialog_close_button", useUnmergedTree = true)
        closeButton.assertIsDisplayed()
        closeButton.performClick()

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aihorde_webview_dialog", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun testSettingsScreenOpensAndDismissesAiHordeWebViewDialog() {
        val dummyCallbacks = SettingsCallbacks(
            clearToast = {},
            saveHordeApiKey = {},
            saveApiBaseUrl = {},
            setGlobalRateLimitSeconds = {},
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
            exportDatabase = { _, _ -> },
            importDatabase = { _, _ -> },
            setAiNoticeDismissed = {},
        )

        composeRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                    SettingsScreen(
                        settings = AppSettings(hordeApiKey = "saved-test-api-key"),
                        callbacks = dummyCallbacks,
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // Expand server address editor in Settings API key card
        composeRule.onNodeWithTag(SettingsTestTags.HORDE_SERVER_ADDRESS_TRIGGER, useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()

        // Button to open active server in webview in server section
        val settingsOpenButton = composeRule.onNodeWithTag("settings_open_aihorde_button", useUnmergedTree = true)
        settingsOpenButton.assertIsDisplayed()
        settingsOpenButton.performClick()

        composeRule.waitForIdle()

        // Dialog appears with open in browser button
        val dialog = composeRule.onNodeWithTag("aihorde_webview_dialog", useUnmergedTree = true)
        dialog.assertIsDisplayed()
        composeRule.onNodeWithTag("dialog_open_in_browser_button", useUnmergedTree = true).assertIsDisplayed()

        // Close it
        composeRule.onNodeWithTag("dialog_close_button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aihorde_webview_dialog", useUnmergedTree = true).assertDoesNotExist()
    }
}
