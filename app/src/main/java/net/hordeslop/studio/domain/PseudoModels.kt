package net.hordeslop.studio.domain

import kotlin.math.roundToInt
import kotlin.random.Random

enum class PseudoModel(
    val styleId: String,
    val displayName: String,
    val subtitle: String,
) {
    LET_HORDE_DECIDE(
        styleId = "pseudo_let_horde_decide",
        displayName = "Let Horde Decide",
        subtitle = "Omit models from request so the Horde chooses automatically",
    ),
    RANDOM_MODEL(
        styleId = "pseudo_random_model",
        displayName = "Random Model",
        subtitle = "Select all active models in Multi-Model (Any selected model) with editable defaults",
    ),
    SD_15(
        styleId = "pseudo_sd15",
        displayName = "SD 1.5",
        subtitle = "SD 1.5 baseline models with 512×512 (0.25 MP locked) editable defaults",
    ),
    SD_2X(
        styleId = "pseudo_sd2x",
        displayName = "SD 2.x",
        subtitle = "SD 2.x / 2.1 baseline models with 768×768 (0.6 MP locked) editable defaults",
    ),
    SDXL(
        styleId = "pseudo_sdxl",
        displayName = "SDXL",
        subtitle = "Standard SDXL baseline models with 1024×1024 (1 MP locked) editable defaults",
    ),
    PONY(
        styleId = "pseudo_pony",
        displayName = "Pony",
        subtitle = "Pony Diffusion XL baseline models with 1024×1024 (1 MP locked) & Clip Skip 2",
    ),
    ILLUSTRIOUS(
        styleId = "pseudo_illustrious",
        displayName = "Illustrious",
        subtitle = "Illustrious-XL baseline models with 1024×1024 (1 MP locked) & Clip Skip 2",
    ),
    NOOBAI(
        styleId = "pseudo_noobai",
        displayName = "NoobAI",
        subtitle = "NoobAI-XL baseline models with 1024×1024 (1 MP locked) & Clip Skip 2",
    ),
}

data class PseudoGroupDefaults(
    val steps: Int,
    val cfg: Float,
    val clipSkip: Int,
    val sampler: String,
    val scheduler: String,
    val width: Int,
    val height: Int,
    val targetResolutionLocked: Boolean = false,
    val lockedTargetMp: Double? = null,
)

object PseudoModels {
    const val STYLE_CATEGORY = "Pseudo-models"

    private val LEGACY_MODEL_NAME_ALIASES = mapOf(
        "sd 1.5 realistic" to PseudoModel.SD_15,
        "sd 1.5 anime" to PseudoModel.SD_15,
        "sdxl realistic" to PseudoModel.SDXL,
        "sdxl anime" to PseudoModel.SDXL,
    )

    private val LEGACY_STYLE_ID_ALIASES = mapOf(
        "pseudo_sd15_realistic" to PseudoModel.SD_15,
        "pseudo_sd15_anime" to PseudoModel.SD_15,
        "pseudo_sdxl_realistic" to PseudoModel.SDXL,
        "pseudo_sdxl_anime" to PseudoModel.SDXL,
    )

    fun toStyle(pseudo: PseudoModel): HordeStyle =
        HordeStyle(
            id = pseudo.styleId,
            name = pseudo.displayName,
            source = STYLE_CATEGORY,
            model = pseudo.displayName,
            categories = listOf(STYLE_CATEGORY),
            inApi = false,
            inRepo = false,
            lockedFields = emptySet(),
        )

    fun allAsStyles(): List<HordeStyle> = PseudoModel.entries.map(::toStyle)

    fun fromModelName(name: String?): PseudoModel? {
        val clean = name?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val lower = clean.lowercase()
        return PseudoModel.entries.firstOrNull {
            it.displayName.equals(clean, ignoreCase = true) ||
                it.styleId.equals(clean, ignoreCase = true)
        } ?: LEGACY_MODEL_NAME_ALIASES[lower] ?: LEGACY_STYLE_ID_ALIASES[lower]
    }

    fun fromStyleId(styleId: String?): PseudoModel? {
        val clean = styleId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val lower = clean.lowercase()
        return PseudoModel.entries.firstOrNull { it.styleId.equals(clean, ignoreCase = true) }
            ?: LEGACY_STYLE_ID_ALIASES[lower]
    }

    fun isPseudoModelName(name: String?): Boolean = fromModelName(name) != null

    fun isPseudoStyleId(styleId: String?): Boolean = fromStyleId(styleId) != null

    fun isPseudoStyle(style: HordeStyle): Boolean =
        style.source.equals(STYLE_CATEGORY, ignoreCase = true) || isPseudoStyleId(style.id)

    fun defaultCfgFor(model: HordeModel): Float {
        val minCfg = model.suggestedMinCfg.coerceAtLeast(1f)
        val maxCfg = model.suggestedMaxCfg.coerceAtLeast(minCfg)
        if (7.0f in minCfg..maxCfg) return 7.0f
        val mid = (minCfg + maxCfg) / 2f
        return ((mid * 2f).roundToInt() / 2f).coerceIn(1f, 30f)
    }

    fun resolveGroupDefaults(group: PseudoModel): PseudoGroupDefaults =
        when (group) {
            PseudoModel.SD_15 -> PseudoGroupDefaults(
                steps = 28,
                cfg = 7.0f,
                clipSkip = 1,
                sampler = "k_euler",
                scheduler = "normal",
                width = 512,
                height = 512,
                targetResolutionLocked = true,
                lockedTargetMp = 0.25,
            )

            PseudoModel.SD_2X -> PseudoGroupDefaults(
                steps = 28,
                cfg = 7.0f,
                clipSkip = 1,
                sampler = "k_euler",
                scheduler = "normal",
                width = 768,
                height = 768,
                targetResolutionLocked = true,
                lockedTargetMp = 0.589824,
            )

            PseudoModel.SDXL -> PseudoGroupDefaults(
                steps = 30,
                cfg = 7.0f,
                clipSkip = 1,
                sampler = "k_euler",
                scheduler = "normal",
                width = 1024,
                height = 1024,
                targetResolutionLocked = true,
                lockedTargetMp = 1.0,
            )

            PseudoModel.PONY,
            PseudoModel.ILLUSTRIOUS,
            PseudoModel.NOOBAI -> PseudoGroupDefaults(
                steps = 30,
                cfg = 7.0f,
                clipSkip = 2,
                sampler = "k_euler",
                scheduler = "normal",
                width = 1024,
                height = 1024,
                targetResolutionLocked = true,
                lockedTargetMp = 1.0,
            )

            PseudoModel.LET_HORDE_DECIDE, PseudoModel.RANDOM_MODEL -> PseudoGroupDefaults(
                steps = 30,
                cfg = 7.0f,
                clipSkip = 1,
                sampler = "k_euler",
                scheduler = "normal",
                width = 1024,
                height = 1024,
                targetResolutionLocked = false,
                lockedTargetMp = null,
            )
        }

    fun pickRandomModel(
        models: List<HordeModel>,
        excludeName: String? = null,
        random: Random = Random.Default,
    ): HordeModel {
        val realModels = models
            .filter { !isPseudoModelName(it.name) && it.name.isNotBlank() }
            .ifEmpty { HordeConstants.FALLBACK_SEED_MODELS }
        val pool = realModels.filter { it.workers > 0 }.ifEmpty { realModels }
        val filtered = if (!excludeName.isNullOrBlank() && pool.size > 1) {
            pool.filterNot { it.name.equals(excludeName, ignoreCase = true) }.ifEmpty { pool }
        } else {
            pool
        }
        return filtered[random.nextInt(filtered.size)]
    }

    fun matchingModels(group: PseudoModel, models: List<HordeModel>): List<HordeModel> {
        val realModels = models.filter { !isPseudoModelName(it.name) && it.name.isNotBlank() }
        return when (group) {
            PseudoModel.SD_15 -> realModels.filter { ModelBaselines.classifyModel(it) == ModelBaselineKind.SD_15 }
            PseudoModel.SD_2X -> realModels.filter { ModelBaselines.classifyModel(it) == ModelBaselineKind.SD_2X }
            PseudoModel.SDXL -> realModels.filter { ModelBaselines.classifyModel(it) == ModelBaselineKind.STANDARD_SDXL }
            PseudoModel.PONY -> realModels.filter { ModelBaselines.classifyModel(it) == ModelBaselineKind.PONY }
            PseudoModel.ILLUSTRIOUS -> realModels.filter { ModelBaselines.classifyModel(it) == ModelBaselineKind.ILLUSTRIOUS }
            PseudoModel.NOOBAI -> realModels.filter { ModelBaselines.classifyModel(it) == ModelBaselineKind.NOOBAI }
            PseudoModel.LET_HORDE_DECIDE, PseudoModel.RANDOM_MODEL -> realModels
        }
    }

    fun resolveGroupModels(group: PseudoModel, models: List<HordeModel>): List<String> {
        val matched = matchingModels(group, models)
        val activeMatched = matched.filter { it.workers > 0 }.sortedByDescending { it.workers }
        if (activeMatched.isNotEmpty()) {
            return activeMatched.map { it.name }.distinct()
        }
        if (matched.isNotEmpty()) {
            return matched.sortedByDescending { it.workers }.map { it.name }.distinct()
        }
        val fallbackMatched = matchingModels(group, HordeConstants.FALLBACK_SEED_MODELS)
        if (fallbackMatched.isNotEmpty()) {
            return fallbackMatched.map { it.name }.distinct()
        }
        return fallbackGroupModelNames(group)
    }

    private fun fallbackGroupModelNames(group: PseudoModel): List<String> =
        when (group) {
            PseudoModel.SD_15 -> listOf("Deliberate", "MeinaMix")
            PseudoModel.SD_2X -> listOf("stable_diffusion_2.1")
            PseudoModel.SDXL -> listOf("Juggernaut XL", "AlbedoBase XL (SDXL)")
            PseudoModel.PONY -> listOf("Pony Diffusion XL", "CyberRealistic Pony")
            PseudoModel.ILLUSTRIOUS -> listOf("Illustrious-XL", "Hassaku XL")
            PseudoModel.NOOBAI -> listOf("noobEvo", "Mistoon Anime")
            PseudoModel.LET_HORDE_DECIDE, PseudoModel.RANDOM_MODEL ->
                HordeConstants.FALLBACK_SEED_MODELS.map { it.name }
        }
}

/**
 * Trims a style ID or name token and returns `null` if it is blank, matches the `"none"` sentinel,
 * or (when requested) refers to a pseudo-model style ID or name.
 */
fun String?.cleanStyleTokenOrNull(
    excludePseudo: Boolean = false,
    excludePseudoNames: Boolean = false,
): String? {
    val clean = this?.trim() ?: return null
    if (clean.isEmpty() || clean.equals("none", ignoreCase = true)) return null
    if (excludePseudo && PseudoModels.isPseudoStyleId(clean)) return null
    if (excludePseudoNames && PseudoModels.isPseudoModelName(clean)) return null
    return clean
}
