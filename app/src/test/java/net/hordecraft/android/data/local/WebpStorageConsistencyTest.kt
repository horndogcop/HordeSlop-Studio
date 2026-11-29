package net.hordeslop.studio.data.local

import kotlinx.coroutines.test.runTest
import net.hordeslop.studio.data.repository.ImageStorageCoordinator
import net.hordeslop.studio.domain.StorageMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream

class WebpStorageConsistencyTest {

    // ── Helpers ──────────────────────────────────────────────────────────────

    /**
     * Minimal in-memory [StoragePlatform] that uses real temp files so the manager's
     * copy / verify logic exercises actual I/O while keeping external-storage paths
     * controllable from tests without Android SDK.
     */
    private class FakeStoragePlatform(
        private val testDir: File,
    ) : StoragePlatform {
        override val cacheDir: File get() = File(testDir, "cache").apply { mkdirs() }
        override val filesDir: File get() = File(testDir, "files").apply { mkdirs() }
        override val sdkInt: Int = 29 // Q

        override fun fileUriString(file: File): String = "file://${file.absolutePath}"

        override fun parseUriSchemeAndPath(uriString: String): Pair<String?, String?> {
            if (uriString.startsWith("file://")) {
                return "file" to uriString.removePrefix("file://")
            }
            if (uriString.startsWith("content://")) {
                return "content" to uriString.removePrefix("content://")
            }
            return null to null
        }

        var safCreationEnabled = true
        var safStreamFails = false
        var safCopyTruncates = false
        var safPublishFails = false
        private val safFiles = mutableMapOf<String, File>()

        override fun createSafDestination(
            treeUriString: String,
            mimeType: String,
            fileName: String,
        ): ExternalDestination? {
            if (!safCreationEnabled) return null
            val destFile = File(File(testDir, "saf").apply { mkdirs() }, fileName)
            val uriStr = "content://saf/$fileName"
            safFiles[uriStr] = destFile
            return ExternalDestination(
                uriString = uriStr,
                openOutputStream = {
                    if (safStreamFails) null
                    else if (safCopyTruncates) TruncatingOutputStream(destFile)
                    else destFile.outputStream()
                },
                publish = { !safPublishFails },
                delete = { destFile.exists() && destFile.delete() },
            )
        }

        var mediaStoreCreationEnabled = false
        var mediaStoreStreamFails = false

        override fun createMediaStoreDestination(
            fileName: String,
            mimeType: String,
            relativeSubDir: String,
        ): ExternalDestination? {
            if (!mediaStoreCreationEnabled) return null
            val destFile = File(File(testDir, "mediastore").apply { mkdirs() }, fileName)
            val uriStr = "content://media/$fileName"
            return ExternalDestination(
                uriString = uriStr,
                openOutputStream = {
                    if (mediaStoreStreamFails) null else destFile.outputStream()
                },
                publish = { true },
                delete = { destFile.exists() && destFile.delete() },
            )
        }

        override fun legacyDownloadsDir(): File =
            File(testDir, "downloads/HordeSlop Studio").apply { mkdirs() }

        override fun deleteContentUri(uriString: String): Boolean {
            val safFile = safFiles[uriString]
            if (safFile != null) return safFile.exists() && safFile.delete()
            return false
        }

        override fun syncExternalNoMedia(settings: AppSettings) {
            // No-op for tests
        }
    }

    private class TruncatingOutputStream(file: File) : OutputStream() {
        private val delegate = file.outputStream()
        private var written = 0
        override fun write(b: Int) {
            if (written < 5) { delegate.write(b); written++ }
            // silently drops the rest
        }
        override fun write(b: ByteArray, off: Int, len: Int) {
            val toWrite = minOf(len, 5 - written).coerceAtLeast(0)
            if (toWrite > 0) { delegate.write(b, off, toWrite); written += toWrite }
        }
        override fun close() = delegate.close()
        override fun flush() = delegate.flush()
    }

    private fun createTestDir(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "webp_test_${System.nanoTime()}")
        dir.mkdirs()
        return dir
    }

    private fun createWebpStorageManager(platform: FakeStoragePlatform): WebpStorageManager =
        WebpStorageManager(platform, androidContext = null)

    private fun createInternalImage(platform: FakeStoragePlatform, name: String, content: ByteArray): String {
        val imagesDir = File(platform.filesDir, "images").apply { mkdirs() }
        val file = File(imagesDir, name)
        file.writeBytes(content)
        return platform.fileUriString(file)
    }

    private val safSettings = AppSettings(
        storageMode = StorageMode.SAF,
        safTreeUri = "content://com.example.provider/tree/root",
        safFolderLabel = "SAF Test Folder",
    )

    private val downloadSettings = AppSettings(
        storageMode = StorageMode.DOWNLOADS,
    )

    private val internalSettings = AppSettings(
        keepImagesInInternalStorage = true,
    )

    // ── writeFileToExternalStorage: SAF null stream → cleanup + fallback to internal ─

    @Test
    fun safWriteFailsOnNullOutputStream_noPartialDestination() {
        val testDir = createTestDir()
        try {
            val platform = FakeStoragePlatform(testDir).apply { safStreamFails = true }
            val mgr = createWebpStorageManager(platform)
            val source = File(platform.cacheDir, "test_image.webp").apply { writeBytes(ByteArray(100) { 0x42 }) }

            val result = mgr.writeFileToExternalStorage(source, "test_image.webp", safSettings)

            // Write must fail (return null) rather than report success with an unwritten file
            assertEquals(null, result)
            // SAF destination should have been cleaned up
            val safDir = File(testDir, "saf")
            val remaining = safDir.listFiles()?.filter { it.name != ".nomedia" } ?: emptyList()
            assertTrue("SAF destination should be cleaned up after failed stream", remaining.isEmpty())
        } finally {
            testDir.deleteRecursively()
        }
    }

    @Test
    fun safWriteFailsOnTruncatedCopy_cleansUp() {
        val testDir = createTestDir()
        try {
            val platform = FakeStoragePlatform(testDir).apply { safCopyTruncates = true }
            val mgr = createWebpStorageManager(platform)
            val source = File(platform.cacheDir, "test_image.webp").apply { writeBytes(ByteArray(100) { 0x42 }) }

            val result = mgr.writeFileToExternalStorage(source, "test_image.webp", safSettings)

            // A truncated copy must not succeed
            assertEquals(null, result)
        } finally {
            testDir.deleteRecursively()
        }
    }

    @Test
    fun safWriteFailsOnPublishFailure_cleansUp() {
        val testDir = createTestDir()
        try {
            val platform = FakeStoragePlatform(testDir).apply { safPublishFails = true }
            val mgr = createWebpStorageManager(platform)
            val source = File(platform.cacheDir, "test_image.webp").apply { writeBytes(ByteArray(100) { 0x42 }) }

            val result = mgr.writeFileToExternalStorage(source, "test_image.webp", safSettings)

            assertEquals(null, result)
        } finally {
            testDir.deleteRecursively()
        }
    }

    @Test
    fun safWriteSucceeds_returnsCorrectUri() {
        val testDir = createTestDir()
        try {
            val platform = FakeStoragePlatform(testDir)
            val mgr = createWebpStorageManager(platform)
            val source = File(platform.cacheDir, "test_image.webp").apply { writeBytes(ByteArray(100) { 0x42 }) }

            val result = mgr.writeFileToExternalStorage(source, "test_image.webp", safSettings)

            assertNotNull("SAF write should succeed", result)
            assertEquals("SAF Test Folder", result!!.destinationLabel)
            assertTrue(result.uriString.startsWith("content://saf/"))
        } finally {
            testDir.deleteRecursively()
        }
    }

    // ── moveInternalImageToExternal: source retained on failure ──────────

    @Test
    fun moveRetainsSourceWhenExternalWriteFails() = runTest {
        val testDir = createTestDir()
        try {
            val platform = FakeStoragePlatform(testDir).apply { safStreamFails = true }
            val mgr = createWebpStorageManager(platform)
            val imageBytes = ByteArray(50) { 0xAA.toByte() }
            val uri = createInternalImage(platform, "retain_test.webp", imageBytes)

            val result = mgr.moveInternalImageToExternal(
                uriString = uri,
                settings = safSettings,
                commitRoomUpdate = { true },
            )

            assertTrue("Move must fail", result is MoveExternalResult.Failure)
            // Original source MUST still exist
            val sourceFile = File(uri.removePrefix("file://"))
            assertTrue("Source file must be retained after failed move", sourceFile.exists())
            assertTrue("Source content must be intact", sourceFile.readBytes().contentEquals(imageBytes))
        } finally {
            testDir.deleteRecursively()
        }
    }

    @Test
    fun moveRetainsSourceWhenRoomUpdateFails() = runTest {
        val testDir = createTestDir()
        try {
            val platform = FakeStoragePlatform(testDir)
            val mgr = createWebpStorageManager(platform)
            val imageBytes = ByteArray(50) { 0xBB.toByte() }
            val uri = createInternalImage(platform, "room_fail_test.webp", imageBytes)

            val result = mgr.moveInternalImageToExternal(
                uriString = uri,
                settings = safSettings,
                commitRoomUpdate = { throw IOException("Simulated Room failure") },
            )

            assertTrue("Move must fail on Room error", result is MoveExternalResult.Failure)
            val failure = result as MoveExternalResult.Failure
            assertTrue("Failure reason should mention the error", failure.reason.contains("Room failure"))
            // Original source MUST still exist
            val sourceFile = File(uri.removePrefix("file://"))
            assertTrue("Source must be retained after Room failure", sourceFile.exists())
            // External destination should be cleaned up
            assertTrue("Destination should be cleaned up", failure.destinationCleanedUp)
        } finally {
            testDir.deleteRecursively()
        }
    }

    @Test
    fun moveRetainsSourceWhenRoomReturnsZeroRowsAffected() = runTest {
        val testDir = createTestDir()
        try {
            val platform = FakeStoragePlatform(testDir)
            val mgr = createWebpStorageManager(platform)
            val imageBytes = ByteArray(50) { 0xCC.toByte() }
            val uri = createInternalImage(platform, "no_rows_test.webp", imageBytes)

            val result = mgr.moveInternalImageToExternal(
                uriString = uri,
                settings = safSettings,
                commitRoomUpdate = { false }, // simulates 0 rows affected
            )

            assertTrue("Move must fail when Room update returns false", result is MoveExternalResult.Failure)
            val sourceFile = File(uri.removePrefix("file://"))
            assertTrue("Source must be retained", sourceFile.exists())
        } finally {
            testDir.deleteRecursively()
        }
    }

    @Test
    fun moveDeletesSourceOnSuccess() = runTest {
        val testDir = createTestDir()
        try {
            val platform = FakeStoragePlatform(testDir)
            val mgr = createWebpStorageManager(platform)
            val imageBytes = ByteArray(50) { 0xDD.toByte() }
            val uri = createInternalImage(platform, "success_test.webp", imageBytes)

            var capturedResult: StoredWebpResult? = null
            val result = mgr.moveInternalImageToExternal(
                uriString = uri,
                settings = safSettings,
                commitRoomUpdate = { stored ->
                    capturedResult = stored
                    true
                },
            )

            assertTrue("Move should succeed", result is MoveExternalResult.Success)
            val success = result as MoveExternalResult.Success
            assertEquals("SAF Test Folder", success.stored.destinationLabel)
            assertTrue("Source should be deleted after success", success.sourceDeleted)
            assertNotNull("Room should have been updated", capturedResult)
            assertEquals(capturedResult!!.uriString, success.stored.uriString)
        } finally {
            testDir.deleteRecursively()
        }
    }

    // ── isInternalImageUri: boundary checks ──────────────────────────────

    @Test
    fun isInternalImageUriDetectsInternalPaths() {
        val testDir = createTestDir()
        try {
            val platform = FakeStoragePlatform(testDir)
            val mgr = createWebpStorageManager(platform)

            val imagesDir = File(platform.filesDir, "images").apply { mkdirs() }
            val testFile = File(imagesDir, "test.webp").apply { writeBytes(byteArrayOf(1)) }
            val internalUri = platform.fileUriString(testFile)

            assertTrue("Internal URI should be detected", mgr.isInternalImageUri(internalUri))
            assertFalse("Content URI should not be internal", mgr.isInternalImageUri("content://media/test.webp"))
            assertFalse("External file URI should not be internal", mgr.isInternalImageUri("file:///sdcard/test.webp"))
            assertFalse("Empty string should not be internal", mgr.isInternalImageUri(""))
        } finally {
            testDir.deleteRecursively()
        }
    }

    // ── ImageStorageCoordinator.saveAndPersistImage ──────────────────────

    @Test
    fun saveAndPersistCleansUpStorageOnRoomInsertFailure() = runTest {
        var deletedUri: String? = null

        try {
            ImageStorageCoordinator.saveAndPersistImage(
                saveToStorage = {
                    StoredWebpResult(
                        uriString = "content://media/new_image.webp",
                        destinationLabel = "Downloads/HordeSlop Studio",
                    )
                },
                buildEntity = { stored ->
                    SavedImageEntity(
                        id = "img_test", requestId = "req1", generationId = "gen1",
                        fileUri = stored.uriString, prompt = "test", negativePrompt = "",
                        model = "TestModel", seed = "1", steps = 20, cfg = 7f, clipSkip = 1,
                        sampler = "k_euler", scheduler = "normal", width = 512, height = 512,
                        destinationLabel = stored.destinationLabel, isFavorite = false,
                        partialFromCancel = false, requestJson = "{}", statusMetadataJson = "{}",
                        createdAtMillis = 1000L,
                    )
                },
                upsertImage = { throw IOException("Disk full") },
                deleteBackedFile = { uri -> deletedUri = uri; true },
            )
            fail("Expected IOException to propagate")
        } catch (e: IOException) {
            assertEquals("Disk full", e.message)
        }

        // The storage file must have been cleaned up
        assertEquals("content://media/new_image.webp", deletedUri)
    }

    @Test
    fun saveAndPersistReturnsEntityOnSuccess() = runTest {
        val entity = ImageStorageCoordinator.saveAndPersistImage(
            saveToStorage = {
                StoredWebpResult(
                    uriString = "content://media/success.webp",
                    destinationLabel = "Downloads/HordeSlop Studio",
                )
            },
            buildEntity = { stored ->
                SavedImageEntity(
                    id = "img_ok", requestId = "req2", generationId = "gen2",
                    fileUri = stored.uriString, prompt = "good", negativePrompt = "",
                    model = "TestModel", seed = "2", steps = 20, cfg = 7f, clipSkip = 1,
                    sampler = "k_euler", scheduler = "normal", width = 512, height = 512,
                    destinationLabel = stored.destinationLabel, isFavorite = false,
                    partialFromCancel = false, requestJson = "{}", statusMetadataJson = "{}",
                    createdAtMillis = 2000L,
                )
            },
            upsertImage = { /* success */ },
            deleteBackedFile = { fail("Should not clean up on success"); false },
        )

        assertEquals("img_ok", entity.id)
        assertEquals("content://media/success.webp", entity.fileUri)
    }

    // ── ImageStorageCoordinator.moveAllInternalImagesToExternal ──────────

    @Test
    fun batchMoveSkipsNonInternalImages() = runTest {
        val testDir = createTestDir()
        try {
            val platform = FakeStoragePlatform(testDir)
            val mgr = createWebpStorageManager(platform)
            val imageBytes = ByteArray(30) { 0x11 }
            val internalUri = createInternalImage(platform, "batch_1.webp", imageBytes)

            val images = listOf(
                testEntity("img1", internalUri),
                testEntity("img2", "content://external/image.webp"), // non-internal
            )

            val updatedIds = mutableListOf<String>()
            val result = ImageStorageCoordinator.moveAllInternalImagesToExternal(
                images = images,
                settings = safSettings,
                storageManager = mgr,
                updateFileLocation = { id, _, _ -> updatedIds.add(id); 1 },
            )

            assertEquals("Only 1 internal image should be attempted", 1, result.attemptedCount)
            assertEquals(1, result.movedCount)
            assertEquals(0, result.failedCount)
            assertTrue("img1 should have been updated", updatedIds.contains("img1"))
            assertFalse("img2 should not have been attempted", updatedIds.contains("img2"))
        } finally {
            testDir.deleteRecursively()
        }
    }

    @Test
    fun batchMoveCountsFailuresWithoutStoppingOthers() = runTest {
        val testDir = createTestDir()
        try {
            val platform = FakeStoragePlatform(testDir)
            val mgr = createWebpStorageManager(platform)
            val imgA = createInternalImage(platform, "batch_a.webp", ByteArray(30) { 0x22 })
            val imgB = createInternalImage(platform, "batch_b.webp", ByteArray(30) { 0x33 })

            val images = listOf(testEntity("a", imgA), testEntity("b", imgB))
            var callCount = 0

            val result = ImageStorageCoordinator.moveAllInternalImagesToExternal(
                images = images,
                settings = safSettings,
                storageManager = mgr,
                updateFileLocation = { _, _, _ ->
                    callCount++
                    if (callCount == 1) throw IOException("First fails")
                    1
                },
            )

            assertEquals(2, result.attemptedCount)
            // First one failed (Room threw), second succeeded
            assertEquals(1, result.movedCount)
            assertEquals(1, result.failedCount)
        } finally {
            testDir.deleteRecursively()
        }
    }

    // ── writeFileToExternalStorage: empty / missing source rejects ───────

    @Test
    fun writeExternalRejectsEmptySourceFile() {
        val testDir = createTestDir()
        try {
            val platform = FakeStoragePlatform(testDir)
            val mgr = createWebpStorageManager(platform)
            val empty = File(platform.cacheDir, "empty.webp").apply { writeBytes(ByteArray(0)) }

            val result = mgr.writeFileToExternalStorage(empty, "empty.webp", safSettings)
            assertEquals("Empty source must be rejected", null, result)
        } finally {
            testDir.deleteRecursively()
        }
    }

    @Test
    fun writeExternalRejectsMissingSourceFile() {
        val testDir = createTestDir()
        try {
            val platform = FakeStoragePlatform(testDir)
            val mgr = createWebpStorageManager(platform)
            val missing = File(platform.cacheDir, "doesnotexist.webp")

            val result = mgr.writeFileToExternalStorage(missing, "doesnotexist.webp", safSettings)
            assertEquals("Missing source must be rejected", null, result)
        } finally {
            testDir.deleteRecursively()
        }
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private fun testEntity(id: String, fileUri: String) = SavedImageEntity(
        id = id, requestId = "req", generationId = "gen",
        fileUri = fileUri, prompt = "test", negativePrompt = "",
        model = "M", seed = "1", steps = 20, cfg = 7f, clipSkip = 1,
        sampler = "k_euler", scheduler = "normal", width = 512, height = 512,
        destinationLabel = "Test", isFavorite = false, partialFromCancel = false,
        requestJson = "{}", statusMetadataJson = "{}", createdAtMillis = 1000L,
    )
}
