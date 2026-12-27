package net.hordeslop.studio.ui.components

import android.annotation.SuppressLint
import android.app.Application
import android.content.BroadcastReceiver
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Environment
import android.webkit.WebView
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiHordeWebViewSecurityTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        runCatching {
            val cacheField = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache")
            cacheField.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            (cacheField.get(null) as? MutableMap<String, Any>)?.clear()
        }
    }

    @Test
    fun extractContentDispositionFilenameHandlesHeaders() {
        assertEquals(
            "../../secret.png",
            AiHordeDownloadHelper.extractContentDispositionFilename("attachment; filename=\"../../secret.png\""),
        )
        assertEquals(
            "art.webp",
            AiHordeDownloadHelper.extractContentDispositionFilename("attachment; FILENAME=art.webp; size=42"),
        )
        assertNull(AiHordeDownloadHelper.extractContentDispositionFilename("attachment; filename=\"\""))
        assertNull(AiHordeDownloadHelper.extractContentDispositionFilename(null))
    }

    @Test
    fun sanitizeFilenameStripsTraversalSeparatorsAndHiddenNames() {
        assertEquals("passwd", AiHordeDownloadHelper.sanitizeFilename("../../etc/passwd"))
        assertEquals("evil.png", AiHordeDownloadHelper.sanitizeFilename("..\\..\\evil.png"))
        assertEquals("bashrc", AiHordeDownloadHelper.sanitizeFilename(".bashrc"))

        val dotDotFallback = AiHordeDownloadHelper.sanitizeFilename("..", fallbackPrefix = "aihorde", defaultExtension = "png")
        assertTrue(dotDotFallback.startsWith("aihorde_"))
        assertTrue(dotDotFallback.endsWith(".png"))

        val dotFallback = AiHordeDownloadHelper.sanitizeFilename(".", fallbackPrefix = "aihorde", defaultExtension = "webp")
        assertTrue(dotFallback.startsWith("aihorde_"))
        assertTrue(dotFallback.endsWith(".webp"))
    }

    @Test
    fun saveBytesToLegacyDirectoryPreventsPathTraversalEscape() {
        val sandboxRoot = File(context.cacheDir, "legacy_dl_sandbox_${System.nanoTime()}").apply { mkdirs() }
        val downloadsDir = File(sandboxRoot, "downloads").apply { mkdirs() }
        val outsideTarget = File(sandboxRoot, "pwned.png")
        outsideTarget.delete()

        try {
            val payload = byteArrayOf(1, 2, 3, 4)
            val saved = AiHordeDownloadHelper.saveBytesToLegacyDirectory(
                downloadsDir = downloadsDir,
                rawFilename = "../../pwned.png",
                bytes = payload,
                defaultExtension = "png",
            )
            assertEquals(downloadsDir.canonicalFile, saved.canonicalFile.parentFile)
            assertEquals("pwned.png", saved.name)
            assertFalse(outsideTarget.exists())
            assertTrue(saved.exists())

            val dotDotSaved = AiHordeDownloadHelper.saveBytesToLegacyDirectory(
                downloadsDir = downloadsDir,
                rawFilename = "..",
                bytes = payload,
                defaultExtension = "png",
            )
            assertEquals(downloadsDir.canonicalFile, dotDotSaved.canonicalFile.parentFile)
            assertTrue(dotDotSaved.name.startsWith("aihorde_"))
        } finally {
            sandboxRoot.deleteRecursively()
        }
    }

    @Test
    fun writeTempSharedFileContainsDotAndTraversalNamesInsideSharedImages() {
        val sharedDir = File(context.cacheDir, "shared_images")
        val parentCanary = File(context.cacheDir, "canary_outside.png")
        parentCanary.delete()

        val saved = AiHordeDownloadHelper.writeTempSharedFile(
            context = context,
            bytes = byteArrayOf(9, 8, 7),
            filename = "../canary_outside.png",
        )
        assertEquals(sharedDir.canonicalFile, saved.canonicalFile.parentFile)
        assertFalse(parentCanary.exists())

        val dotDotSaved = AiHordeDownloadHelper.writeTempSharedFile(
            context = context,
            bytes = byteArrayOf(9, 8, 7),
            filename = "..",
        )
        assertEquals(sharedDir.canonicalFile, dotDotSaved.canonicalFile.parentFile)
        assertTrue(dotDotSaved.name.startsWith("hordeslop_share_"))
    }

    @Test
    @Config(sdk = [28])
    @Suppress("DEPRECATION")
    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    fun downloadDataUriOnApi28SanitizesFilenameInDownloadsDir() {
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val escapedFile = File(downloadsDir.parentFile, "escape_api28.png")
        escapedFile.delete()
        val containedFile = File(downloadsDir, "escape_api28.png")
        containedFile.delete()

        var scannedUri: Uri? = null
        val mediaScanReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_MEDIA_SCANNER_SCAN_FILE) {
                    scannedUri = intent.data
                }
            }
        }
        val mediaScanFilter = IntentFilter(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE).apply {
            addDataScheme("file")
        }
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(
                mediaScanReceiver,
                mediaScanFilter,
                Context.RECEIVER_EXPORTED,
            )
        } else {
            context.registerReceiver(
                mediaScanReceiver,
                mediaScanFilter,
            )
        }

        try {
            var message: String? = null
            val pngDataUri = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
            AiHordeDownloadHelper.downloadUrl(
                context = context,
                url = pngDataUri,
                contentDisposition = "attachment; filename=\"../../escape_api28.png\"",
                mimeType = "image/png",
                onShowMessage = { message = it },
            )
            shadowOf(context.mainLooper).idle()

            assertFalse(escapedFile.exists())
            assertTrue(containedFile.exists())
            assertEquals("Saved image to Downloads: escape_api28.png", message)
            assertEquals(Uri.fromFile(containedFile), scannedUri)
        } finally {
            context.unregisterReceiver(mediaScanReceiver)
        }
    }

    @Test
    fun trustedJsBridgeUrlRequiresRestrictedHttpsHordeOrigin() {
        assertFalse(AiHordeDomainValidator.shouldAttachJsBridge(restrictToHordeDomains = false))
        assertTrue(AiHordeDomainValidator.shouldAttachJsBridge(restrictToHordeDomains = true))

        assertTrue(AiHordeDomainValidator.isTrustedJsBridgeUrl("https://aihorde.net/", restrictToHordeDomains = true))
        assertTrue(AiHordeDomainValidator.isTrustedJsBridgeUrl("https://sub.haidra.net/studio", restrictToHordeDomains = true))

        assertFalse(AiHordeDomainValidator.isTrustedJsBridgeUrl("https://aihorde.net/", restrictToHordeDomains = false))
        assertFalse(AiHordeDomainValidator.isTrustedJsBridgeUrl("http://aihorde.net/", restrictToHordeDomains = true))
        assertFalse(AiHordeDomainValidator.isTrustedJsBridgeUrl("data:text/html,<script></script>", restrictToHordeDomains = true))
        assertFalse(AiHordeDomainValidator.isTrustedJsBridgeUrl("blob:https://aihorde.net/123", restrictToHordeDomains = true))
        assertFalse(AiHordeDomainValidator.isTrustedJsBridgeUrl("about:blank", restrictToHordeDomains = true))
        assertFalse(AiHordeDomainValidator.isTrustedJsBridgeUrl("https://civitai.com/", restrictToHordeDomains = true))
        assertFalse(AiHordeDomainValidator.isTrustedJsBridgeUrl("https://aihorde.net.attacker.org/", restrictToHordeDomains = true))
        assertFalse(AiHordeDomainValidator.isTrustedJsBridgeUrl("https://challenges.cloudflare.com/", restrictToHordeDomains = true))
        assertFalse(AiHordeDomainValidator.isTrustedJsBridgeUrl("https://static.cloudflareinsights.com/", restrictToHordeDomains = true))
        assertFalse(AiHordeDomainValidator.isAllowedHordeDomain("https://challenges.cloudflare.com/"))
        assertFalse(AiHordeDomainValidator.isTrustedJsBridgeUrl(null, restrictToHordeDomains = true))
    }

    @Test
    fun configureHordeJsBridgeDoesNotAttachWhenUnrestricted() {
        val unrestrictedWebView = WebView(context)
        val attachedUnrestricted = configureHordeJsBridge(
            webView = unrestrictedWebView,
            context = context,
            restrictToHordeDomains = false,
            onShowMessage = {},
        )
        assertFalse(attachedUnrestricted)
        assertNull(shadowOf(unrestrictedWebView).getJavascriptInterface("AndroidBridge"))

        val restrictedWebView = WebView(context)
        val attachedRestricted = configureHordeJsBridge(
            webView = restrictedWebView,
            context = context,
            restrictToHordeDomains = true,
            onShowMessage = {},
        )
        assertTrue(attachedRestricted)
        assertNotNull(shadowOf(restrictedWebView).getJavascriptInterface("AndroidBridge"))
    }

    @Test
    fun androidWebBridgeBlocksActionsWhenInvocationGuardDeniesOrigin() {
        var message: String? = null
        val blockedBridge = AndroidWebBridge(
            context = context,
            onShowMessage = { message = it },
            isInvocationAllowed = { false },
        )

        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("seed", "initial"))

        blockedBridge.copyToClipboard("hijacked")
        blockedBridge.shareData("Title", "Body", "https://evil.example")
        blockedBridge.copyImage("data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=")
        shadowOf(context.mainLooper).idle()

        assertEquals("initial", cm.primaryClip?.getItemAt(0)?.text?.toString())
        assertNull(shadowOf(context as Application).nextStartedActivity)
        assertNull(message)
    }
}
