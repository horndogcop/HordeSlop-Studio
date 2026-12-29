package net.hordeslop.studio.domain

import kotlinx.serialization.json.JsonObject

/**
 * Shared helpers for interpreting HordeSlop Studio payload provenance and correlating
 * `studio_loras` enrichment metadata with AI Horde `params.loras` entries.
 */
object StudioPayloadMetadata {
    const val STUDIO_GENERATOR_NAME = "HordeSlop Studio"

    fun isStudioGenerator(rawGenerator: String?): Boolean =
        rawGenerator?.trim().equals(STUDIO_GENERATOR_NAME, ignoreCase = true)

    fun hasStudioMetadataFields(root: JsonObject?): Boolean =
        root?.objectOrNull("studio_style") != null ||
            root?.arrayOrNull("studio_loras") != null

    fun hasStudioProvenance(
        root: JsonObject?,
        rawGenerator: String? = root?.stringOrNull("generator"),
    ): Boolean =
        hasStudioMetadataFields(root) || isStudioGenerator(rawGenerator)

    fun hasDeclaredProvenance(
        root: JsonObject?,
        rawGenerator: String? = root?.stringOrNull("generator"),
    ): Boolean =
        hasStudioProvenance(root, rawGenerator) || !rawGenerator.isNullOrBlank()

    fun resolveExternalStatus(
        root: JsonObject?,
        rawGenerator: String? = root?.stringOrNull("generator"),
    ): Boolean = when {
        hasStudioProvenance(root, rawGenerator) -> false
        !rawGenerator.isNullOrBlank() -> true
        else -> false
    }

    fun parseHordeLoraSpecs(
        root: JsonObject,
        params: JsonObject? = root.objectOrNull("params"),
        defaultStrength: Float = 1.0f,
    ): List<ParsedLoraSpec> {
        val studioLorasList = root.arrayOrNull("studio_loras")
            ?.mapNotNull { it as? JsonObject }
            .orEmpty()
        val studioLorasByRequestName = studioLorasList.mapNotNull { obj ->
            val key = obj.nonBlankStringOrNull("request_name")
                ?: obj.longOrNull("model_version_id")?.takeIf { it > 0L }?.toString()
                ?: obj.longOrNull("model_id")?.takeIf { it > 0L }?.toString()
                ?: return@mapNotNull null
            key to obj
        }.toMap()

        val loraArray = params?.arrayOrNull("loras") ?: root.arrayOrNull("loras")
        return loraArray?.mapIndexedNotNull { index, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val name = obj.nonBlankStringOrNull("name") ?: return@mapIndexedNotNull null
            val strengthModel = obj.floatOrNull("model")
                ?: obj.floatOrNull("strength")
                ?: defaultStrength
            val strengthClip = obj.floatOrNull("clip") ?: strengthModel
            val studioObj = studioLorasByRequestName[name]
                ?: studioLorasList.getOrNull(index)?.takeIf { candidate ->
                    val verStr = candidate.longOrNull("model_version_id")?.takeIf { it > 0L }?.toString()
                    val modStr = candidate.longOrNull("model_id")?.takeIf { it > 0L }?.toString()
                    val reqStr = candidate.stringOrNull("request_name")
                    reqStr == name || verStr == name || modStr == name
                }
            ParsedLoraSpec(
                name = name,
                strengthModel = strengthModel,
                strengthClip = strengthClip,
                isVersion = obj.boolOrNull("is_version"),
                injectTrigger = obj.nonBlankStringOrNull("inject_trigger"),
                injectTriggerTarget = obj.nonBlankStringOrNull("inject_trigger_target"),
                useModelId = studioObj?.boolOrNull("use_model_id"),
                displayName = studioObj?.nonBlankStringOrNull("name"),
                versionName = studioObj?.nonBlankStringOrNull("version_name"),
                modelId = studioObj?.longOrNull("model_id")?.takeIf { it > 0L },
                modelVersionId = studioObj?.longOrNull("model_version_id")?.takeIf { it > 0L },
                baseModel = studioObj?.nonBlankStringOrNull("base_model"),
                trainedWords = studioObj?.arrayOrNull("trained_words")
                    ?.mapNotNull { it.nonBlankContentOrNull() }
                    .orEmpty(),
            )
        }.orEmpty()
    }
}
