package net.hordeslop.studio.data.storage

import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import net.hordeslop.studio.data.local.HordecraftDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.AppStorageVolumes
import net.hordeslop.studio.data.local.SavedImageEntity
import net.hordeslop.studio.domain.ImageFileConventions
import net.hordeslop.studio.domain.ImageMetadataExtractor
import net.hordeslop.studio.domain.ParsedImageMetadata
import net.hordeslop.studio.domain.StorageMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.Executors

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImageRelinkCoordinatorTest {

    private class FakeRelinkImageStore(
        initial: List<SavedImageEntity> = emptyList(),
    ) : RelinkImageStore {
        val rows = initial.associateBy { it.id }.toMutableMap()
        val updatedCalls = mutableListOf<Triple<String, String, String>>()
        val insertedEntities = mutableListOf<SavedImageEntity>()

        override suspend fun getAll(): List<SavedImageEntity> = rows.values.toList()

        override suspend fun updateFileLocation(
            id: String,
            fileUri: String,
            destinationLabel: String,
        ): Int {
            val existing = rows[id] ?: return 0
            rows[id] = existing.copy(fileUri = fileUri, destinationLabel = destinationLabel)
            updatedCalls += Triple(id, fileUri, destinationLabel)
            return 1
        }

        override suspend fun updateFileLocationIfMatching(
            id: String,
            expectedFileUri: String,
            fileUri: String,
            destinationLabel: String,
        ): Int {
            val existing = rows[id] ?: return 0
            if (existing.fileUri != expectedFileUri) return 0
            rows[id] = existing.copy(fileUri = fileUri, destinationLabel = destinationLabel)
            updatedCalls += Triple(id, fileUri, destinationLabel)
            return 1
        }

        override suspend fun insertIgnore(image: SavedImageEntity): Long {
            if (rows.containsKey(image.id)) return -1L
            rows[image.id] = image
            insertedEntities += image
            return rows.size.toLong()
        }
    }

    @Test
    fun matchesRelinkFileFilterAppliesPrefixAndAlwaysExcludesShareTempFiles() {
        assertTrue(ImageFileConventions.matchesRelinkFileFilter("hordeslop_abc123_170000.webp"))
        assertTrue(ImageFileConventions.matchesRelinkFileFilter("HORDESLOP_abc123.png"))
        assertFalse(ImageFileConventions.matchesRelinkFileFilter("hordeslop_share_abc_meta_170000.webp"))
        assertFalse(ImageFileConventions.matchesRelinkFileFilter("hordeslop_share_abc.webp", filenamePrefix = ""))
        assertFalse(ImageFileConventions.matchesRelinkFileFilter("hordeslop_share_abc.webp", filenamePrefix = "hordeslop_share_"))
        assertFalse(ImageFileConventions.matchesRelinkFileFilter("other_image.webp"))
        assertTrue(ImageFileConventions.matchesRelinkFileFilter("other_image.webp", filenamePrefix = "other_"))
        assertFalse(ImageFileConventions.matchesRelinkFileFilter(".nomedia", filenamePrefix = ""))
        assertFalse(ImageFileConventions.matchesRelinkFileFilter("hordeslop_notes.txt"))
    }

    @Test
    fun imageMetadataExtractorExposesGenerationIdAndRequestIdFromHordeJson() {
        val rawJson = """
            {
              "generator": "HordeSlop Studio",
              "generation_id": "gen-abc-123",
              "request_id": "req-xyz-999",
              "created_at_millis": 1735000000000,
              "prompt": "a scenic fjord",
              "model": "Deliberate",
              "params": { "steps": 25, "cfg_scale": 7.5, "width": 512, "height": 768 }
            }
        """.trimIndent()

        val parsed = ImageMetadataExtractor.parseRawMetadataText(rawJson)
        assertEquals("gen-abc-123", parsed?.generationId)
        assertEquals("req-xyz-999", parsed?.requestId)
        assertEquals(1735000000000L, parsed?.timestampMillis)

        val promptlessJson = """
            {
              "generator": "HordeSlop Studio",
              "generation_id": "gen-no-prompt",
              "request_id": "req-no-prompt",
              "created_at_millis": 1735000123000
            }
        """.trimIndent()
        val interpreted = ImageMetadataExtractor.interpretFields(
            format = "WebP",
            rawFields = mapOf("UserComment" to promptlessJson),
        )
        assertEquals("gen-no-prompt", interpreted.generationId)
        assertEquals("req-no-prompt", interpreted.requestId)
        assertEquals(1735000123000L, interpreted.timestampMillis)
    }

    @Test
    fun scanAndRelinkMatchesByGenerationIdAndRequestIdWhileSkippingReadableRowsAndShareFiles() = runTest {
        val missingByGen = SavedImageEntity(
            id = "row-gen",
            requestId = "req-1",
            generationId = "gen-1",
            fileUri = "file:///missing/gen-1.webp",
            prompt = "missing gen",
            destinationLabel = "Old Folder",
        )
        val missingByReq = SavedImageEntity(
            id = "row-req",
            requestId = "req-2",
            generationId = "gen-2-original",
            fileUri = "file:///missing/req-2.webp",
            prompt = "missing req",
            destinationLabel = "Old Folder",
        )
        val alreadyReadable = SavedImageEntity(
            id = "row-ok",
            requestId = "req-ok",
            generationId = "gen-ok",
            fileUri = "file:///ok/gen-ok.webp",
            prompt = "readable",
            destinationLabel = "Current Folder",
        )
        val store = FakeRelinkImageStore(listOf(missingByGen, missingByReq, alreadyReadable))
        val target = ScanTarget.DirectoryFile(File("/virtual/images"), "Restored Folder")
        val files = listOf(
            ScannedImageFile("file:///virtual/hordeslop_gen1.webp", "hordeslop_gen1.webp", "Restored Folder"),
            ScannedImageFile("file:///virtual/hordeslop_req2.webp", "hordeslop_req2.webp", "Restored Folder"),
            ScannedImageFile("file:///virtual/hordeslop_ok.webp", "hordeslop_ok.webp", "Restored Folder"),
            ScannedImageFile("file:///virtual/hordeslop_share_temp.webp", "hordeslop_share_temp.webp", "Restored Folder"),
            ScannedImageFile("file:///virtual/other_unmatched.webp", "other_unmatched.webp", "Restored Folder"),
        )
        val metadataMap = mapOf(
            "file:///virtual/hordeslop_gen1.webp" to ParsedImageMetadata(
                format = "WebP",
                generatorSource = "HordeSlop Studio",
                prompt = "missing gen",
                generationId = "gen-1",
                requestId = "req-1",
            ),
            "file:///virtual/hordeslop_req2.webp" to ParsedImageMetadata(
                format = "WebP",
                generatorSource = "HordeSlop Studio",
                prompt = "missing req",
                generationId = null,
                requestId = "req-2",
            ),
            "file:///virtual/hordeslop_ok.webp" to ParsedImageMetadata(
                format = "WebP",
                generatorSource = "HordeSlop Studio",
                prompt = "readable",
                generationId = "gen-ok",
                requestId = "req-ok",
            ),
        )
        val progressEvents = mutableListOf<ImageRelinkProgress>()
        val coordinator = ImageRelinkCoordinator(
            directoryProvider = object : ImageDirectoryProvider {
                override suspend fun listFiles(target: ScanTarget): DirectoryListingResult =
                    DirectoryListingResult.Ready(files)
            },
            metadataReader = ImageMetadataReader { metadataMap[it.uriString] },
            readabilityChecker = ImageReadabilityChecker { uri -> uri == "file:///ok/gen-ok.webp" },
            imageStore = store,
        )

        val outcome = coordinator.scanAndRelink(
            targets = listOf(target),
            options = ImageRelinkOptions(filenamePrefix = "hordeslop_", importUntrackedImages = false),
            onProgress = { progressEvents += it },
        )

        assertTrue(outcome is ImageRelinkOutcome.Completed)
        val summary = outcome.summary
        assertEquals(3, summary.scannedCount)
        assertEquals(2, summary.relinkedCount)
        assertEquals(0, summary.importedCount)
        assertEquals(1, summary.skippedCount)
        assertEquals(0, summary.errorCount)
        assertEquals(0, summary.stillMissingCount)

        assertEquals("file:///virtual/hordeslop_gen1.webp", store.rows["row-gen"]?.fileUri)
        assertEquals("Restored Folder", store.rows["row-gen"]?.destinationLabel)
        assertEquals("file:///virtual/hordeslop_req2.webp", store.rows["row-req"]?.fileUri)
        assertEquals("Restored Folder", store.rows["row-req"]?.destinationLabel)
        assertEquals("file:///ok/gen-ok.webp", store.rows["row-ok"]?.fileUri)
        assertTrue(progressEvents.isNotEmpty())
        assertEquals(3, progressEvents.last().scannedCount)
    }

    @Test
    fun untrackedImportDefaultsOffAndPreservesTimestampMillisWhenEnabled() = runTest {
        val file = ScannedImageFile(
            uriString = "file:///virtual/hordeslop_new.webp",
            displayName = "hordeslop_new.webp",
            destinationLabel = "App Storage/images",
            lastModifiedMillis = 1700000000000L,
        )
        val meta = ParsedImageMetadata(
            format = "WebP",
            generatorSource = "HordeSlop Studio",
            prompt = "aurora",
            model = "SDXL",
            generationId = "gen-new",
            requestId = "req-new",
            timestampMillis = 1735123456000L,
        )
        val target = ScanTarget.DirectoryFile(File("/virtual"), "App Storage/images")

        val storeOff = FakeRelinkImageStore()
        val coordinatorOff = ImageRelinkCoordinator(
            directoryProvider = object : ImageDirectoryProvider {
                override suspend fun listFiles(target: ScanTarget): DirectoryListingResult =
                    DirectoryListingResult.Ready(listOf(file))
            },
            metadataReader = ImageMetadataReader { meta },
            readabilityChecker = ImageReadabilityChecker { false },
            imageStore = storeOff,
        )
        val outcomeOff = coordinatorOff.scanAndRelink(listOf(target))
        assertEquals(0, outcomeOff.summary.importedCount)
        assertEquals(1, outcomeOff.summary.skippedCount)
        assertTrue(storeOff.rows.isEmpty())

        val storeOn = FakeRelinkImageStore()
        val coordinatorOn = ImageRelinkCoordinator(
            directoryProvider = object : ImageDirectoryProvider {
                override suspend fun listFiles(target: ScanTarget): DirectoryListingResult =
                    DirectoryListingResult.Ready(listOf(file))
            },
            metadataReader = ImageMetadataReader { meta },
            readabilityChecker = ImageReadabilityChecker { false },
            imageStore = storeOn,
        )
        val outcomeOn = coordinatorOn.scanAndRelink(
            targets = listOf(target),
            options = ImageRelinkOptions(importUntrackedImages = true),
        )
        assertEquals(1, outcomeOn.summary.importedCount)
        val inserted = storeOn.rows["gen-new"]
        assertEquals(1735123456000L, inserted?.createdAtMillis)
        assertEquals("aurora", inserted?.prompt)
        assertEquals("req-new", inserted?.requestId)
    }

    @Test
    fun missingSafPermissionReturnsNeedsDirectoryPermissionWhileStillRelinkingReadableTargets() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val missingRow = SavedImageEntity(
            id = "row-internal",
            requestId = "req-i",
            generationId = "gen-i",
            fileUri = "file:///old/gen-i.webp",
            prompt = "internal",
        )
        val store = FakeRelinkImageStore(listOf(missingRow))
        val safTarget = ScanTarget.SafTree(Uri.parse("content://com.android.externalstorage.documents/tree/primary%3ADownload"), "Downloads/HordeSlop Studio")
        val internalTarget = ScanTarget.DirectoryFile(File(context.filesDir, "images"), AppStorageVolumes.INTERNAL_DESTINATION_LABEL)

        val coordinator = ImageRelinkCoordinator(
            directoryProvider = object : ImageDirectoryProvider {
                override suspend fun listFiles(target: ScanTarget): DirectoryListingResult = when (target) {
                    is ScanTarget.SafTree -> DirectoryListingResult.PermissionRequired(
                        PermissionRequiredTarget(target.destinationLabel, target.treeUri.toString()),
                    )
                    is ScanTarget.DirectoryFile -> DirectoryListingResult.Ready(
                        listOf(
                            ScannedImageFile(
                                uriString = "file:///internal/hordeslop_i.webp",
                                displayName = "hordeslop_i.webp",
                                destinationLabel = target.destinationLabel,
                            ),
                        ),
                    )
                    is ScanTarget.PermissionRequired -> DirectoryListingResult.PermissionRequired(
                        PermissionRequiredTarget(target.destinationLabel),
                    )
                }
            },
            metadataReader = ImageMetadataReader {
                ParsedImageMetadata(
                    format = "WebP",
                    generatorSource = "HordeSlop Studio",
                    prompt = "internal",
                    generationId = "gen-i",
                )
            },
            readabilityChecker = ImageReadabilityChecker { false },
            imageStore = store,
        )

        val outcome = coordinator.scanAndRelink(listOf(safTarget, internalTarget))
        assertTrue(outcome is ImageRelinkOutcome.NeedsDirectoryPermission)
        val needs = outcome as ImageRelinkOutcome.NeedsDirectoryPermission
        assertEquals(1, needs.missingTargets.size)
        assertEquals("Downloads/HordeSlop Studio", needs.missingTargets.first().destinationLabel)
        assertEquals(1, needs.summary.relinkedCount)
        assertEquals(0, needs.summary.stillMissingCount)
    }

    @Test
    fun scanExecutesStrictlyOnInjectedDispatcherAndSupportsCooperativeCancellation() = runBlocking {
        val ioExecutor = Executors.newSingleThreadExecutor { r -> Thread(r, "relink-test-io") }
        val ioDispatcher = ioExecutor.asCoroutineDispatcher()
        try {
            val observedThreads = mutableSetOf<String>()
            val files = (1..20).map { idx ->
                ScannedImageFile("file:///dir/hordeslop_$idx.webp", "hordeslop_$idx.webp", "Test")
            }
            var readCount = 0
            val coordinator = ImageRelinkCoordinator(
                directoryProvider = object : ImageDirectoryProvider {
                    override suspend fun listFiles(target: ScanTarget): DirectoryListingResult {
                        observedThreads += Thread.currentThread().name
                        return DirectoryListingResult.Ready(files)
                    }
                },
                metadataReader = ImageMetadataReader {
                    observedThreads += Thread.currentThread().name
                    readCount += 1
                    ParsedImageMetadata(format = "WebP", generatorSource = "HordeSlop Studio", prompt = "p")
                },
                readabilityChecker = ImageReadabilityChecker {
                    observedThreads += Thread.currentThread().name
                    false
                },
                imageStore = FakeRelinkImageStore(),
                ioDispatcher = ioDispatcher,
            )

            val callerThread = Thread.currentThread().name
            coordinator.scanAndRelink(listOf(ScanTarget.DirectoryFile(File("/dir"), "Test")))
            assertTrue(observedThreads.isNotEmpty())
            assertTrue(
                "Expected all threads to start with relink-test-io, got: $observedThreads",
                observedThreads.all { it.startsWith("relink-test-io") },
            )
            assertFalse(
                "Expected scan not to run on caller thread $callerThread, got: $observedThreads",
                observedThreads.any { it.startsWith(callerThread) },
            )

            var cancelled = false
            readCount = 0
            coroutineScope {
                val job = launch {
                    try {
                        coordinator.scanAndRelink(
                            targets = listOf(ScanTarget.DirectoryFile(File("/dir"), "Test")),
                            onProgress = { progress ->
                                if (progress.scannedCount >= 2) {
                                    this@launch.cancel(CancellationException("stop"))
                                }
                            },
                        )
                    } catch (_: CancellationException) {
                        cancelled = true
                    }
                }
                job.join()
            }
            assertTrue(cancelled)
            assertTrue(readCount < files.size)
        } finally {
            ioDispatcher.close()
            ioExecutor.shutdownNow()
        }
    }

    @Test
    fun buildDefaultScanTargetsIncludesInternalStorageWhenExternalIsConfigured() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val externalSettings = AppSettings(
            storageMode = StorageMode.DOWNLOADS,
            keepImagesInInternalStorage = false,
            safFolderLabel = "Downloads/HordeSlop Studio",
        )
        val targets = ImageRelinkCoordinator.buildDefaultScanTargets(
            context = context,
            settings = externalSettings,
            storageStateProvider = { Environment.MEDIA_UNMOUNTED },
        )
        assertTrue(targets.any { it is ScanTarget.PermissionRequired && it.destinationLabel == "Downloads/HordeSlop Studio" })
        assertTrue(
            targets.any {
                it is ScanTarget.DirectoryFile &&
                    it.destinationLabel == AppStorageVolumes.INTERNAL_DESTINATION_LABEL &&
                    it.directory == File(context.filesDir, ImageFileConventions.INTERNAL_IMAGES_DIR_NAME)
            },
        )
    }

    @Test
    fun roomRelinkImageStoreAndAndroidDirectoryProviderWorkEndToEnd() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HordecraftDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val tempRoot = File(context.cacheDir, "relink_dir_test_${System.nanoTime()}").apply { mkdirs() }
        val nestedDir = File(tempRoot, "nested").apply { mkdirs() }
        try {
            val savedFile = File(nestedDir, "hordeslop_room1.webp").apply { writeBytes(ByteArray(32) { 1 }) }
            File(nestedDir, "hordeslop_share_tmp.webp").apply { writeBytes(ByteArray(16) { 2 }) }
            File(nestedDir, ".nomedia").apply { writeText("") }

            val provider = AndroidImageDirectoryProvider(context)
            val listing = provider.listFiles(ScanTarget.DirectoryFile(tempRoot, "App Storage/images"))
            assertTrue(listing is DirectoryListingResult.Ready)
            val listedNames = (listing as DirectoryListingResult.Ready).files.map { it.displayName }.toSet()
            assertTrue(listedNames.contains("hordeslop_room1.webp"))

            val dao = db.savedImageDao()
            val store = RoomRelinkImageStore(dao)
            dao.upsert(
                SavedImageEntity(
                    id = "room-1",
                    requestId = "req-room-1",
                    generationId = "gen-room-1",
                    fileUri = "file:///missing/old.webp",
                    prompt = "room test",
                    destinationLabel = "Old",
                ),
            )

            val updated = store.updateFileLocationIfMatching(
                id = "room-1",
                expectedFileUri = "file:///missing/old.webp",
                fileUri = Uri.fromFile(savedFile).toString(),
                destinationLabel = "App Storage/images",
            )
            assertEquals(1, updated)
            assertEquals(Uri.fromFile(savedFile).toString(), dao.findById("room-1")?.fileUri)
            assertEquals("App Storage/images", dao.findById("room-1")?.destinationLabel)

            // Mismatched expectedFileUri must not overwrite
            val staleUpdated = store.updateFileLocationIfMatching(
                id = "room-1",
                expectedFileUri = "file:///missing/stale.webp",
                fileUri = "file:///other.webp",
                destinationLabel = "Wrong",
            )
            assertEquals(0, staleUpdated)
            assertEquals(Uri.fromFile(savedFile).toString(), dao.findById("room-1")?.fileUri)
        } finally {
            db.close()
            tempRoot.deleteRecursively()
        }
    }
}
