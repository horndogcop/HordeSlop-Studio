package net.hordeslop.studio.data.local

import android.app.WallpaperManager
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Looper
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import net.hordeslop.studio.domain.ImageMetadataStripper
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

class WebpStorageManager(private val context: Context) {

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
    ): StoredWebpResult = withContext(Dispatchers.IO) {
        val tempWebp = File.createTempFile("hordeslop_$generationId", ".webp", context.cacheDir)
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
                )
            } else {
                tempWebp.writeBytes(ImageMetadataStripper.stripMetadata(webpBytes))
            }

            val fileName = "hordeslop_${generationId.take(12)}_${System.currentTimeMillis()}.webp"
            syncNoMediaFiles(settings)
            if (!settings.keepImagesInInternalStorage) {
                writeFileToExternalStorage(tempWebp, fileName, settings)?.let { externalResult ->
                    return@withContext externalResult
                }
            }

            // Internal app storage (when configured or if external storage unavailable)
            val internalDir = File(context.filesDir, "images").apply { mkdirs() }
            val internalFile = File(internalDir, fileName)
            try {
                tempWebp.inputStream().use { input ->
                    FileOutputStream(internalFile).use { output ->
                        val bytesCopied = input.copyTo(output)
                        if (tempWebp.length() > 0L && bytesCopied <= 0L) {
                            throw IOException("Copied 0 bytes to ${internalFile.absolutePath}")
                        }
                        output.flush()
                    }
                }
            } catch (t: Throwable) {
                runCatching { internalFile.delete() }
                throw t
            }
            StoredWebpResult(
                uriString = Uri.fromFile(internalFile).toString(),
                destinationLabel = "App Storage/images",
            )
        } finally {
            tempWebp.delete()
        }
    }

    suspend fun syncNoMediaFiles(settings: AppSettings) = withContext(Dispatchers.IO) {
        val enabled = settings.preventMediaIndexing
        runCatching {
            val internalDir = File(context.filesDir, "images").apply { mkdirs() }
            val internalNoMedia = File(internalDir, ".nomedia")
            if (enabled) {
                if (!internalNoMedia.exists()) internalNoMedia.createNewFile()
            } else if (internalNoMedia.exists()) {
                internalNoMedia.delete()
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
            @Suppress("DEPRECATION")
            val downloadsDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "HordeSlop Studio",
            )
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

    fun isInternalImageUri(uriString: String): Boolean {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
        if (uri.scheme != "file") return false
        val internalDir = File(context.filesDir, "images").absolutePath
        return uri.path?.startsWith(internalDir) == true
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

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            writeToMediaStoreDownloads(sourceFile, fileName)?.let { return it }
        } else {
            writeToLegacyDownloads(sourceFile, fileName)?.let { return it }
        }
        return null
    }

    private fun writeToSaf(
        sourceFile: File,
        fileName: String,
        treeUri: Uri,
        destinationLabel: String,
    ): StoredWebpResult? {
        val parent = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull() ?: return null
        val targetDoc = runCatching { parent.createFile("image/webp", fileName) }.getOrNull() ?: return null
        val copied = copyFileToContentUri(sourceFile, targetDoc.uri) {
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

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun writeToMediaStoreDownloads(
        sourceFile: File,
        fileName: String,
    ): StoredWebpResult? {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, "image/webp")
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/HordeSlop Studio")
        }
        val itemUri = runCatching {
            context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        }.getOrNull() ?: return null
        val copied = copyFileToContentUri(sourceFile, itemUri) {
            runCatching { context.contentResolver.delete(itemUri, null, null) }
        }
        return if (copied) {
            StoredWebpResult(
                uriString = itemUri.toString(),
                destinationLabel = "Downloads/HordeSlop Studio",
            )
        } else {
            null
        }
    }

    private fun writeToLegacyDownloads(
        sourceFile: File,
        fileName: String,
    ): StoredWebpResult? {
        @Suppress("DEPRECATION")
        val downloadsDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "HordeSlop Studio",
        )
        downloadsDir.mkdirs()
        if (!downloadsDir.canWrite()) return null
        val outFile = File(downloadsDir, fileName)
        val copied = try {
            sourceFile.inputStream().use { input ->
                FileOutputStream(outFile).use { output ->
                    val bytesCopied = input.copyTo(output)
                    if (sourceFile.length() > 0L && bytesCopied <= 0L) {
                        throw IOException("Copied 0 bytes to ${outFile.absolutePath}")
                    }
                    output.flush()
                }
            }
            true
        } catch (t: Throwable) {
            runCatching { outFile.delete() }
            if (t is CancellationException) throw t
            false
        }
        return if (copied) {
            StoredWebpResult(
                uriString = Uri.fromFile(outFile).toString(),
                destinationLabel = "Downloads/HordeSlop Studio",
            )
        } else {
            null
        }
    }

    private fun copyFileToContentUri(
        sourceFile: File,
        destinationUri: Uri,
        cleanupDestination: () -> Unit,
    ): Boolean {
        return try {
            val out = context.contentResolver.openOutputStream(destinationUri)
                ?: throw IOException("ContentResolver returned null output stream for $destinationUri")
            out.use { output ->
                sourceFile.inputStream().use { input ->
                    val bytesCopied = input.copyTo(output)
                    if (sourceFile.length() > 0L && bytesCopied <= 0L) {
                        throw IOException("Copied 0 bytes for ${sourceFile.name}")
                    }
                }
                output.flush()
            }
            true
        } catch (t: Throwable) {
            cleanupDestination()
            if (t is CancellationException) throw t
            false
        }
    }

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
        requestJson: String = "",
        statusMetadataJson: String = "",
        styleId: String? = null,
        styleName: String? = null,
        rawPrompt: String? = null,
        rawNegativePrompt: String? = null,
        generatorName: String = "HordeSlop Studio",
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
            )
            val serializedComment = escapeNonAsciiForJson(commentJson.toString())
            val exif = ExifInterface(file.absolutePath)
            exif.setAttribute(ExifInterface.TAG_SOFTWARE, generatorName)
            exif.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, prompt)
            exif.setAttribute(ExifInterface.TAG_USER_COMMENT, serializedComment)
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
        val ext = extensionForMimeType(detectedMime)
        val currentlyHasMetadata = ImageMetadataStripper.hasEmbeddedMetadata(bytes)

        val (contentUri, mimeType) = when (action) {
            ShareMetadataAction.AS_IS -> prepareShareableContent(image.fileUri)
            ShareMetadataAction.STRIP_METADATA -> {
                if (!currentlyHasMetadata) {
                    prepareShareableContent(image.fileUri)
                } else {
                    val strippedBytes = ImageMetadataStripper.stripMetadata(bytes)
                    val uri = writeTempShareFile(
                        fileName = shareTempFileName(image.generationId, "clean", ext),
                        bytes = strippedBytes,
                    )
                    uri to detectedMime
                }
            }
            ShareMetadataAction.INCLUDE_METADATA -> {
                if (currentlyHasMetadata) {
                    prepareShareableContent(image.fileUri)
                } else {
                    val shareFile = createTempShareFile(shareTempFileName(image.generationId, "meta", "webp"))
                    shareFile.writeBytes(ensureWebpBytes(bytes))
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
                    )
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareFile) to "image/webp"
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

        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PackageManager.MATCH_ALL.toLong()
        } else {
            PackageManager.MATCH_DEFAULT_ONLY.toLong()
        }
        val resolveList = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(viewIntent, PackageManager.ResolveInfoFlags.of(flags))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(viewIntent, flags.toInt())
            }
        }.getOrDefault(emptyList())

        val externalHandlers = resolveList.filter { it.activityInfo?.packageName != context.packageName }
        if (externalHandlers.isEmpty()) {
            return OpenInAppResult.Failure(
                reason = OpenInAppFailureReason.NO_COMPATIBLE_APP,
                message = "No compatible external app found to open this image.",
            )
        }

        val ownComponents = resolveList
            .filter { it.activityInfo?.packageName == context.packageName }
            .map { ComponentName(it.activityInfo.packageName, it.activityInfo.name) }
            .toTypedArray()

        val chooser = Intent.createChooser(viewIntent, "Open in...").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && ownComponents.isNotEmpty()) {
                putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, ownComponents)
            }
        }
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
        if (bytes != null) {
            if (bytes.size >= 12 &&
                bytes[0] == 'R'.code.toByte() &&
                bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() &&
                bytes[3] == 'F'.code.toByte() &&
                bytes[8] == 'W'.code.toByte() &&
                bytes[9] == 'E'.code.toByte() &&
                bytes[10] == 'B'.code.toByte() &&
                bytes[11] == 'P'.code.toByte()
            ) {
                return "image/webp"
            }
            if (bytes.size >= 8 &&
                bytes[0] == 0x89.toByte() &&
                bytes[1] == 'P'.code.toByte() &&
                bytes[2] == 'N'.code.toByte() &&
                bytes[3] == 'G'.code.toByte() &&
                bytes[4] == 0x0D.toByte() &&
                bytes[5] == 0x0A.toByte() &&
                bytes[6] == 0x1A.toByte() &&
                bytes[7] == 0x0A.toByte()
            ) {
                return "image/png"
            }
            if (bytes.size >= 3 &&
                bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xD8.toByte() &&
                bytes[2] == 0xFF.toByte()
            ) {
                return "image/jpeg"
            }
            if (bytes.size >= 6 &&
                bytes[0] == 'G'.code.toByte() &&
                bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() &&
                bytes[3] == '8'.code.toByte() &&
                (bytes[4] == '7'.code.toByte() || bytes[4] == '9'.code.toByte()) &&
                bytes[5] == 'a'.code.toByte()
            ) {
                return "image/gif"
            }
        }

        if (!uriString.isNullOrBlank()) {
            val uri = runCatching { Uri.parse(uriString) }.getOrNull()
            if (uri?.scheme == "content") {
                val resolved = runCatching { context.contentResolver.getType(uri) }.getOrNull()
                if (!resolved.isNullOrBlank() && resolved.startsWith("image/") && resolved != "image/*") {
                    return resolved
                }
            }
            val pathLower = (uri?.lastPathSegment ?: uri?.path ?: uriString).lowercase()
            when {
                pathLower.endsWith(".png") -> return "image/png"
                pathLower.endsWith(".jpg") || pathLower.endsWith(".jpeg") -> return "image/jpeg"
                pathLower.endsWith(".gif") -> return "image/gif"
                pathLower.endsWith(".webp") -> return "image/webp"
            }
        }

        return "image/webp"
    }

    private fun extensionForMimeType(mimeType: String): String = when (mimeType.lowercase()) {
        "image/png" -> "png"
        "image/jpeg", "image/jpg" -> "jpg"
        "image/gif" -> "gif"
        else -> "webp"
    }

    private fun shareTempFileName(generationId: String, suffix: String, extension: String = "webp"): String {
        val safeId = generationId.ifBlank { "image" }.take(12).replace(Regex("[^A-Za-z0-9_-]"), "_")
        val safeExt = extension.lowercase().ifBlank { "webp" }
        return "hordeslop_share_${safeId}_${suffix}_${System.currentTimeMillis()}.$safeExt"
    }

    private fun createTempShareFile(fileName: String): File {
        val shareDir = File(context.cacheDir, "shared_images").apply { mkdirs() }
        pruneOldShareFiles(shareDir)
        return File(shareDir, fileName)
    }

    private fun writeTempShareFile(fileName: String, bytes: ByteArray): Uri {
        val shareFile = createTempShareFile(fileName)
        shareFile.writeBytes(bytes)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareFile)
    }

    private fun pruneOldShareFiles(shareDir: File) {
        val cutoff = System.currentTimeMillis() - 60L * 60L * 1000L
        shareDir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) {
                runCatching { file.delete() }
            }
        }
    }

    private fun prepareShareableContent(uriString: String): Pair<Uri, String>? {
        val trimmed = uriString.trim()
        if (trimmed.isEmpty()) return null
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
        val fileProviderAuthority = "${context.packageName}.fileprovider"

        if (uri.scheme == "content") {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
            val mimeType = detectImageMimeType(trimmed, bytes)
            if (uri.authority == fileProviderAuthority) {
                return uri to mimeType
            }
            val ext = extensionForMimeType(mimeType)
            val shareUri = writeTempShareFile(
                fileName = shareTempFileName("content", "raw", ext),
                bytes = bytes,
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
        val expectedExt = extensionForMimeType(mimeType)
        val fileName = if (sourceFile.name.endsWith(".$expectedExt", ignoreCase = true)) {
            sourceFile.name
        } else {
            "${sourceFile.nameWithoutExtension.ifBlank { "hordeslop_share" }}.$expectedExt"
        }
        val shareFile = createTempShareFile(fileName)
        runCatching {
            sourceFile.inputStream().use { input ->
                FileOutputStream(shareFile).use { output ->
                    val copied = input.copyTo(output)
                    if (copied <= 0L) throw IOException("Copied 0 bytes from ${sourceFile.name}")
                    output.flush()
                }
            }
        }.onFailure {
            runCatching { shareFile.delete() }
            return null
        }
        val shareUri = FileProvider.getUriForFile(context, fileProviderAuthority, shareFile)
        return shareUri to mimeType
    }

    private fun toShareableContentUri(uriString: String): Uri? =
        prepareShareableContent(uriString)?.first

    companion object {
        private val parserJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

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
        ): JsonObject {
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
                return buildJsonObject {
                    normalizedRequest.forEach { (k, v) ->
                        if (k != "params") put(k, v)
                    }
                    if (!normalizedRequest.containsKey("generator")) {
                        put("generator", generatorName.ifBlank { "HordeSlop Studio" })
                    }
                    if (requestId.isNotBlank() && !normalizedRequest.containsKey("request_id")) {
                        put("request_id", requestId)
                    }
                    if (generationId.isNotBlank() && !normalizedRequest.containsKey("generation_id")) {
                        put("generation_id", generationId)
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

            val combinedPrompt = if (negativePrompt.isBlank()) {
                prompt
            } else {
                "$prompt ### $negativePrompt"
            }
            return buildJsonObject {
                put("generator", generatorName.ifBlank { "HordeSlop Studio" })
                if (requestId.isNotBlank()) put("request_id", requestId)
                if (generationId.isNotBlank()) put("generation_id", generationId)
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
