package net.hordeslop.studio.data.local

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import net.hordeslop.studio.domain.ImageFileConventions
import net.hordeslop.studio.domain.ImageFormatDetector
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

data class DownloadsSaveResult(
    val uri: Uri,
    val fileName: String,
    val destinationLabel: String,
    val legacyFile: File? = null,
)

fun InputStream.copyVerifiedTo(
    output: OutputStream,
    expectedNonEmpty: Boolean = false,
    description: String = "stream",
): Long {
    val bytesCopied = copyTo(output)
    if (expectedNonEmpty && bytesCopied <= 0L) {
        throw IOException("Copied 0 bytes for $description")
    }
    output.flush()
    return bytesCopied
}

/**
 * Shared file, cache, FileProvider, verified stream copy, and Downloads/MediaStore I/O helper
 * used by [WebpStorageManager] and [net.hordeslop.studio.ui.components.AiHordeDownloadHelper].
 */
object MediaFileHelper {
    const val SHARED_IMAGES_DIR_NAME = "shared_images"
    const val DEFAULT_APP_DOWNLOADS_SUBDIR = "HordeSlop Studio"
    const val DEFAULT_SHARE_CACHE_MAX_AGE_MILLIS = 60L * 60L * 1000L

    private val CONTENT_DISPOSITION_FILENAME_REGEX = Regex(
        """(?:^|;)\s*filename\s*=\s*(?:"([^"]*)"|([^;\r\n]*))""",
        RegexOption.IGNORE_CASE,
    )
    private val FILENAME_UNSAFE_CHAR_REGEX = Regex("[^A-Za-z0-9._-]")
    private val SEGMENT_UNSAFE_CHAR_REGEX = Regex("[^A-Za-z0-9_-]")

    fun fileProviderAuthority(context: Context): String = "${context.packageName}.fileprovider"

    fun extensionForMimeType(
        mimeType: String?,
        defaultExtension: String = "webp",
    ): String = ImageFormatDetector.extensionForMimeType(mimeType, defaultExtension = defaultExtension)

    fun extractContentDispositionFilename(contentDisposition: String?): String? {
        if (contentDisposition.isNullOrBlank()) return null
        val match = CONTENT_DISPOSITION_FILENAME_REGEX.find(contentDisposition) ?: return null
        val raw = (match.groups[1]?.value ?: match.groups[2]?.value).orEmpty().trim()
        return raw.takeIf { it.isNotBlank() }
    }

    fun sanitizePathSegment(
        rawSegment: String?,
        fallback: String = "image",
        maxLength: Int = 12,
    ): String {
        val cleaned = rawSegment.orEmpty()
            .ifBlank { fallback }
            .take(maxLength)
            .replace(SEGMENT_UNSAFE_CHAR_REGEX, "_")
        return cleaned.ifBlank { fallback }
    }

    fun buildShareTempFileName(
        generationId: String,
        suffix: String,
        extension: String = "webp",
        timestampMillis: Long = System.currentTimeMillis(),
    ): String {
        val safeId = sanitizePathSegment(generationId, fallback = "image", maxLength = 12)
        val safeSuffix = sanitizePathSegment(suffix, fallback = "share", maxLength = 24)
        val safeExt = extension.lowercase()
            .replace(SEGMENT_UNSAFE_CHAR_REGEX, "")
            .ifBlank { "webp" }
        return "${ImageFileConventions.SHARE_TEMP_FILE_PREFIX}${safeId}_${safeSuffix}_$timestampMillis.$safeExt"
    }

    fun sanitizeFilename(
        rawFilename: String?,
        fallbackPrefix: String = "aihorde",
        defaultExtension: String = "png",
    ): String {
        val normalized = rawFilename
            ?.trim()
            ?.trim('"', '\'')
            ?.replace('\\', '/')
            ?.substringAfterLast('/')
            ?.trim()
            .orEmpty()
        val replaced = normalized
            .replace(FILENAME_UNSAFE_CHAR_REGEX, "_")
            .trimStart('.')
        if (replaced.isBlank() || replaced == "." || replaced == "..") {
            return "${fallbackPrefix}_${System.currentTimeMillis()}.$defaultExtension"
        }
        val truncated = if (replaced.length > 120) {
            val dotIdx = replaced.lastIndexOf('.')
            if (dotIdx in 1 until replaced.length - 1) {
                val ext = replaced.substring(dotIdx)
                val stem = replaced.substring(0, dotIdx)
                val maxStem = (120 - ext.length).coerceAtLeast(16)
                stem.take(maxStem) + ext.take(20)
            } else {
                replaced.take(120)
            }
        } else {
            replaced
        }
        if (truncated.isBlank() || truncated == "." || truncated == "..") {
            return "${fallbackPrefix}_${System.currentTimeMillis()}.$defaultExtension"
        }
        return truncated
    }

    fun resolveContainedFile(
        parentDir: File,
        rawFilename: String?,
        fallbackPrefix: String = "aihorde",
        defaultExtension: String = "png",
    ): File {
        val canonicalParent = parentDir.canonicalFile
        val safeName = sanitizeFilename(rawFilename, fallbackPrefix, defaultExtension)
        val candidate = File(canonicalParent, safeName).canonicalFile
        val parentPrefix = canonicalParent.path.let { path ->
            if (path.endsWith(File.separator)) path else path + File.separator
        }
        if (candidate.parentFile != canonicalParent || !candidate.path.startsWith(parentPrefix)) {
            throw SecurityException("Resolved path escapes target directory: $safeName")
        }
        return candidate
    }

    fun sharedImagesDir(
        context: Context,
        maxAgeMillis: Long = DEFAULT_SHARE_CACHE_MAX_AGE_MILLIS,
        nowMillis: Long = System.currentTimeMillis(),
    ): File {
        val shareDir = File(context.cacheDir, SHARED_IMAGES_DIR_NAME).apply { mkdirs() }
        pruneOldShareFiles(shareDir, maxAgeMillis = maxAgeMillis, nowMillis = nowMillis)
        return shareDir
    }

    fun pruneOldShareFiles(
        shareDir: File,
        maxAgeMillis: Long = DEFAULT_SHARE_CACHE_MAX_AGE_MILLIS,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        val cutoff = nowMillis - maxAgeMillis
        shareDir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) {
                runCatching { file.delete() }
            }
        }
    }

    fun getShareUriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, fileProviderAuthority(context), file)

    fun createTempShareFile(
        context: Context,
        rawFilename: String?,
        fallbackPrefix: String = "hordeslop_share",
        defaultExtension: String = "webp",
        maxAgeMillis: Long = DEFAULT_SHARE_CACHE_MAX_AGE_MILLIS,
        nowMillis: Long = System.currentTimeMillis(),
    ): File {
        val shareDir = sharedImagesDir(context, maxAgeMillis = maxAgeMillis, nowMillis = nowMillis)
        return resolveContainedFile(
            parentDir = shareDir,
            rawFilename = rawFilename,
            fallbackPrefix = fallbackPrefix,
            defaultExtension = defaultExtension,
        )
    }

    fun writeTempShareFile(
        context: Context,
        bytes: ByteArray,
        rawFilename: String?,
        fallbackPrefix: String = "hordeslop_share",
        defaultExtension: String = "webp",
        maxAgeMillis: Long = DEFAULT_SHARE_CACHE_MAX_AGE_MILLIS,
        nowMillis: Long = System.currentTimeMillis(),
    ): File {
        val shareFile = createTempShareFile(
            context = context,
            rawFilename = rawFilename,
            fallbackPrefix = fallbackPrefix,
            defaultExtension = defaultExtension,
            maxAgeMillis = maxAgeMillis,
            nowMillis = nowMillis,
        )
        writeBytesVerified(shareFile, bytes)
        return shareFile
    }

    fun writeTempShareUri(
        context: Context,
        bytes: ByteArray,
        rawFilename: String?,
        fallbackPrefix: String = "hordeslop_share",
        defaultExtension: String = "webp",
        maxAgeMillis: Long = DEFAULT_SHARE_CACHE_MAX_AGE_MILLIS,
        nowMillis: Long = System.currentTimeMillis(),
    ): Uri {
        val shareFile = writeTempShareFile(
            context = context,
            bytes = bytes,
            rawFilename = rawFilename,
            fallbackPrefix = fallbackPrefix,
            defaultExtension = defaultExtension,
            maxAgeMillis = maxAgeMillis,
            nowMillis = nowMillis,
        )
        return getShareUriForFile(context, shareFile)
    }

    fun copyFileToTempShareUri(
        context: Context,
        sourceFile: File,
        rawFilename: String?,
        fallbackPrefix: String = "hordeslop_share",
        defaultExtension: String = "webp",
        maxAgeMillis: Long = DEFAULT_SHARE_CACHE_MAX_AGE_MILLIS,
        nowMillis: Long = System.currentTimeMillis(),
    ): Uri {
        val shareFile = createTempShareFile(
            context = context,
            rawFilename = rawFilename,
            fallbackPrefix = fallbackPrefix,
            defaultExtension = defaultExtension,
            maxAgeMillis = maxAgeMillis,
            nowMillis = nowMillis,
        )
        copyFileVerified(sourceFile, shareFile)
        return getShareUriForFile(context, shareFile)
    }

    fun copyFileVerified(sourceFile: File, targetFile: File): Long {
        return try {
            sourceFile.inputStream().use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyVerifiedTo(
                        output = output,
                        expectedNonEmpty = sourceFile.length() > 0L,
                        description = targetFile.absolutePath,
                    )
                }
            }
        } catch (t: Throwable) {
            runCatching { targetFile.delete() }
            throw t
        }
    }

    fun writeBytesVerified(targetFile: File, bytes: ByteArray): Long {
        return try {
            ByteArrayInputStream(bytes).use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyVerifiedTo(
                        output = output,
                        expectedNonEmpty = bytes.isNotEmpty(),
                        description = targetFile.absolutePath,
                    )
                }
            }
        } catch (t: Throwable) {
            runCatching { targetFile.delete() }
            throw t
        }
    }

    fun writeToContentUri(
        context: Context,
        destinationUri: Uri,
        cleanupDestination: () -> Unit,
        writePayload: (OutputStream) -> Unit,
    ) {
        try {
            val out = context.contentResolver.openOutputStream(destinationUri)
                ?: throw IOException("ContentResolver returned null output stream for $destinationUri")
            out.use { output ->
                writePayload(output)
            }
        } catch (t: Throwable) {
            cleanupDestination()
            throw t
        }
    }

    fun copyFileToContentUri(
        context: Context,
        sourceFile: File,
        destinationUri: Uri,
        cleanupDestination: () -> Unit,
    ): Boolean {
        return try {
            writeToContentUri(
                context = context,
                destinationUri = destinationUri,
                cleanupDestination = cleanupDestination,
            ) { output ->
                sourceFile.inputStream().use { input ->
                    input.copyVerifiedTo(
                        output = output,
                        expectedNonEmpty = sourceFile.length() > 0L,
                        description = sourceFile.name,
                    )
                }
            }
            true
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            false
        }
    }

    fun legacyDownloadsDirectory(relativeSubdir: String? = null): File {
        @Suppress("DEPRECATION")
        val baseDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        return if (relativeSubdir.isNullOrBlank()) {
            baseDir
        } else {
            File(baseDir, relativeSubdir)
        }
    }

    fun saveBytesToDirectory(
        directory: File,
        rawFilename: String?,
        bytes: ByteArray,
        fallbackPrefix: String = "aihorde",
        defaultExtension: String = "png",
    ): File {
        if (!directory.exists()) directory.mkdirs()
        val targetFile = resolveContainedFile(
            parentDir = directory,
            rawFilename = rawFilename,
            fallbackPrefix = fallbackPrefix,
            defaultExtension = defaultExtension,
        )
        writeBytesVerified(targetFile, bytes)
        return targetFile
    }

    fun saveFileToDownloads(
        context: Context,
        sourceFile: File,
        rawFilename: String?,
        mimeType: String = "image/webp",
        relativeSubdir: String? = DEFAULT_APP_DOWNLOADS_SUBDIR,
        fallbackPrefix: String = "hordeslop",
        defaultExtension: String = extensionForMimeType(mimeType, defaultExtension = "webp"),
        notifyMediaScannerOnLegacy: Boolean = false,
    ): DownloadsSaveResult {
        return saveToDownloads(
            context = context,
            rawFilename = rawFilename,
            mimeType = mimeType,
            relativeSubdir = relativeSubdir,
            fallbackPrefix = fallbackPrefix,
            defaultExtension = defaultExtension,
            notifyMediaScannerOnLegacy = notifyMediaScannerOnLegacy,
        ) { output, safeName ->
            sourceFile.inputStream().use { input ->
                input.copyVerifiedTo(
                    output = output,
                    expectedNonEmpty = sourceFile.length() > 0L,
                    description = safeName,
                )
            }
        }
    }

    fun saveBytesToDownloads(
        context: Context,
        bytes: ByteArray,
        rawFilename: String?,
        mimeType: String,
        relativeSubdir: String? = null,
        fallbackPrefix: String = "aihorde",
        defaultExtension: String = extensionForMimeType(mimeType, defaultExtension = "png"),
        notifyMediaScannerOnLegacy: Boolean = true,
    ): DownloadsSaveResult {
        return saveToDownloads(
            context = context,
            rawFilename = rawFilename,
            mimeType = mimeType,
            relativeSubdir = relativeSubdir,
            fallbackPrefix = fallbackPrefix,
            defaultExtension = defaultExtension,
            notifyMediaScannerOnLegacy = notifyMediaScannerOnLegacy,
        ) { output, safeName ->
            ByteArrayInputStream(bytes).use { input ->
                input.copyVerifiedTo(
                    output = output,
                    expectedNonEmpty = bytes.isNotEmpty(),
                    description = safeName,
                )
            }
        }
    }

    private fun saveToDownloads(
        context: Context,
        rawFilename: String?,
        mimeType: String,
        relativeSubdir: String?,
        fallbackPrefix: String,
        defaultExtension: String,
        notifyMediaScannerOnLegacy: Boolean,
        writePayload: (OutputStream, String) -> Unit,
    ): DownloadsSaveResult {
        val cleanSubdir = relativeSubdir?.trim()?.trim('/', '\\')?.takeIf { it.isNotEmpty() }
        val safeName = sanitizeFilename(
            rawFilename = rawFilename,
            fallbackPrefix = fallbackPrefix,
            defaultExtension = defaultExtension,
        )
        val destinationLabel = if (cleanSubdir == null) "Downloads" else "Downloads/$cleanSubdir"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val relativePath = if (cleanSubdir == null) {
                Environment.DIRECTORY_DOWNLOADS
            } else {
                "${Environment.DIRECTORY_DOWNLOADS}/$cleanSubdir"
            }
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
            }
            val itemUri = runCatching {
                context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            }.getOrNull() ?: throw IOException("Unable to create download entry for $safeName")

            writeToContentUri(
                context = context,
                destinationUri = itemUri,
                cleanupDestination = {
                    runCatching { context.contentResolver.delete(itemUri, null, null) }
                },
                writePayload = { output -> writePayload(output, safeName) },
            )
            return DownloadsSaveResult(
                uri = itemUri,
                fileName = safeName,
                destinationLabel = destinationLabel,
            )
        }

        val downloadsDir = legacyDownloadsDirectory(cleanSubdir)
        downloadsDir.mkdirs()
        if (!downloadsDir.canWrite()) {
            throw IOException("Downloads directory is not writable: ${downloadsDir.absolutePath}")
        }
        val targetFile = resolveContainedFile(
            parentDir = downloadsDir,
            rawFilename = safeName,
            fallbackPrefix = fallbackPrefix,
            defaultExtension = defaultExtension,
        )
        try {
            FileOutputStream(targetFile).use { output ->
                writePayload(output, safeName)
            }
        } catch (t: Throwable) {
            runCatching { targetFile.delete() }
            throw t
        }
        val fileUri = Uri.fromFile(targetFile)
        if (notifyMediaScannerOnLegacy) {
            @Suppress("DEPRECATION")
            context.sendBroadcast(Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE, fileUri))
        }
        return DownloadsSaveResult(
            uri = fileUri,
            fileName = targetFile.name,
            destinationLabel = destinationLabel,
            legacyFile = targetFile,
        )
    }
}
