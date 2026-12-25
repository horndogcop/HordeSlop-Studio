package net.hordeslop.studio.domain

/**
 * Enum contract for preferences persisted by a stable string key rather than enum ordinal/name.
 */
interface StorageKeyed {
    val storageKey: String
}

/**
 * Looks up a [StorageKeyed] enum entry by [key], returning [default] for null or unrecognized values.
 */
inline fun <reified E> enumFromStorageKey(
    key: String?,
    default: E,
    ignoreCase: Boolean = false,
): E where E : Enum<E>, E : StorageKeyed =
    enumValues<E>().firstOrNull { it.storageKey.equals(key, ignoreCase = ignoreCase) } ?: default

/**
 * Looks up an enum entry by its [Enum.name], returning [default] for null or unrecognized values.
 */
inline fun <reified E : Enum<E>> enumFromStorageName(
    raw: String?,
    default: E,
    ignoreCase: Boolean = false,
): E =
    enumValues<E>().firstOrNull { it.name.equals(raw, ignoreCase = ignoreCase) } ?: default

/**
 * Shared bounds and normalization helpers for persisted app settings and backup import/export.
 */
object SettingsPolicy {
    const val MIN_RATE_LIMIT_SECONDS = 1
    const val MAX_RATE_LIMIT_SECONDS = 30
    const val DEFAULT_RATE_LIMIT_SECONDS = 3
    val RATE_LIMIT_RANGE = MIN_RATE_LIMIT_SECONDS..MAX_RATE_LIMIT_SECONDS

    const val MIN_GALLERY_COLUMNS = 1
    const val MAX_GALLERY_COLUMNS = 6
    const val DEFAULT_GALLERY_COLUMNS = 2
    val GALLERY_COLUMNS_RANGE = MIN_GALLERY_COLUMNS..MAX_GALLERY_COLUMNS

    fun clampRateLimit(seconds: Int): Int =
        seconds.coerceIn(MIN_RATE_LIMIT_SECONDS, MAX_RATE_LIMIT_SECONDS)

    fun clampGalleryColumns(columns: Int): Int =
        columns.coerceIn(MIN_GALLERY_COLUMNS, MAX_GALLERY_COLUMNS)

    fun normalizeStylesRepoUrls(urls: Iterable<String>): List<String> =
        urls.map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun parseStylesRepoUrls(raw: String?): List<String> =
        if (raw == null) {
            listOf(HordeConstants.DEFAULT_STYLES_REPO_URL)
        } else {
            normalizeStylesRepoUrls(raw.split('\n'))
        }
}
