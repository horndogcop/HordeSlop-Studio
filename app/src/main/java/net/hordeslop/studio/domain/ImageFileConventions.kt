package net.hordeslop.studio.domain

/**
 * Shared filename prefixes, directory names, and embedded metadata keys used when
 * storing, sharing, parsing, and relinking generated images.
 */
object ImageFileConventions {
    const val SAVED_IMAGE_FILE_PREFIX = "hordeslop_"
    const val SHARE_TEMP_FILE_PREFIX = "hordeslop_share_"
    const val INTERNAL_IMAGES_DIR_NAME = "images"
    const val METADATA_KEY_GENERATION_ID = "generation_id"
    const val METADATA_KEY_REQUEST_ID = "request_id"

    fun isTemporaryShareFileName(displayName: String): Boolean =
        displayName.trim().startsWith(SHARE_TEMP_FILE_PREFIX, ignoreCase = true)

    fun matchesRelinkFileFilter(
        displayName: String,
        filenamePrefix: String = SAVED_IMAGE_FILE_PREFIX,
    ): Boolean {
        val trimmedName = displayName.trim()
        if (trimmedName.isEmpty()) return false
        if (trimmedName.equals(".nomedia", ignoreCase = true)) return false
        if (isTemporaryShareFileName(trimmedName)) return false
        if (ImageFormatDetector.detectFromPathOrName(trimmedName) == null) return false
        val trimmedPrefix = filenamePrefix.trim()
        if (trimmedPrefix.isEmpty()) return true
        return trimmedName.startsWith(trimmedPrefix, ignoreCase = true)
    }
}
