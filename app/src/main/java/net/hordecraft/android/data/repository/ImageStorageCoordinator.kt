package net.hordeslop.studio.data.repository

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.MoveExternalResult
import net.hordeslop.studio.data.local.SavedImageEntity
import net.hordeslop.studio.data.local.StoredWebpResult
import net.hordeslop.studio.data.local.WebpStorageManager

/**
 * Coordinates image storage writes and moves with Room persistence so a saved image record
 * never points to an unwritten or missing file and failed moves never delete the source image.
 */
object ImageStorageCoordinator {

    data class BatchMoveResult(
        val attemptedCount: Int,
        val movedCount: Int,
        val failedCount: Int,
        val destinationCleanupFailedCount: Int = 0,
        val lastFailureReason: String? = null,
    )

    suspend fun saveAndPersistImage(
        saveToStorage: suspend () -> StoredWebpResult,
        buildEntity: (StoredWebpResult) -> SavedImageEntity,
        upsertImage: suspend (SavedImageEntity) -> Unit,
        deleteBackedFile: suspend (String) -> Boolean,
    ): SavedImageEntity {
        val stored = saveToStorage()
        val entity = buildEntity(stored)
        try {
            upsertImage(entity)
        } catch (t: Throwable) {
            withContext(NonCancellable) {
                runCatching { deleteBackedFile(stored.uriString) }
            }
            throw t
        }
        return entity
    }

    suspend fun moveImageToExternal(
        imageId: String,
        fileUri: String,
        settings: AppSettings,
        storageManager: WebpStorageManager,
        updateFileLocation: suspend (id: String, fileUri: String, destinationLabel: String) -> Int,
    ): MoveExternalResult = storageManager.moveInternalImageToExternal(
        uriString = fileUri,
        settings = settings,
        commitRoomUpdate = { stored ->
            updateFileLocation(imageId, stored.uriString, stored.destinationLabel) > 0
        },
    )

    suspend fun moveAllInternalImagesToExternal(
        images: List<SavedImageEntity>,
        settings: AppSettings,
        storageManager: WebpStorageManager,
        updateFileLocation: suspend (id: String, fileUri: String, destinationLabel: String) -> Int,
    ): BatchMoveResult {
        var attempted = 0
        var moved = 0
        var failed = 0
        var cleanupFailed = 0
        var lastFailureReason: String? = null

        for (entity in images) {
            if (!storageManager.isInternalImageUri(entity.fileUri)) continue
            attempted++
            when (
                val outcome = moveImageToExternal(
                    imageId = entity.id,
                    fileUri = entity.fileUri,
                    settings = settings,
                    storageManager = storageManager,
                    updateFileLocation = updateFileLocation,
                )
            ) {
                is MoveExternalResult.Success -> moved++
                is MoveExternalResult.Failure -> {
                    failed++
                    if (!outcome.destinationCleanedUp) cleanupFailed++
                    lastFailureReason = outcome.reason
                }
            }
        }

        return BatchMoveResult(
            attemptedCount = attempted,
            movedCount = moved,
            failedCount = failed,
            destinationCleanupFailedCount = cleanupFailed,
            lastFailureReason = lastFailureReason,
        )
    }
}
