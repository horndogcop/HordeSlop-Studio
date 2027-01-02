package net.hordeslop.studio.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import net.hordeslop.studio.BuildConfig

enum class ActivityDestination(val label: String, val routeKey: String) {
    MAIN("Home", "main"),
    IMAGE_GEN("Image", "image_gen"),
    GALLERY("Gallery", "gallery"),
    USER("Horde", "account"),
    SETTINGS("Settings", "settings"),
    MODELS("Models", "models"),
    STYLES("Styles", "styles"),
    WORKERS("Workers", "workers"),
    USER_LOOKUP("User Lookup", "user_lookup"),
    TEXT_STYLES_STUB("Text Styles", "text_styles_stub"),
    TEXT_GEN_STUB("Text", "text_gen_stub"),
    ALCHEMIST_STUB("Alchemist", "alchemist_stub"),
}

enum class ListDisplayMode(override val storageKey: String, val label: String) : StorageKeyed {
    SCROLL("scroll", "Scroll"),
    PAGED("paged", "Paged");

    val isPaged: Boolean get() = this == PAGED

    companion object {
        fun fromKey(raw: String?): ListDisplayMode = enumFromStorageKey(raw, SCROLL)
    }
}

enum class NavLayoutMode(override val storageKey: String, val label: String) : StorageKeyed {
    BOTTOM("bottom", "Bottom"),
    MENU("menu", "Drawer"),
    ADAPTIVE("adaptive", "Adaptive"),
    ;

    companion object {
        fun fromKey(key: String?): NavLayoutMode =
            enumFromStorageKey(key, BOTTOM)
    }
}

enum class PromptExpandMode(override val storageKey: String, val label: String) : StorageKeyed {
    WHEN_FOCUSED("when_focused", "Expand when focused"),
    ALWAYS("always", "Always expanded"),
    NEVER("never", "Never expand"),
    ;

    fun next(): PromptExpandMode = when (this) {
        WHEN_FOCUSED -> ALWAYS
        ALWAYS -> NEVER
        NEVER -> WHEN_FOCUSED
    }

    companion object {
        fun fromKey(key: String?): PromptExpandMode =
            enumFromStorageKey(key, WHEN_FOCUSED)
    }
}

enum class NavItemStyle(override val storageKey: String, val label: String) : StorageKeyed {
    IMAGES_AND_TEXT("images_and_text", "Images & Text"),
    IMAGES_ONLY("images_only", "Images Only"),
    TEXT_ONLY("text_only", "Text Only"),
    ;

    companion object {
        fun fromKey(key: String?): NavItemStyle =
            enumFromStorageKey(key, IMAGES_AND_TEXT)
    }
}

data class ParsedStudioJsonEdits(
    val prompt: String? = null,
    val negativePrompt: String? = null,
    val models: List<String>? = null,
    val width: Int? = null,
    val height: Int? = null,
    val steps: Int? = null,
    val cfg: Float? = null,
    val sampler: String? = null,
    val scheduler: String? = null,
    val clipSkip: Int? = null,
    val seed: String? = null,
    val nsfw: Boolean? = null,
    val censorNsfw: Boolean? = null,
    val hiresFix: Boolean? = null,
    val faceFixer: String? = null,
    val hasFaceFixer: Boolean = false,
    val faceFixerStrength: Float? = null,
    val upscaler: String? = null,
    val hasUpscaler: Boolean = false,
    val stripBackground: Boolean? = null,
    val omittedFields: Set<String> = emptySet(),
)

object StudioJsonSync {
    val TRACKED_PARAMS = setOf(
        "steps", "cfg_scale", "sampler_name", "scheduler", "karras", "clip_skip",
        "width", "height", "seed", "hires_fix", "post_processing", "facefixer_strength",
        "nsfw", "censor_nsfw", "models",
    )

    fun parseEdits(rawJson: String): Result<ParsedStudioJsonEdits> = runCatching {
        val root = HordeJson.pretty.parseToJsonElement(rawJson) as? kotlinx.serialization.json.JsonObject
            ?: error("Request JSON must be an object")
        val params = root["params"] as? kotlinx.serialization.json.JsonObject
        val omitted = mutableSetOf<String>()

        val rawPrompt = (root["prompt"] as? kotlinx.serialization.json.JsonPrimitive)
            ?.takeIf { it.isString }
            ?.content
        if (!root.containsKey("prompt") || rawPrompt == null) omitted.add("prompt")
        val (prompt, negativePrompt) = if (rawPrompt != null) {
            val (pos, neg) = HordePromptFormat.splitCombinedPrompt(rawPrompt)
            pos to (if (rawPrompt.contains(HordePromptFormat.DELIMITER)) neg else "")
        } else {
            null to null
        }

        val models = if (root.containsKey("models")) {
            (root["models"] as? kotlinx.serialization.json.JsonArray)
                ?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { p -> p.isString }?.content?.trim()?.takeIf(String::isNotEmpty) }
        } else {
            omitted.add("models")
            null
        }

        fun intParam(key: String): Int? {
            if (params == null || !params.containsKey(key)) { omitted.add(key); return null }
            return (params[key] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull()
        }
        fun floatParam(key: String): Float? {
            if (params == null || !params.containsKey(key)) { omitted.add(key); return null }
            return (params[key] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toFloatOrNull()
        }
        fun boolParam(key: String): Boolean? {
            if (params == null || !params.containsKey(key)) { omitted.add(key); return null }
            return (params[key] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toBooleanStrictOrNull()
        }
        fun stringParam(key: String): String? {
            if (params == null || !params.containsKey(key)) { omitted.add(key); return null }
            return (params[key] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content
        }

        val width = intParam("width")
        val height = intParam("height")
        val steps = intParam("steps")
        val cfg = floatParam("cfg_scale")
        val sampler = stringParam("sampler_name")
        val clipSkip = intParam("clip_skip")
        val seed = stringParam("seed")
        val hiresFix = boolParam("hires_fix")
        val scheduler = when {
            params != null && params.containsKey("scheduler") -> {
                (params["scheduler"] as? kotlinx.serialization.json.JsonPrimitive)
                    ?.takeIf { it.isString }
                    ?.content
            }
            params != null && params.containsKey("karras") -> {
                (params["karras"] as? kotlinx.serialization.json.JsonPrimitive)
                    ?.content
                    ?.toBooleanStrictOrNull()
                    ?.let { if (it) "karras" else "normal" }
            }
            else -> {
                omitted.add("scheduler")
                omitted.add("karras")
                null
            }
        }
        val nsfw = if (root.containsKey("nsfw")) {
            (root["nsfw"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toBooleanStrictOrNull()
        } else {
            omitted.add("nsfw"); null
        }
        val censorNsfw = if (root.containsKey("censor_nsfw")) {
            (root["censor_nsfw"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toBooleanStrictOrNull()
        } else {
            omitted.add("censor_nsfw"); null
        }

        var faceFixer: String? = null
        var hasFaceFixer = false
        var upscaler: String? = null
        var hasUpscaler = false
        var stripBg: Boolean? = null
        val pp = params?.get("post_processing") as? kotlinx.serialization.json.JsonArray
        if (pp != null) {
            val items = pp.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { p -> p.isString }?.content }
            hasFaceFixer = true
            faceFixer = items.firstOrNull { it in HordeConstants.FACE_FIXER_POST_PROCESSORS }
            hasUpscaler = true
            upscaler = items.firstOrNull { it in HordeConstants.UPSCALER_POST_PROCESSORS }
            stripBg = "strip_background" in items
        } else if (params == null || !params.containsKey("post_processing")) {
            omitted.add("post_processing")
        }

        ParsedStudioJsonEdits(
            prompt = prompt,
            negativePrompt = negativePrompt,
            models = models,
            width = width,
            height = height,
            steps = steps,
            cfg = cfg,
            sampler = sampler,
            scheduler = scheduler,
            clipSkip = clipSkip,
            seed = seed,
            nsfw = nsfw,
            censorNsfw = censorNsfw,
            hiresFix = hiresFix,
            faceFixer = faceFixer,
            hasFaceFixer = hasFaceFixer,
            faceFixerStrength = floatParam("facefixer_strength"),
            upscaler = upscaler,
            hasUpscaler = hasUpscaler,
            stripBackground = stripBg,
            omittedFields = omitted,
        )
    }
}

object NavigationBarPolicy {
    val DEFAULT_DESTINATIONS: List<ActivityDestination> = listOf(
        ActivityDestination.MAIN,
        ActivityDestination.IMAGE_GEN,
        ActivityDestination.GALLERY,
        ActivityDestination.USER,
        ActivityDestination.SETTINGS,
    )

    val CUSTOMIZABLE_DESTINATIONS: List<ActivityDestination> = listOf(
        ActivityDestination.MAIN,
        ActivityDestination.IMAGE_GEN,
        ActivityDestination.GALLERY,
        ActivityDestination.USER,
        ActivityDestination.SETTINGS,
        ActivityDestination.MODELS,
        ActivityDestination.STYLES,
        ActivityDestination.WORKERS,
        ActivityDestination.USER_LOOKUP,
    )

    val REQUIRED_ANCHORS: Set<ActivityDestination> = setOf(
        ActivityDestination.MAIN,
        ActivityDestination.SETTINGS,
    )

    fun normalizeDestinations(destinations: Collection<ActivityDestination>?): List<ActivityDestination> {
        if (destinations.isNullOrEmpty()) return DEFAULT_DESTINATIONS
        val allowed = destinations.toSet()
        val ordered = CUSTOMIZABLE_DESTINATIONS.filter { it in allowed }
        if (ordered.isEmpty()) return DEFAULT_DESTINATIONS
        return if (ordered.any { it in REQUIRED_ANCHORS }) {
            ordered
        } else {
            CUSTOMIZABLE_DESTINATIONS.filter { it in allowed || it == ActivityDestination.SETTINGS }
        }
    }

    fun normalizeKeys(routeKeys: Collection<String>?): List<ActivityDestination> {
        if (routeKeys.isNullOrEmpty()) return DEFAULT_DESTINATIONS
        val byKey = CUSTOMIZABLE_DESTINATIONS.associateBy { it.routeKey }
        return normalizeDestinations(routeKeys.mapNotNull { byKey[it.trim()] })
    }

    fun canRemove(current: Collection<ActivityDestination>, candidate: ActivityDestination): Boolean {
        val normalized = normalizeDestinations(current)
        if (candidate !in normalized) return true
        val remaining = normalized.filterNot { it == candidate }
        return remaining.any { it in REQUIRED_ANCHORS }
    }

    fun toggle(current: Collection<ActivityDestination>, candidate: ActivityDestination): List<ActivityDestination> {
        val normalized = normalizeDestinations(current)
        return if (candidate in normalized) {
            if (!canRemove(normalized, candidate)) normalized
            else normalizeDestinations(normalized.filterNot { it == candidate })
        } else {
            if (candidate !in CUSTOMIZABLE_DESTINATIONS) normalized
            else normalizeDestinations(normalized + candidate)
        }
    }
}

enum class AuthMode {
    ANONYMOUS,
    USER_KEY,
    SHARED_KEY,
    ;

    companion object {
        private val GUID_REGEX =
            Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$", RegexOption.IGNORE_CASE)

        fun inferFromKey(key: String): AuthMode {
            val trimmed = key.trim()
            return when {
                trimmed.isEmpty() || trimmed == "0000000000" -> ANONYMOUS
                GUID_REGEX.matches(trimmed) -> SHARED_KEY
                else -> USER_KEY
            }
        }
    }
}

enum class ModelSelectionDispatchMode(override val storageKey: String, val label: String) : StorageKeyed {
    HORDE_CHOSEN("horde_chosen", "Chosen by Horde"),
    APP_CHOSEN("app_chosen", "Chosen by App");

    companion object {
        fun fromKey(key: String?): ModelSelectionDispatchMode =
            enumFromStorageKey(key, HORDE_CHOSEN)
    }
}

@Serializable
data class UserModelPreset(
    val steps: Int = 30,
    val cfg: Float? = null,
    val sampler: String = "k_euler",
    val scheduler: String = "normal",
    val clipSkip: Int = 1,
    val width: Int? = null,
    val height: Int? = null,
)

object ModelPresetResolver {
    fun normalizeModelKey(name: String): String = name.trim().lowercase(java.util.Locale.ROOT)

    fun resolvePreset(
        chosenModel: HordeModel,
        modelPresets: Map<String, UserModelPreset>,
        categoryPresets: Map<ModelBaselineKind, UserModelPreset>,
        legacyModelDefaults: Map<String, UserModelPreset> = emptyMap(),
    ): UserModelPreset? {
        val norm = normalizeModelKey(chosenModel.name)
        modelPresets.entries.firstOrNull { normalizeModelKey(it.key) == norm }?.value?.let { return it }
        legacyModelDefaults.entries.firstOrNull { normalizeModelKey(it.key) == norm }?.value?.let { return it }
        val kind = ModelBaselines.classifyModel(chosenModel)
        return categoryPresets[kind]
    }

    fun pickCandidateModel(
        candidateNames: List<String>,
        availableModels: List<HordeModel>,
        random: kotlin.random.Random = kotlin.random.Random.Default,
        excludeModel: String? = null,
    ): Pair<String, HordeModel?> {
        if (candidateNames.isEmpty()) return "" to null
        val byNorm = availableModels.associateBy { normalizeModelKey(it.name) }
        val candidates = candidateNames.map { name -> name to byNorm[normalizeModelKey(name)] }
        val activePool = candidates.filter { (_, model) -> (model?.workers ?: 0) > 0 }
        val basePool = activePool.ifEmpty { candidates }
        val excludedNorm = excludeModel?.trim()?.takeIf { it.isNotEmpty() }?.let(::normalizeModelKey)
        val pool = if (excludedNorm != null && basePool.size > 1) {
            basePool.filterNot { (name, _) -> normalizeModelKey(name) == excludedNorm }.ifEmpty { basePool }
        } else {
            basePool
        }
        return pool[random.nextInt(pool.size)]
    }
}

enum class MultiModelDispatchMode(override val storageKey: String, val label: String) : StorageKeyed {
    COMBINED("combined", "Any selected model"),
    FAN_OUT("fan_out", "One request per model"),
    ;

    companion object {
        fun fromKey(key: String?): MultiModelDispatchMode =
            enumFromStorageKey(key, COMBINED)
    }
}

enum class LauncherIconChoice(
    override val storageKey: String,
    val aliasClassSuffix: String,
    val displayName: String,
    val subtitle: String,
) : StorageKeyed {
    SLIME_PENCIL("slime_pencil", ".LauncherSlimePencil", "Slime Pencil", "Default"),
    ROBOT_PLACEHOLDER("robot_placeholder", ".LauncherRobot", "Robot", "Classic"),
    HORDE_HAIDRA("horde_haidra", ".LauncherHaidra", "Haidra", "Logo"),
    CRYSTAL_ORB("crystal_orb", ".LauncherCrystalOrb", "Crystal Orb", "Glowing"),
    SLIME_CUBE("slime_cube", ".LauncherSlimeCube", "Slime Cube", "Purple"),
    SKULL_BUCKET("skull_bucket", ".LauncherSkullBucket", "Skull Bucket", "Cyan"),
    SLIME_MOUNTAIN("slime_mountain", ".LauncherSlimeMountain", "Prism Slime", "Neon"),
    SLIME_CAMERA("slime_camera", ".LauncherSlimeCamera", "Slime Camera", "Retro"),
    RAINBOW_CLOUD("rainbow_cloud", ".LauncherRainbowCloud", "Cloud Frame", "Pastel"),
    SUNSET_GEAR("sunset_gear", ".LauncherSunsetGear", "Sunset Gear", "Gradient"),
    PAINT_FRAME("paint_frame", ".LauncherPaintFrame", "Paint Frame", "Drips"),
    MAGIC_CAULDRON("magic_cauldron", ".LauncherMagicCauldron", "Cauldron", "Violet"),
    ;

    val settingsLabel: String
        get() = when (this) {
            SLIME_PENCIL -> "Slime Pencil (Default)"
            HORDE_HAIDRA -> "Haidra Logo"
            else -> displayName
        }

    companion object {
        fun fromKey(key: String?): LauncherIconChoice =
            enumFromStorageKey(key, SLIME_PENCIL)
    }
}

enum class GenerateButtonPlacement(override val storageKey: String, val label: String) : StorageKeyed {
    SCROLLING("scrolling", "Inline"),
    TOP("top", "Pin Top"),
    BOTTOM("bottom", "Pin Bottom"),
    ;

    companion object {
        fun fromKey(key: String?): GenerateButtonPlacement =
            enumFromStorageKey(key, SCROLLING)
    }
}

enum class StorageMode(override val storageKey: String) : StorageKeyed {
    DOWNLOADS("downloads"),
    SAF("saf"),
    ;

    companion object {
        fun fromKey(key: String?): StorageMode =
            enumFromStorageKey(key, DOWNLOADS)
    }
}

enum class BackgroundCollectorAutoMode(override val storageKey: String, val label: String) : StorageKeyed {
    NO("no", "No"),
    YES("yes", "Yes"),
    REMEMBER_LAST("last", "Last State"),
    ;

    fun resolveInitialEnabled(lastEnabled: Boolean): Boolean = when (this) {
        YES -> true
        NO -> false
        REMEMBER_LAST -> lastEnabled
    }

    companion object {
        fun fromKey(key: String?): BackgroundCollectorAutoMode =
            enumFromStorageKey(key, NO)
    }
}

enum class ShareMetadataPreference(override val storageKey: String, val label: String) : StorageKeyed {
    ASK("ask", "Ask every time"),
    ALWAYS_INCLUDE("include", "Include metadata"),
    ALWAYS_STRIP("strip", "Strip metadata"),
    ;

    companion object {
        fun fromKey(key: String?): ShareMetadataPreference =
            enumFromStorageKey(key, ASK)
    }
}

enum class GalleryDeleteImagePreference(
    override val storageKey: String,
    val label: String,
) : StorageKeyed {
    ASK("ask", "Ask every time"),
    REMOVE_ONLY("remove_only", "Remove only (no prompt)"),
    DELETE_FILE("delete_file", "Delete file (no prompt)"),
    ;

    val skipsConfirmation: Boolean
        get() = this != ASK

    val defaultDeleteFile: Boolean
        get() = this != REMOVE_ONLY

    companion object {
        fun fromKey(key: String?): GalleryDeleteImagePreference =
            enumFromStorageKey(key, ASK)

        fun fromChoice(alsoDeleteFile: Boolean): GalleryDeleteImagePreference =
            if (alsoDeleteFile) DELETE_FILE else REMOVE_ONLY
    }
}

enum class GalleryNsfwDisplayMode(override val storageKey: String, val label: String) : StorageKeyed {
    SHOW_ALL("show_all", "Show all"),
    BLUR("blur", "Blur NSFW"),
    HIDE("hide", "Hide NSFW"),
    ;

    fun next(): GalleryNsfwDisplayMode = when (this) {
        BLUR -> HIDE
        HIDE -> SHOW_ALL
        SHOW_ALL -> BLUR
    }

    companion object {
        fun fromKey(key: String?): GalleryNsfwDisplayMode =
            enumFromStorageKey(key, BLUR)
    }
}

object CivitaiPreviewDisplayPolicy {
    fun visiblePreviews(
        previews: List<CivitaiPreview>,
        mode: GalleryNsfwDisplayMode,
    ): List<CivitaiPreview> = if (mode == GalleryNsfwDisplayMode.HIDE) {
        previews.filterNot { it.isMature }
    } else {
        previews
    }

    fun shouldBlur(
        preview: CivitaiPreview,
        mode: GalleryNsfwDisplayMode,
        revealedPreviewUrls: Set<String>,
    ): Boolean = preview.isMature &&
        mode == GalleryNsfwDisplayMode.BLUR &&
        preview.url !in revealedPreviewUrls
}

object HordeNsfwDetector {
    private val TOP_LEVEL_NSFW_KEYS = listOf("nsfw", "is_nsfw", "isNsfw", "nsfw_detected")
    private val SAFETY_METADATA_TYPES = setOf(
        "nsfw",
        "safety",
        "nsfw_check",
        "safety_check",
        "nsfw_detection",
        "safety_checker",
        "rating",
        "content_rating",
        "classification",
    )
    private val EXPLICIT_FALSE_VALUES = setOf("false", "0", "no", "safe", "sfw", "clean", "none", "ok")
    private val TRUTHY_NSFW_VALUES = setOf(
        "true",
        "1",
        "yes",
        "nsfw",
        "detected",
        "flagged",
        "explicit",
        "mature",
        "adult",
        "r18",
        "unsafe",
    )

    fun isTruthyNsfwFlag(raw: String?): Boolean {
        val norm = raw?.trim()?.lowercase() ?: return false
        return norm in TRUTHY_NSFW_VALUES
    }

    fun isNsfwGenMetadataEntry(type: String, value: String): Boolean {
        val typeNorm = type.trim().lowercase()
        val valNorm = value.trim().lowercase()
        // Ignore "censorship" metadata entries: censorship tags represent discarded placeholders or
        // filter actions rather than API NSFW classification of a saved image.
        if (typeNorm == "censorship") return false
        if (typeNorm == "nsfw") {
            if (valNorm in EXPLICIT_FALSE_VALUES) return false
            return valNorm.isEmpty() || valNorm in TRUTHY_NSFW_VALUES
        }
        if (typeNorm == "information") {
            return valNorm == "nsfw"
        }
        if (typeNorm in SAFETY_METADATA_TYPES) {
            return valNorm in TRUTHY_NSFW_VALUES
        }
        return false
    }

    fun isNsfwJsonObject(root: JsonObject): Boolean {
        for (key in TOP_LEVEL_NSFW_KEYS) {
            val elem = root[key] ?: continue
            if (elem.primitiveBooleanOrNull() == true) return true
            if (isTruthyNsfwFlag(elem.primitiveContentOrNull())) return true
        }
        val genMeta = root.arrayOrNull("gen_metadata") ?: root.arrayOrNull("genMetadata") ?: return false
        for (item in genMeta) {
            val obj = item.jsonObjectOrNull() ?: continue
            val type = obj.stringOrNull("type").orEmpty()
            val value = obj.stringOrNull("value").orEmpty()
            if (isNsfwGenMetadataEntry(type, value)) return true
        }
        return false
    }

    fun isNsfwStatusJson(statusMetadataJson: String): Boolean {
        val root = HordeJson.parseObjectOrNull(statusMetadataJson) ?: return false
        if (isNsfwJsonObject(root)) return true
        val nestedResponse = root["generation_response"].jsonObjectOrNull()
        return nestedResponse != null && isNsfwJsonObject(nestedResponse)
    }
}

enum class SliderZone {
    NORMAL,
    YELLOW,
    RED,
}

enum class LoraTriggerMode {
    CUSTOM,
    ALL,
    RANDOM,
}

enum class PromptTarget(val apiValue: String) {
    PROMPT("prompt"),
    NEGPROMPT("negprompt"),
}

enum class TiInjectMode(val apiValue: String) {
    NONE("none"),
    PROMPT("prompt"),
    NEGPROMPT("negprompt"),
}

enum class DimensionLockPolicy {
    UNSET,
    SOFT_LOCKED,
    HARD_LOCKED,
}

enum class StyleFieldLock {
    MODEL,
    STEPS,
    CFG,
    SAMPLER,
    SCHEDULER,
    CLIP_SKIP,
    WIDTH,
    HEIGHT,
    @Deprecated("Use WIDTH and/or HEIGHT")
    SIZE,
}

data class HordeModel(
    val name: String,
    val baseline: String,
    val workers: Int,
    val queued: Int = 0,
    val etaSeconds: Int = 0,
    val defaultSteps: Int = 30,
    val defaultSampler: String = "k_euler",
    val defaultScheduler: String = "normal",
    val defaultClipSkip: Int = 1,
    val suggestedMinSteps: Int = 10,
    val suggestedMaxSteps: Int = 50,
    val suggestedMinCfg: Float = 3f,
    val suggestedMaxCfg: Float = 12f,
    val suggestedWidth: Int = 1024,
    val suggestedHeight: Int = 1024,
    val previewImageUrls: List<String> = emptyList(),
    val showcaseText: String = "",
    val description: String = "",
    val modelStyle: String = "",
    val tags: List<String> = emptyList(),
    val availabilityKnown: Boolean = true,
    val homepage: String = "",
    val version: String = "",
    val nsfw: Boolean = false,
    val inpainting: Boolean = false,
    val triggers: List<String> = emptyList(),
    val isPending: Boolean = false,
)

@Serializable
data class HordeStyleLoraParam(
    val name: String,
    val modelStrength: Float? = null,
    val clipStrength: Float? = null,
    val isVersion: Boolean? = null,
    val injectTrigger: String? = null,
    val injectTriggerTarget: String? = null,
)

@Serializable
data class HordeStyleTiParam(
    val name: String,
    val strength: Float? = null,
    val injectTi: String? = null,
)

data class HordeStyle(
    val id: String,
    val name: String,
    val source: String,
    val model: String? = null,
    val promptTemplate: String = "{p}",
    val negativeTemplate: String = "{np}",
    val steps: Int? = null,
    val cfg: Float? = null,
    val sampler: String? = null,
    val scheduler: String? = null,
    val clipSkip: Int? = null,
    val width: Int? = null,
    val height: Int? = null,
    val lockedFields: Set<StyleFieldLock> = emptySet(),
    val previewImageUrl: String? = null,
    val previewImageUrls: List<String> = emptyList(),
    val rawPromptTemplate: String? = null,
    val categories: List<String> = emptyList(),
    val creator: String? = null,
    val isUserCreated: Boolean = false,
    val inApi: Boolean = false,
    val inRepo: Boolean = false,
    val repositoryUrl: String? = null,
    val modelOverrideSupported: Boolean? = null,
    val loras: List<HordeStyleLoraParam> = emptyList(),
    val tis: List<HordeStyleTiParam> = emptyList(),
) {
    fun hasValidWidth(): Boolean = width != null && width > 0
    fun hasValidHeight(): Boolean = height != null && height > 0
    fun hasValidDimensions(): Boolean = hasValidWidth() && hasValidHeight()
}

@Serializable
data class CivitaiVersion(
    val id: Long,
    val name: String,
    val baseModel: String,
    val trainedWords: List<String> = emptyList(),
    val sizeKb: Double? = null,
    val description: String = "",
    val previews: List<CivitaiPreview> = emptyList(),
)

@Serializable
data class CivitaiPreview(
    val url: String,
    val isMature: Boolean,
    val width: Int? = null,
    val height: Int? = null,
    val imageId: Long? = null,
    val metadata: CivitaiImageMetadata? = null,
    val metaUnavailable: Boolean = false,
    val mediaType: String? = null,
    val thumbnailUrl: String? = null,
) {
    val isVideo: Boolean
        get() = CivitaiMediaHelper.isVideoPreview(url = url, type = mediaType)

    val displayThumbnailUrl: String
        get() = thumbnailUrl?.takeIf { it.isNotBlank() }
            ?: CivitaiMediaHelper.resolveStillThumbnailUrl(url = url, type = mediaType)
}

@Serializable
data class AttachedLora(
    val id: String,
    val modelId: Long,
    val name: String,
    val versionName: String,
    val modelVersionId: Long,
    val strengthModel: Float = 1.0f,
    val strengthClip: Float = 1.0f,
    val baseModel: String = "SDXL 1.0",
    val trainedWords: List<String> = emptyList(),
    val useApiTrigger: Boolean = false,
    val triggerTarget: PromptTarget = PromptTarget.PROMPT,
    val triggerMode: LoraTriggerMode = LoraTriggerMode.CUSTOM,
    val selectedTriggers: List<String> = emptyList(),
    val versions: List<CivitaiVersion> = emptyList(),
    val previews: List<CivitaiPreview> = emptyList(),
    val description: String = "",
    val isNsfw: Boolean = false,
    val useModelId: Boolean = false,
) {
    val selectedVersion: CivitaiVersion?
        get() = versions.firstOrNull { it.id == modelVersionId }

    fun previewsForSelectedVersion(): List<CivitaiPreview> =
        selectedVersion?.previews?.ifEmpty { null } ?: previews
}

@Serializable
data class AttachedTi(
    val id: String,
    val modelId: Long,
    val modelVersionId: Long,
    val name: String,
    val versionLabel: String,
    val strength: Float = 1.0f,
    val injectTi: TiInjectMode = TiInjectMode.NEGPROMPT,
    val lastTarget: PromptTarget = PromptTarget.NEGPROMPT,
    val baseModel: String = "SD 1.5",
    val description: String = "",
    val isNsfw: Boolean = false,
    val versions: List<CivitaiVersion> = emptyList(),
    val previews: List<CivitaiPreview> = emptyList(),
) {
    val selectedVersion: CivitaiVersion?
        get() = versions.firstOrNull { it.id == modelVersionId }

    fun previewsForDisplay(): List<CivitaiPreview> =
        selectedVersion?.previews?.ifEmpty { null } ?: previews
}

data class CivitaiSearchPageCursor(
    val cursor: String? = null,
    val page: Int? = null,
) {
    val stableKey: String
        get() = when {
            !cursor.isNullOrBlank() -> "cursor:${cursor.trim()}"
            page != null -> "page:$page"
            else -> ""
        }

    val isValid: Boolean
        get() = !cursor.isNullOrBlank() || (page != null && page > 0)
}

data class CivitaiAssetSearchPage<T>(
    val items: List<T> = emptyList(),
    val nextPageToken: CivitaiSearchPageCursor? = null,
    val currentPage: Int? = null,
    val totalPages: Int? = null,
    val errorMessage: String? = null,
) {
    val hasMore: Boolean
        get() = nextPageToken != null
}

enum class AssetFavoriteType {
    LORA,
    TEXTUAL_INVERSION;

    companion object {
        fun fromStorage(raw: String?): AssetFavoriteType =
            enumFromStorageName(raw, LORA, ignoreCase = true)
    }
}

sealed interface AssetFavorite {
    val id: String
    val type: AssetFavoriteType
    val modelId: Long
    val modelVersionId: Long
    val name: String
    val assetName: String
    val versionLabel: String
    val baseModel: String
    val sourceUrl: String
    val createdAtMillis: Long
    val sortOrder: Int
    val isAvailable: Boolean
    val isNsfw: Boolean
    val displayInStudio: Boolean

    @Serializable
    data class Lora(
        override val id: String,
        override val modelId: Long,
        override val modelVersionId: Long,
        override val name: String,
        override val assetName: String,
        override val versionLabel: String,
        override val baseModel: String = "",
        val strengthModel: Float = 1.0f,
        val strengthClip: Float = 1.0f,
        override val sourceUrl: String = "",
        override val createdAtMillis: Long = 0L,
        override val sortOrder: Int = 0,
        override val isAvailable: Boolean = true,
        override val isNsfw: Boolean = false,
        override val displayInStudio: Boolean = false,
    ) : AssetFavorite {
        override val type: AssetFavoriteType get() = AssetFavoriteType.LORA
    }

    @Serializable
    data class TextualInversion(
        override val id: String,
        override val modelId: Long,
        override val modelVersionId: Long = 0L,
        override val name: String,
        override val assetName: String,
        override val versionLabel: String = "",
        override val baseModel: String = "",
        val triggerText: String = "",
        val strength: Float = 1.0f,
        override val sourceUrl: String = "",
        override val createdAtMillis: Long = 0L,
        override val sortOrder: Int = 0,
        override val isAvailable: Boolean = true,
        override val isNsfw: Boolean = false,
        override val displayInStudio: Boolean = false,
    ) : AssetFavorite {
        override val type: AssetFavoriteType get() = AssetFavoriteType.TEXTUAL_INVERSION
    }
}

object AssetFavoritePolicy {
    fun isWeightValid(value: Float): Boolean =
        value.isFinite() && value in SliderMath.STRENGTH_SLIDER_MIN..SliderMath.STRENGTH_SLIDER_MAX

    fun sanitizeStrength(raw: Float, fallback: Float): Float =
        if (raw.isFinite()) {
            raw.coerceIn(SliderMath.STRENGTH_SLIDER_MIN, SliderMath.STRENGTH_SLIDER_MAX)
        } else {
            fallback
        }

    fun validate(favorite: AssetFavorite): Result<AssetFavorite> = runCatching {
        val cleanName = favorite.name.trim()
        require(cleanName.isNotBlank()) { "Favorite name cannot be empty" }
        when (favorite) {
            is AssetFavorite.Lora -> {
                require(favorite.modelId > 0L) { "Favorite LoRA must reference a valid model ID" }
                require(isWeightValid(favorite.strengthModel)) {
                    "Model weight must be between ${SliderMath.STRENGTH_SLIDER_MIN} and ${SliderMath.STRENGTH_SLIDER_MAX}"
                }
                require(isWeightValid(favorite.strengthClip)) {
                    "CLIP weight must be between ${SliderMath.STRENGTH_SLIDER_MIN} and ${SliderMath.STRENGTH_SLIDER_MAX}"
                }
                favorite.copy(name = cleanName)
            }
            is AssetFavorite.TextualInversion -> {
                require(favorite.modelId > 0L) { "Favorite embedding must reference a valid model ID" }
                require(isWeightValid(favorite.strength)) {
                    "Embedding strength must be between ${SliderMath.STRENGTH_SLIDER_MIN} and ${SliderMath.STRENGTH_SLIDER_MAX}"
                }
                favorite.copy(
                    name = cleanName,
                    triggerText = favorite.triggerText.trim(),
                )
            }
        }
    }

    fun identityKey(type: AssetFavoriteType, modelId: Long, modelVersionId: Long): String =
        "${type.name}:$modelId:$modelVersionId"

    fun deduplicate(favorites: List<AssetFavorite>): List<AssetFavorite> {
        val seen = HashSet<String>(favorites.size)
        return favorites.filter { fav ->
            seen.add(identityKey(fav.type, fav.modelId, fav.modelVersionId))
        }
    }

    fun filterFavorites(
        favorites: List<AssetFavorite>,
        typeFilter: AssetFavoriteType? = null,
        nsfwFilter: TriStateNsfwFilter = TriStateNsfwFilter.BOTH,
        query: String = "",
        displayInStudioOnly: Boolean = false,
        allBaseModels: Boolean = true,
        baseModelGroupIds: Set<String> = emptySet(),
        baseModelGroups: List<CivitaiBaseModelGroup> = emptyList(),
    ): List<AssetFavorite> {
        val matchingBaseModels = baseModelGroups
            .filter { it.id in baseModelGroupIds }
            .flatMap { it.apiValues }
        return favorites.filter { fav ->
            val displayOk = !displayInStudioOnly || fav.displayInStudio
            val baseModelOk = allBaseModels || baseModelGroupIds.isEmpty() ||
                matchingBaseModels.any { it.equals(fav.baseModel, ignoreCase = true) }
            val q = query.trim()
            val typeOk = typeFilter == null || fav.type == typeFilter
            val nsfwOk = nsfwFilter.matches(fav.isNsfw)
            val queryOk = q.isEmpty() ||
                fav.name.contains(q, ignoreCase = true) ||
                fav.assetName.contains(q, ignoreCase = true) ||
                fav.modelId.toString().contains(q) ||
                (fav is AssetFavorite.TextualInversion && fav.triggerText.contains(q, ignoreCase = true))
            typeOk && nsfwOk && queryOk && displayOk && baseModelOk
        }
    }

    fun isAvailableInCatalog(
        favorite: AssetFavorite,
        catalogLoras: List<AttachedLora>,
        catalogTis: List<AttachedTi> = emptyList(),
    ): Boolean {
        if (!favorite.isAvailable || favorite.modelId <= 0L) return false
        return when (favorite) {
            is AssetFavorite.Lora -> {
                val matched = catalogLoras.firstOrNull { it.modelId == favorite.modelId }
                if (matched != null && matched.versions.isNotEmpty()) {
                    matched.versions.any { it.id == favorite.modelVersionId }
                } else {
                    true
                }
            }
            is AssetFavorite.TextualInversion -> {
                val matched = catalogTis.firstOrNull { it.modelId == favorite.modelId }
                if (matched != null && favorite.modelVersionId > 0L && matched.modelVersionId > 0L) {
                    // Only flag unavailable if explicitly marked unavailable; TI catalogs only list one active version
                    favorite.isAvailable
                } else {
                    true
                }
            }
        }
    }

    fun resolveLoraDetailTarget(
        favorite: AssetFavorite.Lora,
        attachedLoras: List<AttachedLora>,
        catalogLoras: List<AttachedLora>,
    ): AttachedLora {
        val attachedMatch = attachedLoras.firstOrNull {
            it.modelId == favorite.modelId && it.modelVersionId == favorite.modelVersionId
        }
        if (attachedMatch != null) return attachedMatch

        val catalogMatch = catalogLoras.firstOrNull {
            it.modelId == favorite.modelId &&
                (it.modelVersionId == favorite.modelVersionId || it.versions.any { v -> v.id == favorite.modelVersionId })
        }
        if (catalogMatch != null) {
            val matchedVersion = catalogMatch.versions.firstOrNull { it.id == favorite.modelVersionId }
            val resolvedVersionId = if (favorite.modelVersionId > 0L) favorite.modelVersionId else catalogMatch.modelVersionId
            return catalogMatch.copy(
                id = "lora_${favorite.modelId}_$resolvedVersionId",
                modelVersionId = resolvedVersionId,
                versionName = matchedVersion?.name ?: favorite.versionLabel.ifBlank { catalogMatch.versionName },
                baseModel = matchedVersion?.baseModel ?: favorite.baseModel.ifBlank { catalogMatch.baseModel },
                trainedWords = matchedVersion?.trainedWords?.ifEmpty { catalogMatch.trainedWords } ?: catalogMatch.trainedWords,
                previews = matchedVersion?.previews?.ifEmpty { catalogMatch.previews } ?: catalogMatch.previews,
                strengthModel = favorite.strengthModel,
                strengthClip = favorite.strengthClip,
                isNsfw = catalogMatch.isNsfw || favorite.isNsfw,
            )
        }

        return AttachedLora(
            id = "lora_${favorite.modelId}_${favorite.modelVersionId}",
            modelId = favorite.modelId,
            name = favorite.assetName.ifBlank { favorite.name },
            versionName = favorite.versionLabel.ifBlank {
                if (favorite.modelVersionId > 0L) "v${favorite.modelVersionId}" else ""
            },
            modelVersionId = favorite.modelVersionId,
            strengthModel = favorite.strengthModel,
            strengthClip = favorite.strengthClip,
            baseModel = favorite.baseModel.ifBlank { "SDXL 1.0" },
            isNsfw = favorite.isNsfw,
        )
    }

    fun resolveTiDetailTarget(
        favorite: AssetFavorite.TextualInversion,
        attachedTis: List<AttachedTi>,
        catalogTis: List<AttachedTi>,
    ): AttachedTi {
        val attachedMatch = attachedTis.firstOrNull { it.modelId == favorite.modelId }
        if (attachedMatch != null) return attachedMatch

        val catalogMatch = catalogTis.firstOrNull { it.modelId == favorite.modelId }
        if (catalogMatch != null) {
            val resolvedVersionId = if (favorite.modelVersionId > 0L) favorite.modelVersionId else catalogMatch.modelVersionId
            return catalogMatch.copy(
                id = "ti_${favorite.modelId}_$resolvedVersionId",
                modelVersionId = resolvedVersionId,
                versionLabel = favorite.versionLabel.ifBlank { catalogMatch.versionLabel },
                baseModel = favorite.baseModel.ifBlank { catalogMatch.baseModel },
                strength = favorite.strength,
                isNsfw = catalogMatch.isNsfw || favorite.isNsfw,
            )
        }

        return AttachedTi(
            id = "ti_${favorite.modelId}_${favorite.modelVersionId}",
            modelId = favorite.modelId,
            modelVersionId = favorite.modelVersionId,
            name = favorite.assetName.ifBlank { favorite.name },
            versionLabel = favorite.versionLabel,
            strength = favorite.strength,
            injectTi = TiInjectMode.PROMPT,
            baseModel = favorite.baseModel.ifBlank { "SD 1.5" },
            isNsfw = favorite.isNsfw,
        )
    }
}

object StylesRepoListPolicy {
    fun move(urls: List<String>, fromIndex: Int, toIndex: Int): List<String> {
        if (fromIndex == toIndex || fromIndex !in urls.indices || toIndex !in urls.indices) {
            return urls
        }
        val mutable = urls.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        return mutable
    }

    fun moveBy(urls: List<String>, index: Int, delta: Int): List<String> =
        move(urls, fromIndex = index, toIndex = index + delta)

    fun promoteToPrimary(urls: List<String>, index: Int): List<String> =
        move(urls, fromIndex = index, toIndex = 0)
}

data class CivitaiBaseModelGroup(
    val id: String,
    val label: String,
    val apiValues: List<String>,
)

@Serializable
data class RequestWarning(
    val code: String = "",
    val message: String = "",
)

data class HordeJob(
    val id: String,
    val requestId: String,
    val prompt: String,
    val negativePrompt: String,
    val models: List<String>,
    val status: JobStatus,
    val waitTimeSeconds: Int,
    val queuePosition: Int,
    val finished: Int,
    val processing: Int,
    val total: Int,
    val submittedPayloadJson: String,
    val errorMessage: String? = null,
    val createdAtMillis: Long = 0L,
    val warnings: List<RequestWarning> = emptyList(),
    val seed: String = "",
    val styleId: String? = null,
    val styleName: String? = null,
    val rawPrompt: String? = null,
    val rawNegativePrompt: String? = null,
    val authSource: JobAuthSource = JobAuthSource.USER,
) {
    val hasNoAvailableWorkerWarning: Boolean
        get() = warnings.any { it.code.equals("NoAvailableWorker", ignoreCase = true) }
}

enum class JobStatus {
    LOCAL_QUEUED,
    QUEUED,
    WAITING_IMPOSSIBLE,
    PROCESSING,
    PAUSED,
    UNOBSERVABLE,
    COMPLETED,
    CANCELLED_PARTIAL,
    FAILED,
    EXPIRED,
    ;

    val isTerminal: Boolean
        get() = this == COMPLETED || this == CANCELLED_PARTIAL || this == FAILED || this == EXPIRED

    val isRunnable: Boolean
        get() = this == LOCAL_QUEUED ||
            this == QUEUED ||
            this == WAITING_IMPOSSIBLE ||
            this == PROCESSING ||
            this == UNOBSERVABLE

    val isActiveInQueue: Boolean
        get() = isRunnable || this == PAUSED

    val isError: Boolean
        get() = this == FAILED || this == EXPIRED

    fun galleryCategory(hasRequestId: Boolean): GalleryStatusCategory? =
        when (this) {
            LOCAL_QUEUED -> GalleryStatusCategory.LOCALLY_QUEUED
            PAUSED -> if (!hasRequestId) GalleryStatusCategory.LOCALLY_QUEUED else GalleryStatusCategory.SENT_TO_SERVER
            QUEUED, WAITING_IMPOSSIBLE, PROCESSING, UNOBSERVABLE -> GalleryStatusCategory.SENT_TO_SERVER
            FAILED, EXPIRED -> GalleryStatusCategory.ERRORS
            COMPLETED, CANCELLED_PARTIAL -> null
        }

    companion object {
        fun fromStorage(raw: String?): JobStatus =
            enumFromStorageName(raw, QUEUED)
    }
}

data class SavedImage(
    val id: String,
    val requestId: String,
    val generationId: String,
    val fileUri: String,
    val prompt: String,
    val negativePrompt: String,
    val model: String,
    val seed: String,
    val steps: Int,
    val cfg: Float,
    val clipSkip: Int,
    val sampler: String,
    val scheduler: String,
    val width: Int,
    val height: Int,
    val destinationLabel: String,
    val isFavorite: Boolean,
    val partialFromCancel: Boolean,
    val requestJson: String,
    val statusMetadataJson: String,
    val createdAtMillis: Long,
    val styleId: String? = null,
    val styleName: String? = null,
    val rawPrompt: String? = null,
    val rawNegativePrompt: String? = null,
    val apiNsfw: Boolean = false,
    val nsfwOverride: Boolean? = null,
) {
    val effectiveIsNsfw: Boolean
        get() = nsfwOverride ?: (apiNsfw || HordeNsfwDetector.isNsfwStatusJson(statusMetadataJson))
}

data class PromptRecord(
    val id: String,
    val title: String?,
    val prompt: String,
    val negativePrompt: String,
    val model: String,
    val steps: Int,
    val cfg: Float,
    val clipSkip: Int,
    val sampler: String,
    val scheduler: String,
    val timestampMillis: Long,
    val isFavorite: Boolean,
    val requestJson: String = "{}",
    val styleId: String? = null,
    val rawPrompt: String? = null,
    val rawNegativePrompt: String? = null,
)

data class UserKudosBreakdown(
    val accumulated: Double? = null,
    val gifted: Double? = null,
    val donated: Double? = null,
    val admin: Double? = null,
    val received: Double? = null,
    val recurring: Double? = null,
    val awarded: Double? = null,
    val styled: Double? = null,
)

data class UserStyleRef(
    val id: String,
    val name: String,
    val type: String = "image",
)

data class UserThingRecord(
    val megapixelsteps: Double? = null,
    val tokens: Long? = null,
    val requests: Long? = null,
)

data class UserAmountRecord(
    val image: Long? = null,
    val text: Long? = null,
    val interrogation: Long? = null,
)

data class UserAllRecords(
    val usage: UserThingRecord? = null,
    val contribution: UserThingRecord? = null,
    val fulfillment: UserAmountRecord? = null,
    val request: UserAmountRecord? = null,
    val style: UserAmountRecord? = null,
)

data class UserStatsSummary(
    val authMode: AuthMode,
    val username: String? = null,
    val trusted: Boolean = false,
    val kudos: Double = 0.0,
    val recordsRequests: Long = 0,
    val recordsMegapixelsteps: Double = 0.0,
    val workerCount: Int = 0,
    val contributedMegapixelsteps: Double = 0.0,
    val sharedKeyName: String? = null,
    val sharedKeyRemainingKudos: Long? = null,
    val sharedKeyMaxPixels: Long? = null,
    val sharedKeyMaxSteps: Int? = null,
    val sharedKeyExpiry: String? = null,
    val sharedKeyMaxTextTokens: Int? = null,
    val userId: Long = 0L,
    val concurrency: Int = 0,
    val workerInvited: Int = 0,
    val moderator: Boolean = false,
    val kudosDetails: UserKudosBreakdown? = null,
    val workerIds: List<String> = emptyList(),
    val userStyles: List<UserStyleRef> = emptyList(),
    val sharedKeyIds: List<String> = emptyList(),
    val activeGenerationsCount: Int = 0,
    val monthlyKudosAmount: Int = 0,
    val monthlyKudosLastReceived: String? = null,
    val service: Boolean = false,
    val education: Boolean = false,
    val customizer: Boolean = false,
    val deleted: Boolean = false,
    val pseudonymous: Boolean = false,
    val contact: String? = null,
    val publicWorkers: Boolean = false,
    val accountAgeSeconds: Int = 0,
    val usageMegapixelsteps: Double = 0.0,
    val usageRequests: Long = 0L,
    val contributionsMegapixelsteps: Double = 0.0,
    val contributionsFulfillments: Long = 0L,
    val records: UserAllRecords? = null,
    val evaluatingKudos: Double? = null,
    val flagged: Boolean? = null,
    val vpn: Boolean? = null,
    val special: Boolean? = null,
    val suspicious: Int? = null,
    val adminComment: String? = null,
    val proxyPasskey: String? = null,
    val usageMultiplier: Double? = null,
    val proxiedConcurrency: Int? = null,
    val isOwnProfile: Boolean = true,
    val workersVisible: Boolean? = null,
    val fieldPresence: UserProfileFieldPresence = UserProfileFieldPresence(),
)

data class UserProfileFieldPresence(
    val kudos: Boolean = true,
    val concurrency: Boolean = true,
    val workerInvited: Boolean = true,
    val activeGenerations: Boolean = true,
    val accountAge: Boolean = true,
    val workerCount: Boolean = true,
    val monthlyKudos: Boolean = true,
    val trusted: Boolean = true,
    val moderator: Boolean = true,
    val service: Boolean = true,
    val education: Boolean = true,
    val customizer: Boolean = true,
    val deleted: Boolean = true,
    val pseudonymous: Boolean = true,
    val sharedKeys: Boolean = true,
    val styles: Boolean = true,
    val usage: Boolean = true,
    val usageRequests: Boolean = true,
    val usageMegapixelsteps: Boolean = true,
    val contributions: Boolean = true,
    val contributionsFulfillments: Boolean = true,
    val contributionsMegapixelsteps: Boolean = true,
    val records: Boolean = true,
)

data class UserModerationPatch(
    val username: String? = null,
    val contact: String? = null,
    val publicWorkers: Boolean? = null,
    val kudosDelta: Double? = null,
    val concurrency: Int? = null,
    val proxiedConcurrency: Int? = null,
    val usageMultiplier: Double? = null,
    val workerInvited: Int? = null,
    val monthlyKudos: Int? = null,
    val trusted: Boolean? = null,
    val moderator: Boolean? = null,
    val customizer: Boolean? = null,
    val vpn: Boolean? = null,
    val service: Boolean? = null,
    val education: Boolean? = null,
    val special: Boolean? = null,
    val flagged: Boolean? = null,
    val filtered: Boolean? = null,
    val resetSuspicion: Boolean? = null,
    val generateProxyPasskey: Boolean? = null,
    val adminComment: String? = null,
) {
    fun isEmpty(): Boolean =
        username == null &&
            contact == null &&
            publicWorkers == null &&
            kudosDelta == null &&
            concurrency == null &&
            proxiedConcurrency == null &&
            usageMultiplier == null &&
            workerInvited == null &&
            monthlyKudos == null &&
            trusted == null &&
            moderator == null &&
            customizer == null &&
            vpn == null &&
            service == null &&
            education == null &&
            special == null &&
            flagged == null &&
            filtered == null &&
            resetSuspicion != true &&
            generateProxyPasskey != true &&
            adminComment == null
}

enum class WorkerFilterChip(val label: String, val onlineApiValue: Boolean? = null) {
    ALL("All", null),
    ONLINE("Online", true),
    OFFLINE("Offline", false),
    MAINTENANCE("Maintenance", null),
}

enum class WorkerDirectoryScope(val label: String) {
    ALL_WORKERS("All Workers"),
    MY_WORKERS("My Workers"),
}

enum class WorkerTypeFilter(val label: String, val apiValue: String?) {
    ALL("All", null),
    IMAGE("Image", "image"),
    TEXT("Text", "text"),
    ALCHEMIST("Alchemist", "interrogation"),
}

enum class WorkerSortOption(val label: String, val apiValue: String) {
    UPTIME("Uptime", "uptime"),
    REQUESTS_FULFILLED("Fulfilled", "requests_fulfilled"),
    KUDOS_REWARDS("Kudos", "kudos_rewards"),
    NAME("Name", "name");

    companion object {
        fun fromApiValue(raw: String?): WorkerSortOption {
            val clean = raw?.trim()?.lowercase() ?: return UPTIME
            return entries.firstOrNull { it.apiValue == clean } ?: UPTIME
        }
    }
}

data class WorkerDirectoryQuery(
    val type: String? = null,
    val nameContains: String? = null,
    val online: Boolean? = null,
    val ownerId: Long? = null,
    val teamId: String? = null,
    val model: String? = null,
    val sort: String = WorkerSortOption.UPTIME.apiValue,
)

data class WorkerDirectoryPage(
    val workers: List<HordeWorker> = emptyList(),
    val nextCursor: String? = null,
    val total: Int = 0,
)

data class WorkerDirectoryPagerState(
    val currentPageIndex: Int = 0,
    val pageCursors: List<String?> = listOf(null),
    val cachedPages: Map<Int, WorkerDirectoryPage> = emptyMap(),
) {
    val pageNumber: Int get() = currentPageIndex + 1
    val hasPrevious: Boolean get() = currentPageIndex > 0
    val currentPage: WorkerDirectoryPage? get() = cachedPages[currentPageIndex]
    val nextCursor: String? get() = currentPage?.nextCursor

    fun cursorForPage(pageIndex: Int): String? = pageCursors.getOrNull(pageIndex)

    fun withLoadedPage(pageIndex: Int, page: WorkerDirectoryPage): WorkerDirectoryPagerState {
        val nextCursors = pageCursors.toMutableList()
        while (nextCursors.size <= pageIndex) nextCursors.add(null)
        val trimmedNext = page.nextCursor?.takeIf { it.isNotBlank() }
        if (trimmedNext != null) {
            if (nextCursors.size == pageIndex + 1) {
                nextCursors.add(trimmedNext)
            } else {
                nextCursors[pageIndex + 1] = trimmedNext
            }
        }
        return copy(
            currentPageIndex = pageIndex,
            pageCursors = nextCursors,
            cachedPages = cachedPages + (pageIndex to page),
        )
    }

    fun pageRangeStart(defaultPageSize: Int = 50): Int {
        if (currentPageIndex <= 0) return 1
        var offset = 0
        for (idx in 0 until currentPageIndex) {
            offset += cachedPages[idx]?.workers?.size ?: defaultPageSize
        }
        return offset + 1
    }

    fun contiguousLoadedWorkers(): List<HordeWorker> {
        val combined = mutableListOf<HordeWorker>()
        var idx = 0
        while (true) {
            val page = cachedPages[idx] ?: break
            combined += page.workers
            idx++
        }
        return combined.distinctBy { it.id }
    }

    fun lastContiguousNextCursor(): String? {
        var idx = 0
        var lastPage: WorkerDirectoryPage? = null
        while (true) {
            val page = cachedPages[idx] ?: break
            lastPage = page
            idx++
        }
        return lastPage?.nextCursor
    }
}

data class UserWorkersLookupResult(
    val userId: Long,
    val username: String? = null,
    val totalWorkerCount: Int = 0,
    val workers: List<HordeWorker> = emptyList(),
    val notFound: Boolean = false,
    val workersPrivate: Boolean = false,
)

data class WorkerChatConfig(
    val modelId: String = "",
    val features: List<String> = emptyList(),
    val maxContextLength: Int? = null,
    val maxLength: Int? = null,
    val toolsMaxTemperature: Double? = null,
    val imageTransports: List<String> = emptyList(),
)

data class WorkerMessageItem(
    val id: String = "",
    val workerId: String? = null,
    val message: String = "",
    val origin: String? = null,
    val expiryHours: Int? = null,
    val expiry: String? = null,
)

data class HordeWorker(
    val id: String,
    val name: String,
    val type: String = "image",
    val online: Boolean = false,
    val maintenanceMode: Boolean = false,
    val paused: Boolean = false,
    val info: String? = null,
    val teamId: String? = null,
    val teamName: String? = null,
    val performance: String = "",
    val threads: Int = 0,
    val uptimeSeconds: Long = 0,
    val requestsFulfilled: Long = 0,
    val kudosRewards: Double = 0.0,
    val kudosGenerated: Double = 0.0,
    val kudosUptime: Long = 0,
    val nsfw: Boolean = false,
    val owner: String? = null,
    val trusted: Boolean = false,
    val uncompletedJobs: Int = 0,
    val nonconformantReplies: Int = 0,
    val models: List<String> = emptyList(),
    val forms: List<String> = emptyList(),
    val annotationTypes: List<String> = emptyList(),
    val bridgeAgent: String = "",
    val maxPixels: Long? = null,
    val megapixelstepsGenerated: Double? = null,
    val img2img: Boolean? = null,
    val painting: Boolean? = null,
    val postProcessing: Boolean? = null,
    val lora: Boolean? = null,
    val controlnet: Boolean? = null,
    val extendedControlnet: Boolean? = null,
    val sdxlControlnet: Boolean? = null,
    val acceptsChatJobs: Boolean? = null,
    val acceptsPromptJobs: Boolean? = null,
    val chatConfig: WorkerChatConfig? = null,
    val maxLength: Int? = null,
    val maxContextLength: Int? = null,
    val tokensGenerated: Double? = null,
    val messages: List<WorkerMessageItem> = emptyList(),
)

data class SharedKeyActiveUsageSummary(
    val imageRequests: Int = 0,
    val imageQueued: Int = 0,
    val imageProcessing: Int = 0,
    val textRequests: Int = 0,
    val textQueued: Int = 0,
    val textProcessing: Int = 0,
)

data class HordeSharedKey(
    val id: String,
    val username: String = "",
    val name: String = "",
    val kudos: Long = 5000,
    val expiry: String? = null,
    val utilized: Long = 0,
    val maxImagePixels: Long = -1,
    val maxImageSteps: Int = -1,
    val maxTextTokens: Int = -1,
    val activeUsage: SharedKeyActiveUsageSummary? = null,
)

data class HordeTeamWorker(
    val id: String,
    val name: String,
    val type: String = "image",
    val online: Boolean = false,
)

data class TeamActiveModel(
    val name: String,
    val count: Int = 0,
)

data class HordeTeam(
    val id: String,
    val name: String,
    val info: String? = null,
    val requestsFulfilled: Long = 0,
    val kudos: Double = 0.0,
    val uptimeSeconds: Long = 0,
    val creator: String? = null,
    val workerCount: Int = 0,
    val workers: List<HordeTeamWorker> = emptyList(),
    val models: List<TeamActiveModel> = emptyList(),
)

data class SharedKeyExpiryStatus(
    val displayLabel: String,
    val isExpired: Boolean = false,
    val isExpiringSoon: Boolean = false,
)

object HordeManagementPolicy {
    private const val MILLIS_PER_DAY = 86_400_000L

    fun parseKudosRecipient(rawInput: String): String {
        val trimmed = rawInput.trim()
        val hashIndex = trimmed.lastIndexOf('#')
        return if (hashIndex >= 0) trimmed.substring(hashIndex + 1).trim() else trimmed
    }

    /**
     * Formats an AI Horde user handle without duplicating `#<userId>` when [username] already
     * ends with `#<userId>` or a numeric `#<digits>` discriminator.
     */
    fun formatUserHandle(username: String?, userId: Long): String {
        val trimmed = username?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return if (userId > 0L) "#$userId" else ""
        }
        if (userId <= 0L) return trimmed
        if (trimmed.endsWith("#$userId")) return trimmed
        val hashIndex = trimmed.lastIndexOf('#')
        if (hashIndex > 0) {
            val suffix = trimmed.substring(hashIndex + 1)
            if (suffix.isNotEmpty() && suffix.all { it.isDigit() }) {
                return trimmed
            }
        }
        return "$trimmed#$userId"
    }

    /**
     * Extracts the editable display-name portion of an AI Horde username by stripping any trailing
     * immutable `#<userId>` (or numeric `#<digits>`) discriminator.
     */
    fun extractEditableUsername(username: String?, userId: Long = 0L): String {
        val trimmed = username?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        if (userId > 0L && trimmed.endsWith("#$userId")) {
            return trimmed.removeSuffix("#$userId").trim()
        }
        val hashIndex = trimmed.lastIndexOf('#')
        if (hashIndex > 0) {
            val suffix = trimmed.substring(hashIndex + 1)
            if (suffix.isNotEmpty() && suffix.all { it.isDigit() }) {
                return trimmed.substring(0, hashIndex).trim()
            }
        }
        return trimmed
    }

    fun shouldConfirmLargeKudosTransfer(amount: Long, currentKudos: Double): Boolean {
        if (amount <= 0L) return false
        return amount > 1000L || (currentKudos > 0.0 && amount > currentKudos * 0.05)
    }

    fun computeExpiryDaysFromEpochMillis(
        targetMillis: Long?,
        nowMillis: Long = System.currentTimeMillis(),
    ): Int? {
        if (targetMillis == null || targetMillis <= nowMillis) return null
        val diff = targetMillis - nowMillis
        return ((diff + MILLIS_PER_DAY - 1L) / MILLIS_PER_DAY).toInt().coerceAtLeast(1)
    }

    fun parseIsoDateTimeMillis(iso: String?): Long? {
        val raw = iso?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val normalized = if (raw.endsWith("Z")) raw.dropLast(1) + "+0000" else raw
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd'T'HH:mm:ss.SSS",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd",
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss z",
            "dd MMM yyyy HH:mm:ss Z",
            "dd MMM yyyy HH:mm:ss z",
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(normalized)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    fun evaluateSharedKeyExpiry(
        isoExpiry: String?,
        nowMillis: Long = System.currentTimeMillis(),
    ): SharedKeyExpiryStatus {
        val raw = isoExpiry?.trim()?.takeIf { it.isNotBlank() }
            ?: return SharedKeyExpiryStatus(displayLabel = "No expiration", isExpired = false, isExpiringSoon = false)
        val parsedMillis = parseIsoDateTimeMillis(raw)
            ?: return SharedKeyExpiryStatus(displayLabel = raw, isExpired = false, isExpiringSoon = false)
        val diff = parsedMillis - nowMillis
        val formatted = GalleryTimestampFormatter.formatShort(parsedMillis)
        return when {
            diff <= 0L -> SharedKeyExpiryStatus(
                displayLabel = "Expired ($formatted)",
                isExpired = true,
                isExpiringSoon = false,
            )
            diff <= 7L * MILLIS_PER_DAY -> {
                val daysLeft = ((diff + MILLIS_PER_DAY - 1L) / MILLIS_PER_DAY).coerceAtLeast(1L)
                SharedKeyExpiryStatus(
                    displayLabel = "Expires in ${daysLeft}d ($formatted)",
                    isExpired = false,
                    isExpiringSoon = true,
                )
            }
            else -> SharedKeyExpiryStatus(
                displayLabel = "Expires $formatted",
                isExpired = false,
                isExpiringSoon = false,
            )
        }
    }

    fun validateWorkerRename(newName: String, currentlyOnline: Boolean): String? {
        if (currentlyOnline) {
            return "Online workers cannot be renamed. Please stop the worker first (maintenance mode alone is not enough)."
        }
        val trimmed = newName.trim()
        if (trimmed.length < 5) {
            return "Worker name must be at least 5 characters."
        }
        if (trimmed.length > 100) {
            return "Worker name cannot exceed 100 characters."
        }
        return null
    }

    fun validateTeamName(name: String): String? =
        if (name.length < 3 || name.length > 100) "Team name must be 3 to 100 characters" else null

    fun validateTeamInfo(info: String): String? =
        if (info.length < 3 || info.length > 1000) "Team info must be 3 to 1000 characters" else null

    fun isTeamOwnedByUser(team: HordeTeam, userStats: UserStatsSummary): Boolean {
        if (userStats.authMode != AuthMode.USER_KEY) return false
        val creator = team.creator?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        val cLower = creator.lowercase()
        if (userStats.userId > 0L && cLower == userStats.userId.toString()) return true
        val username = userStats.username?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        val uLower = username.lowercase()
        if (cLower == uLower) return true
        if (cLower.contains('#') && uLower.contains('#')) return false
        if (cLower.contains('#') && userStats.userId > 0L) {
            val creatorIdSuffix = cLower.substringAfterLast('#')
            if (creatorIdSuffix.all { it.isDigit() } && creatorIdSuffix != userStats.userId.toString()) {
                return false
            }
        }
        val cBase = cLower.substringBefore('#')
        val uBase = uLower.substringBefore('#')
        return cBase.isNotEmpty() && cBase == uBase
    }

    fun sortTeamsWithOwnedFirst(
        teams: List<HordeTeam>,
        userStats: UserStatsSummary,
    ): List<HordeTeam> {
        if (teams.size <= 1 || userStats.authMode != AuthMode.USER_KEY) return teams
        val (owned, others) = teams.partition { isTeamOwnedByUser(it, userStats) }
        return if (owned.isEmpty()) teams else owned + others
    }

    private val TEAM_UUID_REGEX =
        Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

    fun isValidUuid(raw: String): Boolean = TEAM_UUID_REGEX.matches(raw.trim())

    fun buildWorkersDirectoryQuery(
        statusChip: WorkerFilterChip = WorkerFilterChip.ALL,
        typeFilter: WorkerTypeFilter = WorkerTypeFilter.ALL,
        searchQuery: String = "",
        modelFilter: String = "",
        teamIdFilter: String? = null,
        ownerIdFilter: Long? = null,
        sortOption: WorkerSortOption = WorkerSortOption.UPTIME,
    ): WorkerDirectoryQuery {
        val trimmedSearch = searchQuery.trim()
        val cleanName = trimmedSearch
            .takeIf { it.isNotEmpty() && parseUserIdLookupQuery(it) == null }
            ?.take(100)
        val cleanModel = modelFilter.trim().takeIf { it.isNotEmpty() }
        val cleanTeamId = teamIdFilter?.trim()?.takeIf { it.isNotEmpty() }
        val cleanOwnerId = ownerIdFilter?.takeIf { it >= 0L }
        return WorkerDirectoryQuery(
            type = typeFilter.apiValue,
            nameContains = cleanName,
            online = statusChip.onlineApiValue,
            ownerId = cleanOwnerId,
            teamId = cleanTeamId,
            model = cleanModel,
            sort = sortOption.apiValue,
        )
    }

    fun sortWorkers(
        workers: List<HordeWorker>,
        sortOption: WorkerSortOption = WorkerSortOption.UPTIME,
    ): List<HordeWorker> = when (sortOption) {
        WorkerSortOption.UPTIME -> workers.sortedByDescending { it.uptimeSeconds }
        WorkerSortOption.REQUESTS_FULFILLED -> workers.sortedByDescending { it.requestsFulfilled }
        WorkerSortOption.KUDOS_REWARDS -> workers.sortedByDescending { it.kudosRewards }
        WorkerSortOption.NAME -> workers.sortedBy { it.name.lowercase() }
    }

    fun filterWorkers(workers: List<HordeWorker>, chip: WorkerFilterChip): List<HordeWorker> =
        when (chip) {
            WorkerFilterChip.ALL -> workers
            WorkerFilterChip.ONLINE -> workers.filter { it.online }
            WorkerFilterChip.OFFLINE -> workers.filter { !it.online }
            WorkerFilterChip.MAINTENANCE -> workers.filter { it.maintenanceMode }
        }

    fun filterWorkers(
        workers: List<HordeWorker>,
        statusChip: WorkerFilterChip,
        typeFilter: WorkerTypeFilter = WorkerTypeFilter.ALL,
        searchQuery: String = "",
        ignoreSearchFilter: Boolean = false,
        modelFilter: String = "",
        teamIdFilter: String? = null,
        ownerIdFilter: Long? = null,
        sortOption: WorkerSortOption? = null,
    ): List<HordeWorker> {
        val typeFiltered = when (val apiType = typeFilter.apiValue) {
            null -> workers
            else -> workers.filter { it.type.equals(apiType, ignoreCase = true) }
        }
        val statusFiltered = filterWorkers(typeFiltered, statusChip)
        val cleanModel = modelFilter.trim().takeIf { it.isNotEmpty() }
        val cleanTeamId = teamIdFilter?.trim()?.takeIf { it.isNotEmpty() }
        val cleanOwnerId = ownerIdFilter?.takeIf { it >= 0L }
        val attributeFiltered = statusFiltered.filter { worker ->
            val matchesModel = cleanModel == null ||
                worker.models.any { it.equals(cleanModel, ignoreCase = true) }
            val matchesTeam = cleanTeamId == null ||
                worker.teamId.equals(cleanTeamId, ignoreCase = true)
            val matchesOwner = cleanOwnerId == null ||
                worker.owner?.trim()?.substringAfterLast('#')?.toLongOrNull() == cleanOwnerId
            matchesModel && matchesTeam && matchesOwner
        }
        val searchFiltered = if (ignoreSearchFilter || searchQuery.isBlank()) {
            attributeFiltered
        } else {
            val q = searchQuery.trim().lowercase()
            val parsedUserId = parseUserIdLookupQuery(searchQuery)
            attributeFiltered.filter { worker ->
                worker.name.lowercase().contains(q) ||
                    worker.id.lowercase().contains(q) ||
                    (worker.teamName?.lowercase()?.contains(q) == true) ||
                    (worker.owner?.lowercase()?.contains(q) == true) ||
                    worker.models.any { it.lowercase().contains(q) } ||
                    (parsedUserId != null && worker.owner?.trim()?.substringAfterLast('#')?.toLongOrNull() == parsedUserId)
            }
        }
        return if (sortOption != null) sortWorkers(searchFiltered, sortOption) else searchFiltered
    }

    fun parseUserIdLookupQuery(rawQuery: String): Long? {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return null
        val candidate = when {
            trimmed.startsWith("#") -> trimmed.drop(1).trim()
            trimmed.contains("#") -> trimmed.substringAfterLast('#').trim()
            else -> trimmed
        }
        if (candidate.isEmpty() || !candidate.all { it.isDigit() }) return null
        return candidate.toLongOrNull()?.takeIf { it > 0L }
    }

    fun isModeratorCapable(userStats: UserStatsSummary): Boolean =
        userStats.authMode == AuthMode.USER_KEY && userStats.moderator

    fun isWorkerOwnedByUser(
        worker: HordeWorker,
        userStats: UserStatsSummary,
        myWorkerIds: Set<String> = emptySet(),
    ): Boolean {
        if (userStats.authMode != AuthMode.USER_KEY) return false
        if (worker.id in userStats.workerIds || worker.id in myWorkerIds) return true
        if (userStats.userId > 0L) {
            val ownerId = worker.owner?.trim()?.substringAfterLast('#')?.toLongOrNull()
            if (ownerId != null && ownerId == userStats.userId) return true
        }
        return false
    }

    fun canManageWorker(
        worker: HordeWorker,
        userStats: UserStatsSummary,
        myWorkerIds: Set<String> = emptySet(),
        moderatorModeActive: Boolean = false,
    ): Boolean {
        if (userStats.authMode != AuthMode.USER_KEY) return false
        if (isWorkerOwnedByUser(worker, userStats, myWorkerIds)) return true
        return userStats.moderator && moderatorModeActive
    }

    fun canManageTeam(
        team: HordeTeam,
        userStats: UserStatsSummary,
        moderatorModeActive: Boolean = false,
    ): Boolean {
        if (userStats.authMode != AuthMode.USER_KEY) return false
        if (isTeamOwnedByUser(team, userStats)) return true
        return userStats.moderator && moderatorModeActive
    }

    fun canModerateUser(
        viewerStats: UserStatsSummary,
        targetProfile: UserStatsSummary?,
        moderatorModeActive: Boolean = false,
    ): Boolean {
        if (!isModeratorCapable(viewerStats)) return false
        if (!moderatorModeActive) return false
        return targetProfile != null && targetProfile.userId > 0L
    }

    fun validateUserModerationPatch(patch: UserModerationPatch): String? {
        if (patch.isEmpty()) return "No moderation changes to apply"
        patch.username?.let { raw ->
            val trimmed = raw.trim()
            if (trimmed.length !in 3..100) return "Username must be 3 to 100 characters"
        }
        patch.contact?.let { raw ->
            val trimmed = raw.trim()
            if (trimmed.length !in 5..500) return "Contact must be 5 to 500 characters"
        }
        patch.adminComment?.let { raw ->
            val trimmed = raw.trim()
            if (trimmed.length !in 5..500) return "Admin comment must be 5 to 500 characters"
        }
        patch.kudosDelta?.let { delta ->
            if (!delta.isFinite() || delta == 0.0) return "Kudos adjustment must be a non-zero number"
        }
        patch.concurrency?.let { value ->
            if (value !in 0..500) return "Concurrency must be between 0 and 500"
        }
        patch.proxiedConcurrency?.let { value ->
            if (value !in 0..500) return "Proxied concurrency must be between 0 and 500"
        }
        patch.usageMultiplier?.let { value ->
            if (!value.isFinite() || value < 0.1 || value > 10.0) {
                return "Usage multiplier must be between 0.1 and 10.0"
            }
        }
        patch.workerInvited?.let { value ->
            if (value < 0) return "Workers invited must be 0 or greater"
        }
        patch.monthlyKudos?.let { value ->
            if (value < 0) return "Monthly kudos must be 0 or greater"
        }
        return null
    }

    fun highImpactModerationReasons(
        patch: UserModerationPatch,
        targetProfile: UserStatsSummary,
        viewerUserId: Long = 0L,
    ): List<String> = buildList {
        patch.flagged?.let { flag ->
            add(
                if (flag) {
                    "Flag account (blocks kudos transfers and pauses all workers)"
                } else {
                    "Unflag account"
                },
            )
        }
        patch.moderator?.let { grant ->
            if (grant) {
                add("Grant AI Horde moderator role")
            } else if (viewerUserId > 0L && viewerUserId == targetProfile.userId) {
                add("Revoke YOUR OWN AI Horde moderator role")
            } else {
                add("Revoke AI Horde moderator role")
            }
        }
        patch.filtered?.let { enabled ->
            add(if (enabled) "Force replacement filter ON" else "Disable forced replacement filter")
        }
        patch.kudosDelta?.let { delta ->
            if (delta < 0.0) {
                add("Deduct ${HordeFormatters.formatWhole(-delta)} kudos")
            } else if (delta >= 1000.0) {
                add("Grant ${HordeFormatters.formatWhole(delta)} kudos")
            }
        }
        if (patch.resetSuspicion == true) {
            add("Reset suspicion rating to 0")
        }
        if (patch.generateProxyPasskey == true) {
            add("Generate/rotate service account proxy passkey")
        }
    }

    fun formatDurationSeconds(seconds: Long): String {
        if (seconds <= 0L) return "0m"
        val days = seconds / 86_400L
        val hours = (seconds % 86_400L) / 3_600L
        val mins = (seconds % 3_600L) / 60L
        return buildList {
            if (days > 0) add("${days}d")
            if (hours > 0) add("${hours}h")
            if (days == 0L && mins >= 0) add("${mins}m")
        }.joinToString(" ")
    }
}

data class HordePerformanceSummary(
    val workerCount: Int = 0,
    val threadCount: Int = 0,
    val queuedRequests: Int = 0,
    val queuedMegapixelsteps: Double = 0.0,
    val pastMinuteMegapixelsteps: Double = 0.0,
    val textWorkerCount: Int = 0,
    val textThreadCount: Int = 0,
    val queuedTextRequests: Int = 0,
    val queuedTokens: Double = 0.0,
    val pastMinuteTokens: Double = 0.0,
)

data class LiveRemoteGeneration(
    val requestId: String,
    val prompt: String = "",
    val negativePrompt: String = "",
    val promptOmittedLegacy: Boolean = false,
    val models: List<String> = emptyList(),
    val steps: Int? = null,
    val cfg: Float? = null,
    val clipSkip: Int? = null,
    val sampler: String? = null,
    val scheduler: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val seed: String? = null,
    val imageCount: Int = 1,
    val hiresFix: Boolean? = null,
    val nsfw: Boolean? = null,
    val censorNsfw: Boolean? = null,
    val shared: Boolean? = null,
    val r2: Boolean? = null,
    val trustedWorkers: Boolean? = null,
    val slowWorkers: Boolean? = null,
    val sourceProcessing: String? = null,
    val loraNames: List<String> = emptyList(),
    val tiNames: List<String> = emptyList(),
    val finished: Int = 0,
    val processing: Int = 0,
    val waiting: Int = 0,
    val done: Boolean = false,
    val faulted: Boolean = false,
    val isPossible: Boolean = true,
    val queuePosition: Int = 0,
    val waitTimeSeconds: Int = 0,
    val kudos: Double = 0.0,
    val isTrackedLocally: Boolean = false,
    val rawRequestJson: String = "{}",
    val requestLookupError: String? = null,
    val hasCheckSnapshot: Boolean = true,
    val checkNotFound: Boolean = false,
)

data class OssCredit(
    val name: String,
    val license: String,
    val url: String,
)

data class NotificationChannelSpec(
    val id: String,
    val name: String,
    val importanceLabel: String,
    val activeInMvp: Boolean,
)

object ConcurrentRequestPolicy {
    const val MIN_LIMIT = 1
    const val MAX_LIMIT = 30
    const val MAX_FINITE_LIMIT = MAX_LIMIT
    const val DEFAULT_LIMIT = MAX_LIMIT
    val SLIDER_STOPS = listOf(1, 5, 10, 15, 20, 25, 30)

    fun clampLimit(maxConcurrentRequests: Int): Int =
        maxConcurrentRequests.coerceIn(MIN_LIMIT, MAX_LIMIT)

    fun snapToSliderStop(rawValue: Float): Int {
        val clamped = rawValue.coerceIn(MIN_LIMIT.toFloat(), MAX_LIMIT.toFloat())
        return SLIDER_STOPS.minByOrNull { kotlin.math.abs(it - clamped) } ?: MIN_LIMIT
    }

    fun toSliderPosition(maxConcurrentRequests: Int): Int =
        clampLimit(maxConcurrentRequests)

    fun fromSliderPosition(position: Int): Int =
        clampLimit(position)

    fun formatLabel(maxConcurrentRequests: Int): String {
        val clamped = clampLimit(maxConcurrentRequests)
        return when (clamped) {
            1 -> "1 request"
            else -> "$clamped requests"
        }
    }

    fun availableDispatchSlots(maxConcurrentRequests: Int, inFlightServerCount: Int): Int {
        val clamped = clampLimit(maxConcurrentRequests)
        return (clamped - inFlightServerCount.coerceAtLeast(0)).coerceAtLeast(0)
    }

    fun canDispatchMore(maxConcurrentRequests: Int, inFlightServerCount: Int): Boolean =
        availableDispatchSlots(maxConcurrentRequests, inFlightServerCount) > 0
}

object HordeConstants {
    const val DEFAULT_API_BASE_URL = "https://aihorde.net/api/v2/"
    const val FALLBACK_API_BASE_URL = "https://stablehorde.net/api/v2/"
    const val DEFAULT_STYLES_REPO_URL =
        "https://raw.githubusercontent.com/Haidra-Org/AI-Horde-Styles/main/styles.json"
    const val DEFAULT_STYLES_PREVIEWS_URL =
        "https://raw.githubusercontent.com/amiantos/AI-Horde-Styles-Previews/main/previews.json"
    const val PAGES_NEWS_URL =
        "https://horndogcop.github.io/HordeSlop-Studio/news.json"
    const val STYLE_CACHE_DEFAULT_TTL_MS = 24 * 60 * 60 * 1000L
    const val NEWS_CACHE_TTL_MS = 30 * 60 * 1000L
    const val IMAGE_MEMORY_CACHE_MAX_PERCENT = 0.25
    const val IMAGE_DISK_CACHE_DIR_NAME = "image_cache"
    const val IMAGE_DISK_CACHE_MAX_BYTES = 100L * 1024L * 1024L
    const val ANONYMOUS_KEY = "0000000000"
    const val HAIDRA_LOGO_URL = "https://haidra.net/content/images/2024/11/haidra-transparent.png"
    const val APP_REPO_URL = "https://github.com/horndogcop/hordeslop-studio"
    const val CLIENT_AGENT = "HordeSlopStudio:v${BuildConfig.VERSION_NAME}:horndogcop/hordeslop-studio"
    const val MAX_IMAGES_PER_REQUEST = 20
    const val MAX_CONCURRENT_REQUESTS_LIMIT = ConcurrentRequestPolicy.MAX_LIMIT
    const val MAX_ATTACHED_LORAS = 5
    const val MAX_ATTACHED_TIS = 5
    const val MAX_REPLACEMENT_FILTER_PROMPT_CHARS = 7000
    const val DEFAULT_FACE_FIXER_STRENGTH = 0.75f
    const val POST_PROCESSOR_STRIP_BACKGROUND = "strip_background"

    val FACE_FIXER_POST_PROCESSORS = listOf(
        "GFPGAN",
        "CodeFormers",
        "GFPGANv1.3",
        "RestoreFormer",
    )

    val UPSCALER_POST_PROCESSORS = listOf(
        "RealESRGAN_x4plus",
        "RealESRGAN_x2plus",
        "RealESRGAN_x4plus_anime_6B",
        "NMKD_Siax",
        "4x_AnimeSharp",
        "4xNomos8kSC",
        "4xLSDIRplus",
        "4xNomosWebPhoto_RealPLKSR",
        "4xNomos2_realplksr_dysample",
        "4xNomos2_hq_dat2",
        "2xModernSpanimationV1",
    )

    fun supportsHiresFix(model: HordeModel): Boolean =
        ModelBaselines.classifyModel(model).let {
            it.isSdFamily || it == ModelBaselineKind.STABLE_CASCADE
        }

    fun supportsTransparentGeneration(model: HordeModel): Boolean =
        ModelBaselines.classifyModel(model) in setOf(
            ModelBaselineKind.SD_15,
            ModelBaselineKind.STANDARD_SDXL,
            ModelBaselineKind.PONY,
            ModelBaselineKind.ILLUSTRIOUS,
            ModelBaselineKind.NOOBAI,
        )

    val OFFICIAL_SCHEDULERS = listOf(
        "karras",
        "normal",
        "exponential",
        "sgm_uniform",
        "simple",
        "ddim_uniform",
        "align_your_steps",
        "beta",
        "gits",
        "kl_optimal",
        "linear_quadratic",
    )

    val RECOMMENDED_SAMPLERS = listOf(
        "k_euler_a",
        "k_euler",
        "k_dpmpp_2m",
        "dpmpp_2m_sde",
        "k_dpmpp_sde",
        "DDIM",
        "lcm",
        "uni_pc",
    )

    val ADVANCED_SAMPLERS = listOf(
        "ddpm",
        "deis",
        "dpmpp_2m_cfg_pp",
        "dpmpp_2m_sde_heun",
        "dpmpp_2s_ancestral_cfg_pp",
        "dpmpp_3m_sde",
        "dpmsolver",
        "er_sde",
        "euler_ancestral_cfg_pp",
        "euler_cfg_pp",
        "exp_heun_2_x0",
        "exp_heun_2_x0_sde",
        "gradient_estimation",
        "gradient_estimation_cfg_pp",
        "heunpp2",
        "ipndm",
        "ipndm_v",
        "k_dpm_2",
        "k_dpm_2_a",
        "k_dpm_adaptive",
        "k_dpm_fast",
        "k_dpmpp_2s_a",
        "k_heun",
        "k_lms",
        "res_multistep",
        "res_multistep_ancestral",
        "res_multistep_ancestral_cfg_pp",
        "res_multistep_cfg_pp",
        "sa_solver",
        "sa_solver_pece",
        "seeds_2",
        "seeds_3",
        "uni_pc_bh2",
    )

    val CIVITAI_LORA_GROUPS = listOf(
        CivitaiBaseModelGroup(
            id = "sdxl_all",
            label = "SDXL (All + Turbo/Hyper/Lightning)",
            apiValues = listOf("SDXL 1.0", "SDXL 0.9", "SDXL", "SDXL 1.0 LCM", "SDXL Turbo", "SDXL Lightning", "SDXL Hyper"),
        ),
        CivitaiBaseModelGroup("pony", "Pony", listOf("Pony")),
        CivitaiBaseModelGroup("illustrious", "Illustrious", listOf("Illustrious")),
        CivitaiBaseModelGroup("noobai", "NoobAI", listOf("NoobAI")),
        CivitaiBaseModelGroup(
            id = "sd1x_all",
            label = "SD 1.x (1.5, 1.4, LCM, Hyper)",
            apiValues = listOf("SD 1.5", "SD 1.4", "SD 1.5 LCM", "SD 1.5 Hyper", "SD1"),
        ),
        CivitaiBaseModelGroup("flux1_s", "Flux.1 S", listOf("Flux.1 S")),
        CivitaiBaseModelGroup("flux1_d", "Flux.1 D", listOf("Flux.1 D")),
        CivitaiBaseModelGroup("qwen", "Qwen (Qwen Image 1)", listOf("Qwen")),
        CivitaiBaseModelGroup("moss", "Moss", listOf("MOSS Image", "MossImage")),
        CivitaiBaseModelGroup("krea2", "Krea2", listOf("Krea 2", "Krea 2 Turbo", "Krea2")),
        CivitaiBaseModelGroup("z_image", "z-image", listOf("ZImageBase")),
        CivitaiBaseModelGroup("z_image_turbo", "Z-Image-Turbo", listOf("ZImageTurbo")),
        CivitaiBaseModelGroup("anima", "Anima", listOf("Anima")),
    )

    val CIVITAI_TI_GROUPS = listOf(
        CivitaiBaseModelGroup(
            id = "sd15",
            label = "SD 1.5",
            apiValues = listOf("SD 1.5", "SD 1.4", "SD 1.5 LCM", "SD 1.5 Hyper", "SD1"),
        ),
        CivitaiBaseModelGroup(
            id = "sd21",
            label = "SD 2.1",
            apiValues = listOf("SD 2.1", "SD 2.1 768", "SD 2.1 Unclip", "SD 2.0", "SD 2.0 768"),
        ),
        CivitaiBaseModelGroup(
            id = "sdxl",
            label = "SDXL",
            apiValues = listOf("SDXL 1.0", "SDXL 0.9", "SDXL", "SDXL 1.0 LCM", "SDXL Turbo", "SDXL Lightning", "SDXL Hyper"),
        ),
        CivitaiBaseModelGroup("pony", "Pony", listOf("Pony")),
        CivitaiBaseModelGroup("illustrious", "Illustrious", listOf("Illustrious")),
        CivitaiBaseModelGroup("noobai", "NoobAI", listOf("NoobAI")),
    )

    val OSS_CREDITS = listOf(
        OssCredit("Jetpack Compose & Material 3", "Apache-2.0", "https://developer.android.com/jetpack/compose"),
        OssCredit("AndroidX Core & Lifecycle", "Apache-2.0", "https://developer.android.com/jetpack/androidx/releases/lifecycle"),
        OssCredit("AndroidX Activity Compose", "Apache-2.0", "https://developer.android.com/jetpack/androidx/releases/activity"),
        OssCredit("Kotlin Coroutines & Serialization", "Apache-2.0", "https://github.com/Kotlin/kotlinx.serialization"),
        OssCredit("OkHttp & Retrofit", "Apache-2.0", "https://square.github.io/okhttp/"),
        OssCredit("AndroidX Room & DataStore", "Apache-2.0", "https://developer.android.com/jetpack/androidx/releases/room"),
        OssCredit("AndroidX DocumentFile & ExifInterface", "Apache-2.0", "https://developer.android.com/jetpack/androidx/releases/exifinterface"),
        OssCredit("Coil Image Loader", "Apache-2.0", "https://coil-kt.github.io/coil/"),
    )

    val NOTIFICATION_CHANNELS = listOf(
        NotificationChannelSpec("hordeslop_ongoing", "Generation Progress", "Low (Silent)", true),
        NotificationChannelSpec("hordeslop_results", "Finished & Failed Images", "Default", true),
        NotificationChannelSpec("hordeslop_outside", "Other App Checks", "Low (30s Collector)", true),
        NotificationChannelSpec("hordeslop_queue", "Queue & Rate Alerts", "Default", true),
        NotificationChannelSpec("hordeslop_news", "News & Announcements", "Default", true),
    )

    fun normalizeBaseUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return DEFAULT_API_BASE_URL
        val withScheme =
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed
            else "https://$trimmed"
        return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
    }

    val FALLBACK_SEED_MODELS = listOf(
        HordeModel(
            name = "Deliberate",
            baseline = "SD 1.5",
            workers = 0,
            queued = 0,
            etaSeconds = 0,
            defaultSteps = 28,
            defaultSampler = "k_euler",
            defaultScheduler = "normal",
            defaultClipSkip = 1,
            suggestedMinSteps = 20,
            suggestedMaxSteps = 40,
            suggestedMinCfg = 4f,
            suggestedMaxCfg = 10f,
            suggestedWidth = 512,
            suggestedHeight = 768,
            modelStyle = "photorealistic",
            availabilityKnown = false,
        ),
        HordeModel(
            name = "MeinaMix",
            baseline = "SD 1.5",
            workers = 0,
            queued = 0,
            etaSeconds = 0,
            defaultSteps = 28,
            defaultSampler = "k_euler",
            defaultScheduler = "normal",
            defaultClipSkip = 1,
            suggestedMinSteps = 20,
            suggestedMaxSteps = 40,
            suggestedMinCfg = 4f,
            suggestedMaxCfg = 10f,
            suggestedWidth = 512,
            suggestedHeight = 768,
            modelStyle = "anime",
            availabilityKnown = false,
        ),
        HordeModel(
            name = "Juggernaut XL",
            baseline = "Standard SDXL",
            workers = 0,
            queued = 0,
            etaSeconds = 0,
            defaultSteps = 30,
            defaultSampler = "k_euler",
            defaultScheduler = "normal",
            defaultClipSkip = 1,
            suggestedMinSteps = 25,
            suggestedMaxSteps = 45,
            suggestedMinCfg = 3.5f,
            suggestedMaxCfg = 9f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
            modelStyle = "photorealistic",
            availabilityKnown = false,
        ),
        HordeModel(
            name = "Illustrious-XL",
            baseline = "Illustrious",
            workers = 0,
            queued = 0,
            etaSeconds = 0,
            defaultSteps = 30,
            defaultSampler = "k_euler",
            defaultScheduler = "normal",
            defaultClipSkip = 2,
            suggestedMinSteps = 20,
            suggestedMaxSteps = 40,
            suggestedMinCfg = 4f,
            suggestedMaxCfg = 8f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
            modelStyle = "anime",
            availabilityKnown = false,
        ),
    )
}

typealias JsonMap = JsonObject

object GallerySearchFilter {
    fun matches(image: SavedImage, rawQuery: String): Boolean {
        if (rawQuery.isBlank()) return true
        if (rawQuery.contains(HordePromptFormat.DELIMITER)) {
            val (rawPos, rawNeg) = HordePromptFormat.splitCombinedPrompt(rawQuery)
            val posQuery = rawPos.lowercase()
            val negQuery = rawNeg.lowercase()
            val posMatches = if (posQuery.isEmpty()) true else matchesPositiveOrMeta(image, posQuery)
            val negMatches = if (negQuery.isEmpty()) true else image.negativePrompt.lowercase().contains(negQuery)
            return posMatches && negMatches
        }
        return matchesPositiveOrMeta(image, rawQuery.trim().lowercase())
    }

    fun matchesJob(job: HordeJob, rawQuery: String): Boolean {
        if (rawQuery.isBlank()) return true
        if (rawQuery.contains(HordePromptFormat.DELIMITER)) {
            val (rawPos, rawNeg) = HordePromptFormat.splitCombinedPrompt(rawQuery)
            val posQuery = rawPos.lowercase()
            val negQuery = rawNeg.lowercase()
            val posMatches = if (posQuery.isEmpty()) true else matchesJobPositiveOrMeta(job, posQuery)
            val negMatches = if (negQuery.isEmpty()) true else job.negativePrompt.lowercase().contains(negQuery)
            return posMatches && negMatches
        }
        return matchesJobPositiveOrMeta(job, rawQuery.trim().lowercase())
    }

    private fun matchesPositiveOrMeta(image: SavedImage, query: String): Boolean =
        image.prompt.lowercase().contains(query) ||
            image.model.lowercase().contains(query) ||
            image.requestId.lowercase().contains(query) ||
            image.generationId.lowercase().contains(query) ||
            image.seed.lowercase().contains(query)

    private fun matchesJobPositiveOrMeta(job: HordeJob, query: String): Boolean =
        job.prompt.lowercase().contains(query) ||
            job.models.any { it.lowercase().contains(query) } ||
            job.requestId.lowercase().contains(query) ||
            job.id.lowercase().contains(query) ||
            (job.errorMessage?.lowercase()?.contains(query) == true)
}

@Serializable
enum class GalleryStatusCategory(val storageKey: String) {
    LOCALLY_QUEUED("locally_queued"),
    SENT_TO_SERVER("sent_to_server"),
    ERRORS("errors"),
    COMPLETE_GENERATIONS("complete_generations"),
    ;

    companion object {
        fun fromKeyOrNull(key: String?): GalleryStatusCategory? {
            val normalized = key?.trim()?.lowercase() ?: return null
            return entries.firstOrNull {
                it.storageKey == normalized || it.name.lowercase() == normalized
            }
        }
    }
}

@Serializable
data class GalleryFilterState(
    val selectedCategories: Set<GalleryStatusCategory> = setOf(GalleryStatusCategory.COMPLETE_GENERATIONS),
) {
    val includesCompleteGenerations: Boolean
        get() = GalleryStatusCategory.COMPLETE_GENERATIONS in selectedCategories

    val isAllSelected: Boolean
        get() = selectedCategories.containsAll(GalleryStatusCategory.entries)

    val isAllQueuedSelected: Boolean
        get() = GalleryStatusCategory.LOCALLY_QUEUED in selectedCategories &&
            GalleryStatusCategory.SENT_TO_SERVER in selectedCategories

    val isDefault: Boolean
        get() = selectedCategories == setOf(GalleryStatusCategory.COMPLETE_GENERATIONS)

    fun toggleCategory(category: GalleryStatusCategory): GalleryFilterState {
        val next = if (category in selectedCategories) {
            selectedCategories - category
        } else {
            selectedCategories + category
        }
        return copy(selectedCategories = next)
    }

    fun toggleAll(): GalleryFilterState =
        if (isAllSelected) {
            copy(selectedCategories = emptySet())
        } else {
            copy(selectedCategories = GalleryStatusCategory.entries.toSet())
        }

    fun toggleAllQueued(): GalleryFilterState {
        val queuedSet = setOf(
            GalleryStatusCategory.LOCALLY_QUEUED,
            GalleryStatusCategory.SENT_TO_SERVER,
        )
        val next = if (isAllQueuedSelected) {
            selectedCategories - queuedSet
        } else {
            selectedCategories + queuedSet
        }
        return copy(selectedCategories = next)
    }

    fun jobCategory(job: HordeJob): GalleryStatusCategory? =
        job.status.galleryCategory(hasRequestId = job.requestId.isNotBlank())

    fun matchesJob(job: HordeJob): Boolean {
        val cat = jobCategory(job) ?: return false
        return cat in selectedCategories
    }
}

@Serializable
data class GalleryFilterPreferences(
    val searchQuery: String = "",
    val favoritesOnly: Boolean = false,
    val filterState: GalleryFilterState = GalleryFilterState(),
    val nsfwDisplayModeKey: String? = null,
    val identityFilter: GalleryIdentityFilter? = null,
) {
    val hasIdentityFilter: Boolean
        get() = identityFilter != null

    val nsfwDisplayModeOverride: GalleryNsfwDisplayMode?
        get() = nsfwDisplayModeKey?.let { key ->
            GalleryNsfwDisplayMode.entries.firstOrNull { it.storageKey == key }
        }

    fun withNsfwDisplayMode(mode: GalleryNsfwDisplayMode?): GalleryFilterPreferences =
        copy(nsfwDisplayModeKey = mode?.storageKey)

    fun withModelIdentityFilter(modelName: String): GalleryFilterPreferences =
        ensureCompleteGenerationsVisible().copy(
            identityFilter = GalleryIdentityFilter.forModel(modelName),
        )

    fun withStyleIdentityFilter(style: HordeStyle): GalleryFilterPreferences =
        ensureCompleteGenerationsVisible().copy(
            identityFilter = GalleryIdentityFilter.forStyle(style),
        )

    fun clearIdentityFilter(): GalleryFilterPreferences =
        copy(identityFilter = null)

    fun ensureCompleteGenerationsVisible(query: String = searchQuery): GalleryFilterPreferences {
        val nextFilter = if (filterState.includesCompleteGenerations) {
            filterState
        } else {
            filterState.toggleCategory(GalleryStatusCategory.COMPLETE_GENERATIONS)
        }
        return copy(
            searchQuery = query,
            filterState = nextFilter,
        )
    }

    companion object {
        fun decodeSafe(
            raw: String,
            json: Json = HordeJson.app,
        ): GalleryFilterPreferences {
            if (raw.isBlank()) return GalleryFilterPreferences()
            runCatching { json.decodeFromString<GalleryFilterPreferences>(raw) }
                .getOrNull()
                ?.let { parsed ->
                    return parsed.copy(nsfwDisplayModeKey = parsed.nsfwDisplayModeOverride?.storageKey)
                }
            return runCatching {
                val obj = json.parseToJsonElement(raw) as? JsonObject
                    ?: return@runCatching GalleryFilterPreferences()
                val query = (obj["searchQuery"] as? JsonPrimitive)?.contentOrNull ?: ""
                val favorites = (obj["favoritesOnly"] as? JsonPrimitive)?.booleanOrNull ?: false
                val rawNsfwKey = (obj["nsfwDisplayModeKey"] as? JsonPrimitive)?.contentOrNull
                val validNsfwKey = rawNsfwKey?.let { key ->
                    GalleryNsfwDisplayMode.entries.firstOrNull { it.storageKey == key }?.storageKey
                }
                val filterObj = obj["filterState"] as? JsonObject
                val categoriesEl = filterObj?.get("selectedCategories") ?: obj["selectedCategories"]
                val selectedCategories = if (categoriesEl is JsonArray) {
                    val parsed = categoriesEl.mapNotNull { el ->
                        (el as? JsonPrimitive)?.contentOrNull?.let(GalleryStatusCategory::fromKeyOrNull)
                    }.toSet()
                    if (categoriesEl.isNotEmpty() && parsed.isEmpty()) {
                        setOf(GalleryStatusCategory.COMPLETE_GENERATIONS)
                    } else {
                        parsed
                    }
                } else {
                    setOf(GalleryStatusCategory.COMPLETE_GENERATIONS)
                }
                GalleryFilterPreferences(
                    searchQuery = query,
                    favoritesOnly = favorites,
                    filterState = GalleryFilterState(selectedCategories = selectedCategories),
                    nsfwDisplayModeKey = validNsfwKey,
                )
            }.getOrDefault(GalleryFilterPreferences())
        }
    }
}

object GalleryTimestampFormatter {
    fun formatShort(
        epochMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault(),
    ): String {
        if (epochMillis <= 0L) return "Unknown"
        val fmt = SimpleDateFormat("MMM d, yyyy · HH:mm", locale)
        fmt.timeZone = timeZone
        return fmt.format(Date(epochMillis))
    }

    fun formatFull(
        epochMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault(),
    ): String {
        if (epochMillis <= 0L) return "Unknown"
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", locale)
        fmt.timeZone = timeZone
        return fmt.format(Date(epochMillis))
    }
}

enum class SettingsSectionKey {
    AI_HORDE,
    INTERFACE,
    CIVITAI,
    STYLES_REPOS,
    STORAGE,
    DATABASE,
    NOTIFICATIONS,
    LEGAL,
}

@Serializable
data class CollapsibleSectionsState(
    // Studio sections
    val studioPromptCollapsed: Boolean = false,
    val studioModelsCollapsed: Boolean = false,
    val studioSamplingCollapsed: Boolean = false,
    val studioAdvancedCollapsed: Boolean = true,
    val studioLockedSettingsCollapsed: Boolean = false,
    val studioPostProcessingCollapsed: Boolean = true,
    val studioHordeSettingsCollapsed: Boolean = true,
    val studioLorasCollapsed: Boolean = true,
    val studioInlineFavoritesCollapsed: Boolean = true,
    val studioQueueCollapsed: Boolean = false,
    val collapsedLoraIds: Set<String> = emptySet(),
    val collapsedTiIds: Set<String> = emptySet(),
    // Settings sections
    val settingsAiHordeCollapsed: Boolean = false,
    val settingsInterfaceCollapsed: Boolean = false,
    val settingsCivitaiCollapsed: Boolean = false,
    val settingsStylesReposCollapsed: Boolean = false,
    val settingsStorageCollapsed: Boolean = false,
    val settingsDatabaseCollapsed: Boolean = false,
    val settingsNotificationsCollapsed: Boolean = false,
    val settingsLegalCollapsed: Boolean = false,
    // Gallery / Image Metadata modal
    val galleryRawMetadataExpanded: Boolean = false,
    val galleryParametersExpanded: Boolean = false,
) {
    fun toggleLoraCollapsed(id: String): CollapsibleSectionsState = copy(
        collapsedLoraIds = if (id in collapsedLoraIds) collapsedLoraIds - id else collapsedLoraIds + id,
    )

    fun toggleTiCollapsed(id: String): CollapsibleSectionsState = copy(
        collapsedTiIds = if (id in collapsedTiIds) collapsedTiIds - id else collapsedTiIds + id,
    )

    fun withoutLoraId(id: String): CollapsibleSectionsState =
        if (id in collapsedLoraIds) copy(collapsedLoraIds = collapsedLoraIds - id) else this

    fun withoutTiId(id: String): CollapsibleSectionsState =
        if (id in collapsedTiIds) copy(collapsedTiIds = collapsedTiIds - id) else this

    fun isSettingsSectionCollapsed(key: SettingsSectionKey): Boolean = when (key) {
        SettingsSectionKey.AI_HORDE -> settingsAiHordeCollapsed
        SettingsSectionKey.INTERFACE -> settingsInterfaceCollapsed
        SettingsSectionKey.CIVITAI -> settingsCivitaiCollapsed
        SettingsSectionKey.STYLES_REPOS -> settingsStylesReposCollapsed
        SettingsSectionKey.STORAGE -> settingsStorageCollapsed
        SettingsSectionKey.DATABASE -> settingsDatabaseCollapsed
        SettingsSectionKey.NOTIFICATIONS -> settingsNotificationsCollapsed
        SettingsSectionKey.LEGAL -> settingsLegalCollapsed
    }

    fun toggleSettingsSection(key: SettingsSectionKey): CollapsibleSectionsState = when (key) {
        SettingsSectionKey.AI_HORDE -> copy(settingsAiHordeCollapsed = !settingsAiHordeCollapsed)
        SettingsSectionKey.INTERFACE -> copy(settingsInterfaceCollapsed = !settingsInterfaceCollapsed)
        SettingsSectionKey.CIVITAI -> copy(settingsCivitaiCollapsed = !settingsCivitaiCollapsed)
        SettingsSectionKey.STYLES_REPOS -> copy(settingsStylesReposCollapsed = !settingsStylesReposCollapsed)
        SettingsSectionKey.STORAGE -> copy(settingsStorageCollapsed = !settingsStorageCollapsed)
        SettingsSectionKey.DATABASE -> copy(settingsDatabaseCollapsed = !settingsDatabaseCollapsed)
        SettingsSectionKey.NOTIFICATIONS -> copy(settingsNotificationsCollapsed = !settingsNotificationsCollapsed)
        SettingsSectionKey.LEGAL -> copy(settingsLegalCollapsed = !settingsLegalCollapsed)
    }
}

interface PickerFilterState {
    val query: String
    val selectedCategory: String
    val twoColumns: Boolean
    val hasActiveFilters: Boolean

    companion object {
        const val ALL_CATEGORY = "All"

        internal fun hasBaseFilters(query: String, selectedCategory: String): Boolean =
            query.isNotBlank() || selectedCategory != ALL_CATEGORY

        internal fun matchesQuery(query: String, vararg candidates: String?): Boolean =
            query.isBlank() || candidates.any { it?.contains(query, ignoreCase = true) == true }

        internal fun matchesQuery(
            query: String,
            directCandidates: List<String?>,
            listCandidates: List<String> = emptyList(),
        ): Boolean =
            query.isBlank() ||
                directCandidates.any { it?.contains(query, ignoreCase = true) == true } ||
                listCandidates.any { it.contains(query, ignoreCase = true) }

        internal fun matchesCategory(selectedCategory: String, vararg candidates: String?): Boolean =
            selectedCategory == ALL_CATEGORY || candidates.any { it.equals(selectedCategory, ignoreCase = true) }

        internal fun normalizeCategories(raw: Iterable<String>): List<String> =
            raw.map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
                .sortedBy { it.lowercase() }
    }
}

@Serializable
data class StylesPickerFilterState(
    override val query: String = "",
    val filterApi: Boolean = false,
    val filterRepo: Boolean = false,
    override val selectedCategory: String = PickerFilterState.ALL_CATEGORY,
    override val twoColumns: Boolean = false,
    val presentationKey: String = BrowserPresentation.COMPACT.storageKey,
    val preferredColumns: Int = 0,
) : PickerFilterState {
    fun effectivePresentation(): BrowserPresentation =
        BrowserPresentation.fromKey(presentationKey)

    fun effectiveColumns(): Int =
        if (preferredColumns > 0) preferredColumns.coerceIn(ModelStyleBrowserEngine.MIN_COLUMNS, ModelStyleBrowserEngine.MAX_COLUMNS)
        else if (twoColumns) 2 else 1

    fun withPresentation(presentation: BrowserPresentation): StylesPickerFilterState =
        copy(presentationKey = presentation.storageKey)

    fun withColumns(columns: Int): StylesPickerFilterState {
        val clamped = columns.coerceIn(ModelStyleBrowserEngine.MIN_COLUMNS, ModelStyleBrowserEngine.MAX_COLUMNS)
        return copy(preferredColumns = clamped, twoColumns = clamped >= 2)
    }
    val hasSourceFilter: Boolean
        get() = filterApi || filterRepo

    override val hasActiveFilters: Boolean
        get() = PickerFilterState.hasBaseFilters(query, selectedCategory) || hasSourceFilter

    fun resetFilters(): StylesPickerFilterState = copy(
        query = "",
        filterApi = false,
        filterRepo = false,
        selectedCategory = PickerFilterState.ALL_CATEGORY,
    )

    fun matches(style: HordeStyle): Boolean {
        if (PseudoModels.isPseudoStyle(style)) return false
        if (style.id == "none") {
            return PickerFilterState.matchesQuery(query, style.name)
        }
        val isApi = style.inApi ||
            style.source.equals("api", ignoreCase = true) ||
            style.source.equals("Styles API", ignoreCase = true)
        val isRepo = style.inRepo ||
            style.source.equals("repo", ignoreCase = true) ||
            style.source.equals("Styles repo", ignoreCase = true)
        val matchesSource = if (!hasSourceFilter) {
            true
        } else {
            (filterApi && isApi) || (filterRepo && isRepo)
        }
        if (!matchesSource) return false

        val matchesCategory = selectedCategory == PickerFilterState.ALL_CATEGORY ||
            style.categories.any { it.equals(selectedCategory, ignoreCase = true) }
        if (!matchesCategory) return false

        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) return true
        return PickerFilterState.matchesQuery(
            query = trimmedQuery,
            directCandidates = listOf(style.name, style.model, style.id),
            listCandidates = style.categories,
        ) || matchesCreatorQuery(style.creator, trimmedQuery)
    }

    fun filterStyles(styles: List<HordeStyle>): List<HordeStyle> {
        val matched = styles.filter(::matches)
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return matched
        val (exact, rest) = matched.partition { it.name.trim().equals(trimmed, ignoreCase = true) }
        return exact + rest
    }

    private fun matchesCreatorQuery(creator: String?, rawQuery: String): Boolean {
        val cleanCreator = creator?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return true
        val parsedId = HordeManagementPolicy.parseUserIdLookupQuery(trimmed)
        val creatorId = cleanCreator.takeIf { it.contains('#') }?.substringAfterLast('#')?.trim()?.toLongOrNull()
        if (parsedId != null && trimmed.startsWith('#')) {
            return creatorId == parsedId
        }
        if (trimmed.all { it.isDigit() }) {
            return parsedId != null && creatorId == parsedId
        }
        return cleanCreator.contains(trimmed, ignoreCase = true)
    }

    companion object {
        fun availableCategories(
            styles: List<HordeStyle>,
        ): List<String> = PickerFilterState.normalizeCategories(
            styles
                .filterNot { it.id == "none" || PseudoModels.isPseudoStyle(it) }
                .flatMap { it.categories },
        )
    }
}

@Serializable
data class ModelsPickerFilterState(
    override val query: String = "",
    val filterPseudo: Boolean = false,
    override val selectedCategory: String = PickerFilterState.ALL_CATEGORY,
    override val twoColumns: Boolean = false,
    val presentationKey: String = BrowserPresentation.COMPACT.storageKey,
    val preferredColumns: Int = 0,
) : PickerFilterState {
    fun effectivePresentation(): BrowserPresentation =
        BrowserPresentation.fromKey(presentationKey)

    fun effectiveColumns(): Int =
        if (preferredColumns > 0) preferredColumns.coerceIn(ModelStyleBrowserEngine.MIN_COLUMNS, ModelStyleBrowserEngine.MAX_COLUMNS)
        else if (twoColumns) 2 else 1

    fun withPresentation(presentation: BrowserPresentation): ModelsPickerFilterState =
        copy(presentationKey = presentation.storageKey)

    fun withColumns(columns: Int): ModelsPickerFilterState {
        val clamped = columns.coerceIn(ModelStyleBrowserEngine.MIN_COLUMNS, ModelStyleBrowserEngine.MAX_COLUMNS)
        return copy(preferredColumns = clamped, twoColumns = clamped >= 2)
    }
    override val hasActiveFilters: Boolean
        get() = PickerFilterState.hasBaseFilters(query, selectedCategory) || filterPseudo

    fun resetFilters(): ModelsPickerFilterState = copy(
        query = "",
        filterPseudo = false,
        selectedCategory = PickerFilterState.ALL_CATEGORY,
    )

    fun matchesPseudo(pseudo: PseudoModel): Boolean {
        if (!filterPseudo) return false
        if (!PickerFilterState.matchesCategory(selectedCategory, PseudoModels.STYLE_CATEGORY)) {
            return false
        }
        return PickerFilterState.matchesQuery(
            query,
            pseudo.displayName,
            pseudo.subtitle,
            PseudoModels.STYLE_CATEGORY,
        )
    }

    fun matchesModel(model: HordeModel): Boolean {
        if (selectedCategory != PickerFilterState.ALL_CATEGORY) {
            val classified = ModelBaselines.classifyModel(model)
            val matchesCat = PickerFilterState.matchesCategory(
                selectedCategory,
                model.baseline,
                classified.displayLabel,
            ) || (selectedCategory.equals("SDXL", ignoreCase = true) && classified == ModelBaselineKind.STANDARD_SDXL)
            if (!matchesCat) return false
        }
        return PickerFilterState.matchesQuery(
            query = query.trim(),
            directCandidates = listOf(model.name, model.baseline, model.modelStyle),
            listCandidates = model.tags,
        )
    }

    fun filterPseudoModels(): List<PseudoModel> =
        PseudoModel.entries.filter(::matchesPseudo)

    fun filterModels(
        models: List<HordeModel>,
        pinNonSdModels: Boolean = false,
    ): List<HordeModel> {
        val matched = models.filter(::matchesModel)
        val ordered = if (!pinNonSdModels) {
            matched
        } else {
            val (sdFamily, nonSd) = matched.partition { ModelBaselines.isSdFamily(it) }
            nonSd.sortedByDescending { it.workers } + sdFamily.sortedByDescending { it.workers }
        }
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return ordered
        val (exact, rest) = ordered.partition { it.name.trim().equals(trimmed, ignoreCase = true) }
        return exact + rest
    }

    companion object {
        fun availableCategories(
            models: List<HordeModel>,
            includePseudo: Boolean = false,
        ): List<String> = PickerFilterState.normalizeCategories(
            buildList {
                models.forEach { add(it.baseline) }
                if (includePseudo && PseudoModel.entries.isNotEmpty()) {
                    add(PseudoModels.STYLE_CATEGORY)
                }
            },
        )
    }
}

data class StudioModelAvailabilitySummary(
    val text: String,
    val isWarning: Boolean = false,
    val isPositive: Boolean = false,
)

object HordeModelAvailability {
    fun normalizeModelKey(name: String): String = name.trim().lowercase()

    fun formatWorkerCount(workers: Int): String =
        if (workers == 1) "1 worker" else "$workers workers"

    fun formatCardSubtitle(
        model: HordeModel,
        isStale: Boolean = false,
    ): String = when {
        !model.availabilityKnown && model.workers <= 0 ->
            "${model.baseline} · Availability unknown · requests allowed"
        model.workers <= 0 ->
            "${model.baseline} · 0 workers · may wait or time out"
        isStale || !model.availabilityKnown ->
            "${model.baseline} · ${formatWorkerCount(model.workers)} (cached) · ${model.etaSeconds}s ETA"
        else ->
            "${model.baseline} · ${formatWorkerCount(model.workers)} · ${model.etaSeconds}s ETA"
    }

    fun formatInfoLiveStatus(
        model: HordeModel,
        isStale: Boolean = false,
    ): String = when {
        !model.availabilityKnown && model.workers <= 0 ->
            "Status unavailable (cached/offline) — selectable & requestable"
        model.workers <= 0 ->
            "0 active workers · ${model.queued} queued — selectable & requestable (higher timeout risk)"
        isStale || !model.availabilityKnown ->
            "${formatWorkerCount(model.workers)} (cached) · ${model.queued} queued · ${model.etaSeconds}s ETA"
        else ->
            "${formatWorkerCount(model.workers)} · ${model.queued} queued · ${model.etaSeconds}s ETA"
    }

    fun formatPseudoCountsSummary(
        matched: List<HordeModel>,
        isStale: Boolean = false,
    ): String {
        val activeModels = matched.count { it.workers > 0 }
        val totalWorkers = matched.sumOf { it.workers.coerceAtLeast(0) }
        val anyKnown = matched.any { it.availabilityKnown }
        return when {
            !anyKnown && totalWorkers == 0 -> "${matched.size} matching models · availability unknown"
            isStale && totalWorkers > 0 -> "$activeModels active models (${formatWorkerCount(totalWorkers)} cached) · ${matched.size} total"
            else -> "$activeModels active models (${formatWorkerCount(totalWorkers)}) · ${matched.size} total"
        }
    }

    fun formatPseudoCardSubtitle(
        matched: List<HordeModel>,
        subtitle: String,
        isStale: Boolean = false,
    ): String = "${formatPseudoCountsSummary(matched, isStale)} · $subtitle"

    fun formatBrowserSummary(
        models: List<HordeModel>,
        isStale: Boolean = false,
    ): String {
        if (models.isEmpty()) return "0 workers · 0/0 models active"
        val activeModels = models.count { it.workers > 0 }
        val totalWorkers = models.sumOf { it.workers.coerceAtLeast(0) }
        val anyKnown = models.any { it.availabilityKnown }
        return when {
            !anyKnown && totalWorkers == 0 -> "${if (models.size == 1) "1 model" else "${models.size} models"} · availability unknown"
            isStale && totalWorkers > 0 -> "${formatWorkerCount(totalWorkers)} (cached) · $activeModels/${models.size} models active"
            else -> "${formatWorkerCount(totalWorkers)} · $activeModels/${models.size} models active"
        }
    }

    fun summarizeSelectedModels(
        selectedModels: List<String>,
        availableModels: List<HordeModel>,
        loading: Boolean = false,
        isStale: Boolean = false,
    ): StudioModelAvailabilitySummary {
        val selectedPseudo = selectedModels.firstNotNullOfOrNull { PseudoModels.fromModelName(it) }
        if (selectedPseudo == PseudoModel.LET_HORDE_DECIDE) {
            return StudioModelAvailabilitySummary(
                text = "Any online worker (Horde chooses model)",
                isPositive = true,
            )
        }
        val byKey = availableModels.associateBy { normalizeModelKey(it.name) }
        val matched = selectedModels
            .mapNotNull { byKey[normalizeModelKey(it)] }
            .distinctBy { normalizeModelKey(it.name) }
        val totalWorkers = matched.sumOf { it.workers.coerceAtLeast(0) }
        val anyKnown = matched.any { it.availabilityKnown }
        val activeSelected = matched.count { it.workers > 0 }

        return when {
            loading && !anyKnown && totalWorkers == 0 -> StudioModelAvailabilitySummary(
                text = "Checking live worker availability...",
            )
            matched.isEmpty() || (!anyKnown && totalWorkers == 0) -> StudioModelAvailabilitySummary(
                text = "Worker count unavailable — requests are still allowed",
            )
            totalWorkers > 0 && (isStale || !anyKnown) -> StudioModelAvailabilitySummary(
                text = if (matched.size > 1) {
                    "${formatWorkerCount(totalWorkers)} across $activeSelected/${matched.size} models (cached · refresh failed)"
                } else {
                    "${formatWorkerCount(totalWorkers)} (cached · live refresh failed)"
                },
                isWarning = true,
            )
            totalWorkers > 0 -> StudioModelAvailabilitySummary(
                text = if (matched.size > 1) {
                    "${formatWorkerCount(totalWorkers)} online across $activeSelected/${matched.size} models"
                } else {
                    "${formatWorkerCount(totalWorkers)} online"
                },
                isPositive = true,
            )
            else -> StudioModelAvailabilitySummary(
                text = "0 active workers right now — request still allowed (higher timeout risk)",
                isWarning = true,
            )
        }
    }
}



