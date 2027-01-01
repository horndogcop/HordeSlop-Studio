package net.hordeslop.studio.domain

import kotlinx.serialization.Serializable

enum class BrowserSourceType(val label: String, val shortLabel: String) {
    API_STYLE("API styles", "API"),
    REPO_STYLE("Repository styles", "Repo"),
    MODEL("Models", "Models"),
    PSEUDO_MODEL("Pseudo-models", "Pseudo"),
}

enum class BrowserHostContext {
    IMAGE_GEN_PICKER,
    FULL_PAGE,
    MODEL_OVERRIDE,
}

@Serializable
enum class BrowserPresentation(override val storageKey: String, val label: String) : StorageKeyed {
    COMPACT("compact", "Compact"),
    LARGE("large", "Large");

    companion object {
        fun fromKey(raw: String?): BrowserPresentation =
            enumFromStorageKey(raw, COMPACT)
    }
}

enum class BrowserResultFamily(val heading: String) {
    MODELS("Models"),
    STYLES("Styles"),
    MIXED("Styles & models"),
}

enum class MultiSelectMode {
    NONE,
    MULTI_MODEL,
    MULTI_STYLE,
}

enum class ModelOverrideCompatibility {
    ALLOWED,
    LOCKED_BY_API_STYLE,
    UNSUPPORTED_API_STYLE,
    ;

    val isAllowed: Boolean get() = this == ALLOWED
}

@Serializable
sealed interface BrowserItemIdentity {
    val stableKey: String

    @Serializable
    data class Model(val modelName: String) : BrowserItemIdentity {
        override val stableKey: String
            get() = "model:${modelName.trim().lowercase()}"
    }

    @Serializable
    data class PseudoModelItem(val pseudoStyleId: String) : BrowserItemIdentity {
        override val stableKey: String
            get() = "pseudo:${pseudoStyleId.trim().lowercase()}"
    }

    @Serializable
    data class ApiStyle(val styleId: String) : BrowserItemIdentity {
        override val stableKey: String
            get() = "style:api:${styleId.trim().lowercase()}"
    }

    @Serializable
    data class RepoStyle(val styleId: String) : BrowserItemIdentity {
        override val stableKey: String
            get() = "style:repo:${styleId.trim().lowercase()}"
    }
}

sealed interface BrowserEntry {
    val identity: BrowserItemIdentity
    val sourceTypes: Set<BrowserSourceType>
    val displayName: String
    val categories: List<String>

    data class ModelEntry(
        val model: HordeModel,
    ) : BrowserEntry {
        override val identity: BrowserItemIdentity = BrowserItemIdentity.Model(model.name)
        override val sourceTypes: Set<BrowserSourceType> = setOf(BrowserSourceType.MODEL)
        override val displayName: String = model.name
        override val categories: List<String> = listOfNotNull(
            model.baseline.takeIf { it.isNotBlank() },
            ModelBaselines.classifyModel(model).displayLabel.takeIf { it.isNotBlank() },
        ).distinct()
    }

    data class PseudoModelEntry(
        val pseudo: PseudoModel,
    ) : BrowserEntry {
        override val identity: BrowserItemIdentity = BrowserItemIdentity.PseudoModelItem(pseudo.styleId)
        override val sourceTypes: Set<BrowserSourceType> = setOf(BrowserSourceType.PSEUDO_MODEL)
        override val displayName: String = pseudo.displayName
        override val categories: List<String> = listOf(PseudoModels.STYLE_CATEGORY)
    }

    data class StyleEntry(
        val style: HordeStyle,
    ) : BrowserEntry {
        override val identity: BrowserItemIdentity = ModelStyleBrowserEngine.identityForStyle(style)
        override val sourceTypes: Set<BrowserSourceType> = ModelStyleBrowserEngine.sourceTypesForStyle(style)
        override val displayName: String = style.name
        override val categories: List<String> = style.categories
    }
}

@Serializable
sealed interface GalleryIdentityFilter {
    val label: String

    fun matches(image: SavedImage): Boolean

    @Serializable
    data class Model(
        val modelName: String,
    ) : GalleryIdentityFilter {
        override val label: String
            get() = "Model: $modelName"

        override fun matches(image: SavedImage): Boolean {
            val target = modelName.trim()
            if (target.isEmpty()) return false
            // Always compare against the actual producing model recorded on the result.
            return image.model.trim().equals(target, ignoreCase = true)
        }
    }

    @Serializable
    data class Style(
        val styleId: String,
        val sourceKey: String,
        val displayLabel: String,
    ) : GalleryIdentityFilter {
        override val label: String
            get() = "Style: $displayLabel"

        override fun matches(image: SavedImage): Boolean {
            val targetId = styleId.trim()
            if (targetId.isEmpty()) return false
            val actualId = image.styleId?.trim().orEmpty()
            if (actualId.isEmpty()) return false
            // Exact source-scoped style ID match only — never name, creator, or prompt substring.
            if (actualId.equals(targetId, ignoreCase = true)) {
                return true
            }
            // Support matching when either side carries the explicit source prefix (e.g. api:<id> / repo:<id>).
            val scopedTarget = "$sourceKey:$targetId"
            return actualId.equals(scopedTarget, ignoreCase = true)
        }
    }

    companion object {
        fun forModel(modelName: String): Model = Model(modelName = modelName.trim())

        fun forStyle(style: HordeStyle): Style {
            val sourceKey = when {
                PseudoModels.isPseudoStyle(style) -> "pseudo"
                ModelStyleBrowserEngine.isApiStyle(style) -> "api"
                else -> "repo"
            }
            val displayLabel = ModelStyleBrowserEngine.formatStyleSourceLabel(style)
                .takeIf { it.isNotBlank() }
                ?: style.name
            return Style(
                styleId = style.id.trim(),
                sourceKey = sourceKey,
                displayLabel = displayLabel,
            )
        }
    }
}

object ModelStyleBrowserEngine {
    const val MIN_COLUMNS: Int = 1
    const val MAX_COLUMNS: Int = 4

    fun isApiStyle(style: HordeStyle): Boolean =
        style.inApi ||
            style.source.equals("api", ignoreCase = true) ||
            style.source.equals("Styles API", ignoreCase = true)

    fun isRepoStyle(style: HordeStyle): Boolean =
        style.inRepo ||
            style.source.equals("repo", ignoreCase = true) ||
            style.source.equals("Styles repo", ignoreCase = true)

    fun identityForStyle(style: HordeStyle): BrowserItemIdentity = when {
        PseudoModels.isPseudoStyle(style) -> BrowserItemIdentity.PseudoModelItem(style.id)
        isApiStyle(style) -> BrowserItemIdentity.ApiStyle(style.id)
        else -> BrowserItemIdentity.RepoStyle(style.id)
    }

    fun sourceTypesForStyle(style: HordeStyle): Set<BrowserSourceType> = when {
        PseudoModels.isPseudoStyle(style) -> setOf(BrowserSourceType.PSEUDO_MODEL)
        else -> buildSet {
            if (isApiStyle(style)) add(BrowserSourceType.API_STYLE)
            if (isRepoStyle(style)) add(BrowserSourceType.REPO_STYLE)
            if (isEmpty()) add(BrowserSourceType.REPO_STYLE)
        }
    }

    /**
     * Exact Issue #71 source label formatting:
     * - Repository style: "Repo"
     * - API style: "API — <name> (<creator>)" (or "API — <name>" if creator is missing)
     * - API + Repo dual-source style: "API — <name> (<creator>) · Repo"
     * - Pseudo-model: "Pseudo-model"
     */
    fun formatStyleSourceLabel(style: HordeStyle): String {
        if (PseudoModels.isPseudoStyle(style)) return "Pseudo-model"
        val isApi = isApiStyle(style)
        val isRepo = isRepoStyle(style)
        if (isApi) {
            val cleanName = style.name.trim().ifBlank { style.id }
            val cleanCreator = style.creator?.trim()?.takeIf { it.isNotEmpty() }
            val base = if (cleanCreator != null) {
                "API — $cleanName ($cleanCreator)"
            } else {
                "API — $cleanName"
            }
            return if (isRepo) "$base · Repo" else base
        }
        if (isRepo) return "Repo"
        return style.source.trim().ifBlank { "Repo" }
    }

    fun formatStyleCardSubtitle(style: HordeStyle): String = buildList {
        add(formatStyleSourceLabel(style))
        style.model?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
        if (style.categories.isNotEmpty()) {
            add(style.categories.take(2).joinToString(", "))
        }
    }.joinToString(" · ")

    fun buildCatalogEntries(
        models: List<HordeModel>,
        styles: List<HordeStyle>,
        includeRawPrompt: Boolean = false,
        includePseudo: Boolean = true,
    ): List<BrowserEntry> = buildList {
        styles
            .filterNot { PseudoModels.isPseudoStyle(it) }
            .filter { includeRawPrompt || it.id != "none" }
            .forEach { add(BrowserEntry.StyleEntry(it)) }
        if (includePseudo) {
            PseudoModel.entries.forEach { add(BrowserEntry.PseudoModelEntry(it)) }
        }
        models.forEach { add(BrowserEntry.ModelEntry(it)) }
    }

    fun availableCategories(entries: List<BrowserEntry>): List<String> =
        PickerFilterState.normalizeCategories(
            entries.flatMap { entry ->
                when (entry) {
                    is BrowserEntry.ModelEntry -> listOf(entry.model.baseline)
                    is BrowserEntry.PseudoModelEntry -> listOf(PseudoModels.STYLE_CATEGORY)
                    is BrowserEntry.StyleEntry ->
                        if (entry.style.id == "none") emptyList() else entry.style.categories
                }
            },
        )

    fun allowedSourcesFor(hostContext: BrowserHostContext): List<BrowserSourceType> =
        when (hostContext) {
            BrowserHostContext.MODEL_OVERRIDE -> listOf(
                BrowserSourceType.MODEL,
                BrowserSourceType.PSEUDO_MODEL,
            )
            BrowserHostContext.IMAGE_GEN_PICKER,
            BrowserHostContext.FULL_PAGE -> listOf(
                BrowserSourceType.API_STYLE,
                BrowserSourceType.REPO_STYLE,
                BrowserSourceType.MODEL,
                BrowserSourceType.PSEUDO_MODEL,
            )
        }

    fun matchesSources(
        entry: BrowserEntry,
        selectedSources: Set<BrowserSourceType>,
        hostContext: BrowserHostContext = BrowserHostContext.FULL_PAGE,
    ): Boolean {
        val allowed = allowedSourcesFor(hostContext).toSet()
        if (entry.sourceTypes.none { it in allowed }) return false
        val effectiveSelected = selectedSources.intersect(allowed)
        // None selected means all allowed sources selected.
        if (effectiveSelected.isEmpty()) return true
        return entry.sourceTypes.any { it in effectiveSelected }
    }

    fun matchesCategory(
        entry: BrowserEntry,
        selectedCategory: String,
    ): Boolean {
        if (selectedCategory == PickerFilterState.ALL_CATEGORY) return true
        return when (entry) {
            is BrowserEntry.ModelEntry -> {
                val classified = ModelBaselines.classifyModel(entry.model)
                PickerFilterState.matchesCategory(
                    selectedCategory,
                    entry.model.baseline,
                    classified.displayLabel,
                ) || (selectedCategory.equals("SDXL", ignoreCase = true) && classified == ModelBaselineKind.STANDARD_SDXL)
            }
            is BrowserEntry.PseudoModelEntry ->
                PickerFilterState.matchesCategory(selectedCategory, PseudoModels.STYLE_CATEGORY)
            is BrowserEntry.StyleEntry ->
                entry.style.categories.any { it.equals(selectedCategory, ignoreCase = true) }
        }
    }

    fun matchesQuery(
        entry: BrowserEntry,
        rawQuery: String,
    ): Boolean {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return true
        return when (entry) {
            is BrowserEntry.ModelEntry -> {
                val m = entry.model
                PickerFilterState.matchesQuery(
                    query = trimmed,
                    directCandidates = listOf(m.name, m.baseline, m.modelStyle, m.description, m.showcaseText),
                    listCandidates = m.tags + m.triggers,
                )
            }
            is BrowserEntry.PseudoModelEntry -> {
                val p = entry.pseudo
                PickerFilterState.matchesQuery(
                    trimmed,
                    p.displayName,
                    p.subtitle,
                    p.styleId,
                    PseudoModels.STYLE_CATEGORY,
                )
            }
            is BrowserEntry.StyleEntry -> {
                val s = entry.style
                PickerFilterState.matchesQuery(
                    query = trimmed,
                    directCandidates = listOf(s.name, s.model, s.id, s.source, s.creator),
                    listCandidates = s.categories,
                ) || matchesCreatorQuery(s.creator, trimmed)
            }
        }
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

    /**
     * Deterministic search ranking:
     * - When query is non-blank:
     *   tier 0 = exact style-name match
     *   tier 1 = exact model-name or pseudo-model display-name match
     *   tier 2 = substring / metadata match
     *   Tie-breakers: displayName (case-insensitive), then stableKey.
     * - When query is blank:
     *   Preserves catalog grouping while optionally pinning non-SD models above SD models.
     */
    fun filterAndRankEntries(
        entries: List<BrowserEntry>,
        query: String,
        selectedSources: Set<BrowserSourceType> = emptySet(),
        selectedCategory: String = PickerFilterState.ALL_CATEGORY,
        hostContext: BrowserHostContext = BrowserHostContext.FULL_PAGE,
        pinNonSdModels: Boolean = false,
    ): List<BrowserEntry> {
        val filtered = entries.filter { entry ->
            matchesSources(entry, selectedSources, hostContext) &&
                matchesCategory(entry, selectedCategory) &&
                matchesQuery(entry, query)
        }
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            if (!pinNonSdModels) return filtered
            val styles = filtered.filterIsInstance<BrowserEntry.StyleEntry>()
            val pseudos = filtered.filterIsInstance<BrowserEntry.PseudoModelEntry>()
            val models = filtered.filterIsInstance<BrowserEntry.ModelEntry>()
            val (sdFamily, nonSd) = models.partition { ModelBaselines.isSdFamily(it.model) }
            val orderedModels = nonSd.sortedByDescending { it.model.workers } +
                sdFamily.sortedByDescending { it.model.workers }
            return styles + pseudos + orderedModels
        }
        return filtered.sortedWith(
            compareBy<BrowserEntry> { matchRankTier(it, trimmed) }
                .thenBy { it.displayName.lowercase() }
                .thenBy { it.identity.stableKey },
        )
    }

    fun matchRankTier(entry: BrowserEntry, trimmedQuery: String): Int = when {
        entry is BrowserEntry.StyleEntry &&
            entry.style.name.trim().equals(trimmedQuery, ignoreCase = true) -> 0
        entry is BrowserEntry.ModelEntry &&
            entry.model.name.trim().equals(trimmedQuery, ignoreCase = true) -> 1
        entry is BrowserEntry.PseudoModelEntry &&
            entry.pseudo.displayName.trim().equals(trimmedQuery, ignoreCase = true) -> 1
        else -> 2
    }

    fun activeResultFamily(
        filteredEntries: List<BrowserEntry>,
        selectedSources: Set<BrowserSourceType>,
        hostContext: BrowserHostContext = BrowserHostContext.FULL_PAGE,
    ): BrowserResultFamily {
        val allowed = allowedSourcesFor(hostContext).toSet()
        val effectiveSources = selectedSources.intersect(allowed)
        if (hostContext == BrowserHostContext.MODEL_OVERRIDE) {
            return BrowserResultFamily.MODELS
        }
        if (filteredEntries.isNotEmpty()) {
            val hasModels = filteredEntries.any {
                it is BrowserEntry.ModelEntry || it is BrowserEntry.PseudoModelEntry
            }
            val hasStyles = filteredEntries.any { it is BrowserEntry.StyleEntry }
            return when {
                hasModels && hasStyles -> BrowserResultFamily.MIXED
                hasModels -> BrowserResultFamily.MODELS
                else -> BrowserResultFamily.STYLES
            }
        }
        if (effectiveSources.isNotEmpty()) {
            val wantsModels = BrowserSourceType.MODEL in effectiveSources ||
                BrowserSourceType.PSEUDO_MODEL in effectiveSources
            val wantsStyles = BrowserSourceType.API_STYLE in effectiveSources ||
                BrowserSourceType.REPO_STYLE in effectiveSources
            return when {
                wantsModels && wantsStyles -> BrowserResultFamily.MIXED
                wantsModels -> BrowserResultFamily.MODELS
                else -> BrowserResultFamily.STYLES
            }
        }
        return BrowserResultFamily.MIXED
    }

    fun multiSelectModeFor(
        family: BrowserResultFamily,
        hostContext: BrowserHostContext,
    ): MultiSelectMode {
        if (hostContext != BrowserHostContext.IMAGE_GEN_PICKER) return MultiSelectMode.NONE
        return when (family) {
            BrowserResultFamily.MODELS -> MultiSelectMode.MULTI_MODEL
            BrowserResultFamily.STYLES -> MultiSelectMode.MULTI_STYLE
            BrowserResultFamily.MIXED -> MultiSelectMode.NONE
        }
    }

    /**
     * Checks whether the user is allowed to override the model for a single active style.
     * - Repo styles and pseudo-models allow model override.
     * - API styles allow override only when real metadata does NOT lock MODEL.
     * - An API style that locks MODEL (or has a fixed model with locked metadata) blocks silent replacement.
     */
    fun styleModelOverrideCompatibility(style: HordeStyle?): ModelOverrideCompatibility {
        if (style == null || style.id == "none" || PseudoModels.isPseudoStyle(style)) {
            return ModelOverrideCompatibility.ALLOWED
        }
        if (!isApiStyle(style)) {
            return ModelOverrideCompatibility.ALLOWED
        }
        if (StyleFieldLock.MODEL in style.lockedFields) {
            return ModelOverrideCompatibility.LOCKED_BY_API_STYLE
        }
        if (style.modelOverrideSupported == false) {
            return ModelOverrideCompatibility.UNSUPPORTED_API_STYLE
        }
        // Dual-source styles or API styles whose metadata explicitly leaves MODEL overridable may override.
        if (style.modelOverrideSupported == true || style.inRepo || style.lockedFields.isNotEmpty() || style.model.isNullOrBlank()) {
            return ModelOverrideCompatibility.ALLOWED
        }
        // For API-only styles with a pinned model and no lock metadata establishing override support,
        // preserve the preset model rather than silently replacing it.
        return ModelOverrideCompatibility.UNSUPPORTED_API_STYLE
    }

    fun activeStyleModelOverrideCompatibility(activeStyles: List<HordeStyle>): ModelOverrideCompatibility {
        val realStyles = activeStyles.filter { it.id != "none" && !PseudoModels.isPseudoStyle(it) }
        for (style in realStyles) {
            val compat = styleModelOverrideCompatibility(style)
            if (!compat.isAllowed) return compat
        }
        return ModelOverrideCompatibility.ALLOWED
    }

    fun maxColumnsForWidth(availableWidthDp: Float): Int = when {
        availableWidthDp >= 1020f -> 4
        availableWidthDp >= 740f -> 3
        availableWidthDp >= 520f -> 2
        else -> 1
    }

    fun clampColumns(requested: Int, availableWidthDp: Float): Int =
        requested.coerceIn(MIN_COLUMNS, maxColumnsForWidth(availableWidthDp))
}
