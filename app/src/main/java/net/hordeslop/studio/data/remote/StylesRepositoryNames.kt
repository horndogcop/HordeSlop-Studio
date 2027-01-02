package net.hordeslop.studio.data.remote

import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.HordeConstants

/** Display-only repository aliases. URL normalization and fetch identity stay unchanged. */
object StylesRepositoryNames {
    const val OFFICIAL_REPOSITORY_NAME = "Official Repo"

    fun canonicalize(rawUrl: String): String = ModelReferenceRepository.normalizeStylesRepoUrl(rawUrl)

    fun resolveName(rawUrl: String, aliases: Map<String, String>): String {
        val normalized = normalize(rawUrl)
        associatedNameOrNull(normalized, aliases)?.let { return it }
        if (normalized.equals(HORDE_OFFICIAL_URL, ignoreCase = true)) return OFFICIAL_REPOSITORY_NAME
        return suggestName(normalized)
    }

    fun suggestName(rawUrl: String): String {
        val normalized = normalize(rawUrl)
        if (normalized.isBlank()) return OFFICIAL_REPOSITORY_NAME
        if (ModelReferenceRepository.isOfficialStylesRepoUrl(normalized)) return OFFICIAL_REPOSITORY_NAME

        val officialParts = pathParts(HORDE_OFFICIAL_URL).map { it.lowercase() }.toSet()
        return pathParts(normalized)
            .filterNot { it.lowercase() in officialParts }
            .distinctBy { it.lowercase() }
            .joinToString("/")
            .ifBlank { OFFICIAL_REPOSITORY_NAME }
    }

    fun normalizeNames(aliases: Map<String, String>): Map<String, String> {
        val byLowerKey = linkedMapOf<String, Pair<String, String>>()
        aliases.forEach { (rawUrl, name) ->
            val normalized = normalize(rawUrl)
            val trimmed = name.trim()
            if (normalized.isNotEmpty() && trimmed.isNotEmpty()) {
                byLowerKey[normalized.lowercase()] = normalized to trimmed
            }
        }
        return byLowerKey.values.toMap(LinkedHashMap())
    }

    fun pruneNames(
        aliases: Map<String, String>,
        configuredUrls: Iterable<String>,
    ): Map<String, String> {
        val allowedLower = configuredUrls
            .map(::normalize)
            .filter { it.isNotEmpty() }
            .map { it.lowercase() }
            .toSet()
        return normalizeNames(aliases).filterKeys { it.lowercase() in allowedLower }
    }

    fun labelForStyle(
        style: HordeStyle,
        configuredUrls: List<String>,
        aliases: Map<String, String>,
    ): String? {
        if (!style.inRepo || configuredUrls.distinctNormalizedRepositories().size <= 1) return null
        val repositoryUrl = style.repositoryUrl?.takeIf { it.isNotBlank() } ?: return null
        return resolveName(repositoryUrl, aliases)
    }

    fun countRepositories(rawUrls: List<String>): Int = rawUrls.distinctNormalizedRepositories().size

    fun associatedNameOrNull(rawUrl: String, aliases: Map<String, String>): String? {
        val target = normalize(rawUrl).lowercase()
        if (target.isEmpty()) return null
        return aliases.entries
            .lastOrNull { (url, alias) -> normalize(url).lowercase() == target && alias.isNotBlank() }
            ?.value
            ?.trim()
    }

    private fun List<String>.distinctNormalizedRepositories(): List<String> =
        map(::normalize).filter { it.isNotBlank() }.distinctBy { it.lowercase() }

    private fun normalize(rawUrl: String): String = ModelReferenceRepository.normalizeStylesRepoUrl(rawUrl)

    private fun pathParts(normalizedUrl: String): List<String> {
        val segments = normalizedUrl
            .substringBefore('#')
            .substringBefore('?')
            .removePrefix("https://")
            .removePrefix("http://")
            .split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .drop(1) // The host is not part of a useful alias.
        return segments.mapIndexed { index, segment ->
            if (index == segments.lastIndex) {
                segment.substringBeforeLast('.', segment)
            } else {
                segment
            }
        }
    }

    private const val HORDE_OFFICIAL_URL = HordeConstants.DEFAULT_STYLES_REPO_URL
}
