package net.hordeslop.studio.data.local

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import net.hordeslop.studio.domain.SavedImage
import java.io.File

/**
 * Checks whether persisted [SavedImage.fileUri] values can currently be opened for reading.
 * Runs off the main thread via an injectable [CoroutineDispatcher] (defaulting to [Dispatchers.IO])
 * so imported or stale SAF/private URIs never block Compose rendering.
 */
object ImageUriReadabilityChecker {

    /**
     * Checks readability for a single [uriString]. Must be called off the main thread.
     */
    fun isReadableSync(
        uriString: String,
        contentResolver: ContentResolver,
    ): Boolean {
        val trimmed = uriString.trim()
        if (trimmed.isEmpty()) return false
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
        return when (uri.scheme?.lowercase()) {
            null, "file" -> {
                val path = uri.path ?: return false
                if (path.isBlank()) return false
                val file = File(path)
                file.exists() && file.isFile && file.canRead() && file.length() > 0L
            }
            "content", "android.resource" -> {
                try {
                    val afd = contentResolver.openAssetFileDescriptor(uri, "r")
                    if (afd != null) {
                        afd.use { it.length != 0L }
                    } else {
                        contentResolver.openInputStream(uri)?.use { true } ?: false
                    }
                } catch (_: UnsupportedOperationException) {
                    runCatching {
                        contentResolver.openInputStream(uri)?.use { true } ?: false
                    }.getOrDefault(false)
                } catch (_: Exception) {
                    false
                }
            }
            "http", "https" -> true
            else -> false
        }
    }

    /**
     * Returns the IDs of [images] whose [SavedImage.fileUri] cannot be opened for reading.
     * Executes entirely on [ioDispatcher].
     */
    suspend fun findUnreadableImageIds(
        images: List<SavedImage>,
        context: Context,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ): Set<String> = findUnreadableImageIds(
        images = images,
        contentResolver = context.contentResolver,
        ioDispatcher = ioDispatcher,
    )

    suspend fun findUnreadableImageIds(
        images: List<SavedImage>,
        contentResolver: ContentResolver,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ): Set<String> = withContext(ioDispatcher) {
        if (images.isEmpty()) return@withContext emptySet()
        buildSet {
            for (image in images) {
                currentCoroutineContext().ensureActive()
                if (!isReadableSync(image.fileUri, contentResolver)) {
                    add(image.id)
                }
            }
        }
    }
}
