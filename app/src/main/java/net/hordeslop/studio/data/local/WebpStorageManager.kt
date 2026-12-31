package net.hordeslop.studio.data.local

import android.app.WallpaperManager
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Looper
import androidx.documentfile.provider.DocumentFile
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import net.hordeslop.studio.domain.HordeJson
import net.hordeslop.studio.domain.HordePromptFormat
import net.hordeslop.studio.domain.ImageFileConventions
import net.hordeslop.studio.domain.ImageFormatDetector
import net.hordeslop.studio.domain.IntentChooserHelper
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.io.File
import net.hordeslop.studio.domain.ImageMetadataStripper
import net.hordeslop.studio.domain.ImageMetadataTimestamp
import net.hordeslop.studio.domain.SavedImage
import net.hordeslop.studio.domain.StyleContractEngine

enum class ShareMetadataAction {
    AS_IS,
    INCLUDE_METADATA,
    STRIP_METADATA,
}

sealed interface CopyImageResult {
    data class Success(val contentUri: Uri, val mimeType: String) : CopyImageResult
    data class Failure(val message: String) : CopyImageResult
}

enum class OpenInAppFailureReason {
    MISSING_IMAGE_DATA,
    NO_COMPATIBLE_APP,
}

sealed interface OpenInAppResult {
    data class Ready(val chooserIntent: Intent, val mimeType: String) : OpenInAppResult
    data class Failure(val reason: OpenInAppFailureReason, val message: String) : OpenInAppResult
}

data class StoredWebpResult(
    val uriString: String,
    val destinationLabel: String,
)

class WebpStorageManager(
    private val context: Context,
    private val storageStateProvider: (File) -> String = { dir ->
        runCatching { Environment.getExternalStorageState(dir) }
            .getOrDefault(Environment.MEDIA_UNKNOWN)
    },
    private val externalFilesDirsProvider: () -> Array<File?> = {
        runCatching { context.getExternalFilesDirs(null) }.getOrDefault(emptyArray())
    },
) {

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
        requestJson: String = "",
        statusMetadataJson: String = "",
        styleId: String? = null,
        styleName: String? = null,
        rawPrompt: String? = null,
        rawNegativePrompt: String? = null,
        generatorName: String = "HordeSlop Studio",
        createdAtMillis: Long = System.currentTimeMillis(),
    ): StoredWebpResult = withContext(Dispatchers.IO) {
        val effectiveCreatedAtMillis = ImageMetadataTimestamp.normalizeEpochMillis(createdAtMillis)
            ?: System.currentTimeMillis()
        val tempWebp = File.createTempFile("${ImageFileConventions.SAVED_IMAGE_FILE_PREFIX}$generationId", ".webp", context.cacheDir)
        try {
            val webpBytes = ensureWebpBytes(rawBytes)
            if (settings.embedMetadataOnSave) {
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
                    requestJson = requestJson,
                    statusMetadataJson = statusMetadataJson,
                    styleId = styleId,
                    styleName = styleName,
                    rawPrompt = rawPrompt,
                    rawNegativePrompt = rawNegativePrompt,
                    generatorName = generatorName,
                    createdAtMillis = effectiveCreatedAtMillis,
                )
            } else {
                tempWebp.writeBytes(ImageMetadataStripper.stripMetadata(webpBytes))
            }

            val fileName = "${ImageFileConventions.SAVED_IMAGE_FILE_PREFIX}${generationId.take(12)}_${effectiveCreatedAtMillis}.webp"
            syncNoMediaFiles(settings)
            if (!settings.keepImagesInInternalStorage) {
                writeFileToExternalStorage(tempWebp, fileName, settings)?.let { externalResult ->
                    return@withContext externalResult
                }
            } else if (!settings.appStorageVolumePath.isNullOrBlank()) {
                writeToRemovableAppStorage(tempWebp, fileName, settings)?.let { removableResult ->
                    return@withContext removableResult
                }
            }

            // Private internal app storage (when configured or if external/removable storage unavailable)
            val internalDir = File(context.filesDir, ImageFileConventions.INTERNAL_IMAGES_DIR_NAME).apply { mkdirs() }
            val internalFile = File(internalDir, fileName)
            MediaFileHelper.copyFileVerified(tempWebp, internalFile)
            StoredWebpResult(
                uriString = Uri.fromFile(internalFile).toString(),
                destinationLabel = AppStorageVolumes.INTERNAL_DESTINATION_LABEL,
            )
        } finally {
            tempWebp.delete()
        }
    }

    suspend fun syncNoMediaFiles(settings: AppSettings) = withContext(Dispatchers.IO) {
        val enabled = settings.preventMediaIndexing
        runCatching {
            val internalDir = File(context.filesDir, ImageFileConventions.INTERNAL_IMAGES_DIR_NAME).apply { mkdirs() }
            syncDirectoryNoMedia(internalDir, enabled)
        }
        val configuredRemovablePath = settings.appStorageVolumePath?.trim()?.takeIf { it.isNotEmpty() }
        val externalRoots = buildList {
            externalFilesDirsProvider().forEach { dir ->
                if (dir != null) add(dir)
            }
            configuredRemovablePath?.let { add(File(it)) }
        }.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
        externalRoots.forEach { volumeRoot ->
            runCatching {
                if (storageStateProvider(volumeRoot) != Environment.MEDIA_MOUNTED) return@runCatching
                val imagesDir = File(volumeRoot, ImageFileConventions.INTERNAL_IMAGES_DIR_NAME)
                val isSelectedVolume = settings.keepImagesInInternalStorage &&
                    configuredRemovablePath != null &&
                    runCatching { volumeRoot.canonicalPath == File(configuredRemovablePath).canonicalPath }
                        .getOrDefault(volumeRoot.absolutePath == configuredRemovablePath)
                if (imagesDir.exists() || (enabled && isSelectedVolume && imagesDir.mkdirs())) {
                    if (imagesDir.isDirectory) {
                        syncDirectoryNoMedia(imagesDir, enabled)
                    }
                }
            }
        }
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
            val downloadsDir = MediaFileHelper.legacyDownloadsDirectory(MediaFileHelper.DEFAULT_APP_DOWNLOADS_SUBDIR)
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
        Unit
    }

    private fun syncDirectoryNoMedia(dir: File, enabled: Boolean) {
        val noMedia = File(dir, ".nomedia")
        if (enabled) {
            if (!noMedia.exists() && dir.canWrite()) {
                noMedia.createNewFile()
            }
        } else if (noMedia.exists()) {
            noMedia.delete()
        }
    }

    private fun appStorageImageDirectories(): List<File> {
        val dirs = mutableListOf(File(context.filesDir, ImageFileConventions.INTERNAL_IMAGES_DIR_NAME))
        externalFilesDirsProvider().forEach { externalRoot ->
            if (externalRoot != null) {
                dirs += File(externalRoot, ImageFileConventions.INTERNAL_IMAGES_DIR_NAME)
            }
        }
        return dirs.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
    }

    fun isInternalImageUri(uriString: String): Boolean {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
        if (uri.scheme != "file") return false
        val rawPath = uri.path ?: return false
        val filePath = runCatching { File(rawPath).canonicalPath }.getOrDefault(File(rawPath).absolutePath)
        return appStorageImageDirectories().any { dir ->
            val dirPath = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
            filePath == dirPath || filePath.startsWith(dirPath.trimEnd(File.separatorChar) + File.separatorChar)
        }
    }

    private fun writeToRemovableAppStorage(
        sourceFile: File,
        fileName: String,
        settings: AppSettings,
    ): StoredWebpResult? {
        val volumePath = settings.appStorageVolumePath?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val volumeRoot = File(volumePath)
        if (storageStateProvider(volumeRoot) != Environment.MEDIA_MOUNTED) {
            return null
        }
        val imagesDir = File(volumeRoot, ImageFileConventions.INTERNAL_IMAGES_DIR_NAME)
        if (!imagesDir.exists() && !imagesDir.mkdirs()) {
            return null
        }
        if (!imagesDir.isDirectory || !imagesDir.canWrite()) {
            return null
        }
        val targetFile = File(imagesDir, fileName)
        return try {
            MediaFileHelper.copyFileVerified(sourceFile, targetFile)
            StoredWebpResult(
                uriString = Uri.fromFile(targetFile).toString(),
                destinationLabel = AppStorageVolumes.destinationLabelForVolume(settings.appStorageVolumeLabel),
            )
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            if (targetFile.isFile) {
                runCatching { targetFile.delete() }
            }
            null
        }
    }

    suspend fun copyInternalImageToExternal(
        uriString: String,
        settings: AppSettings,
    ): StoredWebpResult? = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext null
        if (uri.scheme != null && uri.scheme != "file") return@withContext null
        val sourceFile = uri.path?.let(::File)?.takeIf { it.exists() && it.isFile } ?: return@withContext null
        writeFileToExternalStorage(sourceFile, sourceFile.name, settings)
    }

    suspend fun moveInternalImageToExternal(
        uriString: String,
        settings: AppSettings,
        persistNewLocation: suspend (StoredWebpResult) -> Boolean,
    ): StoredWebpResult? {
        val externalResult = copyInternalImageToExternal(uriString, settings) ?: return null
        val persisted = try {
            persistNewLocation(externalResult)
        } catch (t: Throwable) {
            withContext(NonCancellable) {
                runCatching { deleteBackedFile(externalResult.uriString) }
            }
            if (t is CancellationException) throw t
            return null
        }
        if (!persisted) {
            withContext(NonCancellable) {
                runCatching { deleteBackedFile(externalResult.uriString) }
            }
            return null
        }
        deleteBackedFile(uriString)
        return externalResult
    }

    private fun writeFileToExternalStorage(
        sourceFile: File,
        fileName: String,
        settings: AppSettings,
    ): StoredWebpResult? {
        val treeUri = settings.safTreeUri?.let(Uri::parse)
        if (settings.storageMode.name == "SAF" && treeUri != null) {
            writeToSaf(sourceFile, fileName, treeUri, settings.safFolderLabel)?.let { return it }
        }

        return writeToDownloads(sourceFile, fileName)
    }

    private fun writeToSaf(
        sourceFile: File,
        fileName: String,
        treeUri: Uri,
        destinationLabel: String,
    ): StoredWebpResult? {
        val parent = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull() ?: return null
        val targetDoc = runCatching { parent.createFile("image/webp", fileName) }.getOrNull() ?: return null
        val copied = MediaFileHelper.copyFileToContentUri(context, sourceFile, targetDoc.uri) {
            val deleted = runCatching { targetDoc.delete() }.getOrDefault(false)
            if (!deleted) {
                runCatching { context.contentResolver.delete(targetDoc.uri, null, null) }
            }
        }
        return if (copied) {
            StoredWebpResult(
                uriString = targetDoc.uri.toString(),
                destinationLabel = destinationLabel,
            )
        } else {
            null
        }
    }

    private fun writeToDownloads(
        sourceFile: File,
        fileName: String,
    ): StoredWebpResult? {
        val saved = try {
            MediaFileHelper.saveFileToDownloads(
                context = context,
                sourceFile = sourceFile,
                rawFilename = fileName,
                mimeType = "image/webp",
                relativeSubdir = MediaFileHelper.DEFAULT_APP_DOWNLOADS_SUBDIR,
                fallbackPrefix = "hordeslop",
                defaultExtension = "webp",
                notifyMediaScannerOnLegacy = false,
            )
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            null
        } ?: return null
        return StoredWebpResult(
            uriString = saved.uri.toString(),
            destinationLabel = saved.destinationLabel,
        )
    }

    private fun ensureWebpBytes(rawBytes: ByteArray): ByteArray {
        if (ImageFormatDetector.isWebp(rawBytes)) return rawBytes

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
        requestJson: String = "",
        statusMetadataJson: String = "",
        styleId: String? = null,
        styleName: String? = null,
        rawPrompt: String? = null,
        rawNegativePrompt: String? = null,
        generatorName: String = "HordeSlop Studio",
        createdAtMillis: Long? = null,
    ) {
        try {
            val commentJson = buildEmbeddedMetadataJson(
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
                requestJson = requestJson,
                statusMetadataJson = statusMetadataJson,
                styleId = styleId,
                styleName = styleName,
                rawPrompt = rawPrompt,
                rawNegativePrompt = rawNegativePrompt,
                generatorName = generatorName,
                createdAtMillis = createdAtMillis,
            )
            val serializedComment = escapeNonAsciiForJson(commentJson.toString())
            val exif = ExifInterface(file.absolutePath)
            exif.setAttribute(ExifInterface.TAG_SOFTWARE, generatorName)
            exif.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, prompt)
            exif.setAttribute(ExifInterface.TAG_USER_COMMENT, serializedComment)
            val exifTimestamp = ImageMetadataTimestamp.normalizeEpochMillis(createdAtMillis)
                ?: ImageMetadataTimestamp.parseFromJsonElement(commentJson[ImageMetadataTimestamp.JSON_KEY_CREATED_AT_MILLIS])
            exifTimestamp?.let(ImageMetadataTimestamp::formatExifDateTime)?.let { formatted ->
                exif.setAttribute(ExifInterface.TAG_DATETIME, formatted)
            }
            exif.saveAttributes()
        } catch (_: Throwable) {
            // Non-fatal if ExifInterface cannot rewrite chunks on older WebP variants
        }
    }

    suspend fun deleteBackedFile(uriString: String): Boolean = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext false
        when (uri.scheme) {
            "file" -> uri.path?.let { File(it).delete() } ?: false
            "content" -> runCatching { context.contentResolver.delete(uri, null, null) > 0 }.getOrDefault(false)
            else -> false
        }
    }

    fun copyText(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    suspend fun copyImageToClipboard(uriString: String): CopyImageResult {
        val prepared = withContext(Dispatchers.IO) {
            prepareShareableContent(uriString)
        } ?: return CopyImageResult.Failure("Image file is missing or unavailable.")

        val (contentUri, mimeType) = prepared
        val clip = ClipData(
            ClipDescription("HordeSlop Studio Image", arrayOf(mimeType)),
            ClipData.Item(contentUri),
        )

        return runCatching {
            val applyClip = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(clip)
            }
            if (Looper.myLooper() == Looper.getMainLooper()) {
                applyClip()
            } else {
                withContext(Dispatchers.Main.immediate) {
                    applyClip()
                }
            }
            CopyImageResult.Success(contentUri = contentUri, mimeType = mimeType)
        }.getOrElse { err ->
            if (err is CancellationException) throw err
            CopyImageResult.Failure(err.message ?: "Unable to copy image to clipboard.")
        }
    }

    suspend fun hasEmbeddedMetadata(uriString: String): Boolean = withContext(Dispatchers.IO) {
        val bytes = readBytesForUri(uriString) ?: return@withContext false
        ImageMetadataStripper.hasEmbeddedMetadata(bytes)
    }

    suspend fun createShareIntent(uriString: String): Intent? = withContext(Dispatchers.IO) {
        val (contentUri, mimeType) = prepareShareableContent(uriString) ?: return@withContext null
        buildShareIntentForUri(contentUri, mimeType)
    }

    suspend fun createShareIntent(
        image: SavedImage,
        action: ShareMetadataAction,
    ): Intent? = withContext(Dispatchers.IO) {
        if (action == ShareMetadataAction.AS_IS) {
            val (contentUri, mimeType) = prepareShareableContent(image.fileUri) ?: return@withContext null
            return@withContext buildShareIntentForUri(contentUri, mimeType)
        }

        val bytes = readBytesForUri(image.fileUri)?.takeIf { it.isNotEmpty() } ?: return@withContext null
        val detectedMime = detectImageMimeType(image.fileUri, bytes)
        val ext = MediaFileHelper.extensionForMimeType(detectedMime)
        val currentlyHasMetadata = ImageMetadataStripper.hasEmbeddedMetadata(bytes)

        val (contentUri, mimeType) = when (action) {
            ShareMetadataAction.AS_IS -> prepareShareableContent(image.fileUri)
            ShareMetadataAction.STRIP_METADATA -> {
                if (!currentlyHasMetadata) {
                    prepareShareableContent(image.fileUri)
                } else {
                    val strippedBytes = ImageMetadataStripper.stripMetadata(bytes)
                    val uri = MediaFileHelper.writeTempShareUri(
                        context = context,
                        bytes = strippedBytes,
                        rawFilename = MediaFileHelper.buildShareTempFileName(image.generationId, "clean", ext),
                        defaultExtension = ext,
                    )
                    uri to detectedMime
                }
            }
            ShareMetadataAction.INCLUDE_METADATA -> {
                if (currentlyHasMetadata) {
                    prepareShareableContent(image.fileUri)
                } else {
                    val shareFile = MediaFileHelper.createTempShareFile(
                        context = context,
                        rawFilename = MediaFileHelper.buildShareTempFileName(image.generationId, "meta", "webp"),
                        defaultExtension = "webp",
                    )
                    MediaFileHelper.writeBytesVerified(shareFile, ensureWebpBytes(bytes))
                    embedExifMetadata(
                        file = shareFile,
                        generationId = image.generationId,
                        requestId = image.requestId,
                        prompt = image.prompt,
                        negativePrompt = image.negativePrompt,
                        model = image.model,
                        seed = image.seed,
                        steps = image.steps,
                        cfg = image.cfg,
                        clipSkip = image.clipSkip,
                        sampler = image.sampler,
                        scheduler = image.scheduler,
                        width = image.width,
                        height = image.height,
                        requestJson = image.requestJson,
                        statusMetadataJson = image.statusMetadataJson,
                        styleId = image.styleId,
                        styleName = image.styleName,
                        rawPrompt = image.rawPrompt,
                        rawNegativePrompt = image.rawNegativePrompt,
                        generatorName = "HordeSlop Studio",
                        createdAtMillis = image.createdAtMillis,
                    )
                    MediaFileHelper.getShareUriForFile(context, shareFile) to "image/webp"
                }
            }
        } ?: return@withContext null

        buildShareIntentForUri(contentUri, mimeType)
    }

    private fun buildShareIntentForUri(
        contentUri: Uri,
        mimeType: String = "image/webp",
    ): Intent =
        Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, contentUri)
            clipData = ClipData.newUri(context.contentResolver, "HordeSlop Studio Image", contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

    suspend fun createOpenInIntent(uriString: String): Intent? = withContext(Dispatchers.IO) {
        val (contentUri, mimeType) = prepareShareableContent(uriString) ?: return@withContext null
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun prepareOpenInExternalApp(uriString: String): OpenInAppResult {
        val prepared = withContext(Dispatchers.IO) {
            prepareShareableContent(uriString)
        } ?: return OpenInAppResult.Failure(
            reason = OpenInAppFailureReason.MISSING_IMAGE_DATA,
            message = "Image file is missing or unavailable.",
        )

        val (contentUri, mimeType) = prepared
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = IntentChooserHelper.buildExternalChooser(
            context = context,
            targetIntent = viewIntent,
            title = "Open in...",
            extraChooserFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION,
        ) ?: return OpenInAppResult.Failure(
            reason = OpenInAppFailureReason.NO_COMPATIBLE_APP,
            message = "No compatible external app found to open this image.",
        )
        return OpenInAppResult.Ready(chooserIntent = chooser, mimeType = mimeType)
    }

    suspend fun setAsWallpaper(uriString: String, whichFlags: Int): Boolean = withContext(Dispatchers.IO) {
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

    private fun readBytesForUri(uriString: String): ByteArray? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        return runCatching {
            when (uri.scheme) {
                "file", null -> uri.path?.let(::File)?.takeIf { it.exists() && it.isFile }?.readBytes()
                else -> context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }
        }.getOrNull()
    }

    internal fun detectImageMimeType(uriString: String? = null, bytes: ByteArray? = null): String {
        ImageFormatDetector.detectFromBytes(bytes)?.let { return it.mimeType }

        if (!uriString.isNullOrBlank()) {
            val uri = runCatching { Uri.parse(uriString) }.getOrNull()
            if (uri?.scheme == "content") {
                val resolved = runCatching { context.contentResolver.getType(uri) }.getOrNull()
                if (!resolved.isNullOrBlank() && resolved.startsWith("image/") && resolved != "image/*") {
                    return resolved
                }
            }
            val candidatePath = uri?.lastPathSegment ?: uri?.path ?: uriString
            ImageFormatDetector.detectFromPathOrName(candidatePath)?.let { return it.mimeType }
        }

        return "image/webp"
    }

    private fun prepareShareableContent(uriString: String): Pair<Uri, String>? {
        val trimmed = uriString.trim()
        if (trimmed.isEmpty()) return null
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
        val fileProviderAuthority = MediaFileHelper.fileProviderAuthority(context)

        if (uri.scheme == "content") {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
            val mimeType = detectImageMimeType(trimmed, bytes)
            if (uri.authority == fileProviderAuthority) {
                return uri to mimeType
            }
            val ext = MediaFileHelper.extensionForMimeType(mimeType)
            val shareUri = MediaFileHelper.writeTempShareUri(
                context = context,
                bytes = bytes,
                rawFilename = MediaFileHelper.buildShareTempFileName("content", "raw", ext),
                defaultExtension = ext,
            )
            return shareUri to mimeType
        }

        if (uri.scheme != null && uri.scheme != "file") return null
        val sourceFile = uri.path?.let(::File)?.takeIf { it.exists() && it.isFile && it.length() > 0L }
            ?: return null
        val header = runCatching {
            sourceFile.inputStream().use { input ->
                val buf = ByteArray(32)
                val read = input.read(buf)
                if (read > 0) buf.copyOf(read) else ByteArray(0)
            }
        }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null

        val mimeType = detectImageMimeType(trimmed, header)
        val expectedExt = MediaFileHelper.extensionForMimeType(mimeType)
        val fileName = if (sourceFile.name.endsWith(".$expectedExt", ignoreCase = true)) {
            sourceFile.name
        } else {
            "${sourceFile.nameWithoutExtension.ifBlank { "hordeslop_share" }}.$expectedExt"
        }
        val shareUri = runCatching {
            MediaFileHelper.copyFileToTempShareUri(
                context = context,
                sourceFile = sourceFile,
                rawFilename = fileName,
                defaultExtension = expectedExt,
            )
        }.getOrNull() ?: return null
        return shareUri to mimeType
    }

    private fun toShareableContentUri(uriString: String): Uri? =
        prepareShareableContent(uriString)?.first

    companion object {
        private val parserJson = HordeJson.lenient

        internal fun escapeNonAsciiForJson(jsonText: String): String {
            var hasNonAscii = false
            for (ch in jsonText) {
                if (ch.code > 0x7F) {
                    hasNonAscii = true
                    break
                }
            }
            if (!hasNonAscii) return jsonText
            return buildString(jsonText.length + 32) {
                for (ch in jsonText) {
                    if (ch.code <= 0x7F) {
                        append(ch)
                    } else {
                        append(String.format("\\u%04x", ch.code))
                    }
                }
            }
        }

        internal fun buildEmbeddedMetadataJson(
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
            requestJson: String = "",
            statusMetadataJson: String = "",
            styleId: String? = null,
            styleName: String? = null,
            rawPrompt: String? = null,
            rawNegativePrompt: String? = null,
            generatorName: String = "HordeSlop Studio",
            createdAtMillis: Long? = null,
        ): JsonObject {
            val validCreatedAtMillis = ImageMetadataTimestamp.normalizeEpochMillis(createdAtMillis)
            val hasStyleProvenance = !styleId.isNullOrBlank() ||
                !styleName.isNullOrBlank() ||
                !rawPrompt.isNullOrBlank() ||
                !rawNegativePrompt.isNullOrBlank()
            val studioStyleObj = if (hasStyleProvenance) {
                buildJsonObject {
                    if (!styleId.isNullOrBlank()) put("id", styleId)
                    if (!styleName.isNullOrBlank()) put("name", styleName)
                    if (!rawPrompt.isNullOrBlank()) put("raw_prompt", rawPrompt)
                    if (rawNegativePrompt != null) put("raw_negative_prompt", rawNegativePrompt)
                }.takeIf { it.isNotEmpty() }
            } else {
                null
            }
            val parsedRequest = requestJson.trim().takeIf { it.startsWith("{") }?.let { raw ->
                runCatching { parserJson.parseToJsonElement(raw) as? JsonObject }.getOrNull()
            }
            val parsedStatus = statusMetadataJson.trim().takeIf { it.startsWith("{") }?.let { raw ->
                runCatching { parserJson.parseToJsonElement(raw) as? JsonObject }.getOrNull()
            }?.let { statusObj ->
                buildJsonObject {
                    statusObj.forEach { (k, v) ->
                        if (k != "img") put(k, v)
                    }
                }.takeIf { it.isNotEmpty() }
            }

            if (parsedRequest != null) {
                val normalizedRequest = StyleContractEngine.stripInvalidNegativePromptField(parsedRequest)
                val existingParams = normalizedRequest["params"] as? JsonObject
                val mergedParams = buildJsonObject {
                    existingParams?.forEach { (k, v) -> put(k, v) }
                    val existingSeed = existingParams?.get("seed")?.let { elem ->
                        runCatching { elem.jsonPrimitive.contentOrNull }.getOrNull()
                    }
                    if (existingSeed.isNullOrBlank() && seed.isNotBlank()) {
                        put("seed", seed)
                    }
                }
                val existingCreatedAt = ImageMetadataTimestamp.parseFromJsonElement(
                    normalizedRequest[ImageMetadataTimestamp.JSON_KEY_CREATED_AT_MILLIS],
                )
                return buildJsonObject {
                    normalizedRequest.forEach { (k, v) ->
                        if (k != "params" &&
                            !(k == ImageMetadataTimestamp.JSON_KEY_CREATED_AT_MILLIS && existingCreatedAt == null)
                        ) {
                            put(k, v)
                        }
                    }
                    if (!normalizedRequest.containsKey("generator")) {
                        put("generator", generatorName.ifBlank { "HordeSlop Studio" })
                    }
                    if (requestId.isNotBlank() && !normalizedRequest.containsKey(ImageFileConventions.METADATA_KEY_REQUEST_ID)) {
                        put(ImageFileConventions.METADATA_KEY_REQUEST_ID, requestId)
                    }
                    if (generationId.isNotBlank() && !normalizedRequest.containsKey(ImageFileConventions.METADATA_KEY_GENERATION_ID)) {
                        put(ImageFileConventions.METADATA_KEY_GENERATION_ID, generationId)
                    }
                    if (existingCreatedAt == null && validCreatedAtMillis != null) {
                        put(ImageMetadataTimestamp.JSON_KEY_CREATED_AT_MILLIS, validCreatedAtMillis)
                    }
                    if (model.isNotBlank() && !normalizedRequest.containsKey("model")) {
                        put("model", model)
                    }
                    val existingModels = normalizedRequest["models"] as? JsonArray
                    if ((existingModels == null || existingModels.isEmpty()) && model.isNotBlank()) {
                        put("models", JsonArray(listOf(JsonPrimitive(model))))
                    }
                    put("params", mergedParams)
                    if (studioStyleObj != null && !normalizedRequest.containsKey("studio_style")) {
                        put("studio_style", studioStyleObj)
                    }
                    if (parsedStatus != null && !normalizedRequest.containsKey("generation_response")) {
                        put("generation_response", parsedStatus)
                    }
                }
            }

            val combinedPrompt = HordePromptFormat.joinCombinedPrompt(prompt, negativePrompt)
            return buildJsonObject {
                put("generator", generatorName.ifBlank { "HordeSlop Studio" })
                if (requestId.isNotBlank()) put(ImageFileConventions.METADATA_KEY_REQUEST_ID, requestId)
                if (generationId.isNotBlank()) put(ImageFileConventions.METADATA_KEY_GENERATION_ID, generationId)
                if (validCreatedAtMillis != null) {
                    put(ImageMetadataTimestamp.JSON_KEY_CREATED_AT_MILLIS, validCreatedAtMillis)
                }
                put("prompt", combinedPrompt)
                if (model.isNotBlank()) {
                    put("models", JsonArray(listOf(JsonPrimitive(model))))
                    put("model", model)
                }
                put(
                    "params",
                    buildJsonObject {
                        put("steps", steps)
                        put("cfg_scale", cfg)
                        put("clip_skip", clipSkip)
                        put("sampler_name", sampler)
                        put("scheduler", scheduler)
                        put("width", width)
                        put("height", height)
                        if (seed.isNotBlank()) put("seed", seed)
                    },
                )
                if (studioStyleObj != null) {
                    put("studio_style", studioStyleObj)
                }
                if (requestJson.isNotBlank()) {
                    put("raw_request_metadata", requestJson)
                }
                if (parsedStatus != null) {
                    put("generation_response", parsedStatus)
                }
            }
        }
    }
}
