package net.hordeslop.studio.domain

/**
 * Classifies an item shown in [net.hordeslop.studio.ui.screens.GalleryViewerModal]
 * so all HUD bars, overflow menus, and action pills share one capability contract.
 */
enum class GalleryViewerEntryKind {
    IMAGE,
    CENSORED_NSFW,
    CSAM_BLOCKED,
    CENSORED_MIXED,
    GENERAL_ERROR,
    NONE,
    ;

    val isErrorEntry: Boolean
        get() = this == CENSORED_NSFW ||
            this == CSAM_BLOCKED ||
            this == CENSORED_MIXED ||
            this == GENERAL_ERROR

    val isCensoredOrBlocked: Boolean
        get() = this == CENSORED_NSFW ||
            this == CSAM_BLOCKED ||
            this == CENSORED_MIXED
}

data class GalleryViewerCapabilities(
    val entryKind: GalleryViewerEntryKind,
    val canToggleFavorite: Boolean,
    val canDirectReroll: Boolean,
    val canResubmitWithSeedMenu: Boolean,
    val canApplySettingsToStudio: Boolean,
    val canToggleFullscreen: Boolean,
    val canOpenMoreMenu: Boolean,
    val canViewRequestInfo: Boolean,
    val canViewServerResponse: Boolean,
    val canShareParameters: Boolean,
    val canCopyRequestJson: Boolean,
    val canCopyCurl: Boolean,
    val canOpenInExternalApp: Boolean,
    val canSetWallpaper: Boolean,
    val canInspectEmbeddedMetadata: Boolean,
    val canMoveToExternalStorage: Boolean,
    val canFilterSameRequest: Boolean,
    val canViewDetails: Boolean,
    val canCopyImage: Boolean,
    val canOpenShareMenu: Boolean,
    val canShareImage: Boolean,
    val canDelete: Boolean,
    val supportsNsfwOverride: Boolean,
) {
    companion object {
        private const val APP_STORAGE_DESTINATION = "App Storage/images"

        fun classifyJob(job: HordeJob): GalleryViewerEntryKind {
            val msg = job.errorMessage?.trim().orEmpty()
            val hasCsam = msg.contains("CSAM blocked", ignoreCase = true) ||
                msg.equals("csam", ignoreCase = true)
            val hasCensoredNsfw = msg.contains("Censored NSFW", ignoreCase = true) ||
                msg.equals("censored", ignoreCase = true)
            return when {
                hasCsam && hasCensoredNsfw -> GalleryViewerEntryKind.CENSORED_MIXED
                hasCsam -> GalleryViewerEntryKind.CSAM_BLOCKED
                hasCensoredNsfw -> GalleryViewerEntryKind.CENSORED_NSFW
                else -> GalleryViewerEntryKind.GENERAL_ERROR
            }
        }

        fun forImage(image: SavedImage): GalleryViewerCapabilities {
            val hasRequestPayload = image.requestJson.isNotBlank()
            return GalleryViewerCapabilities(
                entryKind = GalleryViewerEntryKind.IMAGE,
                canToggleFavorite = true,
                canDirectReroll = true,
                canResubmitWithSeedMenu = false,
                canApplySettingsToStudio = true,
                canToggleFullscreen = true,
                canOpenMoreMenu = true,
                canViewRequestInfo = true,
                canViewServerResponse = true,
                canShareParameters = true,
                canCopyRequestJson = hasRequestPayload,
                canCopyCurl = hasRequestPayload,
                canOpenInExternalApp = true,
                canSetWallpaper = true,
                canInspectEmbeddedMetadata = true,
                canMoveToExternalStorage = image.destinationLabel == APP_STORAGE_DESTINATION,
                canFilterSameRequest = true,
                canViewDetails = true,
                canCopyImage = true,
                canOpenShareMenu = true,
                canShareImage = true,
                canDelete = true,
                supportsNsfwOverride = true,
            )
        }

        fun forJob(job: HordeJob): GalleryViewerCapabilities {
            val kind = classifyJob(job)
            val hasRequestPayload = !LiveGenerationParser.isEmptyPayloadJson(job.submittedPayloadJson)
            val hasResubmittable = LiveGenerationParser.hasResubmittableMetadata(job)
            val hasAnyParams = LiveGenerationParser.hasAnyJobParameters(job)
            return GalleryViewerCapabilities(
                entryKind = kind,
                canToggleFavorite = false,
                canDirectReroll = false,
                canResubmitWithSeedMenu = hasResubmittable,
                canApplySettingsToStudio = hasAnyParams,
                canToggleFullscreen = true,
                canOpenMoreMenu = true,
                canViewRequestInfo = true,
                canViewServerResponse = true,
                canShareParameters = hasResubmittable,
                canCopyRequestJson = hasRequestPayload,
                canCopyCurl = hasRequestPayload,
                canOpenInExternalApp = false,
                canSetWallpaper = false,
                canInspectEmbeddedMetadata = false,
                canMoveToExternalStorage = false,
                canFilterSameRequest = job.requestId.isNotBlank(),
                canViewDetails = true,
                canCopyImage = false,
                canOpenShareMenu = true,
                canShareImage = false,
                canDelete = true,
                supportsNsfwOverride = false,
            )
        }

        fun empty(): GalleryViewerCapabilities = GalleryViewerCapabilities(
            entryKind = GalleryViewerEntryKind.NONE,
            canToggleFavorite = false,
            canDirectReroll = false,
            canResubmitWithSeedMenu = false,
            canApplySettingsToStudio = false,
            canToggleFullscreen = false,
            canOpenMoreMenu = false,
            canViewRequestInfo = false,
            canViewServerResponse = false,
            canShareParameters = false,
            canCopyRequestJson = false,
            canCopyCurl = false,
            canOpenInExternalApp = false,
            canSetWallpaper = false,
            canInspectEmbeddedMetadata = false,
            canMoveToExternalStorage = false,
            canFilterSameRequest = false,
            canViewDetails = false,
            canCopyImage = false,
            canOpenShareMenu = false,
            canShareImage = false,
            canDelete = false,
            supportsNsfwOverride = false,
        )
    }
}

/**
 * Formats the shared Gallery viewer metadata header lines (ID/seed and model/style)
 * so windowed and fullscreen HUD surfaces stay consistent and omit absent/pseudo styles.
 */
object GalleryViewerHeaderFormatter {
    fun resolveDisplayStyleName(styleId: String?, styleName: String?): String? {
        fun cleanRealToken(raw: String?, isId: Boolean): String? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            if (trimmed.equals("none", ignoreCase = true)) return null
            if (trimmed.equals("Raw Prompt", ignoreCase = true)) return null
            if (isId) {
                if (PseudoModels.isPseudoStyleId(trimmed)) return null
            } else {
                if (PseudoModels.fromModelName(trimmed) != null || PseudoModels.isPseudoStyleId(trimmed)) {
                    return null
                }
            }
            return trimmed
        }
        return cleanRealToken(styleName, isId = false) ?: cleanRealToken(styleId, isId = true)
    }

    fun formatIdAndSeedLabel(
        activeImage: SavedImage?,
        activeErrorJob: HordeJob?,
    ): String {
        val base = when {
            activeImage != null -> "${activeImage.requestId.take(8)} · ${activeImage.generationId.take(8)}"
            activeErrorJob != null -> "${activeErrorJob.requestId.ifBlank { activeErrorJob.id }.take(8)} · ${activeErrorJob.finished}/${activeErrorJob.total}"
            else -> return ""
        }
        val seed = when {
            activeImage != null -> activeImage.seed.trim()
            activeErrorJob != null -> CensorshipRecoveryPolicy.resolveSeed(activeErrorJob)
            else -> ""
        }
        return if (seed.isNotEmpty()) "$base · $seed" else base
    }

    fun formatModelLabel(
        activeImage: SavedImage?,
        activeErrorJob: HordeJob?,
    ): String = when {
        activeImage != null -> activeImage.model.trim()
        activeErrorJob != null -> activeErrorJob.models.joinToString(", ").trim()
        else -> ""
    }

    fun formatStyleLabel(
        activeImage: SavedImage?,
        activeErrorJob: HordeJob?,
    ): String? = when {
        activeImage != null -> resolveDisplayStyleName(activeImage.styleId, activeImage.styleName)
        activeErrorJob != null -> resolveDisplayStyleName(activeErrorJob.styleId, activeErrorJob.styleName)
        else -> null
    }

    fun formatModelAndStyleLabel(
        activeImage: SavedImage?,
        activeErrorJob: HordeJob?,
    ): String {
        val model = formatModelLabel(activeImage, activeErrorJob)
        val style = formatStyleLabel(activeImage, activeErrorJob)
        return when {
            model.isNotEmpty() && style != null -> "$model · $style"
            style != null -> style
            else -> model
        }
    }
}
