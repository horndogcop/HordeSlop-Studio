package net.hordeslop.studio.data.repository

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import net.hordeslop.studio.data.local.StoredWebpResult

sealed interface GenerationPersistOutcome {
    data class NewlyPersisted(val stored: StoredWebpResult) : GenerationPersistOutcome
    data object AlreadyPersisted : GenerationPersistOutcome
    data object DownloadUnavailable : GenerationPersistOutcome
}

class GenerationPersistenceCoordinator {
    private val requestLocks = ConcurrentHashMap<String, Mutex>()
    private val generationLocks = ConcurrentHashMap<String, Mutex>()

    suspend fun <T> withRequestLock(requestId: String, block: suspend () -> T): T {
        val lock = requestLocks.computeIfAbsent(requestId) { Mutex() }
        return lock.withLock { block() }
    }

    suspend fun <T> withGenerationLock(generationId: String, block: suspend () -> T): T {
        val lock = generationLocks.computeIfAbsent(generationId) { Mutex() }
        return lock.withLock { block() }
    }

    suspend fun persistGenerationIdempotently(
        generationId: String,
        existsInDb: suspend (String) -> Boolean,
        downloadBytes: suspend () -> ByteArray?,
        saveFile: suspend (ByteArray) -> StoredWebpResult,
        insertInDbTransaction: suspend (StoredWebpResult) -> Boolean,
        deleteFile: suspend (String) -> Boolean,
    ): GenerationPersistOutcome = withGenerationLock(generationId) {
        if (existsInDb(generationId)) {
            return@withGenerationLock GenerationPersistOutcome.AlreadyPersisted
        }

        val rawBytes = downloadBytes() ?: return@withGenerationLock GenerationPersistOutcome.DownloadUnavailable
        var stored: StoredWebpResult? = null
        try {
            stored = saveFile(rawBytes)
            val inserted = insertInDbTransaction(stored)
            if (!inserted) {
                withContext(NonCancellable) {
                    runCatching { deleteFile(stored.uriString) }
                }
                return@withGenerationLock GenerationPersistOutcome.AlreadyPersisted
            }
            GenerationPersistOutcome.NewlyPersisted(stored)
        } catch (t: Throwable) {
            withContext(NonCancellable) {
                stored?.let {
                    runCatching { deleteFile(it.uriString) }
                }
            }
            throw t
        }
    }
}
