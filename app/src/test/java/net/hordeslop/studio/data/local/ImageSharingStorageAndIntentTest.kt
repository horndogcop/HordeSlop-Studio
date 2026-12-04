package net.hordeslop.studio.data.local

import androidx.core.content.FileProvider
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import androidx.core.content.IntentCompat
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ImageSharingStorageAndIntentTest {

    private lateinit var context: Context
    private lateinit var storageManager: WebpStorageManager

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        clearFileProviderCache()
        storageManager = WebpStorageManager(context)
    }

    private fun clearFileProviderCache() {
        val cacheField = FileProvider::class.java.getDeclaredField("sCache")
        cacheField.isAccessible = true

        @Suppress("UNCHECKED_CAST")
        val cache = cacheField.get(null) as MutableMap<String, Any>

        cache.clear()
    }

    private fun validWebpBytes(): ByteArray = byteArrayOf(
        'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
        26, 0, 0, 0,
        'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte(),
        'V'.code.toByte(), 'P'.code.toByte(), '8'.code.toByte(), ' '.code.toByte(),
        14, 0, 0, 0,
        0xd0.toByte(), 0x01, 0x00, 0x9d.toByte(), 0x01, 0x2a, 0x01, 0x00, 0x01, 0x00, 0x02, 0x00, 0x34, 0x25,
    )

    private fun validPngHeaderBytes(): ByteArray = byteArrayOf(
        0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(),
        0x0D, 0x0A, 0x1A, 0x0A,
        0x00, 0x00, 0x00, 0x0D,
        'I'.code.toByte(), 'H'.code.toByte(), 'D'.code.toByte(), 'R'.code.toByte(),
        0x00, 0x00, 0x02, 0x00,
    )

    private fun validJpegHeaderBytes(): ByteArray = byteArrayOf(
        0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(),
        0x00, 0x10, 'J'.code.toByte(), 'F'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(),
    )

    @Test
    fun detectsMimeTypesFromMagicBytesAndFileExtensions() {
        assertEquals("image/webp", storageManager.detectImageMimeType(bytes = validWebpBytes()))
        assertEquals("image/png", storageManager.detectImageMimeType(bytes = validPngHeaderBytes()))
        assertEquals("image/jpeg", storageManager.detectImageMimeType(bytes = validJpegHeaderBytes()))
        assertEquals("image/png", storageManager.detectImageMimeType(uriString = "file:///tmp/out.png", bytes = null))
        assertEquals("image/jpeg", storageManager.detectImageMimeType(uriString = "file:///tmp/out.jpeg", bytes = null))
        assertEquals("image/gif", storageManager.detectImageMimeType(uriString = "file:///tmp/anim.gif", bytes = null))
        assertEquals("image/webp", storageManager.detectImageMimeType(uriString = "file:///tmp/unknown.bin", bytes = null))
    }

    @Test
    fun createShareIntentUsesFileProviderAccurateMimeAndLosslessByteCopy() = runBlocking {
        val originalBytes = validPngHeaderBytes()
        val imagesDir = File(context.filesDir, "images").apply { mkdirs() }
        val pngFile = File(imagesDir, "lossless_sample.png").apply {
            writeBytes(originalBytes)
        }

        val shareIntent = storageManager.createShareIntent(Uri.fromFile(pngFile).toString())
        assertNotNull(shareIntent)
        shareIntent!!
        assertEquals(Intent.ACTION_SEND, shareIntent.action)
        assertEquals("image/png", shareIntent.type)
        assertTrue((shareIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)

        val streamUri = IntentCompat.getParcelableExtra(shareIntent, Intent.EXTRA_STREAM, Uri::class.java)
        assertNotNull(streamUri)
        assertEquals("${context.packageName}.fileprovider", streamUri!!.authority)
        assertNotNull(shareIntent.clipData)
        assertEquals(streamUri, shareIntent.clipData!!.getItemAt(0).uri)

        val sharedCacheFile = File(File(context.cacheDir, "shared_images"), streamUri.lastPathSegment!!)
        assertTrue(sharedCacheFile.exists())
        // Must copy bytes untouched without bitmap recompression
        assertArrayEquals(originalBytes, sharedCacheFile.readBytes())

        // Missing file returns null cleanly
        assertNull(storageManager.createShareIntent("file:///nonexistent/missing.webp"))
    }

    @Test
    fun copyImageToClipboardSetsContentUriAndReportsMissingFileFailure() = runBlocking {
        val webpBytes = validWebpBytes()
        val imagesDir = File(context.filesDir, "images").apply { mkdirs() }
        val webpFile = File(imagesDir, "clipboard_sample.webp").apply {
            writeBytes(webpBytes)
        }

        val result = storageManager.copyImageToClipboard(Uri.fromFile(webpFile).toString())
        assertTrue(result is CopyImageResult.Success)
        val success = result as CopyImageResult.Success
        assertEquals("image/webp", success.mimeType)
        assertEquals("${context.packageName}.fileprovider", success.contentUri.authority)

        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val primaryClip = cm.primaryClip
        assertNotNull(primaryClip)
        assertEquals(success.contentUri, primaryClip!!.getItemAt(0).uri)
        assertTrue(primaryClip.description.hasMimeType("image/webp"))

        val failure = storageManager.copyImageToClipboard("file:///nonexistent/missing.webp")
        assertTrue(failure is CopyImageResult.Failure)
    }

    @Test
    fun prepareOpenInExternalAppExcludesSelfAndHandlesNoAppAndMissingDataSafely() = runBlocking {
        val webpBytes = validWebpBytes()
        val imagesDir = File(context.filesDir, "images").apply { mkdirs() }
        val webpFile = File(imagesDir, "external_open_sample.webp").apply {
            writeBytes(webpBytes)
        }
        val uriString = Uri.fromFile(webpFile).toString()

        // 1. Missing image returns MISSING_IMAGE_DATA without crashing
        val missingRes = storageManager.prepareOpenInExternalApp("file:///nonexistent/missing.webp")
        assertTrue(missingRes is OpenInAppResult.Failure)
        assertEquals(OpenInAppFailureReason.MISSING_IMAGE_DATA, (missingRes as OpenInAppResult.Failure).reason)

        // 2. No external viewer installed -> NO_COMPATIBLE_APP
        val noAppRes = storageManager.prepareOpenInExternalApp(uriString)
        assertTrue(noAppRes is OpenInAppResult.Failure)
        assertEquals(OpenInAppFailureReason.NO_COMPATIBLE_APP, (noAppRes as OpenInAppResult.Failure).reason)

        // 3. Only own app matches -> still NO_COMPATIBLE_APP
        val shadowPm = shadowOf(context.packageManager)
        val ownViewer = ComponentName(context.packageName, "${context.packageName}.OwnImageViewer")
        shadowPm.addActivityIfNotPresent(ownViewer)
        shadowPm.addIntentFilterForActivity(
            ownViewer,
            IntentFilter(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addDataScheme("content")
                addDataType("image/*")
            },
        )
        val ownOnlyRes = storageManager.prepareOpenInExternalApp(uriString)
        assertTrue(ownOnlyRes is OpenInAppResult.Failure)
        assertEquals(OpenInAppFailureReason.NO_COMPATIBLE_APP, (ownOnlyRes as OpenInAppResult.Failure).reason)

        // 4. Register external viewer -> Ready with ACTION_CHOOSER wrapping ACTION_VIEW and excluding own component
        val externalViewer = ComponentName("org.example.viewer", "org.example.viewer.ImageActivity")
        shadowPm.addActivityIfNotPresent(externalViewer)
        shadowPm.addIntentFilterForActivity(
            externalViewer,
            IntentFilter(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addDataScheme("content")
                addDataType("image/*")
            },
        )

        val readyRes = storageManager.prepareOpenInExternalApp(uriString)
        assertTrue(readyRes is OpenInAppResult.Ready)
        val ready = readyRes as OpenInAppResult.Ready
        assertEquals("image/webp", ready.mimeType)
        assertEquals(Intent.ACTION_CHOOSER, ready.chooserIntent.action)
        val innerViewIntent = IntentCompat.getParcelableExtra(
            ready.chooserIntent,
            Intent.EXTRA_INTENT,
            Intent::class.java,
        )!!
        assertEquals(Intent.ACTION_VIEW, innerViewIntent.action)
        assertEquals("image/webp", innerViewIntent.type)
        assertEquals("${context.packageName}.fileprovider", innerViewIntent.data?.authority)
        assertTrue((innerViewIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
        val excluded = IntentCompat.getParcelableArrayExtra(
            ready.chooserIntent,
            Intent.EXTRA_EXCLUDE_COMPONENTS,
            ComponentName::class.java,
        )?.filterIsInstance<ComponentName>().orEmpty()
        assertTrue(excluded.contains(ownViewer))
    }
}
