package net.hordeslop.studio.data.storage

import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.AppStorageVolumes
import net.hordeslop.studio.data.local.ImageUriReadabilityChecker
import net.hordeslop.studio.data.local.SavedImageDao
import net.hordeslop.studio.data.local.SavedImageEntity
import net.hordeslop.studio.domain.ImageFileConventions
import net.hordeslop.studio.domain.ImageMetadataExtractor
import net.hordeslop.studio.domain.ImageMetadataTimestamp
import net.hordeslop.studio.domain.ParsedImageMetadata
import net.hordeslop.studio.domain.StorageMode
import java.io.File
import java.util.UUID

data class ScannedImageFile(
    val uriString: String,
    val displayName: String,
    val destinationLabel: String,
    val sizeBytes: Long = 0L,
    val lastModifiedMillis: Long = 0L,
)

sealed interface ScanTarget {
    val destinationLabel: String

    data class DirectoryFile(
        val directory: File,
        override val destinationLabel: String,
    ) : ScanTarget

    data class SafTree(
        val treeUri: Uri,
        override val destinationLabel: String,
    ) : ScanTarget

    /**
     * Represents a configured external location (such as Downloads) for which no
     * persisted SAF tree URI is granted yet, so the UI should prompt the user.
     */
    data class PermissionRequired(
        override val destinationLabel: String,
        val reason: String,
    ) : ScanTarget
}

data class PermissionRequiredTarget(
    val destinationLabel: String,
    val treeUri: String? = null,
    val reason: String = "Directory access permission is required to scan this folder.",
)

sealed interface DirectoryListingResult {
    data class Ready(val files: List<ScannedImageFile>) : DirectoryListingResult
    data class PermissionRequired(val target: PermissionRequiredTarget) : DirectoryListingResult
    data class Error(val targetLabel: String, val message: String) : DirectoryListingResult
}

interface ImageDirectoryProvider {
    suspend fun listFiles(target: ScanTarget): DirectoryListingResult
}

fun interface ImageMetadataReader {
    suspend fun readMetadata(file: ScannedImageFile): ParsedImageMetadata?
}

fun interface ImageReadabilityChecker {
    suspend fun isReadable(uriString: String): Boolean
}

interface RelinkImageStore {
    suspend fun getAll(): List<SavedImageEntity>
    suspend fun updateFileLocation(id: String, fileUri: String, destinationLabel: String): Int
    suspend fun updateFileLocationIfMatching(
        id: String,
        expectedFileUri: String,
        fileUri: String,
        destinationLabel: String,
    ): Int
    suspend fun insertIgnore(image: SavedImageEntity): Long
}

data class ImageRelinkOptions(
    val filenamePrefix: String = ImageFileConventions.SAVED_IMAGE_FILE_PREFIX,
    val importUntrackedImages: Boolean = false,
)

data class ImageRelinkProgress(
    val totalCandidates: Int = 0,
    val scannedCount: Int = 0,
    val relinkedCount: Int = 0,
    val importedCount: Int = 0,
    val skippedCount: Int = 0,
    val errorCount: Int = 0,
    val currentFileName: String? = null,
)

data class ImageRelinkSummary(
    val scannedCount: Int,
    val relinkedCount: Int,
    val importedCount: Int,
    val skippedCount: Int,
    val errorCount: Int,
    val stillMissingCount: Int,
    val permissionRequiredTargets: List<PermissionRequiredTarget> = emptyList(),
    val errors: List<String> = emptyList(),
)

sealed interface ImageRelinkOutcome {
    val summary: ImageRelinkSummary

    data class Completed(override val summary: ImageRelinkSummary) : ImageRelinkOutcome
    data class NeedsDirectoryPermission(
        val missingTargets: List<PermissionRequiredTarget>,
        override val summary: ImageRelinkSummary,
    ) : ImageRelinkOutcome
}

class RoomRelinkImageStore(
    private val savedImageDao: SavedImageDao,
) : RelinkImageStore {
    override suspend fun getAll(): List<SavedImageEntity> = savedImageDao.getAll()

    override suspend fun updateFileLocation(
        id: String,
        fileUri: String,
        destinationLabel: String,
    ): Int = savedImageDao.updateFileLocation(id, fileUri, destinationLabel)

    override suspend fun updateFileLocationIfMatching(
        id: String,
        expectedFileUri: String,
        fileUri: String,
        destinationLabel: String,
    ): Int = savedImageDao.updateFileLocationIfMatching(id, expectedFileUri, fileUri, destinationLabel)

    override suspend fun insertIgnore(image: SavedImageEntity): Long = savedImageDao.insertIgnore(image)
}

class AndroidImageDirectoryProvider(
    private val context: Context,
) : ImageDirectoryProvider {
    override suspend fun listFiles(target: ScanTarget): DirectoryListingResult {
        currentCoroutineContext().ensureActive()
        return when (target) {
            is ScanTarget.PermissionRequired -> DirectoryListingResult.PermissionRequired(
                PermissionRequiredTarget(
                    destinationLabel = target.destinationLabel,
                    reason = target.reason,
                ),
            )
            is ScanTarget.DirectoryFile -> listDirectoryFiles(target.directory, target.destinationLabel)
            is ScanTarget.SafTree -> listSafTreeFiles(target.treeUri, target.destinationLabel)
        }
    }

    private suspend fun listDirectoryFiles(
        rootDir: File,
        destinationLabel: String,
    ): DirectoryListingResult {
        if (!rootDir.exists()) {
            return DirectoryListingResult.Ready(emptyList())
        }
        if (!rootDir.isDirectory || !rootDir.canRead()) {
            return DirectoryListingResult.Error(
                targetLabel = destinationLabel,
                message = "Unable to read directory: $destinationLabel",
            )
        }
        val results = mutableListOf<ScannedImageFile>()
        val stack = ArrayDeque<File>()
        stack.addLast(rootDir)
        while (stack.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val dir = stack.removeLast()
            val children = dir.listFiles() ?: continue
            for (child in children) {
                currentCoroutineContext().ensureActive()
                if (child.isDirectory) {
                    stack.addLast(child)
                } else if (child.isFile && child.canRead()) {
                    results += ScannedImageFile(
                        uriString = Uri.fromFile(child).toString(),
                        displayName = child.name,
                        destinationLabel = destinationLabel,
                        sizeBytes = child.length(),
                        lastModifiedMillis = child.lastModified(),
                    )
                }
            }
        }
        return DirectoryListingResult.Ready(results)
    }

    private suspend fun listSafTreeFiles(
        treeUri: Uri,
        destinationLabel: String,
    ): DirectoryListingResult {
        val persistedUris = runCatching {
            context.contentResolver.persistedUriPermissions
        }.getOrNull().orEmpty()
        val hasReadGrant = persistedUris.any { perm ->
            perm.isReadPermission && perm.uri == treeUri
        }
        val rootDoc = runCatching {
            DocumentFile.fromTreeUri(context, treeUri)
        }.getOrNull()
        if (!hasReadGrant || rootDoc == null || !rootDoc.exists() || !rootDoc.isDirectory || !rootDoc.canRead()) {
            return DirectoryListingResult.PermissionRequired(
                PermissionRequiredTarget(
                    destinationLabel = destinationLabel,
                    treeUri = treeUri.toString(),
                    reason = "Folder permission is missing or expired for $destinationLabel.",
                ),
            )
        }
        val results = mutableListOf<ScannedImageFile>()
        val stack = ArrayDeque<DocumentFile>()
        stack.addLast(rootDoc)
        while (stack.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val dir = stack.removeLast()
            val children = runCatching { dir.listFiles() }.getOrNull() ?: continue
            for (child in children) {
                currentCoroutineContext().ensureActive()
                if (child.isDirectory) {
                    stack.addLast(child)
                } else if (child.isFile && child.canRead()) {
                    val name = child.name ?: continue
                    results += ScannedImageFile(
                        uriString = child.uri.toString(),
                        displayName = name,
                        destinationLabel = destinationLabel,
                        sizeBytes = child.length().coerceAtLeast(0L),
                        lastModifiedMillis = child.lastModified().coerceAtLeast(0L),
                    )
                }
            }
        }
        return DirectoryListingResult.Ready(results)
    }
}

class AndroidImageMetadataReader(
    private val context: Context,
) : ImageMetadataReader {
    override suspend fun readMetadata(file: ScannedImageFile): ParsedImageMetadata? {
        val uri = runCatching { Uri.parse(file.uriString) }.getOrNull() ?: return null
        val bytes = when (uri.scheme?.lowercase()) {
            null, "file" -> uri.path?.let(::File)
                ?.takeIf { it.exists() && it.isFile && it.canRead() }
                ?.let { runCatching { it.readBytes() }.getOrNull() }
            else -> runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
        } ?: return null
        return ImageMetadataExtractor.extractFromBytes(bytes)
    }
}

class AndroidImageReadabilityChecker(
    private val context: Context,
) : ImageReadabilityChecker {
    override suspend fun isReadable(uriString: String): Boolean =
        ImageUriReadabilityChecker.isReadableSync(uriString, context.contentResolver)
}

/**
 * Off-main-thread directory scanner and metadata relink coordinator.
 *
 * Scans [ScanTarget]s for generated image files matching [ImageRelinkOptions.filenamePrefix]
 * (always excluding `hordeslop_share_*` temporary files), matches embedded `generation_id`
 * and `request_id` metadata against `saved_images` rows, updates unreadable rows via
 * [RelinkImageStore.updateFileLocationIfMatching], and optionally imports untracked files
 * (disabled by default) preserving [ParsedImageMetadata.timestampMillis].
 */
class ImageRelinkCoordinator(
    private val directoryProvider: ImageDirectoryProvider,
    private val metadataReader: ImageMetadataReader,
    private val readabilityChecker: ImageReadabilityChecker,
    private val imageStore: RelinkImageStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
) {
    suspend fun scanAndRelink(
        targets: List<ScanTarget>,
        options: ImageRelinkOptions = ImageRelinkOptions(),
        onProgress: (ImageRelinkProgress) -> Unit = {},
    ): ImageRelinkOutcome = withContext(ioDispatcher) {
        val rows = imageStore.getAll()
        val unreadableIds = mutableSetOf<String>()
        val byGenerationId = mutableMapOf<String, MutableList<SavedImageEntity>>()
        val byRequestId = mutableMapOf<String, MutableList<SavedImageEntity>>()

        for (row in rows) {
            currentCoroutineContext().ensureActive()
            val readable = try {
                readabilityChecker.isReadable(row.fileUri)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                false
            }
            if (!readable) {
                unreadableIds += row.id
            }
            row.generationId.trim().lowercase().takeIf { it.isNotEmpty() }?.let { key ->
                byGenerationId.getOrPut(key) { mutableListOf() }.add(row)
            }
            row.requestId.trim().lowercase().takeIf { it.isNotEmpty() }?.let { key ->
                byRequestId.getOrPut(key) { mutableListOf() }.add(row)
            }
        }

        val permissionRequired = mutableListOf<PermissionRequiredTarget>()
        val errors = mutableListOf<String>()
        val candidateFiles = mutableListOf<ScannedImageFile>()
        val seenUris = mutableSetOf<String>()

        for (target in targets) {
            currentCoroutineContext().ensureActive()
            when (val listing = directoryProvider.listFiles(target)) {
                is DirectoryListingResult.PermissionRequired -> {
                    permissionRequired += listing.target
                }
                is DirectoryListingResult.Error -> {
                    errors += listing.message
                }
                is DirectoryListingResult.Ready -> {
                    for (file in listing.files) {
                        currentCoroutineContext().ensureActive()
                        if (!ImageFileConventions.matchesRelinkFileFilter(file.displayName, options.filenamePrefix)) {
                            continue
                        }
                        if (seenUris.add(file.uriString)) {
                            candidateFiles += file
                        }
                    }
                }
            }
        }

        val total = candidateFiles.size
        var scannedCount = 0
        var relinkedCount = 0
        var importedCount = 0
        var skippedCount = 0
        var errorCount = errors.size

        onProgress(
            ImageRelinkProgress(
                totalCandidates = total,
                scannedCount = 0,
                relinkedCount = 0,
                importedCount = 0,
                skippedCount = 0,
                errorCount = errorCount,
                currentFileName = candidateFiles.firstOrNull()?.displayName,
            ),
        )

        for (file in candidateFiles) {
            currentCoroutineContext().ensureActive()
            val metadata = try {
                metadataReader.readMetadata(file)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                errorCount += 1
                errors += "Failed to read metadata for ${file.displayName}: ${t.message ?: "unknown error"}"
                scannedCount += 1
                onProgress(
                    ImageRelinkProgress(
                        totalCandidates = total,
                        scannedCount = scannedCount,
                        relinkedCount = relinkedCount,
                        importedCount = importedCount,
                        skippedCount = skippedCount,
                        errorCount = errorCount,
                        currentFileName = file.displayName,
                    ),
                )
                continue
            }

            val genKey = metadata?.generationId?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            val reqKey = metadata?.requestId?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }

            val matchedRow = findBestMatch(
                genKey = genKey,
                reqKey = reqKey,
                byGenerationId = byGenerationId,
                byRequestId = byRequestId,
                unreadableIds = unreadableIds,
            )

            when {
                matchedRow != null && matchedRow.id in unreadableIds -> {
                    val updated = imageStore.updateFileLocationIfMatching(
                        id = matchedRow.id,
                        expectedFileUri = matchedRow.fileUri,
                        fileUri = file.uriString,
                        destinationLabel = file.destinationLabel,
                    )
                    if (updated > 0) {
                        unreadableIds.remove(matchedRow.id)
                        relinkedCount += 1
                    } else {
                        skippedCount += 1
                    }
                }
                matchedRow != null -> {
                    skippedCount += 1
                }
                options.importUntrackedImages && metadata != null && metadata.hasMeaningfulMetadata -> {
                    val entity = buildImportedEntity(file, metadata)
                    val insertedRowId = imageStore.insertIgnore(entity)
                    if (insertedRowId > 0L) {
                        importedCount += 1
                        entity.generationId.trim().lowercase().takeIf { it.isNotEmpty() }?.let { key ->
                            byGenerationId.getOrPut(key) { mutableListOf() }.add(entity)
                        }
                        entity.requestId.trim().lowercase().takeIf { it.isNotEmpty() }?.let { key ->
                            byRequestId.getOrPut(key) { mutableListOf() }.add(entity)
                        }
                    } else {
                        skippedCount += 1
                    }
                }
                else -> {
                    skippedCount += 1
                }
            }

            scannedCount += 1
            onProgress(
                ImageRelinkProgress(
                    totalCandidates = total,
                    scannedCount = scannedCount,
                    relinkedCount = relinkedCount,
                    importedCount = importedCount,
                    skippedCount = skippedCount,
                    errorCount = errorCount,
                    currentFileName = file.displayName,
                ),
            )
        }

        val summary = ImageRelinkSummary(
            scannedCount = scannedCount,
            relinkedCount = relinkedCount,
            importedCount = importedCount,
            skippedCount = skippedCount,
            errorCount = errorCount,
            stillMissingCount = unreadableIds.size,
            permissionRequiredTargets = permissionRequired.toList(),
            errors = errors.toList(),
        )
        if (permissionRequired.isNotEmpty()) {
            ImageRelinkOutcome.NeedsDirectoryPermission(
                missingTargets = permissionRequired.toList(),
                summary = summary,
            )
        } else {
            ImageRelinkOutcome.Completed(summary)
        }
    }

    private fun findBestMatch(
        genKey: String?,
        reqKey: String?,
        byGenerationId: Map<String, List<SavedImageEntity>>,
        byRequestId: Map<String, List<SavedImageEntity>>,
        unreadableIds: Set<String>,
    ): SavedImageEntity? {
        if (genKey != null) {
            val genMatches = byGenerationId[genKey].orEmpty()
            if (genMatches.isNotEmpty()) {
                return genMatches.firstOrNull { it.id in unreadableIds } ?: genMatches.first()
            }
        }
        if (reqKey != null) {
            val reqMatches = byRequestId[reqKey].orEmpty()
            if (reqMatches.isNotEmpty()) {
                val missingMatches = reqMatches.filter { it.id in unreadableIds }
                if (missingMatches.size == 1) {
                    return missingMatches.first()
                }
                if (missingMatches.isEmpty()) {
                    return reqMatches.first()
                }
            }
        }
        return null
    }

    private fun buildImportedEntity(
        file: ScannedImageFile,
        metadata: ParsedImageMetadata,
    ): SavedImageEntity {
        val genId = metadata.generationId?.trim()?.takeIf { it.isNotEmpty() }
            ?: "imported_${file.displayName.hashCode().toUInt()}_${UUID.randomUUID().toString().take(8)}"
        val reqId = metadata.requestId?.trim().orEmpty()
        val resolvedTimestamp = ImageMetadataTimestamp.normalizeEpochMillis(metadata.timestampMillis)
            ?: file.lastModifiedMillis.takeIf { it > 0L }
            ?: clockMillis()
        return SavedImageEntity(
            id = genId,
            requestId = reqId,
            generationId = genId,
            fileUri = file.uriString,
            prompt = metadata.prompt,
            negativePrompt = metadata.negativePrompt,
            model = metadata.model.orEmpty(),
            seed = metadata.seed.orEmpty(),
            steps = metadata.steps ?: 30,
            cfg = metadata.cfg ?: 7.0f,
            clipSkip = metadata.clipSkip ?: 1,
            sampler = metadata.sampler ?: "k_euler",
            scheduler = metadata.scheduler ?: "normal",
            width = metadata.width ?: 1024,
            height = metadata.height ?: 1024,
            destinationLabel = file.destinationLabel,
            requestJson = metadata.rawPayloadJson ?: "{}",
            createdAtMillis = resolvedTimestamp,
            styleId = metadata.styleId,
            styleName = metadata.styleName,
            rawPrompt = metadata.rawPrompt,
            rawNegativePrompt = metadata.rawNegativePrompt,
            apiNsfw = metadata.nsfw ?: false,
        )
    }

    companion object {
        fun buildDefaultScanTargets(
            context: Context,
            settings: AppSettings,
            storageStateProvider: (File) -> String = { dir ->
                runCatching { Environment.getExternalStorageState(dir) }.getOrDefault(Environment.MEDIA_UNMOUNTED)
            },
        ): List<ScanTarget> = buildList {
            if (!settings.keepImagesInInternalStorage) {
                if (settings.storageMode == StorageMode.SAF && !settings.safTreeUri.isNullOrBlank()) {
                    add(
                        ScanTarget.SafTree(
                            treeUri = Uri.parse(settings.safTreeUri),
                            destinationLabel = settings.safFolderLabel,
                        ),
                    )
                } else {
                    add(
                        ScanTarget.PermissionRequired(
                            destinationLabel = settings.safFolderLabel,
                            reason = "Grant access to your Downloads folder to scan external images.",
                        ),
                    )
                }
            }
            val removablePath = settings.appStorageVolumePath?.trim()?.takeIf { it.isNotEmpty() }
            if (removablePath != null) {
                val root = File(removablePath)
                if (storageStateProvider(root) == Environment.MEDIA_MOUNTED) {
                    add(
                        ScanTarget.DirectoryFile(
                            directory = File(root, ImageFileConventions.INTERNAL_IMAGES_DIR_NAME),
                            destinationLabel = AppStorageVolumes.destinationLabelForVolume(settings.appStorageVolumeLabel),
                        ),
                    )
                }
            }
            // Always include private internal app storage (also required when configured storage is external)
            add(
                ScanTarget.DirectoryFile(
                    directory = File(context.filesDir, ImageFileConventions.INTERNAL_IMAGES_DIR_NAME),
                    destinationLabel = AppStorageVolumes.INTERNAL_DESTINATION_LABEL,
                ),
            )
        }
    }
}
