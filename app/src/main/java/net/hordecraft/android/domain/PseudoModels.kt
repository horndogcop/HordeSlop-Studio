package net.hordeslop.studio.domain

import kotlin.math.roundToInt
import kotlin.random.Random

enum class PseudoModel(
    val styleId: String,
    val displayName: String,
    val subtitle: String,
    val locksAllParameters: Boolean,
) {
    LET_HORDE_DECIDE(
        styleId = "pseudo_let_horde_decide",
        displayName = "Let Horde Decide",
        subtitle = "Omit models from request so the Horde chooses automatically",
        locksAllParameters = false,
    ),
    RANDOM_MODEL(
        styleId = "pseudo_random_model",
        displayName = "Random Model",
        subtitle = "Pick a different real model & its defaults for each request",
        locksAllParameters = true,
    ),
    SD15_REALISTIC(
        styleId = "pseudo_sd15_realistic",
        displayName = "SD 1.5 Realistic",
        subtitle = "SD 1.5 photorealistic models with SD 1.5 defaults",
        locksAllParameters = true,
    ),
    SD15_ANIME(
        styleId = "pseudo_sd15_anime",
        displayName = "SD 1.5 Anime",
        subtitle = "SD 1.5 anime & illustration models with SD 1.5 defaults",
        locksAllParameters = true,
    ),
    SDXL_REALISTIC(
        styleId = "pseudo_sdxl_realistic",
        displayName = "SDXL Realistic",
        subtitle = "SDXL photorealistic models with SDXL defaults",
        locksAllParameters = true,
    ),
    SDXL_ANIME(
        styleId = "pseudo_sdxl_anime",
        displayName = "SDXL Anime",
        subtitle = "SDXL / Pony / Illustrious anime models with SDXL defaults",
        locksAllParameters = true,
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
)

object PseudoModels {
    const val STYLE_CATEGORY = "Pseudo-models"

    private val ANIME_KEYWORDS = listOf(
        "anime",
        "hentai",
        "manga",
        "waifu",
        "cel",
        "2d",
        "cartoon",
        "toon",
        "illustrious",
        "noobai",
        "noob",
        "anything",
        "abyssorange",
        "counterfeit",
        "meinamix",
        "meinapastel",
        "hassaku",
        "cetus",
        "pony",
        "nijijourney",
    )

    private val REALISTIC_KEYWORDS = listOf(
        "photorealistic",
        "realistic",
        "realism",
        "photo",
        "portrait",
        "cinematic",
        "deliberate",
        "juggernaut",
        "epicrealism",
        "cyberrealistic",
        "absolutereality",
        "majicmix",
        "dreamshaper",
        "icbinp",
        "analog",
        "albedobase",
        "realvis",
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
            lockedFields = if (pseudo.locksAllParameters) {
                setOf(
                    StyleFieldLock.STEPS,
                    StyleFieldLock.CFG,
                    StyleFieldLock.SAMPLER,
                    StyleFieldLock.SCHEDULER,
                    StyleFieldLock.CLIP_SKIP,
                    StyleFieldLock.SIZE,
                )
            } else {
                emptySet()
            },
        )

    fun allAsStyles(): List<HordeStyle> = PseudoModel.entries.map(::toStyle)

    fun fromModelName(name: String?): PseudoModel? {
        val clean = name?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return PseudoModel.entries.firstOrNull {
            it.displayName.equals(clean, ignoreCase = true) ||
                it.styleId.equals(clean, ignoreCase = true)
        }
    }

    fun fromStyleId(styleId: String?): PseudoModel? {
        val clean = styleId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return PseudoModel.entries.firstOrNull { it.styleId.equals(clean, ignoreCase = true) }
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
            PseudoModel.SD15_REALISTIC, PseudoModel.SD15_ANIME -> PseudoGroupDefaults(
                steps = 28,
                cfg = 7.0f,
                clipSkip = 1,
                sampler = "k_euler",
                scheduler = "normal",
                width = 512,
                height = 512,
            )

            PseudoModel.SDXL_REALISTIC, PseudoModel.SDXL_ANIME -> PseudoGroupDefaults(
                steps = 30,
                cfg = 7.0f,
                clipSkip = 1,
                sampler = "k_euler",
                scheduler = "normal",
                width = 1024,
                height = 1024,
            )

            PseudoModel.LET_HORDE_DECIDE, PseudoModel.RANDOM_MODEL -> PseudoGroupDefaults(
                steps = 30,
                cfg = 7.0f,
                clipSkip = 1,
                sampler = "k_euler",
                scheduler = "normal",
                width = 1024,
                height = 1024,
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
            PseudoModel.SD15_REALISTIC -> realModels.filter { isSd15(it) && classifyStyle(it) == ModelVisualStyle.REALISTIC }
            PseudoModel.SD15_ANIME -> realModels.filter { isSd15(it) && classifyStyle(it) == ModelVisualStyle.ANIME }
            PseudoModel.SDXL_REALISTIC -> realModels.filter { isSdxlFamily(it) && classifyStyle(it) == ModelVisualStyle.REALISTIC }
            PseudoModel.SDXL_ANIME -> realModels.filter { isSdxlFamily(it) && classifyStyle(it) == ModelVisualStyle.ANIME }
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
            PseudoModel.SD15_REALISTIC -> listOf("Deliberate", "epiCRealism")
            PseudoModel.SD15_ANIME -> listOf("MeinaMix", "Anything Diffusion")
            PseudoModel.SDXL_REALISTIC -> listOf("Juggernaut XL", "AlbedoBase XL (SDXL)")
            PseudoModel.SDXL_ANIME -> listOf("Illustrious-XL", "Pony Diffusion XL")
            PseudoModel.LET_HORDE_DECIDE, PseudoModel.RANDOM_MODEL ->
                HordeConstants.FALLBACK_SEED_MODELS.map { it.name }
        }

    private enum class ModelVisualStyle {
        REALISTIC,
        ANIME,
        OTHER,
    }

    private fun isSdxlFamily(model: HordeModel): Boolean {
        val b = model.baseline.lowercase()
        val n = model.name.lowercase()
        if (b.contains("flux") || b.contains("sd 1") || b.contains("sd1") || b.contains("stable diffusion 1") || b.contains("stable_diffusion_1")) {
            return false
        }
        if (b.contains("sd 2") || b.contains("sd2") || b.contains("stable diffusion 2") || b.contains("sd 3") || b.contains("sd3")) {
            return false
        }
        return b.contains("xl") ||
            b.contains("pony") ||
            b.contains("illustrious") ||
            b.contains("noob") ||
            n.contains("sdxl") ||
            n.contains(" xl") ||
            n.endsWith("xl") ||
            n.contains("pony") ||
            n.contains("illustrious") ||
            n.contains("noob")
    }

    private fun isSd15(model: HordeModel): Boolean {
        if (isSdxlFamily(model)) return false
        val b = model.baseline.lowercase()
        val n = model.name.lowercase()
        if (b.contains("flux") || b.contains("sd 2") || b.contains("sd2") || b.contains("stable diffusion 2") || b.contains("sd 3") || b.contains("sd3") || b.contains("cascade") || b.contains("pixart")) {
            return false
        }
        return b.contains("1.5") ||
            b.contains("sd 1") ||
            b.contains("sd1") ||
            b.contains("stable diffusion 1") ||
            b.contains("stable_diffusion_1") ||
            b == "stable_diffusion" ||
            n == "stable_diffusion" ||
            b.isBlank()
    }

    private fun classifyStyle(model: HordeModel): ModelVisualStyle {
        val refStyle = model.modelStyle.trim().lowercase()
        if (refStyle.contains("anime")) return ModelVisualStyle.ANIME
        if (refStyle.contains("photo") || refStyle.contains("real")) return ModelVisualStyle.REALISTIC

        val tagsLower = model.tags.map { it.lowercase() }
        if (tagsLower.any { tag -> ANIME_KEYWORDS.any { k -> tag.contains(k) } }) {
            if (tagsLower.none { tag -> REALISTIC_KEYWORDS.any { k -> tag.contains(k) } }) {
                return ModelVisualStyle.ANIME
            }
        }
        if (tagsLower.any { tag -> REALISTIC_KEYWORDS.any { k -> tag.contains(k) } }) {
            return ModelVisualStyle.REALISTIC
        }

        val combined = "${model.name} ${model.baseline} ${model.showcaseText}".lowercase()
        val hasRealistic = REALISTIC_KEYWORDS.any { combined.contains(it) }
        val hasAnime = ANIME_KEYWORDS.any { combined.contains(it) }
        return when {
            hasRealistic && !hasAnime -> ModelVisualStyle.REALISTIC
            hasRealistic && hasAnime -> {
                // e.g. "CyberRealistic Pony": realistic takes priority over Pony baseline
                if (model.name.lowercase().let { n ->
                        n.contains("realistic") || n.contains("photo") || n.contains("realism")
                    }
                ) {
                    ModelVisualStyle.REALISTIC
                } else {
                    ModelVisualStyle.ANIME
                }
            }
            hasAnime -> ModelVisualStyle.ANIME
            else -> ModelVisualStyle.OTHER
        }
    }
}
