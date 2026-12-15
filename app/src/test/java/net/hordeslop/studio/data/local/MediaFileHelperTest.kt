package net.hordeslop.studio.data.local

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.core.content.FileProvider
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MediaFileHelperTest {

    private lateinit var context: Context
    private lateinit var tempBackingDir: File

    private class FakeMediaStoreProvider(
        private val backingDir: File,
    ) : ContentProvider() {
        var failWriteStream: Boolean = false
        val insertedValues = mutableListOf<ContentValues>()
        val createdUris = mutableListOf<Uri>()
        val deletedUris = mutableListOf<Uri>()
        val activeFiles = ConcurrentHashMap<Uri, File>()
        private val seq = AtomicInteger(0)

        override fun onCreate(): Boolean = true

        override fun insert(uri: Uri, values: ContentValues?): Uri {
            if (values != null) insertedValues += ContentValues(values)
            val id = seq.incrementAndGet()
            val itemUri = Uri.parse("content://${MediaStore.AUTHORITY}/downloads/$id")
            val file = File(backingDir, "mediastore_$id.bin").apply { createNewFile() }
            createdUris += itemUri
            activeFiles[itemUri] = file
            return itemUri
        }

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
            if (mode.contains("w") && failWriteStream) return null
            val file = activeFiles[uri] ?: throw FileNotFoundException("Missing $uri")
            val pfdMode = if (mode.contains("w")) {
                ParcelFileDescriptor.MODE_WRITE_ONLY or
                    ParcelFileDescriptor.MODE_CREATE or
                    ParcelFileDescriptor.MODE_TRUNCATE
            } else {
                ParcelFileDescriptor.MODE_READ_ONLY
            }
            return ParcelFileDescriptor.open(file, pfdMode)
        }

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
            deletedUris += uri
            return if (activeFiles.remove(uri)?.delete() == true) 1 else 0
        }

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor = MatrixCursor(projection ?: emptyArray())

        override fun getType(uri: Uri): String = "image/png"

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = 0
    }

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        clearFileProviderCache()
        tempBackingDir = File(context.cacheDir, "media_helper_test_${System.nanoTime()}").apply { mkdirs() }
        File(context.cacheDir, MediaFileHelper.SHARED_IMAGES_DIR_NAME).deleteRecursively()
    }

    @After
    fun tearDown() {
        tempBackingDir.deleteRecursively()
        File(context.cacheDir, MediaFileHelper.SHARED_IMAGES_DIR_NAME).deleteRecursively()
    }

    private fun clearFileProviderCache() {
        runCatching {
            val cacheField = FileProvider::class.java.getDeclaredField("sCache")
            cacheField.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            (cacheField.get(null) as? MutableMap<String, Any>)?.clear()
        }
    }

    private fun registerMediaStoreProvider(): FakeMediaStoreProvider {
        val provider = FakeMediaStoreProvider(tempBackingDir)
        val info = ProviderInfo().apply {
            authority = MediaStore.AUTHORITY
            exported = true
        }
        provider.attachInfo(context, info)
        ShadowContentResolver.registerProviderInternal(MediaStore.AUTHORITY, provider)
        return provider
    }

    @Test
    fun copyVerifiedToCopiesPayloadAndRejectsUnexpectedEmptyStreams() {
        val payload = byteArrayOf(10, 20, 30, 40)
        val out = ByteArrayOutputStream()
        val copied = ByteArrayInputStream(payload).copyVerifiedTo(
            output = out,
            expectedNonEmpty = true,
            description = "sample payload",
        )
        assertEquals(4L, copied)
        assertArrayEquals(payload, out.toByteArray())

        assertThrows(IOException::class.java) {
            ByteArrayInputStream(ByteArray(0)).copyVerifiedTo(
                output = ByteArrayOutputStream(),
                expectedNonEmpty = true,
                description = "empty stream",
            )
        }

        val missingSource = File(tempBackingDir, "does_not_exist.webp")
        val failedTarget = File(tempBackingDir, "should_be_deleted.webp")
        assertThrows(FileNotFoundException::class.java) {
            MediaFileHelper.copyFileVerified(missingSource, failedTarget)
        }
        assertFalse(failedTarget.exists())
    }

    @Test
    fun sharedImagesCachePrunesStaleFilesAndWrapsFileProviderUris() {
        val now = 10_000_000L
        val shareDir = File(context.cacheDir, MediaFileHelper.SHARED_IMAGES_DIR_NAME).apply { mkdirs() }
        val staleFile = File(shareDir, "stale.png").apply {
            writeBytes(byteArrayOf(1, 2))
            setLastModified(now - MediaFileHelper.DEFAULT_SHARE_CACHE_MAX_AGE_MILLIS - 1_000L)
        }
        val recentFile = File(shareDir, "recent.png").apply {
            writeBytes(byteArrayOf(3, 4))
            setLastModified(now - 5_000L)
        }

        val payload = byteArrayOf(5, 6, 7, 8)
        val uri = MediaFileHelper.writeTempShareUri(
            context = context,
            bytes = payload,
            rawFilename = "../../webview_share.png",
            fallbackPrefix = "hordeslop_share",
            defaultExtension = "png",
            nowMillis = now,
        )

        assertFalse(staleFile.exists())
        assertTrue(recentFile.exists())
        assertEquals(MediaFileHelper.fileProviderAuthority(context), uri.authority)
        assertEquals("webview_share.png", uri.lastPathSegment)

        val writtenFile = File(shareDir, "webview_share.png")
        assertTrue(writtenFile.exists())
        assertArrayEquals(payload, writtenFile.readBytes())
    }

    @Test
    fun copyFileToTempShareUriCopiesSourceFileAndCleansUpOnEmptySource() {
        val source = File(tempBackingDir, "render.webp").apply {
            writeBytes(byteArrayOf(11, 22, 33))
        }
        val uri = MediaFileHelper.copyFileToTempShareUri(
            context = context,
            sourceFile = source,
            rawFilename = "../render.webp",
            defaultExtension = "webp",
        )
        assertEquals(MediaFileHelper.fileProviderAuthority(context), uri.authority)
        val cached = File(File(context.cacheDir, MediaFileHelper.SHARED_IMAGES_DIR_NAME), "render.webp")
        assertTrue(cached.exists())
        assertArrayEquals(byteArrayOf(11, 22, 33), cached.readBytes())
    }

    @Test
    fun saveBytesToDownloadsOnApi35WritesToMediaStoreAndCleansUpOnNullStream() {
        val provider = registerMediaStoreProvider()
        val payload = byteArrayOf(1, 3, 5, 7)

        val saved = MediaFileHelper.saveBytesToDownloads(
            context = context,
            bytes = payload,
            rawFilename = "../../chart.png",
            mimeType = "image/png",
            relativeSubdir = MediaFileHelper.DEFAULT_APP_DOWNLOADS_SUBDIR,
            fallbackPrefix = "aihorde",
            defaultExtension = "png",
            notifyMediaScannerOnLegacy = true,
        )

        assertEquals("chart.png", saved.fileName)
        assertEquals("Downloads/${MediaFileHelper.DEFAULT_APP_DOWNLOADS_SUBDIR}", saved.destinationLabel)
        assertEquals(1, provider.createdUris.size)
        assertEquals(saved.uri, provider.createdUris.single())
        assertArrayEquals(payload, provider.activeFiles[saved.uri]?.readBytes())
        assertEquals(
            "${Environment.DIRECTORY_DOWNLOADS}/${MediaFileHelper.DEFAULT_APP_DOWNLOADS_SUBDIR}",
            provider.insertedValues.single().getAsString(MediaStore.Downloads.RELATIVE_PATH),
        )

        provider.failWriteStream = true
        assertThrows(IOException::class.java) {
            MediaFileHelper.saveBytesToDownloads(
                context = context,
                bytes = payload,
                rawFilename = "broken.png",
                mimeType = "image/png",
            )
        }
        assertEquals(2, provider.createdUris.size)
        assertEquals(listOf(provider.createdUris[1]), provider.deletedUris)
    }

    @Test
    @Config(sdk = [28])
    @Suppress("DEPRECATION")
    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    fun saveFileToDownloadsOnApi28WritesSubdirAndSanitizesFilename() {
        val subdir = "HordeSlop Studio Test_${System.nanoTime()}"
        val targetDir = MediaFileHelper.legacyDownloadsDirectory(subdir)
        val source = File(tempBackingDir, "sample.webp").apply {
            writeBytes(byteArrayOf(9, 8, 7, 6))
        }

        var broadcastUri: Uri? = null
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_MEDIA_SCANNER_SCAN_FILE) {
                    broadcastUri = intent.data
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE).apply { addDataScheme("file") }
        context.registerReceiver(receiver, filter)

        try {
            val saved = MediaFileHelper.saveFileToDownloads(
                context = context,
                sourceFile = source,
                rawFilename = "../../nested_escape.webp",
                mimeType = "image/webp",
                relativeSubdir = subdir,
                notifyMediaScannerOnLegacy = true,
            )
            shadowOf(context.mainLooper).idle()

            assertNotNull(saved.legacyFile)
            assertEquals(targetDir.canonicalFile, saved.legacyFile!!.canonicalFile.parentFile)
            assertEquals("nested_escape.webp", saved.fileName)
            assertEquals("Downloads/$subdir", saved.destinationLabel)
            assertArrayEquals(byteArrayOf(9, 8, 7, 6), saved.legacyFile!!.readBytes())
            assertEquals(saved.uri, broadcastUri)
        } finally {
            context.unregisterReceiver(receiver)
            targetDir.deleteRecursively()
        }
    }
}
