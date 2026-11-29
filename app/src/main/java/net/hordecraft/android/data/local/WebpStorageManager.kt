package net.hordeslop.studio.data.local

import android.app.WallpaperManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import net.hordeslop.studio.domain.StorageMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream

data class StoredWebpResult(
    val uriString: String,
    val destinationLabel: String,
)

sealed interface MoveExternalResult {
    data class Success(
        val stored: StoredWebpResult,
        val sourceDeleted: Boolean,
    ) : MoveExternalResult

    data class Failure(
        val reason: String,
        val destinationCleanedUp: Boolean = true,
    ) : MoveExternalResult
}

internal data class ExternalDestination(
    val uriString: String,
    val openOutputStream: () -> OutputStream?,
    val publish: () -> Boolean = { true },
    val delete: () -> Boolean,
)

internal interface StoragePlatform {
    val cacheDir: File
    val filesDir: File
    val sdkInt: Int
    fun fileUriString(file: File): String
    fun parseUriSchemeAndPath(uriString: String): Pair<String?, String?>
    fun createSafDestination(treeUriString: String, mimeType: String, fileName: String): ExternalDestination?
    fun createMediaStoreDestination(fileName: String, mimeType: String, relativeSubDir: String): ExternalDestination?
    fun legacyDownloadsDir(): File
    fun deleteContentUri(uriString: String): Boolean
    fun syncExternalNoMedia(settings: AppSettings)
}

private class AndroidStoragePlatform(private val context: Context) : StoragePlatform {
    override val cacheDir: File get() = context.cacheDir
    override val filesDir: File get() = context.filesDir
    override val sdkInt: Int get() = Build.VERSION.SDK_INT

    override fun fileUriString(file: File): String = Uri.fromFile(file).toString()

    override fun parseUriSchemeAndPath(uriString: String): Pair<String?, String?> {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null to null
        return uri.scheme to uri.path
    }

    override fun createSafDestination(
        treeUriString: String,
        mimeType: String,
        fileName: String,
    ): ExternalDestination? {
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return null
        val parent = DocumentFile.fromTreeUri(context, treeUri) ?: return null
        val targetDoc = parent.createFile(mimeType, fileName) ?: return null
        val docUri = targetDoc.uri
        return ExternalDestination(
            uriString = docUri.toString(),
            openOutputStream = { context.contentResolver.openOutputStream(docUri) },
            publish = { true },
            delete = {
                if (targetDoc.delete()) {
                    true
                } else {
                    runCatching {
                        DocumentsContract.deleteDocument(context.contentResolver, docUri)
                    }.getOrDefault(false)
                }
            },
        )
    }

    override fun createMediaStoreDestination(
        fileName: String,
        mimeType: String,
        relativeSubDir: String,
    ): ExternalDestination? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$relativeSubDir")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val itemUri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return null
        return ExternalDestination(
            uriString = itemUri.toString(),
            openOutputStream = { context.contentResolver.openOutputStream(itemUri) },
            publish = {
                val clearPending = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                context.contentResolver.update(itemUri, clearPending, null, null) > 0
            },
            delete = {
                context.contentResolver.delete(itemUri, null, null) > 0
            },
        )
    }

    @Suppress("DEPRECATION")
    override fun legacyDownloadsDir(): File = File(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
        "HordeSlop Studio",
    )

    override fun deleteContentUri(uriString: String): Boolean {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
        if (DocumentsContract.isDocumentUri(context, uri)) {
            val docDeleted = runCatching {
                DocumentsContract.deleteDocument(context.contentResolver, uri)
            }.getOrDefault(false)
            if (docDeleted) return true
            return runCatching {
                DocumentFile.fromSingleUri(context, uri)?.delete() == true
            }.getOrDefault(false)
        }
        return runCatching {
            context.contentResolver.delete(uri, null, null) > 0
        }.getOrDefault(false)
    }

    override fun syncExternalNoMedia(settings: AppSettings) {
        val enabled = settings.preventMediaIndexing
        runCatching {
            val treeUri = settings.safTreeUri?.let(Uri::parse) ?: return@runCatching
            val parent = DocumentFile.fromTreeUri(context, treeUri) ?: return@runCatching
            val existing = parent.findFile(".nomedia")
            if (enabled) {
                if (existing == null) {
                    parent.createFile("application/octet-stream", ".nomedia")
                }
            } else {
                existing?.delete()
            }
        }
        runCatching {
            val downloadsDir = legacyDownloadsDir()
            if (downloadsDir.exists() || enabled) {
                downloadsDir.mkdirs()
                val externalNoMedia = File(downloadsDir, ".nomedia")
                if (enabled) {
                    if (!externalNoMedia.exists() && downloadsDir.canWrite()) {
                        externalNoMedia.createNewFile()
                    }
                } else if (externalNoMedia.exists()) {
                    externalNoMedia.delete()
                }
            }
        }
    }
}

class WebpStorageManager internal constructor(
    private val platform: StoragePlatform,
    private val androidContext: Context?,
) {
    constructor(context: Context) : this(
        platform = AndroidStoragePlatform(context.applicationContext),
        androidContext = context.applicationContext,
    )

    suspend fun saveGeneratedWebp(
        rawBytes: ByteArray,
        generationId: String,
        requestId: String,
        prompt: String,
        negativePrompt: String,
        model: String,
        seed: String,
        steps: Int,
        cfg: Float,
        clipSkip: Int,
        sampler: String,
        scheduler: String,
        width: Int,
        height: Int,
        settings: AppSettings,
    ): StoredWebpResult = withContext(Dispatchers.IO) {
        require(rawBytes.isNotEmpty()) { "Cannot save empty image bytes" }
        platform.cacheDir.mkdirs()
        val safeGenPrefix = generationId.ifBlank { "img" }.replace(Regex("[^A-Za-z0-9_-]"), "")
            .ifBlank { "img" }
            .take(12)
        val tempWebp = File.createTempFile("hordeslop_$safeGenPrefix", ".webp", platform.cacheDir)
        try {
            val webpBytes = ensureWebpBytes(rawBytes)
            require(webpBytes.isNotEmpty()) { "Encoded WebP bytes are empty" }
            tempWebp.writeBytes(webpBytes)
            embedExifMetadata(
                file = tempWebp,
                generationId = generationId,
                requestId = requestId,
                prompt = prompt,
                negativePrompt = negativePrompt,
                model = model,
                seed = seed,
                steps = steps,
                cfg = cfg,
                clipSkip = clipSkip,
                sampler = sampler,
                scheduler = scheduler,
                width = width,
                height = height,
            )

            val fileName = "hordeslop_${safeGenPrefix}_${System.currentTimeMillis()}.webp"
            syncNoMediaFiles(settings)
            if (!settings.keepImagesInInternalStorage) {
                writeFileToExternalStorage(tempWebp, fileName, settings)?.let { externalResult ->
                    return@withContext externalResult
                }
            }

            // Internal app storage (when configured or if external storage fails/is unavailable)
            writeToInternalStorage(tempWebp, fileName)
        } finally {
            tempWebp.delete()
        }
    }

    suspend fun syncNoMediaFiles(settings: AppSettings) = withContext(Dispatchers.IO) {
        val enabled = settings.preventMediaIndexing
        runCatching {
            val internalDir = File(platform.filesDir, "images").apply { mkdirs() }
            val internalNoMedia = File(internalDir, ".nomedia")
            if (enabled) {
                if (!internalNoMedia.exists()) internalNoMedia.createNewFile()
            } else if (internalNoMedia.exists()) {
                internalNoMedia.delete()
            }
        }
        runCatching {
            platform.syncExternalNoMedia(settings)
        }
        Unit
    }

    fun isInternalImageUri(uriString: String): Boolean {
        val (scheme, path) = platform.parseUriSchemeAndPath(uriString)
        if (scheme != "file" || path.isNullOrBlank()) return false
        val internalDir = runCatching { File(platform.filesDir, "images").canonicalFile }.getOrNull()
            ?: return false
        val targetFile = runCatching { File(path).canonicalFile }.getOrNull()
            ?: return false
        val internalPrefix = internalDir.path.trimEnd(File.separatorChar) + File.separatorChar
        return targetFile.path.startsWith(internalPrefix)
    }

    /**
     * Copies an internally stored image to external storage and commits the Room location update
     * via [commitRoomUpdate] before deleting the internal source file. If either the external
     * write or [commitRoomUpdate] fails, the internal source is preserved and any newly created
     * external destination is cleaned up.
     */
    suspend fun moveInternalImageToExternal(
        uriString: String,
        settings: AppSettings,
        commitRoomUpdate: suspend (StoredWebpResult) -> Boolean,
    ): MoveExternalResult = withContext(Dispatchers.IO) {
        if (!isInternalImageUri(uriString)) {
            return@withContext MoveExternalResult.Failure("Image is not stored internally")
        }
        val (_, path) = platform.parseUriSchemeAndPath(uriString)
        val sourceFile = path?.let(::File)?.takeIf(::isReadableNonEmptyFile)
            ?: return@withContext MoveExternalResult.Failure("Internal source image is missing or unreadable")

        val externalResult = writeFileToExternalStorage(sourceFile, sourceFile.name, settings)
            ?: return@withContext MoveExternalResult.Failure("Failed to write image to external storage")

        val roomUpdated = try {
            commitRoomUpdate(externalResult)
        } catch (t: Throwable) {
            val cleanedUp = withContext(NonCancellable) {
                runCatching { deleteBackedFile(externalResult.uriString) }.getOrDefault(false)
            }
            if (t is CancellationException) throw t
            return@withContext MoveExternalResult.Failure(
                reason = t.message?.takeIf { it.isNotBlank() } ?: "Database update failed",
                destinationCleanedUp = cleanedUp,
            )
        }

        if (!roomUpdated) {
            val cleanedUp = withContext(NonCancellable) {
                runCatching { deleteBackedFile(externalResult.uriString) }.getOrDefault(false)
            }
            return@withContext MoveExternalResult.Failure(
                reason = "Image record no longer exists in database",
                destinationCleanedUp = cleanedUp,
            )
        }

        val sourceDeleted = runCatching { sourceFile.delete() }.getOrDefault(false)
        MoveExternalResult.Success(
            stored = externalResult,
            sourceDeleted = sourceDeleted,
        )
    }

    internal fun writeFileToExternalStorage(
        sourceFile: File,
        fileName: String,
        settings: AppSettings,
    ): StoredWebpResult? {
        if (!isReadableNonEmptyFile(sourceFile)) return null
        return when (settings.storageMode) {
            StorageMode.SAF -> writeToSaf(sourceFile, fileName, settings)
            StorageMode.DOWNLOADS -> writeToDownloads(sourceFile, fileName)
        }
    }

    private fun writeToSaf(
        sourceFile: File,
        fileName: String,
        settings: AppSettings,
    ): StoredWebpResult? {
        val treeUri = settings.safTreeUri?.takeIf { it.isNotBlank() } ?: return null
        return writeToDestination(
            sourceFile = sourceFile,
            destinationLabel = settings.safFolderLabel,
            createDestination = {
                platform.createSafDestination(
                    treeUriString = treeUri,
                    mimeType = "image/webp",
                    fileName = fileName,
                )
            },
        )
    }

    private fun writeToDownloads(sourceFile: File, fileName: String): StoredWebpResult? {
        if (platform.sdkInt >= Build.VERSION_CODES.Q) {
            return writeToDestination(
                sourceFile = sourceFile,
                destinationLabel = "Downloads/HordeSlop Studio",
                createDestination = {
                    platform.createMediaStoreDestination(
                        fileName = fileName,
                        mimeType = "image/webp",
                        relativeSubDir = "HordeSlop Studio",
                    )
                },
            )
        }

        val downloadsDir = platform.legacyDownloadsDir()
        val dirReady = runCatching {
            (downloadsDir.exists() || downloadsDir.mkdirs()) &&
                downloadsDir.isDirectory &&
                downloadsDir.canWrite()
        }.getOrDefault(false)
        if (!dirReady) return null

        val outFile = uniqueDestinationFile(downloadsDir, fileName)
        return writeToDestination(
            sourceFile = sourceFile,
            destinationLabel = "Downloads/HordeSlop Studio",
            createDestination = {
                ExternalDestination(
                    uriString = platform.fileUriString(outFile),
                    openOutputStream = { FileOutputStream(outFile) },
                    publish = { outFile.exists() && outFile.length() == sourceFile.length() },
                    delete = { !outFile.exists() || outFile.delete() },
                )
            },
        )
    }

    private fun writeToDestination(
        sourceFile: File,
        destinationLabel: String,
        createDestination: () -> ExternalDestination?,
    ): StoredWebpResult? {
        val dest = try {
            createDestination()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            null
        } ?: return null

        return try {
            val expectedSize = sourceFile.length()
            val out = dest.openOutputStream()
                ?: throw IOException("Unable to open output stream for ${dest.uriString}")
            var copiedBytes = 0L
            out.use { output ->
                sourceFile.inputStream().use { input ->
                    copiedBytes = input.copyTo(output)
                }
                output.flush()
            }
            if (copiedBytes != expectedSize) {
                throw IOException("Incomplete external copy: copied $copiedBytes of $expectedSize bytes")
            }
            if (!dest.publish()) {
                throw IOException("Failed to publish external destination ${dest.uriString}")
            }
            StoredWebpResult(
                uriString = dest.uriString,
                destinationLabel = destinationLabel,
            )
        } catch (t: Throwable) {
            runCatching { dest.delete() }
            if (t is CancellationException) throw t
            null
        }
    }

    private fun writeToInternalStorage(sourceFile: File, fileName: String): StoredWebpResult {
        val internalDir = File(platform.filesDir, "images")
        if (!internalDir.exists() && !internalDir.mkdirs()) {
            throw IOException("Unable to create internal images directory")
        }
        val internalFile = uniqueDestinationFile(internalDir, fileName)
        try {
            val expectedSize = sourceFile.length()
            var copiedBytes = 0L
            FileOutputStream(internalFile).use { output ->
                sourceFile.inputStream().use { input ->
                    copiedBytes = input.copyTo(output)
                }
                output.flush()
            }
            if (copiedBytes != expectedSize) {
                throw IOException("Incomplete internal copy: copied $copiedBytes of $expectedSize bytes")
            }
            return StoredWebpResult(
                uriString = platform.fileUriString(internalFile),
                destinationLabel = "App Storage/images",
            )
        } catch (t: Throwable) {
            runCatching { internalFile.delete() }
            throw t
        }
    }

    private fun uniqueDestinationFile(dir: File, fileName: String): File {
        val baseCandidate = File(dir, fileName)
        if (!baseCandidate.exists()) return baseCandidate
        val dotIndex = fileName.lastIndexOf('.')
        val baseName = if (dotIndex > 0) fileName.substring(0, dotIndex) else fileName
        val ext = if (dotIndex > 0) fileName.substring(dotIndex) else ""
        var suffix = 1
        while (true) {
            val candidate = File(dir, "$baseName ($suffix)$ext")
            if (!candidate.exists()) return candidate
            suffix++
        }
    }

    private fun isReadableNonEmptyFile(file: File): Boolean =
        file.exists() && file.isFile && file.canRead() && file.length() > 0L

    private fun ensureWebpBytes(rawBytes: ByteArray): ByteArray {
        val isWebpHeader = rawBytes.size >= 12 &&
            rawBytes[0] == 'R'.code.toByte() &&
            rawBytes[1] == 'I'.code.toByte() &&
            rawBytes[2] == 'F'.code.toByte() &&
            rawBytes[3] == 'F'.code.toByte() &&
            rawBytes[8] == 'W'.code.toByte() &&
            rawBytes[9] == 'E'.code.toByte() &&
            rawBytes[10] == 'B'.code.toByte() &&
            rawBytes[11] == 'P'.code.toByte()
        if (isWebpHeader) return rawBytes

        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            ?: return rawBytes
        return try {
            val out = ByteArrayOutputStream()
            @Suppress("DEPRECATION")
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSLESS
            } else {
                Bitmap.CompressFormat.WEBP
            }
            decoded.compress(format, 100, out)
            out.toByteArray()
        } finally {
            decoded.recycle()
        }
    }

    private fun embedExifMetadata(
        file: File,
        generationId: String,
        requestId: String,
        prompt: String,
        negativePrompt: String,
        model: String,
        seed: String,
        steps: Int,
        cfg: Float,
        clipSkip: Int,
        sampler: String,
        scheduler: String,
        width: Int,
        height: Int,
    ) {
        try {
            val commentJson: JsonObject = buildJsonObject {
                put("request_id", requestId)
                put("generation_id", generationId)
                put("prompt", prompt)
                put("negative_prompt", negativePrompt)
                put("model", model)
                put("seed", seed)
                put("steps", steps)
                put("cfg_scale", cfg)
                put("clip_skip", clipSkip)
                put("sampler", sampler)
                put("scheduler", scheduler)
                put("width", width)
                put("height", height)
            }
            val exif = ExifInterface(file.absolutePath)
            exif.setAttribute(ExifInterface.TAG_SOFTWARE, "HordeSlop Studio")
            exif.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, prompt)
            exif.setAttribute(ExifInterface.TAG_USER_COMMENT, commentJson.toString())
            exif.saveAttributes()
        } catch (_: Throwable) {
            // Non-fatal if ExifInterface cannot rewrite chunks on older WebP variants
        }
    }

    suspend fun deleteBackedFile(uriString: String): Boolean = withContext(Dispatchers.IO) {
        val (scheme, path) = platform.parseUriSchemeAndPath(uriString)
        when (scheme) {
            "file" -> path?.let { File(it).delete() } ?: false
            "content" -> platform.deleteContentUri(uriString)
            else -> false
        }
    }

    private fun requireAndroidContext(): Context =
        requireNotNull(androidContext) { "Android Context is required for UI/system actions" }

    fun copyText(label: String, text: String) {
        val context = requireAndroidContext()
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    suspend fun copyImageToClipboard(uriString: String) = withContext(Dispatchers.IO) {
        val context = requireAndroidContext()
        val contentUri = toShareableContentUri(context, uriString) ?: return@withContext
        withContext(Dispatchers.Main) {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newUri(context.contentResolver, "HordeSlop Studio Image", contentUri))
        }
    }

    suspend fun createShareIntent(uriString: String): Intent? = withContext(Dispatchers.IO) {
        val context = requireAndroidContext()
        val contentUri = toShareableContentUri(context, uriString) ?: return@withContext null
        Intent(Intent.ACTION_SEND).apply {
            type = "image/webp"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun createOpenInIntent(uriString: String): Intent? = withContext(Dispatchers.IO) {
        val context = requireAndroidContext()
        val contentUri = toShareableContentUri(context, uriString) ?: return@withContext null
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "image/webp")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun setAsWallpaper(uriString: String, whichFlags: Int): Boolean = withContext(Dispatchers.IO) {
        val context = requireAndroidContext()
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext false
        val bitmap = runCatching {
            when (uri.scheme) {
                "file" -> uri.path?.let(BitmapFactory::decodeFile)
                else -> context.contentResolver.openInputStream(uri)?.use(BitmapFactory::decodeStream)
            }
        }.getOrNull() ?: return@withContext false
        try {
            val wm = WallpaperManager.getInstance(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                wm.setBitmap(bitmap, null, true, whichFlags)
            } else {
                wm.setBitmap(bitmap)
            }
            true
        } catch (_: Throwable) {
            false
        } finally {
            bitmap.recycle()
        }
    }

    private fun toShareableContentUri(context: Context, uriString: String): Uri? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        if (uri.scheme == "content") return uri
        val sourceFile = uri.path?.let(::File)?.takeIf { it.exists() } ?: return null
        val shareDir = File(context.cacheDir, "shared_images").apply { mkdirs() }
        val shareFile = File(shareDir, sourceFile.name)
        FileOutputStream(shareFile).use { out ->
            sourceFile.inputStream().use { input ->
                input.copyTo(out)
            }
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareFile)
    }
}
