package net.hordeslop.studio.data.local

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import net.hordeslop.studio.domain.StorageMode
import java.io.File

data class AppStorageVolumeOption(
    val volumePath: String?,
    val label: String,
    val description: String? = null,
    val isRemovable: Boolean = false,
)

object AppStorageVolumes {
    const val PRIVATE_INTERNAL_LABEL = "Private Internal App Storage"
    const val INTERNAL_APP_STORAGE_PATH_LABEL = "Internal App Storage"
    const val APP_STORAGE_SUMMARY_LABEL = "App Storage"
    const val INTERNAL_DESTINATION_LABEL = "App Storage/images"
    const val ROUND_SYNC_URL = "https://github.com/newhinton/Round-Sync"
    const val RSAF_URL = "https://github.com/chenxiaolong/RSAF"

    fun discoverRemovableAppStorageVolumes(context: Context): List<AppStorageVolumeOption> {
        val externalDirs = runCatching { context.getExternalFilesDirs(null) }.getOrNull() ?: return emptyList()
        val storageManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { context.getSystemService(StorageManager::class.java) }.getOrNull()
        } else {
            null
        }
        val seenPaths = linkedSetOf<String>()
        val results = mutableListOf<AppStorageVolumeOption>()
        externalDirs.forEach { dir ->
            if (dir == null) return@forEach
            val state = runCatching { Environment.getExternalStorageState(dir) }.getOrNull()
            if (state != Environment.MEDIA_MOUNTED) return@forEach

            val storageVolume = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                runCatching { storageManager?.getStorageVolume(dir) }.getOrNull()
            } else {
                null
            }
            val isRemovable = storageVolume?.isRemovable
                ?: runCatching { Environment.isExternalStorageRemovable(dir) }.getOrDefault(false)
            if (!isRemovable) return@forEach

            val canonicalPath = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
            if (!seenPaths.add(canonicalPath)) return@forEach

            val volumeDesc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                runCatching { storageVolume?.getDescription(context) }.getOrNull()?.trim().orEmpty()
            } else {
                ""
            }
            val friendlyLabel = volumeDesc.ifBlank { "Removable Storage" }
            results += AppStorageVolumeOption(
                volumePath = dir.absolutePath,
                label = friendlyLabel,
                description = dir.absolutePath,
                isRemovable = true,
            )
        }
        return results
    }

    fun destinationLabelForVolume(volumeLabel: String?): String {
        val clean = volumeLabel?.trim()?.takeIf { it.isNotEmpty() }
        return if (clean != null) {
            "App Storage ($clean)"
        } else {
            INTERNAL_DESTINATION_LABEL
        }
    }

    fun formatActiveStoragePath(settings: AppSettings): String {
        if (!settings.keepImagesInInternalStorage) {
            return settings.safFolderLabel
        }
        val hasRemovable = !settings.appStorageVolumePath.isNullOrBlank()
        if (!hasRemovable) {
            return INTERNAL_APP_STORAGE_PATH_LABEL
        }
        val cleanLabel = settings.appStorageVolumeLabel?.trim()?.takeIf { it.isNotEmpty() } ?: "Removable"
        return "App Storage ($cleanLabel)"
    }

    fun formatActiveStorageSummary(settings: AppSettings): String = when {
        settings.keepImagesInInternalStorage -> APP_STORAGE_SUMMARY_LABEL
        settings.storageMode == StorageMode.SAF -> "Custom"
        else -> "Downloads"
    }
}
