package net.hordeslop.studio.data.repository

import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import net.hordeslop.studio.data.local.StoredWebpResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ConcurrentPersistenceTest {

    @Test
    fun concurrentPersistenceSavesSingleRowAndSingleFile() = runTest {
        val coordinator = GenerationPersistenceCoordinator()
        val generationId = "gen_concurrent_123"
        val activeFiles = ConcurrentHashMap.newKeySet<String>()
        val deletedFiles = ConcurrentHashMap.newKeySet<String>()
        val db = ConcurrentHashMap.newKeySet<String>()
        val fileCounter = AtomicInteger(0)

        val concurrency = 20
        val results = (1..concurrency).map {
            async(Dispatchers.Default) {
                coordinator.persistGenerationIdempotently(
                    generationId = generationId,
                    existsInDb = { db.contains(it) },
                    downloadBytes = { byteArrayOf(1, 2, 3) },
                    saveFile = {
                        val fileUri = "file:///storage/gen_${generationId}_${fileCounter.incrementAndGet()}.webp"
                        activeFiles.add(fileUri)
                        StoredWebpResult(fileUri, "App Storage/images")
                    },
                    insertInDbTransaction = { stored ->
                        // Emulates Room's atomic insertIgnore or primary key constraint
                        synchronized(db) {
                            if (db.contains(generationId)) {
                                false
                            } else {
                                db.add(generationId)
                                true
                            }
                        }
                    },
                    deleteFile = { uri ->
                        activeFiles.remove(uri)
                        deletedFiles.add(uri)
                        true
                    },
                )
            }
        }.awaitAll()

        val newlySaved = results.filterIsInstance<GenerationPersistOutcome.NewlyPersisted>()
        val alreadySaved = results.filterIsInstance<GenerationPersistOutcome.AlreadyPersisted>()

        // Exactly one persist call succeeded in creating and inserting the generation
        assertEquals(1, newlySaved.size)
        assertEquals(concurrency - 1, alreadySaved.size)

        // Exactly one database row and one backing file remain active
        assertEquals(1, db.size)
        assertTrue(db.contains(generationId))
        assertEquals(1, activeFiles.size)
        assertEquals(newlySaved.first().stored.uriString, activeFiles.first())

        // All duplicate files written during lost races were cleaned up
        assertEquals(fileCounter.get() - 1, deletedFiles.size)
        for (deleted in deletedFiles) {
            assertFalse(activeFiles.contains(deleted))
        }
    }

    @Test
    fun lostRaceCleansUpWrittenFileWhenRoomInsertFails() = runTest {
        val coordinator = GenerationPersistenceCoordinator()
        val generationId = "gen_lost_race_789"
        val activeFiles = ConcurrentHashMap.newKeySet<String>()
        val deletedFiles = ConcurrentHashMap.newKeySet<String>()

        val fileUri = "file:///storage/gen_${generationId}_duplicate.webp"

        val outcome = coordinator.persistGenerationIdempotently(
            generationId = generationId,
            existsInDb = { false },
            downloadBytes = { byteArrayOf(1, 2, 3) },
            saveFile = {
                activeFiles.add(fileUri)
                StoredWebpResult(fileUri, "App Storage/images")
            },
            insertInDbTransaction = { false },
            deleteFile = { uri ->
                activeFiles.remove(uri)
                deletedFiles.add(uri)
                true
            },
        )

        assertEquals(GenerationPersistOutcome.AlreadyPersisted, outcome)
        assertEquals(0, activeFiles.size)
        assertTrue(deletedFiles.contains(fileUri))
    }

    @Test
    fun failureBetweenFileCreationAndRoomInsertCleansUpUnreferencedFile() = runTest {
        val coordinator = GenerationPersistenceCoordinator()
        val generationId = "gen_failure_cleanup_456"
        val activeFiles = ConcurrentHashMap.newKeySet<String>()
        val db = ConcurrentHashMap.newKeySet<String>()

        try {
            coordinator.persistGenerationIdempotently(
                generationId = generationId,
                existsInDb = { db.contains(it) },
                downloadBytes = { byteArrayOf(1, 2, 3) },
                saveFile = {
                    val fileUri = "file:///storage/gen_${generationId}.webp"
                    activeFiles.add(fileUri)
                    StoredWebpResult(fileUri, "App Storage/images")
                },
                insertInDbTransaction = {
                    throw IOException("Simulated SQLite write failure")
                },
                deleteFile = { uri ->
                    activeFiles.remove(uri)
                    true
                },
            )
            fail("Expected IOException")
        } catch (expected: IOException) {
            assertEquals("Simulated SQLite write failure", expected.message)
        }

        // Unreferenced file was deleted, no orphaned file or DB entry remains
        assertEquals(0, activeFiles.size)
        assertEquals(0, db.size)

        // Subsequent retry succeeds without issues
        val retryOutcome = coordinator.persistGenerationIdempotently(
            generationId = generationId,
            existsInDb = { db.contains(it) },
            downloadBytes = { byteArrayOf(1, 2, 3) },
            saveFile = {
                val fileUri = "file:///storage/gen_${generationId}_retry.webp"
                activeFiles.add(fileUri)
                StoredWebpResult(fileUri, "App Storage/images")
            },
            insertInDbTransaction = {
                db.add(generationId)
                true
            },
            deleteFile = { uri ->
                activeFiles.remove(uri)
                true
            },
        )

        assertTrue(retryOutcome is GenerationPersistOutcome.NewlyPersisted)
        assertEquals(1, activeFiles.size)
        assertEquals(1, db.size)
    }

    @Test
    fun requestLockSerializesOverlappingPollsForTheSameRequest() = runTest {
        val coordinator = GenerationPersistenceCoordinator()
        val requestId = "req_123_overlapping"
        val executionLog = mutableListOf<String>()

        val job1 = async(Dispatchers.Default) {
            coordinator.withRequestLock(requestId) {
                executionLog.add("job1-start")
                delay(50)
                executionLog.add("job1-end")
                "job1-result"
            }
        }

        val job2 = async(Dispatchers.Default) {
            delay(10) // Ensure job1 acquires lock first
            coordinator.withRequestLock(requestId) {
                executionLog.add("job2-start")
                delay(10)
                executionLog.add("job2-end")
                "job2-result"
            }
        }

        val r1 = job1.await()
        val r2 = job2.await()

        assertEquals("job1-result", r1)
        assertEquals("job2-result", r2)
        assertEquals(listOf("job1-start", "job1-end", "job2-start", "job2-end"), executionLog)
    }
}
