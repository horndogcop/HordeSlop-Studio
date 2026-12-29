package net.hordeslop.studio.data.local

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.room.Room
import androidx.room.withTransaction
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.domain.StorageMode
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WebpStorageConsistencyTest {

    private lateinit var context: Context
    private lateinit var tempBackingDir: File
    private lateinit var storageManager: WebpStorageManager
    private lateinit var database: HordecraftDatabase

    private enum class WriteBehavior {
        SUCCESS,
        NULL_STREAM,
        READ_ONLY_FAIL_WRITE,
    }

    private class FakeExternalProvider(
        private val backingDir: File,
        private val authority: String,
    ) : ContentProvider() {
        var writeBehavior: WriteBehavior = WriteBehavior.SUCCESS
        val createdUris = mutableListOf<Uri>()
        val deletedUris = mutableListOf<Uri>()
        val activeFiles = ConcurrentHashMap<Uri, File>()
        private val seq = AtomicInteger(0)

        override fun onCreate(): Boolean = true

        override fun insert(uri: Uri, values: ContentValues?): Uri {
            val id = seq.incrementAndGet()
            val itemUri = Uri.parse("content://$authority/item/$id")
            val file = File(backingDir, "${authority}_$id.webp")
            file.createNewFile()
            createdUris += itemUri
            activeFiles[itemUri] = file
            return itemUri
        }

        override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
            return when (method) {
                "android:createDocument" -> {
                    val parentUri = extras?.getParcelable("uri", Uri::class.java)
                    val id = "doc_${seq.incrementAndGet()}"
                    val docUri = if (parentUri != null && DocumentsContract.isTreeUri(parentUri)) {
                        DocumentsContract.buildDocumentUriUsingTree(parentUri, id)
                    } else {
                        Uri.parse("content://$authority/document/$id")
                    }
                    val file = File(backingDir, "${authority}_$id.webp")
                    file.createNewFile()
                    createdUris += docUri
                    activeFiles[docUri] = file
                    Bundle().apply {
                        putParcelable("uri", docUri)
                    }
                }
                "android:deleteDocument" -> {
                    val targetUri = extras?.getParcelable("uri", Uri::class.java)
                    if (targetUri != null) {
                        deletedUris += targetUri
                        activeFiles.remove(targetUri)?.delete()
                    }
                    Bundle()
                }
                else -> Bundle()
            }
        }

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
            if (mode.contains("w")) {
                return when (writeBehavior) {
                    WriteBehavior.NULL_STREAM -> null
                    WriteBehavior.READ_ONLY_FAIL_WRITE -> {
                        val file = activeFiles[uri] ?: throw FileNotFoundException("Missing $uri")
                        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    }
                    WriteBehavior.SUCCESS -> {
                        val file = activeFiles[uri] ?: throw FileNotFoundException("Missing $uri")
                        ParcelFileDescriptor.open(
                            file,
                            ParcelFileDescriptor.MODE_WRITE_ONLY or
                                ParcelFileDescriptor.MODE_CREATE or
                                ParcelFileDescriptor.MODE_TRUNCATE,
                        )
                    }
                }
            }
            val file = activeFiles[uri] ?: throw FileNotFoundException("Missing $uri")
            return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        }

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
            deletedUris += uri
            val removed = activeFiles.remove(uri)
            return if (removed != null) {
                removed.delete()
                1
            } else {
                0
            }
        }

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor = MatrixCursor(projection ?: emptyArray())

        override fun getType(uri: Uri): String = "image/webp"

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = 0
    }

    private fun registerProvider(authority: String): FakeExternalProvider {
        val provider = FakeExternalProvider(tempBackingDir, authority)
        val info = ProviderInfo().apply {
            this.authority = authority
            this.exported = true
        }
        provider.attachInfo(context, info)
        ShadowContentResolver.registerProviderInternal(authority, provider)
        return provider
    }

    private fun minimalWebpPayload(): ByteArray {
        // Minimal valid RIFF/WEBP header payload
        return byteArrayOf(
            'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
            12, 0, 0, 0,
            'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte(),
            'V'.code.toByte(), 'P'.code.toByte(), '8'.code.toByte(), ' '.code.toByte(),
            0, 0, 0, 0,
        )
    }

    private suspend fun saveInternalSample(genId: String): StoredWebpResult {
        return storageManager.saveGeneratedWebp(
            rawBytes = minimalWebpPayload(),
            generationId = genId,
            requestId = "req_$genId",
            prompt = "test prompt",
            negativePrompt = "",
            model = "Deliberate",
            seed = "42",
            steps = 20,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "normal",
            width = 512,
            height = 512,
            settings = AppSettings(keepImagesInInternalStorage = true),
        )
    }

    private fun entityFor(genId: String, stored: StoredWebpResult): SavedImageEntity {
        return SavedImageEntity(
            id = "img_$genId",
            requestId = "req_$genId",
            generationId = genId,
            fileUri = stored.uriString,
            prompt = "test prompt",
            negativePrompt = "",
            model = "Deliberate",
            seed = "42",
            steps = 20,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "normal",
            width = 512,
            height = 512,
            destinationLabel = stored.destinationLabel,
            isFavorite = false,
            partialFromCancel = false,
            requestJson = "{}",
            statusMetadataJson = "{}",
            createdAtMillis = 1_000L,
        )
    }

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        tempBackingDir = File(context.cacheDir, "fake_external_${System.nanoTime()}").apply { mkdirs() }
        storageManager = WebpStorageManager(context)
        database = Room.inMemoryDatabaseBuilder(context, HordecraftDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
        tempBackingDir.deleteRecursively()
    }

    @Test
    fun mediaStoreNullStreamCleansUpDestinationAndFallsBackToInternal() = runBlocking {
        val mediaProvider = registerProvider(MediaStore.AUTHORITY)
        mediaProvider.writeBehavior = WriteBehavior.NULL_STREAM

        val stored = storageManager.saveGeneratedWebp(
            rawBytes = minimalWebpPayload(),
            generationId = "gen_null_media",
            requestId = "req_1",
            prompt = "prompt",
            negativePrompt = "",
            model = "Deliberate",
            seed = "1",
            steps = 20,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "normal",
            width = 512,
            height = 512,
            settings = AppSettings(
                storageMode = StorageMode.DOWNLOADS,
                keepImagesInInternalStorage = false,
            ),
        )

        assertEquals(1, mediaProvider.createdUris.size)
        assertEquals(mediaProvider.createdUris, mediaProvider.deletedUris)
        assertTrue(mediaProvider.activeFiles.isEmpty())

        assertTrue(storageManager.isInternalImageUri(stored.uriString))
        val internalFile = File(Uri.parse(stored.uriString).path!!)
        assertTrue(internalFile.exists())
        assertTrue(internalFile.readBytes().isNotEmpty())
    }

    @Test
    fun mediaStoreCopyExceptionCleansUpPartialDestinationAndFallsBackToInternal() = runBlocking {
        val mediaProvider = registerProvider(MediaStore.AUTHORITY)
        mediaProvider.writeBehavior = WriteBehavior.READ_ONLY_FAIL_WRITE

        val stored = storageManager.saveGeneratedWebp(
            rawBytes = minimalWebpPayload(),
            generationId = "gen_pipe_media",
            requestId = "req_2",
            prompt = "prompt",
            negativePrompt = "",
            model = "Deliberate",
            seed = "1",
            steps = 20,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "normal",
            width = 512,
            height = 512,
            settings = AppSettings(
                storageMode = StorageMode.DOWNLOADS,
                keepImagesInInternalStorage = false,
            ),
        )

        assertEquals(1, mediaProvider.createdUris.size)
        assertEquals(mediaProvider.createdUris, mediaProvider.deletedUris)
        assertTrue(mediaProvider.activeFiles.isEmpty())
        assertTrue(storageManager.isInternalImageUri(stored.uriString))
    }

    @Test
    fun safNullStreamAndWriteErrorCleanUpSafDestinationAndAllowFallback() = runBlocking {
        val safAuthority = "com.example.saf"
        val safProvider = registerProvider(safAuthority)
        val mediaProvider = registerProvider(MediaStore.AUTHORITY)
        mediaProvider.writeBehavior = WriteBehavior.NULL_STREAM

        val treeUri = DocumentsContract.buildTreeDocumentUri(safAuthority, "root")
        val safSettings = AppSettings(
            storageMode = StorageMode.SAF,
            safTreeUri = treeUri.toString(),
            safFolderLabel = "Custom SAF",
            keepImagesInInternalStorage = false,
        )

        // 1) Null stream on SAF
        safProvider.writeBehavior = WriteBehavior.NULL_STREAM
        val afterNullStream = storageManager.saveGeneratedWebp(
            rawBytes = minimalWebpPayload(),
            generationId = "gen_saf_null",
            requestId = "req_3",
            prompt = "prompt",
            negativePrompt = "",
            model = "Deliberate",
            seed = "1",
            steps = 20,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "normal",
            width = 512,
            height = 512,
            settings = safSettings,
        )

        assertEquals(1, safProvider.createdUris.size)
        assertEquals(safProvider.createdUris, safProvider.deletedUris)
        assertTrue(safProvider.activeFiles.isEmpty())
        assertTrue(storageManager.isInternalImageUri(afterNullStream.uriString))

        // 2) Exception during SAF copy
        safProvider.writeBehavior = WriteBehavior.READ_ONLY_FAIL_WRITE
        val afterCopyError = storageManager.saveGeneratedWebp(
            rawBytes = minimalWebpPayload(),
            generationId = "gen_saf_pipe",
            requestId = "req_4",
            prompt = "prompt",
            negativePrompt = "",
            model = "Deliberate",
            seed = "1",
            steps = 20,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "normal",
            width = 512,
            height = 512,
            settings = safSettings,
        )

        assertEquals(2, safProvider.createdUris.size)
        assertEquals(safProvider.createdUris, safProvider.deletedUris)
        assertTrue(safProvider.activeFiles.isEmpty())
        assertTrue(storageManager.isInternalImageUri(afterCopyError.uriString))
    }

    @Test
    fun successfulMoveUpdatesRoomUriToUsableCopyAndDeletesInternalSource() = runBlocking {
        val mediaProvider = registerProvider(MediaStore.AUTHORITY)
        mediaProvider.writeBehavior = WriteBehavior.SUCCESS

        val internalStored = saveInternalSample("gen_move_ok")
        val sourceFile = File(Uri.parse(internalStored.uriString).path!!)
        val expectedBytes = sourceFile.readBytes()
        val dao = database.savedImageDao()
        val entity = entityFor("gen_move_ok", internalStored)
        dao.upsert(entity)

        val moved = storageManager.moveInternalImageToExternal(
            uriString = entity.fileUri,
            settings = AppSettings(
                storageMode = StorageMode.DOWNLOADS,
                keepImagesInInternalStorage = false,
            ),
        ) { external ->
            database.withTransaction {
                dao.updateFileLocationIfMatching(
                    id = entity.id,
                    expectedFileUri = entity.fileUri,
                    fileUri = external.uriString,
                    destinationLabel = external.destinationLabel,
                ) > 0
            }
        }

        assertNotNull(moved)
        assertFalse(sourceFile.exists())

        val updatedRow = dao.findById(entity.id)!!
        assertEquals(moved!!.uriString, updatedRow.fileUri)
        assertEquals("Downloads/HordeSlop Studio", updatedRow.destinationLabel)

        val copiedBytes = context.contentResolver.openInputStream(Uri.parse(updatedRow.fileUri))!!.use {
            it.readBytes()
        }
        assertArrayEquals(expectedBytes, copiedBytes)
    }

    @Test
    fun failedRoomUpdateDuringMoveRetainsSourceCleansUpExternalAndPreservesRoomUri() = runBlocking {
        val mediaProvider = registerProvider(MediaStore.AUTHORITY)
        mediaProvider.writeBehavior = WriteBehavior.SUCCESS

        val internalStored = saveInternalSample("gen_move_fail")
        val sourceFile = File(Uri.parse(internalStored.uriString).path!!)
        val originalBytes = sourceFile.readBytes()
        val dao = database.savedImageDao()
        val entity = entityFor("gen_move_fail", internalStored)
        dao.upsert(entity)

        // 1) Room update throws exception
        val moveAfterThrow = storageManager.moveInternalImageToExternal(
            uriString = entity.fileUri,
            settings = AppSettings(
                storageMode = StorageMode.DOWNLOADS,
                keepImagesInInternalStorage = false,
            ),
        ) {
            throw IOException("Simulated Room update failure")
        }

        assertNull(moveAfterThrow)
        assertEquals(1, mediaProvider.createdUris.size)
        assertEquals(mediaProvider.createdUris, mediaProvider.deletedUris)
        assertTrue(mediaProvider.activeFiles.isEmpty())
        assertTrue(sourceFile.exists())
        assertArrayEquals(originalBytes, sourceFile.readBytes())
        assertEquals(internalStored.uriString, dao.findById(entity.id)!!.fileUri)

        // 2) Room update returns false (0 rows matched / aborted)
        val moveAfterZeroRows = storageManager.moveInternalImageToExternal(
            uriString = entity.fileUri,
            settings = AppSettings(
                storageMode = StorageMode.DOWNLOADS,
                keepImagesInInternalStorage = false,
            ),
        ) { external ->
            dao.updateFileLocationIfMatching(
                id = entity.id,
                expectedFileUri = "file:///non_matching_uri",
                fileUri = external.uriString,
                destinationLabel = external.destinationLabel,
            ) > 0
        }

        assertNull(moveAfterZeroRows)
        assertEquals(2, mediaProvider.createdUris.size)
        assertEquals(mediaProvider.createdUris, mediaProvider.deletedUris)
        assertTrue(mediaProvider.activeFiles.isEmpty())
        assertTrue(sourceFile.exists())
        assertArrayEquals(originalBytes, sourceFile.readBytes())
        assertEquals(internalStored.uriString, dao.findById(entity.id)!!.fileUri)
    }

    @Test
    fun removableAppStorageWritesWhenMountedAndSupportsMoveToExternal() = runBlocking {
        val mediaProvider = registerProvider(MediaStore.AUTHORITY)
        mediaProvider.writeBehavior = WriteBehavior.SUCCESS

        val removableRoot = File(tempBackingDir, "sd_card_app_files").apply { mkdirs() }
        val customManager = WebpStorageManager(
            context = context,
            storageStateProvider = { dir ->
                if (dir.canonicalPath == removableRoot.canonicalPath) {
                    Environment.MEDIA_MOUNTED
                } else {
                    Environment.MEDIA_UNKNOWN
                }
            },
            externalFilesDirsProvider = { arrayOf(removableRoot) },
        )

        val stored = customManager.saveGeneratedWebp(
            rawBytes = minimalWebpPayload(),
            generationId = "gen_removable_ok",
            requestId = "req_rem_1",
            prompt = "removable volume test",
            negativePrompt = "",
            model = "Deliberate",
            seed = "7",
            steps = 20,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "normal",
            width = 512,
            height = 512,
            settings = AppSettings(
                keepImagesInInternalStorage = true,
                appStorageVolumePath = removableRoot.absolutePath,
                appStorageVolumeLabel = "SD Card",
            ),
        )

        val savedFile = File(Uri.parse(stored.uriString).path!!)
        assertTrue(savedFile.exists())
        assertTrue(savedFile.canonicalPath.startsWith(File(removableRoot, "images").canonicalPath))
        assertEquals("App Storage (SD Card)", stored.destinationLabel)
        assertTrue(customManager.isInternalImageUri(stored.uriString))

        val dao = database.savedImageDao()
        val entity = entityFor("gen_removable_ok", stored)
        dao.upsert(entity)
        val moved = customManager.moveInternalImageToExternal(
            uriString = entity.fileUri,
            settings = AppSettings(
                storageMode = StorageMode.DOWNLOADS,
                keepImagesInInternalStorage = false,
            ),
        ) { external ->
            dao.updateFileLocationIfMatching(
                id = entity.id,
                expectedFileUri = entity.fileUri,
                fileUri = external.uriString,
                destinationLabel = external.destinationLabel,
            ) > 0
        }

        assertNotNull(moved)
        assertFalse(savedFile.exists())
        assertEquals("Downloads/HordeSlop Studio", dao.findById(entity.id)!!.destinationLabel)
    }

    @Test
    fun removableAppStorageSilentlyFallsBackToInternalWhenUnmountedOrUnwritable() = runBlocking {
        val unmountedRoot = File(tempBackingDir, "unmounted_sd_files")
        var volumeState = Environment.MEDIA_REMOVED
        val manager = WebpStorageManager(
            context = context,
            storageStateProvider = { volumeState },
            externalFilesDirsProvider = { arrayOf(unmountedRoot) },
        )

        // 1) Unmounted volume: must not create directories on unmounted mount point; falls back internally
        val afterUnmounted = manager.saveGeneratedWebp(
            rawBytes = minimalWebpPayload(),
            generationId = "gen_rem_unmounted",
            requestId = "req_rem_2",
            prompt = "unmounted fallback",
            negativePrompt = "",
            model = "Deliberate",
            seed = "8",
            steps = 20,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "normal",
            width = 512,
            height = 512,
            settings = AppSettings(
                keepImagesInInternalStorage = true,
                appStorageVolumePath = unmountedRoot.absolutePath,
                appStorageVolumeLabel = "SD Card",
            ),
        )

        assertFalse(unmountedRoot.exists())
        assertEquals("App Storage/images", afterUnmounted.destinationLabel)
        assertTrue(manager.isInternalImageUri(afterUnmounted.uriString))
        val fallbackFile1 = File(Uri.parse(afterUnmounted.uriString).path!!)
        assertTrue(fallbackFile1.exists())
        assertTrue(fallbackFile1.canonicalPath.startsWith(File(context.filesDir, "images").canonicalPath))

        // 2) Mounted state reported, but target "images" path is blocked by a regular file (unwritable dir)
        val blockedRoot = File(tempBackingDir, "blocked_sd_files").apply { mkdirs() }
        val blockingFile = File(blockedRoot, "images").apply { writeText("not a directory") }
        volumeState = Environment.MEDIA_MOUNTED
        val afterBlocked = manager.saveGeneratedWebp(
            rawBytes = minimalWebpPayload(),
            generationId = "gen_rem_blocked",
            requestId = "req_rem_3",
            prompt = "blocked fallback",
            negativePrompt = "",
            model = "Deliberate",
            seed = "9",
            steps = 20,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "normal",
            width = 512,
            height = 512,
            settings = AppSettings(
                keepImagesInInternalStorage = true,
                appStorageVolumePath = blockedRoot.absolutePath,
                appStorageVolumeLabel = "USB Drive",
            ),
        )

        assertTrue(blockingFile.isFile)
        assertEquals("App Storage/images", afterBlocked.destinationLabel)
        val fallbackFile2 = File(Uri.parse(afterBlocked.uriString).path!!)
        assertTrue(fallbackFile2.exists())
        assertTrue(fallbackFile2.canonicalPath.startsWith(File(context.filesDir, "images").canonicalPath))
    }
}
