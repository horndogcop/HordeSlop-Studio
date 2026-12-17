package net.hordeslop.studio.domain

import java.util.Locale

enum class ModelBaselineKind(
    val displayLabel: String,
    val isSdFamily: Boolean,
    val supportsClipSkip: Boolean,
    val defaultClipSkip: Int = 1,
    val defaultDimension: Int = 1024,
) {
    SD_15(
        displayLabel = "SD 1.5",
        isSdFamily = true,
        supportsClipSkip = true,
        defaultClipSkip = 1,
        defaultDimension = 512,
    ),
    SD_2X(
        displayLabel = "SD 2.x",
        isSdFamily = true,
        supportsClipSkip = true,
        defaultClipSkip = 1,
        defaultDimension = 768,
    ),
    STANDARD_SDXL(
        displayLabel = "Standard SDXL",
        isSdFamily = true,
        supportsClipSkip = true,
        defaultClipSkip = 1,
        defaultDimension = 1024,
    ),
    PONY(
        displayLabel = "Pony",
        isSdFamily = true,
        supportsClipSkip = true,
        defaultClipSkip = 2,
        defaultDimension = 1024,
    ),
    ILLUSTRIOUS(
        displayLabel = "Illustrious",
        isSdFamily = true,
        supportsClipSkip = true,
        defaultClipSkip = 2,
        defaultDimension = 1024,
    ),
    NOOBAI(
        displayLabel = "NoobAI",
        isSdFamily = true,
        supportsClipSkip = true,
        defaultClipSkip = 2,
        defaultDimension = 1024,
    ),
    FLUX_1(
        displayLabel = "Flux.1",
        isSdFamily = false,
        supportsClipSkip = false,
        defaultClipSkip = 1,
        defaultDimension = 1024,
    ),
    STABLE_CASCADE(
        displayLabel = "Stable Cascade",
        isSdFamily = false,
        supportsClipSkip = true,
        defaultClipSkip = 1,
        defaultDimension = 1024,
    ),
    Z_IMAGE_TURBO(
        displayLabel = "Z-Image Turbo",
        isSdFamily = false,
        supportsClipSkip = false,
        defaultClipSkip = 1,
        defaultDimension = 1024,
    ),
    QWEN_IMAGE(
        displayLabel = "Qwen-Image",
        isSdFamily = false,
        supportsClipSkip = false,
        defaultClipSkip = 1,
        defaultDimension = 1024,
    ),
    ANIMA(
        displayLabel = "Anima",
        isSdFamily = false,
        supportsClipSkip = false,
        defaultClipSkip = 1,
        defaultDimension = 1024,
    ),
    KREA(
        displayLabel = "Krea",
        isSdFamily = false,
        supportsClipSkip = false,
        defaultClipSkip = 1,
        defaultDimension = 1024,
    ),
    MOSS_IMAGE(
        displayLabel = "MOSS-Image",
        isSdFamily = false,
        supportsClipSkip = false,
        defaultClipSkip = 1,
        defaultDimension = 1024,
    ),
    OTHER(
        displayLabel = "Other",
        isSdFamily = false,
        supportsClipSkip = true,
        defaultClipSkip = 1,
        defaultDimension = 1024,
    ),
}

object ModelBaselines {
    private val KNOWN_NOOBAI_NAMES = setOf(
        "mistoon anime",
        "new era",
        "noob_v_pencil xl",
        "noobevo",
        "ntr mix il-noob xl",
    )

    private val KNOWN_ILLUSTRIOUS_NAMES = setOf(
        "hassaku xl",
        "nova anime xl",
        "nova flat xl",
        "nova furry xl",
        "perfectdeliberate",
        "perfect deliberate",
        "ri-mix",
        "hidden canvas",
        "holymix ilxl",
        "kaynegillustriousxl",
        "pixel illustrious",
        "rag illustrious mix",
        "wai-nsfw-illustrious-sdxl",
    )

    private val KNOWN_PONY_NAMES = setOf(
        "amponyxl",
        "blendermix pony",
        "cyberrealistic pony",
        "duchaiten gameart (unreal) pony",
        "nova furry pony",
        "pony diffusion xl",
        "pony diffusion v6 xl",
        "pony realism",
        "prefect pony",
        "swamponyxl",
        "tunix pony",
        "wai-ani-nsfw-ponyxl",
        "wai-cute pony",
        "white pony diffusion 4",
    )

    private val Z_IMAGE_REGEX = Regex("""(?:^|[^a-z0-9])z[-_ ]?image(?:$|[^a-z0-9])""")
    private val IMAGE_TURBO_REGEX = Regex("""(?:^|[^a-z0-9])[a-z0-9]+[-_ ]image[-_ ]turbo(?:$|[^a-z0-9])""")
    private val ANIMA_TOKEN_REGEX = Regex("""(?:^|[^a-z0-9])anima(?:$|[^a-z0-9])""")
    private val MOSS_REGEX = Regex("""moss[-_ ]?image|(?:^|[^a-z0-9])moss(?:$|[^a-z0-9])""")
    private val FLUX_REGEX = Regex("""(?:^|[^a-z0-9])flux(?:$|[^a-z0-9.])""")
    private val NOOBAI_STRONG_REGEX = Regex(
        """noobai|noob[-_ ]?ai|il[-_ ]?noob|noob[-_ ]?v|noobevo|noob[-_ ]?xl|naiepsilon|nai[-_ ]?epsilon|(?:^|[^a-z0-9])noob(?:$|[^a-z0-9])""",
    )
    private val NOOBAI_DESC_REGEX = Regex(
        """noobai|noob[-_ ]?ai|il[-_ ]?noob|noob[-_ ]?xl|naiepsilon|nai[-_ ]?epsilon""",
    )
    private val ILLUSTRIOUS_STRONG_REGEX = Regex(
        """illustrious|ilxl|[_-]ilv\d|(?:^|[^a-z0-9])il[-_ ]?xl(?:$|[^a-z0-9])""",
    )
    private val PONY_STRONG_REGEX = Regex(
        """ponyxl|pony[_-]?xl|ampony|swampony|pony[_-]|[_-]pony|(?:^|[^a-z0-9])pony(?:$|[^a-z0-9])""",
    )
    private val PONY_DESC_REGEX = Regex("""pony diffusion|pony v6|ponyxl|pony[-_ ]?xl""")
    private val XL_TOKEN_REGEX = Regex("""sdxl|stable[-_ ]diffusion[-_ ]xl|(?:^|[^a-z0-9])xl(?:$|[^a-z0-9])""")
    private val SD2_TOKEN_REGEX = Regex(
        """stable[-_ ]diffusion[-_ ]2|sd[-_ ]?2(?:\.[01x])?\b|sd2\.1|sd2\.0|768[-_ ]?v""",
    )
    private val SD15_TOKEN_REGEX = Regex(
        """stable[-_ ]diffusion[-_ ]1|sd[-_ ]?1(?:\.[45])?\b|sd15|1\.5""",
    )
    private val DISTILLED_FAST_REGEX = Regex("""schnell|turbo|lightning""")

    fun isDistilledFastModel(name: String, rawBaseline: String? = null): Boolean {
        val combined = listOfNotNull(name, rawBaseline).joinToString(" ").lowercase(Locale.US)
        return DISTILLED_FAST_REGEX.containsMatchIn(combined)
    }

    fun classifyKind(
        name: String,
        rawBaseline: String? = null,
        configFilePaths: List<String> = emptyList(),
        homepage: String = "",
        description: String = "",
    ): ModelBaselineKind {
        val normName = name.trim().lowercase(Locale.US)
        val normRaw = rawBaseline?.trim().orEmpty().lowercase(Locale.US)
        val normPaths = configFilePaths.joinToString(" ").lowercase(Locale.US)
        val normMeta = "$homepage $description".lowercase(Locale.US)
        val primaryTokens = "$normRaw $normName $normPaths"

        // 1. Non-SD architectures detected from baseline, model name, or config file paths
        if (normRaw.contains("flux") || FLUX_REGEX.containsMatchIn("$normName $normPaths")) {
            return ModelBaselineKind.FLUX_1
        }
        if (Z_IMAGE_REGEX.containsMatchIn(primaryTokens)) {
            return ModelBaselineKind.Z_IMAGE_TURBO
        }
        if (primaryTokens.contains("qwen")) {
            return ModelBaselineKind.QWEN_IMAGE
        }
        if (primaryTokens.contains("krea")) {
            return ModelBaselineKind.KREA
        }
        if (MOSS_REGEX.containsMatchIn(primaryTokens)) {
            return ModelBaselineKind.MOSS_IMAGE
        }
        if (primaryTokens.contains("cascade")) {
            return ModelBaselineKind.STABLE_CASCADE
        }
        val hasXlMarker = normRaw.contains("xl") || XL_TOKEN_REGEX.containsMatchIn(normName)
        if (ANIMA_TOKEN_REGEX.containsMatchIn(normRaw) ||
            (!hasXlMarker && ANIMA_TOKEN_REGEX.containsMatchIn("$normName $normPaths"))
        ) {
            return ModelBaselineKind.ANIMA
        }

        // 2. Explicit / hybrid NoobAI checkpoints (checked before Illustrious & Pony)
        if (normName in KNOWN_NOOBAI_NAMES ||
            normRaw.contains("noob") ||
            NOOBAI_STRONG_REGEX.containsMatchIn("$normName $normPaths")
        ) {
            return ModelBaselineKind.NOOBAI
        }

        // 3. Explicit Illustrious checkpoints (checked before Pony so Ri-Mix -> Illustrious)
        if (normName in KNOWN_ILLUSTRIOUS_NAMES ||
            normRaw.contains("illustrious") ||
            ILLUSTRIOUS_STRONG_REGEX.containsMatchIn("$normName $normPaths")
        ) {
            return ModelBaselineKind.ILLUSTRIOUS
        }

        // 4. Explicit Pony checkpoints
        if (normName in KNOWN_PONY_NAMES ||
            normRaw.contains("pony") ||
            PONY_STRONG_REGEX.containsMatchIn("$normName $normPaths")
        ) {
            return ModelBaselineKind.PONY
        }

        // 5. Fallback metadata/description inspection for Illustrious / NoobAI / Pony
        if (NOOBAI_DESC_REGEX.containsMatchIn(normMeta)) {
            return ModelBaselineKind.NOOBAI
        }
        if (normMeta.contains("illustrious")) {
            return ModelBaselineKind.ILLUSTRIOUS
        }
        if (PONY_DESC_REGEX.containsMatchIn(normMeta)) {
            return ModelBaselineKind.PONY
        }

        // 6. Standard SDXL (excluding Pony / Illustrious / NoobAI handled above)
        if (normRaw == "standard sdxl" ||
            normRaw == "sdxl" ||
            normRaw == "sdxl 1.0" ||
            normRaw.contains("sdxl") ||
            normRaw.contains("stable_diffusion_xl") ||
            normRaw.contains("stable diffusion xl") ||
            XL_TOKEN_REGEX.containsMatchIn("$normName $normPaths")
        ) {
            return ModelBaselineKind.STANDARD_SDXL
        }

        // 7. SD 2.x
        if (SD2_TOKEN_REGEX.containsMatchIn(normRaw) ||
            (normRaw.isBlank() && SD2_TOKEN_REGEX.containsMatchIn("$normName $normPaths"))
        ) {
            return ModelBaselineKind.SD_2X
        }

        // 8. SD 1.5
        if (normRaw == "stable_diffusion" ||
            SD15_TOKEN_REGEX.containsMatchIn(normRaw) ||
            (normRaw.isBlank() && (
                normName == "stable_diffusion" ||
                    SD15_TOKEN_REGEX.containsMatchIn("$normName $normPaths")
                ))
        ) {
            return ModelBaselineKind.SD_15
        }

        // 9. Safe fallback for unrecognized / unreferenced architectures
        return ModelBaselineKind.OTHER
    }

    fun classifyBaseline(
        name: String,
        rawBaseline: String? = null,
        configFilePaths: List<String> = emptyList(),
        homepage: String = "",
        description: String = "",
    ): String = classifyKind(
        name = name,
        rawBaseline = rawBaseline,
        configFilePaths = configFilePaths,
        homepage = homepage,
        description = description,
    ).displayLabel

    fun classifyModel(model: HordeModel): ModelBaselineKind =
        classifyKind(
            name = model.name,
            rawBaseline = model.baseline,
            description = model.description.ifBlank { model.showcaseText },
        )

    fun isSdFamily(model: HordeModel): Boolean =
        classifyModel(model).isSdFamily

    fun supportsClipSkip(
        name: String,
        rawBaseline: String? = null,
        description: String = "",
    ): Boolean {
        val kind = classifyKind(
            name = name,
            rawBaseline = rawBaseline,
            description = description,
        )
        if (!kind.supportsClipSkip) return false
        val combined = "$name ${rawBaseline.orEmpty()}".lowercase(Locale.US)
        return !IMAGE_TURBO_REGEX.containsMatchIn(combined)
    }

    fun supportsClipSkip(model: HordeModel): Boolean =
        supportsClipSkip(
            name = model.name,
            rawBaseline = model.baseline,
            description = model.description.ifBlank { model.showcaseText },
        )

    fun supportsClipSkip(
        selectedModels: List<String>,
        availableModels: List<HordeModel>,
    ): Boolean {
        if (selectedModels.isEmpty()) return true
        return selectedModels.any { selectedName ->
            val pseudo = PseudoModels.fromModelName(selectedName)
            if (pseudo != null) {
                true
            } else {
                val modelObj = availableModels.firstOrNull { it.name.equals(selectedName, ignoreCase = true) }
                if (modelObj != null) {
                    supportsClipSkip(modelObj)
                } else {
                    supportsClipSkip(name = selectedName)
                }
            }
        }
    }
}
