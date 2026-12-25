package net.hordeslop.studio.domain

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/**
 * Pure resolution helpers for Civitai LoRA/TI identifier matching, version labeling,
 * and AI Horde payload TI specification parsing.
 */
object LoraVersionResolver {
    fun parsePositiveLongOrNull(raw: String?): Long? =
        raw?.toLongOrNull()?.takeIf { it > 0L }

    fun isPlaceholderName(name: String): Boolean =
        name.isBlank() || name.toLongOrNull() != null

    fun shouldUseModelId(
        useModelIdFlag: Boolean?,
        isVersion: Boolean?,
        isExternalSource: Boolean,
        numericId: Long?,
    ): Boolean {
        val explicitModelIdRequest = (isVersion == false && numericId != null)
        return explicitModelIdRequest ||
            useModelIdFlag == true ||
            (numericId != null && isExternalSource && isVersion != true)
    }

    fun findMatchingLora(
        pool: List<AttachedLora>,
        useModelId: Boolean,
        targetModelId: Long,
        targetVersionId: Long,
        fallbackName: String? = null,
        displayName: String? = null,
    ): AttachedLora? = when {
        useModelId -> {
            pool.firstOrNull { targetModelId > 0L && it.modelId == targetModelId }
                ?: displayName?.let { dn -> pool.firstOrNull { it.name.equals(dn, ignoreCase = true) } }
        }
        targetVersionId > 0L -> {
            pool.firstOrNull {
                it.modelVersionId == targetVersionId || it.versions.any { v -> v.id == targetVersionId }
            }
                ?: pool.firstOrNull { targetModelId > 0L && it.modelId == targetModelId }
                ?: displayName?.let { dn -> pool.firstOrNull { it.name.equals(dn, ignoreCase = true) } }
        }
        !fallbackName.isNullOrBlank() -> {
            pool.firstOrNull { it.name.equals(fallbackName, ignoreCase = true) }
        }
        else -> null
    }

    fun resolveVersionName(
        useModelId: Boolean,
        versionId: Long,
        matchedVersionName: String?,
        existingVersionName: String?,
        fallbackVersionName: String?,
        defaultLabel: String,
    ): String = if (useModelId) {
        "Model ID"
    } else {
        matchedVersionName
            ?: existingVersionName?.takeIf { it.isNotBlank() && !it.startsWith("v$versionId") }
            ?: fallbackVersionName?.takeIf { it.isNotBlank() }
            ?: defaultLabel
    }

    fun parseTiSpecsFromArray(tiArray: JsonArray?): List<ParsedTiSpec> =
        tiArray?.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val name = obj.nonBlankStringOrNull("name") ?: return@mapNotNull null
            val strength = obj.floatOrNull("strength") ?: 1.0f
            val injectTi = obj.nonBlankStringOrNull("inject_ti")
            ParsedTiSpec(name = name, strength = strength, injectTi = injectTi)
        }.orEmpty()
}

/**
 * Immutable preview metadata replacement helpers for attached and search-result LoRAs/TIs.
 */
object AssetPreviewUpdater {
    fun replaceMatching(
        previews: List<CivitaiPreview>,
        target: CivitaiPreview,
        replacement: CivitaiPreview,
    ): List<CivitaiPreview> =
        previews.map { preview ->
            if (CivitaiModelHelper.previewMatches(preview, target)) replacement else preview
        }

    fun updateLora(
        lora: AttachedLora,
        target: CivitaiPreview,
        replacement: CivitaiPreview,
    ): AttachedLora = lora.copy(
        previews = replaceMatching(lora.previews, target, replacement),
        versions = lora.versions.map { version ->
            version.copy(previews = replaceMatching(version.previews, target, replacement))
        },
    )

    fun updateTi(
        ti: AttachedTi,
        target: CivitaiPreview,
        replacement: CivitaiPreview,
    ): AttachedTi = ti.copy(
        previews = replaceMatching(ti.previews, target, replacement),
        versions = ti.versions.map { version ->
            version.copy(previews = replaceMatching(version.previews, target, replacement))
        },
    )
}
