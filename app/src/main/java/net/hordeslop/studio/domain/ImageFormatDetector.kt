package net.hordeslop.studio.domain

/**
 * Supported binary image container formats recognized by magic-byte signatures,
 * MIME types, or file extensions.
 */
enum class ImageContainerFormat(
    val mimeType: String,
    val extension: String,
    val displayName: String,
) {
    WEBP(mimeType = "image/webp", extension = "webp", displayName = "WebP"),
    PNG(mimeType = "image/png", extension = "png", displayName = "PNG"),
    JPEG(mimeType = "image/jpeg", extension = "jpg", displayName = "JPEG"),
    GIF(mimeType = "image/gif", extension = "gif", displayName = "GIF"),
}

/**
 * Centralized magic-byte signature, MIME type, and file extension detection
 * shared across [net.hordeslop.studio.data.local.WebpStorageManager],
 * [ImageMetadataExtractor], and [ImageMetadataStripper].
 */
object ImageFormatDetector {

    fun isWebp(bytes: ByteArray): Boolean =
        bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()

    fun isPng(bytes: ByteArray): Boolean =
        bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte() &&
            bytes[4] == 0x0D.toByte() &&
            bytes[5] == 0x0A.toByte() &&
            bytes[6] == 0x1A.toByte() &&
            bytes[7] == 0x0A.toByte()

    fun isJpeg(bytes: ByteArray): Boolean =
        bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()

    fun isGif(bytes: ByteArray): Boolean =
        bytes.size >= 6 &&
            bytes[0] == 'G'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == '8'.code.toByte() &&
            (bytes[4] == '7'.code.toByte() || bytes[4] == '9'.code.toByte()) &&
            bytes[5] == 'a'.code.toByte()

    fun detectFromBytes(bytes: ByteArray?): ImageContainerFormat? {
        if (bytes == null || bytes.isEmpty()) return null
        return when {
            isWebp(bytes) -> ImageContainerFormat.WEBP
            isPng(bytes) -> ImageContainerFormat.PNG
            isJpeg(bytes) -> ImageContainerFormat.JPEG
            isGif(bytes) -> ImageContainerFormat.GIF
            else -> null
        }
    }

    fun detectFromPathOrName(path: String?): ImageContainerFormat? {
        val lower = path?.trim()?.lowercase()?.ifBlank { null } ?: return null
        return when {
            lower.endsWith(".png") -> ImageContainerFormat.PNG
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> ImageContainerFormat.JPEG
            lower.endsWith(".gif") -> ImageContainerFormat.GIF
            lower.endsWith(".webp") -> ImageContainerFormat.WEBP
            else -> null
        }
    }

    fun fromMimeType(mimeType: String?): ImageContainerFormat? {
        val lower = mimeType?.trim()?.lowercase()?.ifBlank { null } ?: return null
        return when {
            lower.contains("png") -> ImageContainerFormat.PNG
            lower.contains("jpeg") || lower.contains("jpg") -> ImageContainerFormat.JPEG
            lower.contains("gif") -> ImageContainerFormat.GIF
            lower.contains("webp") -> ImageContainerFormat.WEBP
            else -> null
        }
    }

    fun extensionForMimeType(
        mimeType: String?,
        defaultExtension: String = ImageContainerFormat.WEBP.extension,
    ): String = fromMimeType(mimeType)?.extension ?: defaultExtension
}
