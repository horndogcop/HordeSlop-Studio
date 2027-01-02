package net.hordeslop.studio.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import net.hordeslop.studio.data.storage.ImageRelinkOptions
import net.hordeslop.studio.data.storage.ImageRelinkOutcome
import net.hordeslop.studio.data.storage.ImageRelinkProgress
import net.hordeslop.studio.data.storage.ScanTarget
import net.hordeslop.studio.ui.screens.ImageRelinkUiState
import net.hordeslop.studio.ui.screens.buildImageRelinkPermissionMessage
import net.hordeslop.studio.ui.screens.buildImageRelinkToastMessage
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.repository.HordecraftRepository
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.CopyImageResult
import net.hordeslop.studio.data.local.OpenInAppResult
import net.hordeslop.studio.data.local.ShareMetadataAction
import net.hordeslop.studio.domain.*
import net.hordeslop.studio.domain.TiInjectMode
import net.hordeslop.studio.domain.TriStateNsfwFilter
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.service.HordeJobService
import net.hordeslop.studio.service.OutsideCollectorService
import net.hordeslop.studio.domain.StyleContractEngine
import kotlinx.serialization.json.JsonArray

data class StudioUiState(
    val prompt: String = TemplatePrompts.pickRandomTemplatePrompt(),
    val negativePrompt: String = "blurry, watermark, oversaturated, plastic",
    val models: List<HordeModel> = HordeConstants.FALLBACK_SEED_MODELS,
    val selectedModels: List<String> = listOf("Juggernaut XL"),
    val multiModelEnabled: Boolean = false,
    val dispatchMode: MultiModelDispatchMode = MultiModelDispatchMode.COMBINED,
    val hasManualGenerationOverrides: Boolean = false,
    val lastAppPickedModel: String? = null,
    val omittedRequestFields: Set<String> = emptySet(),
    val legacyModelDefaults: Map<String, UserModelPreset> = emptyMap(),
    val styles: List<HordeStyle> = listOf(HordeStyle(id = "none", name = "Raw Prompt", source = "None")),
    val selectedStyleId: String = "none",
    val selectedStyleIds: List<String> = listOf("none"),
    val multiStyleEnabled: Boolean = false,
    val seed: String = "",
    val steps: Int = 30,
    val cfg: Float = 7.0f,
    val clipSkip: Int = 1,
    val width: Int = 1024,
    val height: Int = 1024,
    val sampler: String = "k_euler",
    val scheduler: String = "normal",
    val showAllSamplers: Boolean = false,
    val recommendedSamplers: List<String> = HordeConstants.RECOMMENDED_SAMPLERS,
    val allSamplers: List<String> = (HordeConstants.RECOMMENDED_SAMPLERS + HordeConstants.ADVANCED_SAMPLERS).distinct(),
    val nsfw: Boolean = false,
    val censorNsfw: Boolean = true,
    val imageCount: Int = 1,
    val loras: List<AttachedLora> = emptyList(),
    val tis: List<AttachedTi> = emptyList(),
    val queuePaused: Boolean = false,
    val civitaiResultsLoras: List<AttachedLora> = emptyList(),
    val civitaiResultsTis: List<AttachedTi> = emptyList(),
    val civitaiLoading: Boolean = false,
    val civitaiLoraNextToken: CivitaiSearchPageCursor? = null,
    val civitaiTiNextToken: CivitaiSearchPageCursor? = null,
    val civitaiLoraLoadingMore: Boolean = false,
    val civitaiTiLoadingMore: Boolean = false,
    val civitaiLoraError: String? = null,
    val civitaiTiError: String? = null,
    val userStats: UserStatsSummary = UserStatsSummary(authMode = net.hordeslop.studio.domain.AuthMode.ANONYMOUS),
    val hordePerformance: HordePerformanceSummary? = null,
    val loadingModels: Boolean = false,
    val modelsAvailabilityStale: Boolean = false,
    val modelsFetchError: String? = null,
    val toastMessage: String? = null,
    val clipSkipInAdvanced: Boolean = true,
    val hiresFix: Boolean = false,
    val transparent: Boolean = false,
    val faceFixer: String? = null,
    val faceFixerStrength: Float = HordeConstants.DEFAULT_FACE_FIXER_STRENGTH,
    val upscaler: String? = null,
    val stripBackground: Boolean = false,
    val trustedWorkers: Boolean = false,
    val slowWorkers: Boolean = true,
    val extraSlowWorkers: Boolean = false,
    val allowDowngrade: Boolean = true,
    val replacementFilter: Boolean = true,
    val liveRemoteGenerations: List<LiveRemoteGeneration> = emptyList(),
    val liveRemoteTextIds: List<String> = emptyList(),
    val liveRemoteAlchemyIds: List<String> = emptyList(),
    val liveRemoteAuthMode: AuthMode = AuthMode.ANONYMOUS,
    val liveRemoteLoading: Boolean = false,
    val liveRemoteError: String? = null,
    val liveRemoteLastUpdatedMillis: Long = 0L,
    val manualWidth: Int = width,
    val manualHeight: Int = height,
    val hasManualWidthOverride: Boolean = false,
    val hasManualHeightOverride: Boolean = false,
    val hasManualSizeOverride: Boolean = hasManualWidthOverride || hasManualHeightOverride,
    val hasUserCustomizedSize: Boolean = false,
    val sizeLockEnabled: Boolean = false,
    val aspectRatioLocked: Boolean = false,
    val targetResolutionLocked: Boolean = false,
    val lockedAspectRatio: Pair<Int, Int>? = null,
    val lockedTargetMp: Double? = null,
    val showKudosModal: Boolean = false,
    val kudosTransferInitialRecipient: String? = null,
    val showProfileModal: Boolean = false,
    val showUserLookupModal: Boolean = false,
    val inspectedUserLookupQuery: String = "",
    val inspectedUserLookupLoading: Boolean = false,
    val inspectedUserLookupError: String? = null,
    val inspectedUserProfile: UserStatsSummary? = null,
    val inspectedUserModSaving: Boolean = false,
    val showWorkersModal: Boolean = false,
    val showSharedKeysModal: Boolean = false,
    val showTeamsModal: Boolean = false,
    val kudosTransferConfirmData: Pair<String, Long>? = null,
    val kudosTransferBusy: Boolean = false,
    val profileSaving: Boolean = false,
    val workersList: List<HordeWorker> = emptyList(),
    val workersLoading: Boolean = false,
    val workersFilter: WorkerFilterChip = WorkerFilterChip.ALL,
    val workersScope: WorkerDirectoryScope = WorkerDirectoryScope.MY_WORKERS,
    val workersTypeFilter: WorkerTypeFilter = WorkerTypeFilter.ALL,
    val workersSearchQuery: String = "",
    val workersSort: WorkerSortOption = WorkerSortOption.UPTIME,
    val workersModelFilter: String = "",
    val workersTeamIdFilter: String? = null,
    val workersTeamNameFilter: String? = null,
    val workersOwnerIdFilter: Long? = null,
    val workersDirectoryList: List<HordeWorker> = emptyList(),
    val workersNextCursor: String? = null,
    val workersTotalCount: Int = 0,
    val workersPager: WorkerDirectoryPagerState = WorkerDirectoryPagerState(),
    val workersLoadingMore: Boolean = false,
    val workersUserLookupResult: UserWorkersLookupResult? = null,
    val selectedInspectionWorker: HordeWorker? = null,
    val workerInspectionFromModal: Boolean = false,
    val sharedKeysList: List<HordeSharedKey> = emptyList(),
    val sharedKeysLoading: Boolean = false,
    val createdSharedKeyBanner: HordeSharedKey? = null,
    val showCreateSharedKeyDialog: Boolean = false,
    val teamsList: List<HordeTeam> = emptyList(),
    val teamsLoading: Boolean = false,
    val selectedTeamDetail: HordeTeam? = null,
) {
    val activeStyles: List<HordeStyle>
        get() = selectedStyleIds
            .filterNot { PseudoModels.isPseudoStyleId(it) }
            .mapNotNull { id -> styles.firstOrNull { it.id == id } }
            .ifEmpty {
                val fallbackId = if (PseudoModels.isPseudoStyleId(selectedStyleId)) "none" else selectedStyleId
                listOfNotNull(
                    styles.firstOrNull { it.id == fallbackId }
                        ?: styles.firstOrNull { it.id == "none" },
                )
            }

    val activeStyle: HordeStyle?
        get() = activeStyles.firstOrNull()

    val activePseudoModel: PseudoModel?
        get() = selectedModels.firstNotNullOfOrNull { PseudoModels.fromModelName(it) }

    val primaryModel: HordeModel
        get() {
            val firstSelected = selectedModels.firstOrNull()
            return models.firstOrNull { it.name == firstSelected }
                ?: firstSelected?.let { sel ->
                    models.firstOrNull {
                        HordeModelAvailability.normalizeModelKey(it.name) ==
                            HordeModelAvailability.normalizeModelKey(sel)
                    }
                }
                ?: models.firstOrNull()
                ?: HordeConstants.FALLBACK_SEED_MODELS.first()
        }

    fun resolveSize(sizeLockEnabled: Boolean = this.sizeLockEnabled): StyleSizeResolution =
        StyleContractEngine.resolveStyleSize(
            selectedStyles = activeStyles,
            sizeLockEnabled = sizeLockEnabled,
            manualWidth = manualWidth,
            manualHeight = manualHeight,
            hasManualWidthOverride = hasManualWidthOverride || hasManualSizeOverride,
            hasManualHeightOverride = hasManualHeightOverride || hasManualSizeOverride,
            multiStyleEnabled = multiStyleEnabled,
        )

    fun isFieldLocked(lock: StyleFieldLock): Boolean =
        when (lock) {
            StyleFieldLock.WIDTH -> resolveSize().isWidthLocked
            StyleFieldLock.HEIGHT -> resolveSize().isHeightLocked
            StyleFieldLock.SIZE -> resolveSize().isLocked
            else -> activeStyles.any { it.id != "none" && !PseudoModels.isPseudoStyle(it) && lock in it.lockedFields }
        }

    fun withResolvedStyleSize(
        sizeLockEnabled: Boolean = this.sizeLockEnabled,
        previousState: StudioUiState? = null,
    ): StudioUiState {
        var nextManualW = manualWidth
        var nextManualH = manualHeight
        val widthOverride = hasManualWidthOverride || hasManualSizeOverride
        val heightOverride = hasManualHeightOverride || hasManualSizeOverride
        val initial = StyleContractEngine.resolveStyleSize(
            selectedStyles = activeStyles,
            sizeLockEnabled = sizeLockEnabled,
            manualWidth = nextManualW,
            manualHeight = nextManualH,
            hasManualWidthOverride = widthOverride,
            hasManualHeightOverride = heightOverride,
            multiStyleEnabled = multiStyleEnabled,
        )
        if (previousState != null) {
            val prevResolved = previousState.resolveSize(sizeLockEnabled)
            if (!initial.hasStyleWidth && !widthOverride && prevResolved.hasStyleWidth) {
                nextManualW = previousState.width
            }
            if (!initial.hasStyleHeight && !heightOverride && prevResolved.hasStyleHeight) {
                nextManualH = previousState.height
            }
        }
        val resolved = StyleContractEngine.resolveStyleSize(
            selectedStyles = activeStyles,
            sizeLockEnabled = sizeLockEnabled,
            manualWidth = nextManualW,
            manualHeight = nextManualH,
            hasManualWidthOverride = widthOverride,
            hasManualHeightOverride = heightOverride,
            multiStyleEnabled = multiStyleEnabled,
        )
        return copy(
            sizeLockEnabled = sizeLockEnabled,
            manualWidth = nextManualW,
            manualHeight = nextManualH,
            width = resolved.width,
            height = resolved.height,
        )
    }

    fun withRecomputedClipSkipLocation(): StudioUiState =
        copy(clipSkipInAdvanced = shouldMoveClipSkipToAdvanced(primaryModel, clipSkip, activeStyle))

    fun enforcingReplacementFilterLimit(
        previousFilterEnabled: Boolean = replacementFilter,
    ): StudioUiState {
        if (!replacementFilter) return this
        val expandedLen = StyleContractEngine.maxExpandedPromptLength(
            prompt = prompt,
            negativePrompt = negativePrompt,
            activeStyles = activeStyles,
            multiStyleEnabled = multiStyleEnabled,
        )
        return if (expandedLen > HordeConstants.MAX_REPLACEMENT_FILTER_PROMPT_CHARS) {
            copy(
                replacementFilter = false,
                toastMessage = if (previousFilterEnabled) {
                    "Prompt filter disabled automatically (prompt exceeds 7000 characters)"
                } else {
                    toastMessage
                },
            )
        } else {
            this
        }
    }

    fun applyingParsedMetadata(
        meta: ParsedImageMetadata,
        toastMessage: String? = this.toastMessage,
    ): StudioUiState {
        val explicitLoras = meta.loraSpecs.ifEmpty {
            meta.loras.mapNotNull(ParsedImageMetadata::parseDisplayLora)
        }
        val explicitStyleId = meta.styleId
            ?: meta.rawFields["styleId"]
            ?: meta.rawFields["styleid"]
            ?: meta.rawFields["styleKey"]?.substringAfter(':')
        val explicitStyleName = meta.styleName
            ?: meta.rawFields["title"]
            ?: meta.rawFields["style"]
        val isPartialSimpleLink = meta.format == "URL" &&
            meta.prompt.isBlank() &&
            meta.negativePrompt.isBlank() &&
            meta.rawPayloadJson == null &&
            explicitLoras.isEmpty() &&
            meta.tiSpecs.isEmpty() &&
            meta.steps == null &&
            meta.cfg == null &&
            meta.width == null &&
            meta.height == null

        return applyingGenerationParameters(
            payloadJson = meta.rawPayloadJson,
            explicitPrompt = meta.prompt,
            explicitNegativePrompt = meta.negativePrompt,
            explicitModels = meta.model?.trim()?.ifBlank { null }?.let(::listOf),
            explicitStyleId = explicitStyleId,
            explicitStyleName = explicitStyleName,
            explicitRawPrompt = meta.rawPrompt,
            explicitRawNegativePrompt = meta.rawNegativePrompt,
            explicitSeed = meta.seed,
            explicitSteps = meta.steps,
            explicitCfg = meta.cfg,
            explicitClipSkip = meta.clipSkip,
            explicitSampler = meta.sampler,
            explicitScheduler = meta.scheduler,
            explicitWidth = meta.width,
            explicitHeight = meta.height,
            explicitImageCount = meta.imageCount,
            explicitHiresFix = meta.hiresFix,
            explicitNsfw = meta.nsfw,
            explicitCensorNsfw = meta.censorNsfw,
            explicitLoras = explicitLoras.takeIf { it.isNotEmpty() },
            explicitTis = meta.tiSpecs.takeIf { it.isNotEmpty() },
            explicitIsExternal = meta.isExternalSource,
            preserveAttachmentsWhenAbsent = isPartialSimpleLink,
            resetMissingFlags = !isPartialSimpleLink,
            toastMessage = toastMessage,
        )
    }

    fun applyingJobParameters(
        job: HordeJob,
        overrideNsfw: Boolean? = null,
        overrideCensorNsfw: Boolean? = null,
        overrideClipSkip: Int? = null,
        toastMessage: String? = this.toastMessage,
    ): StudioUiState {
        val parsedJobObj = HordeJson.parseObjectOrNull(job.submittedPayloadJson)
        val genHeader = parsedJobObj?.stringOrNull("generator")?.trim()
        val isExternalJob = !genHeader.isNullOrBlank() && !StudioPayloadMetadata.isStudioGenerator(genHeader)
        return applyingGenerationParameters(
            payloadJson = job.submittedPayloadJson,
            explicitPrompt = job.prompt.takeUnless {
                LiveGenerationParser.isFallbackPrompt(it, job.requestId.ifBlank { job.id })
            },
            explicitNegativePrompt = job.negativePrompt,
            explicitModels = job.models.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() },
            explicitStyleId = job.styleId,
            explicitStyleName = job.styleName,
            explicitRawPrompt = job.rawPrompt,
            explicitRawNegativePrompt = job.rawNegativePrompt,
            explicitSeed = job.seed,
            explicitClipSkip = overrideClipSkip,
            explicitNsfw = overrideNsfw,
            explicitCensorNsfw = overrideCensorNsfw,
            explicitImageCount = job.total.takeIf { it > 0 },
            explicitIsExternal = isExternalJob,
            preserveAttachmentsWhenAbsent = false,
            resetMissingFlags = true,
            toastMessage = toastMessage,
        )
    }

    fun applyingSavedImage(
        image: SavedImage,
        toastMessage: String? = "Sent settings to Studio",
    ): StudioUiState {
        val textMeta = if (!image.requestJson.trim().startsWith("{") && image.requestJson.isNotBlank()) {
            ImageMetadataExtractor.parseRawMetadataText(image.requestJson)
        } else {
            null
        }
        val textLoraSpecs = textMeta?.let {
            it.loraSpecs.ifEmpty { it.loras.mapNotNull(ParsedImageMetadata::parseDisplayLora) }
        }?.takeIf { it.isNotEmpty() }
        val statusObj = HordeJson.parseObjectOrNull(image.statusMetadataJson)
        val statusModel = statusObj?.nonBlankStringOrNull("model")
        val statusImported = statusObj?.boolOrNull("imported") == true
        val reqObj = HordeJson.parseObjectOrNull(image.requestJson)
        val reqGen = reqObj?.stringOrNull("generator")?.trim()
        val isExternalSaved = when {
            textMeta != null -> textMeta.isExternalSource
            !reqGen.isNullOrBlank() -> !StudioPayloadMetadata.isStudioGenerator(reqGen)
            statusImported -> true
            else -> false
        }
        val fallbackModel = image.model.trim().ifBlank { null } ?: statusModel

        return applyingGenerationParameters(
            payloadJson = image.requestJson,
            explicitPrompt = image.prompt,
            explicitNegativePrompt = image.negativePrompt,
            explicitModels = fallbackModel?.let(::listOf),
            explicitStyleId = image.styleId ?: textMeta?.styleId,
            explicitStyleName = image.styleName ?: textMeta?.styleName,
            explicitRawPrompt = image.rawPrompt ?: textMeta?.rawPrompt,
            explicitRawNegativePrompt = image.rawNegativePrompt ?: textMeta?.rawNegativePrompt,
            explicitSeed = image.seed,
            explicitSteps = image.steps.takeIf { it > 0 } ?: textMeta?.steps,
            explicitCfg = image.cfg.takeIf { it.isFinite() && it > 0f } ?: textMeta?.cfg,
            explicitClipSkip = image.clipSkip.takeIf { it > 0 } ?: textMeta?.clipSkip,
            explicitSampler = image.sampler.ifBlank { null } ?: textMeta?.sampler,
            explicitScheduler = image.scheduler.ifBlank { null } ?: textMeta?.scheduler,
            explicitWidth = image.width.takeIf { it > 0 } ?: textMeta?.width,
            explicitHeight = image.height.takeIf { it > 0 } ?: textMeta?.height,
            explicitHiresFix = textMeta?.hiresFix,
            explicitNsfw = textMeta?.nsfw,
            explicitCensorNsfw = textMeta?.censorNsfw,
            explicitImageCount = textMeta?.imageCount,
            explicitLoras = textLoraSpecs,
            explicitTis = textMeta?.tiSpecs?.takeIf { it.isNotEmpty() },
            explicitIsExternal = isExternalSaved,
            preserveAttachmentsWhenAbsent = false,
            resetMissingFlags = true,
            toastMessage = toastMessage,
        )
    }

    fun applyingHistoryRecord(
        record: PromptRecord,
        toastMessage: String? = "Applied prompt from history",
    ): StudioUiState {
        val parsedPayload = HordeJson.parseObjectOrNull(record.requestJson)
            ?.let(StyleContractEngine::stripInvalidNegativePromptField)
        val studioStyleObj = parsedPayload?.objectOrNull("studio_style")
        val studioRawPrompt = studioStyleObj?.stringOrNull("raw_prompt")
        val studioRawNegativePrompt = studioStyleObj?.stringOrNull("raw_negative_prompt")

        val payloadPromptRaw = parsedPayload?.stringOrNull("prompt")
        val splitPayloadPrompt = payloadPromptRaw?.let(HordePromptFormat::splitCombinedPrompt)
        val basePos = record.prompt.trim().ifBlank { null }
            ?: splitPayloadPrompt?.first?.ifBlank { null }
            ?: ""
        val baseNeg = when {
            record.prompt.isNotBlank() -> record.negativePrompt
            splitPayloadPrompt != null -> splitPayloadPrompt.second.ifBlank { record.negativePrompt }
            else -> record.negativePrompt
        }

        val resolvedRawPrompt = record.rawPrompt?.takeIf { it.isNotBlank() }
            ?: studioRawPrompt?.takeIf { it.isNotBlank() }
        val resolvedRawNegative = record.rawNegativePrompt ?: studioRawNegativePrompt

        // Legacy records created before rawPrompt/rawNegativePrompt were stored may reference
        // a client-side style via styleId/title/studio_style; unexpand purely to recover raw prompts.
        val legacyClientStyle = if (resolvedRawPrompt == null || resolvedRawNegative == null) {
            val studioStyleId = studioStyleObj?.stringOrNull("id")
                .cleanStyleTokenOrNull(excludePseudo = true)
            val studioStyleName = studioStyleObj?.stringOrNull("name")
                .cleanStyleTokenOrNull()
            val cleanRecordStyleId = record.styleId
                .cleanStyleTokenOrNull(excludePseudo = true)
            val cleanRecordTitle = record.title
                .cleanStyleTokenOrNull()
            val eligibleClientStyles = styles.filter {
                it.id != "none" && !PseudoModels.isPseudoStyle(it) && !it.inApi && it.source != "Styles API"
            }
            val candidateIds = listOfNotNull(cleanRecordStyleId, studioStyleId).distinct()
            val candidateNames = listOfNotNull(cleanRecordTitle, studioStyleName).distinct()
            candidateIds.firstNotNullOfOrNull { cid ->
                eligibleClientStyles.firstOrNull { it.id.equals(cid, ignoreCase = true) }
            } ?: candidateNames.firstNotNullOfOrNull { cname ->
                eligibleClientStyles.firstOrNull { it.name.equals(cname, ignoreCase = true) }
            } ?: studioStyleObj?.let { obj ->
                val isApi = obj.boolOrNull("in_api") ?: (parsedPayload?.get("style") != null)
                if (!isApi && !studioStyleId.isNullOrBlank()) {
                    HordeStyle(
                        id = studioStyleId,
                        name = studioStyleName ?: studioStyleId,
                        source = obj.stringOrNull("source")?.takeIf { it.isNotBlank() } ?: "Styles Repo",
                        promptTemplate = obj.stringOrNull("prompt_template") ?: "{p}",
                        negativeTemplate = obj.stringOrNull("negative_template") ?: "{np}",
                        rawPromptTemplate = obj.stringOrNull("raw_prompt_template"),
                        inApi = false,
                        inRepo = obj.boolOrNull("in_repo") ?: true,
                    )
                } else {
                    null
                }
            }
        } else {
            null
        }

        val (nextPrompt, nextNegative) = when {
            resolvedRawPrompt != null || (legacyClientStyle != null && resolvedRawNegative != null) -> {
                val safeNeg = resolvedRawNegative
                    ?: StyleContractEngine.unexpandClientStylePrompt(legacyClientStyle!!, basePos, baseNeg).second
                (resolvedRawPrompt ?: basePos).ifBlank { prompt } to safeNeg
            }
            legacyClientStyle != null && basePos.isNotBlank() -> {
                val (uPos, uNeg) = StyleContractEngine.unexpandClientStylePrompt(legacyClientStyle, basePos, baseNeg)
                uPos.ifBlank { prompt } to uNeg
            }
            else -> {
                basePos.ifBlank { prompt } to baseNeg
            }
        }

        return copy(
            prompt = nextPrompt,
            negativePrompt = nextNegative,
            toastMessage = toastMessage,
        ).enforcingReplacementFilterLimit(previousFilterEnabled = replacementFilter)
    }

    fun applyingLiveGeneration(
        live: LiveRemoteGeneration,
        toastMessage: String? = "Applied live request parameters to Studio",
    ): StudioUiState {
        val fallbackLoras = live.loraNames.mapNotNull(ParsedImageMetadata::parseDisplayLora)
            .takeIf { it.isNotEmpty() }
        val fallbackTis = live.tiNames.mapNotNull(::parseDisplayTi)
            .takeIf { it.isNotEmpty() }
        val rawObj = HordeJson.parseObjectOrNull(live.rawRequestJson)
        val genHeader = rawObj?.stringOrNull("generator")?.trim()
        val hasStudioProvenance = StudioPayloadMetadata.hasStudioProvenance(
            root = rawObj,
            rawGenerator = genHeader,
        )
        return applyingGenerationParameters(
            payloadJson = live.rawRequestJson,
            explicitPrompt = live.prompt,
            explicitNegativePrompt = live.negativePrompt,
            explicitModels = live.models.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() },
            explicitSeed = live.seed,
            explicitSteps = live.steps,
            explicitCfg = live.cfg,
            explicitClipSkip = live.clipSkip,
            explicitSampler = live.sampler,
            explicitScheduler = live.scheduler,
            explicitWidth = live.width,
            explicitHeight = live.height,
            explicitImageCount = live.imageCount.takeIf { it > 0 },
            explicitHiresFix = live.hiresFix,
            explicitTrustedWorkers = live.trustedWorkers,
            explicitSlowWorkers = live.slowWorkers,
            explicitNsfw = live.nsfw,
            explicitCensorNsfw = live.censorNsfw,
            explicitLoras = fallbackLoras,
            explicitTis = fallbackTis,
            explicitIsExternal = !hasStudioProvenance,
            preserveAttachmentsWhenAbsent = false,
            resetMissingFlags = true,
            toastMessage = toastMessage,
        )
    }

    private fun applyingGenerationParameters(
        payloadJson: String?,
        explicitPrompt: String? = null,
        explicitNegativePrompt: String? = null,
        explicitModels: List<String>? = null,
        explicitStyleId: String? = null,
        explicitStyleName: String? = null,
        explicitRawPrompt: String? = null,
        explicitRawNegativePrompt: String? = null,
        explicitSeed: String? = null,
        explicitSteps: Int? = null,
        explicitCfg: Float? = null,
        explicitClipSkip: Int? = null,
        explicitSampler: String? = null,
        explicitScheduler: String? = null,
        explicitWidth: Int? = null,
        explicitHeight: Int? = null,
        explicitImageCount: Int? = null,
        explicitHiresFix: Boolean? = null,
        explicitTrustedWorkers: Boolean? = null,
        explicitSlowWorkers: Boolean? = null,
        explicitNsfw: Boolean? = null,
        explicitCensorNsfw: Boolean? = null,
        explicitLoras: List<ParsedLoraSpec>? = null,
        explicitTis: List<ParsedTiSpec>? = null,
        explicitIsExternal: Boolean? = null,
        preserveAttachmentsWhenAbsent: Boolean = false,
        resetMissingFlags: Boolean = false,
        toastMessage: String? = this.toastMessage,
    ): StudioUiState {
        val parsedPayload = HordeJson.parseObjectOrNull(payloadJson)
            ?.let(StyleContractEngine::stripInvalidNegativePromptField)
        val paramsObj = parsedPayload?.objectOrNull("params")
        val hasPayloadBody = parsedPayload != null && (
            parsedPayload.containsKey("prompt") ||
                parsedPayload.containsKey("params") ||
                parsedPayload.containsKey("models") ||
                parsedPayload.containsKey("style") ||
                parsedPayload.containsKey("styleId") ||
                parsedPayload.containsKey("style_id") ||
                parsedPayload.containsKey("studio_style") ||
                parsedPayload.containsKey("studio_loras") ||
                parsedPayload.containsKey("nsfw") ||
                parsedPayload.containsKey("censor_nsfw")
            )

        val studioStyleObj = parsedPayload?.objectOrNull("studio_style")
        val studioStyleId = studioStyleObj?.stringOrNull("id")
            .cleanStyleTokenOrNull(excludePseudo = true)
        val studioStyleName = studioStyleObj?.stringOrNull("name")
            .cleanStyleTokenOrNull()
        val studioRawPrompt = studioStyleObj?.stringOrNull("raw_prompt")
        val studioRawNegativePrompt = studioStyleObj?.stringOrNull("raw_negative_prompt")

        val payloadServerStyle = (parsedPayload?.get("styleId") ?: parsedPayload?.get("style_id") ?: parsedPayload?.get("style"))
            .primitiveContentOrNull()
            .cleanStyleTokenOrNull(excludePseudo = true)
        val cleanExplicitStyleId = explicitStyleId
            .cleanStyleTokenOrNull(excludePseudo = true)
        val cleanExplicitStyleName = explicitStyleName
            .cleanStyleTokenOrNull()

        val candidateIds = listOfNotNull(cleanExplicitStyleId, studioStyleId, payloadServerStyle).distinct()
        val candidateNames = listOfNotNull(cleanExplicitStyleName, studioStyleName, payloadServerStyle).distinct()
        val preferApiStyle = parsedPayload?.get("style") != null
        val eligibleStyles = styles.filter { it.id != "none" && !PseudoModels.isPseudoStyle(it) }
        val catalogMatchedStyle = candidateIds.firstNotNullOfOrNull { cid ->
            val byId = eligibleStyles.filter { it.id.equals(cid, ignoreCase = true) }
            if (preferApiStyle) byId.firstOrNull { it.inApi || it.source == "Styles API" } ?: byId.firstOrNull()
            else byId.firstOrNull { !it.inApi && it.source != "Styles API" } ?: byId.firstOrNull()
        } ?: candidateNames.firstNotNullOfOrNull { cname ->
            val byName = eligibleStyles.filter { it.name.equals(cname, ignoreCase = true) }
            if (preferApiStyle) byName.firstOrNull { it.inApi || it.source == "Styles API" } ?: byName.firstOrNull()
            else byName.firstOrNull { !it.inApi && it.source != "Styles API" } ?: byName.firstOrNull()
        }
        val syntheticFallbackStyle = if (catalogMatchedStyle == null) {
            val fallbackId = studioStyleId ?: payloadServerStyle ?: cleanExplicitStyleId
            val fallbackName = studioStyleName ?: cleanExplicitStyleName ?: fallbackId
            when {
                studioStyleObj != null && !fallbackId.isNullOrBlank() -> {
                    val isApi = studioStyleObj.boolOrNull("in_api")
                        ?: (parsedPayload["style"] != null)
                    val isRepo = studioStyleObj.boolOrNull("in_repo") ?: !isApi
                    val src = studioStyleObj.stringOrNull("source")?.takeIf { it.isNotBlank() }
                        ?: if (isApi) "Styles API" else "Styles Repo"
                    val locks = studioStyleObj.arrayOrNull("locked_fields")?.flatMap { elem ->
                        val text = elem.primitiveContentOrNull()
                        when (text) {
                            "SIZE" -> listOf(
                                StyleFieldLock.WIDTH,
                                StyleFieldLock.HEIGHT,
                                @Suppress("DEPRECATION") StyleFieldLock.SIZE,
                            )
                            null -> emptyList()
                            else -> runCatching { StyleFieldLock.valueOf(text) }.getOrNull()?.let(::listOf).orEmpty()
                        }
                    }?.toSet().orEmpty()
                    HordeStyle(
                        id = fallbackId,
                        name = fallbackName ?: fallbackId,
                        source = src,
                        model = studioStyleObj.stringOrNull("model"),
                        promptTemplate = studioStyleObj.stringOrNull("prompt_template") ?: "{p}",
                        negativeTemplate = studioStyleObj.stringOrNull("negative_template") ?: "{np}",
                        steps = studioStyleObj.intOrNull("steps"),
                        cfg = studioStyleObj.floatOrNull("cfg"),
                        sampler = studioStyleObj.stringOrNull("sampler"),
                        scheduler = studioStyleObj.stringOrNull("scheduler"),
                        clipSkip = studioStyleObj.intOrNull("clip_skip"),
                        width = studioStyleObj.intOrNull("width"),
                        height = studioStyleObj.intOrNull("height"),
                        lockedFields = locks,
                        rawPromptTemplate = studioStyleObj.stringOrNull("raw_prompt_template"),
                        inApi = isApi,
                        inRepo = isRepo,
                    )
                }
                !payloadServerStyle.isNullOrBlank() -> HordeStyle(
                    id = payloadServerStyle,
                    name = fallbackName ?: payloadServerStyle,
                    source = "Styles API",
                    inApi = true,
                )
                else -> null
            }
        } else {
            null
        }
        val matchedStyle = catalogMatchedStyle ?: syntheticFallbackStyle
        val nextStyles = if (syntheticFallbackStyle != null &&
            styles.none { it.id.equals(syntheticFallbackStyle.id, ignoreCase = true) }
        ) {
            styles + syntheticFallbackStyle
        } else {
            styles
        }
        val nextStyleId = matchedStyle?.id ?: "none"
        val nextStyleIds = listOf(nextStyleId)

        val payloadPromptRaw = parsedPayload?.stringOrNull("prompt")
        val splitPayloadPrompt = payloadPromptRaw?.let(HordePromptFormat::splitCombinedPrompt)
        val basePos = explicitPrompt?.trim()?.ifBlank { null }
            ?: splitPayloadPrompt?.first?.ifBlank { null }
            ?: ""
        val baseNeg = when {
            explicitPrompt != null && explicitPrompt.isNotBlank() ->
                explicitNegativePrompt ?: splitPayloadPrompt?.second.orEmpty()
            splitPayloadPrompt != null ->
                splitPayloadPrompt.second.ifBlank { explicitNegativePrompt.orEmpty() }
            else -> explicitNegativePrompt.orEmpty()
        }
        val resolvedRawPrompt = explicitRawPrompt ?: studioRawPrompt
        val resolvedRawNegative = explicitRawNegativePrompt ?: studioRawNegativePrompt
        val isClientStyle = matchedStyle != null && !matchedStyle.inApi && matchedStyle.source != "Styles API"
        val (nextPrompt, nextNegative) = when {
            !resolvedRawPrompt.isNullOrBlank() || (isClientStyle && resolvedRawNegative != null) -> {
                val safeNeg = resolvedRawNegative
                    ?: if (isClientStyle) {
                        StyleContractEngine.unexpandClientStylePrompt(matchedStyle!!, basePos, baseNeg).second
                    } else {
                        baseNeg
                    }
                resolvedRawPrompt.orEmpty().ifBlank { basePos }.ifBlank { prompt } to safeNeg
            }
            isClientStyle && basePos.isNotBlank() -> {
                val (uPos, uNeg) = StyleContractEngine.unexpandClientStylePrompt(matchedStyle!!, basePos, baseNeg)
                uPos.ifBlank { prompt } to uNeg
            }
            basePos.isBlank() && baseNeg.isBlank() && preserveAttachmentsWhenAbsent ->
                prompt to negativePrompt
            else ->
                basePos.ifBlank { prompt } to baseNeg
        }

        val payloadModels = parsedPayload?.arrayOrNull("models")
            ?.mapNotNull { it.nonBlankContentOrNull() }
        val hasExplicitEmptyModels = hasPayloadBody &&
            parsedPayload!!.containsKey("models") &&
            payloadModels.isNullOrEmpty()
        val rawModels = when {
            !payloadModels.isNullOrEmpty() -> payloadModels
            hasExplicitEmptyModels -> emptyList()
            !explicitModels.isNullOrEmpty() -> explicitModels.filter { it.isNotBlank() }
            else -> emptyList()
        }
        val nextModels = when {
            rawModels.isNotEmpty() -> rawModels.map { rawModel ->
                models.firstOrNull { it.name.equals(rawModel, ignoreCase = true) }?.name ?: rawModel
            }
            hasExplicitEmptyModels || (hasPayloadBody && !parsedPayload!!.containsKey("models") && matchedStyle == null && explicitModels.isNullOrEmpty()) ->
                listOf(PseudoModel.LET_HORDE_DECIDE.displayName)
            !matchedStyle?.model.isNullOrBlank() -> {
                val styleModel = matchedStyle!!.model!!
                listOf(models.firstOrNull { it.name.equals(styleModel, ignoreCase = true) }?.name ?: styleModel)
            }
            else -> selectedModels
        }
        val nextPrimaryBaseline = models.firstOrNull { it.name == nextModels.firstOrNull() }?.baseline
            ?: primaryModel.baseline

        val payloadSeed = paramsObj?.stringOrNull("seed")?.trim()
            ?: parsedPayload?.stringOrNull("seed")?.trim()
        val nextSeed = when {
            !explicitSeed.isNullOrBlank() -> explicitSeed.trim()
            !payloadSeed.isNullOrBlank() -> payloadSeed
            hasPayloadBody || resetMissingFlags -> ""
            else -> seed
        }

        val rawSteps = paramsObj?.intOrNull("steps")
            ?: parsedPayload?.intOrNull("steps")
            ?: explicitSteps
            ?: matchedStyle?.steps
        val rawCfg = paramsObj?.floatOrNull("cfg_scale")
            ?: paramsObj?.floatOrNull("cfg")
            ?: parsedPayload?.floatOrNull("cfg_scale")
            ?: explicitCfg
            ?: matchedStyle?.cfg
        val rawClip = paramsObj?.intOrNull("clip_skip")
            ?: paramsObj?.intOrNull("clipskip")
            ?: parsedPayload?.intOrNull("clip_skip")
            ?: explicitClipSkip
            ?: matchedStyle?.clipSkip
        val rawSampler = paramsObj?.nonBlankStringOrNull("sampler_name")
            ?: paramsObj?.nonBlankStringOrNull("sampler")
            ?: parsedPayload?.nonBlankStringOrNull("sampler_name")
            ?: parsedPayload?.nonBlankStringOrNull("sampler")
            ?: explicitSampler?.trim()?.ifBlank { null }
            ?: matchedStyle?.sampler
        val rawScheduler = paramsObj?.nonBlankStringOrNull("scheduler")
            ?: parsedPayload?.nonBlankStringOrNull("scheduler")
            ?: if (paramsObj?.boolOrNull("karras") == true ||
                parsedPayload?.boolOrNull("karras") == true
            ) {
                "karras"
            } else {
                null
            }
            ?: explicitScheduler?.trim()?.ifBlank { null }
            ?: matchedStyle?.scheduler
        val rawWidth = paramsObj?.intOrNull("width")?.takeIf { it > 0 }
            ?: parsedPayload?.intOrNull("width")?.takeIf { it > 0 }
            ?: explicitWidth?.takeIf { it > 0 }
            ?: matchedStyle?.width
        val rawHeight = paramsObj?.intOrNull("height")?.takeIf { it > 0 }
            ?: parsedPayload?.intOrNull("height")?.takeIf { it > 0 }
            ?: explicitHeight?.takeIf { it > 0 }
            ?: matchedStyle?.height
        val rawCount = paramsObj?.intOrNull("n")?.takeIf { it > 0 }
            ?: parsedPayload?.intOrNull("n")?.takeIf { it > 0 }
            ?: explicitImageCount?.takeIf { it > 0 }
        val rawHires = paramsObj?.boolOrNull("hires_fix")
            ?: parsedPayload?.boolOrNull("hires_fix")
            ?: explicitHiresFix
        val rawTransparent = paramsObj?.boolOrNull("transparent")
            ?: parsedPayload?.boolOrNull("transparent")
        val rawPostProcessing = (paramsObj?.arrayOrNull("post_processing")
            ?: parsedPayload?.arrayOrNull("post_processing"))
            ?.mapNotNull { it.nonBlankContentOrNull() }
        val rawFaceFixer = rawPostProcessing?.firstOrNull { pp ->
            HordeConstants.FACE_FIXER_POST_PROCESSORS.any { it.equals(pp, ignoreCase = true) }
        }?.let { matched ->
            HordeConstants.FACE_FIXER_POST_PROCESSORS.first { it.equals(matched, ignoreCase = true) }
        }
        val rawUpscaler = rawPostProcessing?.firstOrNull { pp ->
            HordeConstants.UPSCALER_POST_PROCESSORS.any { it.equals(pp, ignoreCase = true) }
        }?.let { matched ->
            HordeConstants.UPSCALER_POST_PROCESSORS.first { it.equals(matched, ignoreCase = true) }
        }
        val rawStripBackground = rawPostProcessing?.any {
            it.equals(HordeConstants.POST_PROCESSOR_STRIP_BACKGROUND, ignoreCase = true)
        }
        val rawFaceFixerStrength = (paramsObj?.floatOrNull("facefixer_strength")
            ?: parsedPayload?.floatOrNull("facefixer_strength"))
            ?.coerceIn(0f, 1f)
        val rawTrustedWorkers = parsedPayload?.boolOrNull("trusted_workers")
            ?: explicitTrustedWorkers
        val rawSlowWorkers = parsedPayload?.boolOrNull("slow_workers")
            ?: explicitSlowWorkers
        val rawExtraSlowWorkers = parsedPayload?.boolOrNull("extra_slow_workers")
        val rawAllowDowngrade = parsedPayload?.boolOrNull("allow_downgrade")
        val rawReplacementFilter = parsedPayload?.boolOrNull("replacement_filter")
        val rawCensorNsfw = explicitCensorNsfw ?: parsedPayload?.boolOrNull("censor_nsfw")
        val rawNsfw = explicitNsfw ?: parsedPayload?.boolOrNull("nsfw")

        val rawGenerator = parsedPayload?.stringOrNull("generator")?.trim()
        val isExternalPayload = explicitIsExternal ?: StudioPayloadMetadata.resolveExternalStatus(
            root = parsedPayload,
            rawGenerator = rawGenerator,
        )

        val payloadLoraSpecs = parsedPayload?.let { root ->
            StudioPayloadMetadata.parseHordeLoraSpecs(
                root = root,
                params = paramsObj,
                defaultStrength = 0.75f,
            )
        }.orEmpty()
        val combinedLoraSpecs = when {
            payloadLoraSpecs.isNotEmpty() -> payloadLoraSpecs
            !explicitLoras.isNullOrEmpty() -> explicitLoras
            else -> emptyList()
        }
        val nextLoras = when {
            combinedLoraSpecs.isNotEmpty() -> resolveAttachedLoras(
                meta = ParsedImageMetadata(
                    format = "API",
                    generatorSource = rawGenerator ?: "AI Horde",
                    loraSpecs = combinedLoraSpecs,
                    isExternalSource = isExternalPayload,
                ),
                existingLoras = loras,
                catalogLoras = civitaiResultsLoras,
                fallbackBaseModel = nextPrimaryBaseline,
            ) ?: emptyList()
            preserveAttachmentsWhenAbsent && !hasPayloadBody -> loras
            else -> emptyList()
        }

        val payloadTiSpecs = LoraVersionResolver.parseTiSpecsFromArray(
            paramsObj?.arrayOrNull("tis") ?: parsedPayload?.arrayOrNull("tis"),
        )
        val combinedTiSpecs = when {
            payloadTiSpecs.isNotEmpty() -> payloadTiSpecs
            !explicitTis.isNullOrEmpty() -> explicitTis
            else -> emptyList()
        }
        val nextTis = when {
            combinedTiSpecs.isNotEmpty() -> resolveAttachedTisFromSpecs(
                tiSpecs = combinedTiSpecs,
                existingTis = tis,
                catalogTis = civitaiResultsTis,
                fallbackBaseModel = nextPrimaryBaseline,
            )
            preserveAttachmentsWhenAbsent && !hasPayloadBody -> tis
            else -> emptyList()
        }

        val snappedWidth = rawWidth?.let(SizeMathEngine::snapTo64) ?: manualWidth
        val snappedHeight = rawHeight?.let(SizeMathEngine::snapTo64) ?: manualHeight
        val manualWidthOverride = matchedStyle?.let { st ->
            st.hasValidWidth() && (snappedWidth != SizeMathEngine.snapTo64(st.width!!))
        } ?: false
        val manualHeightOverride = matchedStyle?.let { st ->
            st.hasValidHeight() && (snappedHeight != SizeMathEngine.snapTo64(st.height!!))
        } ?: false
        val (normalizedNsfw, normalizedCensorNsfw) = when {
            rawNsfw != null && rawCensorNsfw != null ->
                StyleContractEngine.normalizeNsfwFlags(rawNsfw, rawCensorNsfw)
            rawNsfw != null ->
                rawNsfw to if (rawNsfw) false else censorNsfw
            rawCensorNsfw != null ->
                (if (rawCensorNsfw) false else nsfw) to rawCensorNsfw
            else ->
                StyleContractEngine.normalizeNsfwFlags(nsfw, censorNsfw)
        }

        return copy(
            prompt = nextPrompt,
            negativePrompt = nextNegative,
            selectedModels = nextModels,
            multiModelEnabled = nextModels.size > 1,
            styles = nextStyles,
            selectedStyleId = nextStyleId,
            selectedStyleIds = nextStyleIds,
            multiStyleEnabled = false,
            seed = nextSeed,
            steps = rawSteps?.coerceIn(1, 100) ?: steps,
            cfg = rawCfg?.coerceIn(1f, 30f) ?: cfg,
            clipSkip = rawClip?.coerceIn(1, 12) ?: clipSkip,
            sampler = rawSampler?.let { s ->
                allSamplers.firstOrNull { it.equals(s, ignoreCase = true) } ?: s
            } ?: sampler,
            scheduler = rawScheduler?.let { sc ->
                HordeConstants.OFFICIAL_SCHEDULERS.firstOrNull { it.equals(sc, ignoreCase = true) } ?: sc
            } ?: scheduler,
            manualWidth = snappedWidth,
            manualHeight = snappedHeight,
            hasManualWidthOverride = manualWidthOverride,
            hasManualHeightOverride = manualHeightOverride,
            hasManualSizeOverride = manualWidthOverride || manualHeightOverride,
            hasUserCustomizedSize = (rawWidth != null || rawHeight != null) ||
                (if (hasPayloadBody || resetMissingFlags) false else hasUserCustomizedSize),
            imageCount = rawCount?.coerceIn(1, 100) ?: imageCount,
            hiresFix = rawHires ?: if (hasPayloadBody || resetMissingFlags) false else hiresFix,
            transparent = rawTransparent ?: if (hasPayloadBody || resetMissingFlags) false else transparent,
            faceFixer = if (rawPostProcessing != null) rawFaceFixer else if (hasPayloadBody || resetMissingFlags) null else faceFixer,
            faceFixerStrength = rawFaceFixerStrength ?: if (hasPayloadBody || resetMissingFlags) HordeConstants.DEFAULT_FACE_FIXER_STRENGTH else faceFixerStrength,
            upscaler = if (rawPostProcessing != null) rawUpscaler else if (hasPayloadBody || resetMissingFlags) null else upscaler,
            stripBackground = rawStripBackground ?: if (hasPayloadBody || resetMissingFlags) false else stripBackground,
            trustedWorkers = rawTrustedWorkers ?: if (hasPayloadBody || resetMissingFlags) false else trustedWorkers,
            slowWorkers = rawSlowWorkers ?: if (hasPayloadBody || resetMissingFlags) true else slowWorkers,
            extraSlowWorkers = rawExtraSlowWorkers ?: if (hasPayloadBody || resetMissingFlags) false else extraSlowWorkers,
            allowDowngrade = rawAllowDowngrade ?: if (hasPayloadBody || resetMissingFlags) true else allowDowngrade,
            replacementFilter = rawReplacementFilter ?: if (hasPayloadBody || resetMissingFlags) true else replacementFilter,
            nsfw = normalizedNsfw,
            censorNsfw = normalizedCensorNsfw,
            loras = nextLoras,
            tis = nextTis,
            toastMessage = toastMessage,
        ).withResolvedStyleSize().withRecomputedClipSkipLocation().enforcingReplacementFilterLimit(
            previousFilterEnabled = rawReplacementFilter ?: if (hasPayloadBody || resetMissingFlags) true else replacementFilter,
        )
    }

    internal fun withModelDefaults(
        steps: Int,
        sampler: String,
        scheduler: String,
        clipSkip: Int,
        manualWidth: Int,
        manualHeight: Int,
        cfg: Float? = null,
        targetResolutionLocked: Boolean? = null,
        lockedTargetMp: Double? = null,
        multiModelEnabled: Boolean = this.multiModelEnabled,
        dispatchMode: MultiModelDispatchMode = this.dispatchMode,
        selectedModels: List<String> = this.selectedModels,
        previousStateForSize: StudioUiState? = null,
    ): StudioUiState {
        val sizeRes = resolveSize()
        val isWidthLocked = sizeRes.isWidthLocked
        val isHeightLocked = sizeRes.isHeightLocked
        val hasNonEmptyStyle = activeStyles.any { it.id != "none" && !PseudoModels.isPseudoStyle(it) }
        val nextWOverride = if (!isWidthLocked) hasNonEmptyStyle else (previousStateForSize?.hasManualWidthOverride ?: hasManualWidthOverride)
        val nextHOverride = if (!isHeightLocked) hasNonEmptyStyle else (previousStateForSize?.hasManualHeightOverride ?: hasManualHeightOverride)
        val lockBase = previousStateForSize ?: this
        return copy(
            multiModelEnabled = multiModelEnabled,
            dispatchMode = dispatchMode,
            selectedModels = selectedModels,
            steps = if (!isFieldLocked(StyleFieldLock.STEPS)) steps else lockBase.steps,
            cfg = if (cfg != null && !isFieldLocked(StyleFieldLock.CFG)) cfg else lockBase.cfg,
            clipSkip = if (!isFieldLocked(StyleFieldLock.CLIP_SKIP)) clipSkip else lockBase.clipSkip,
            sampler = if (!isFieldLocked(StyleFieldLock.SAMPLER)) sampler else lockBase.sampler,
            scheduler = if (!isFieldLocked(StyleFieldLock.SCHEDULER)) scheduler else lockBase.scheduler,
            manualWidth = if (!isWidthLocked) manualWidth else lockBase.manualWidth,
            manualHeight = if (!isHeightLocked) manualHeight else lockBase.manualHeight,
            targetResolutionLocked = if (targetResolutionLocked != null && !isWidthLocked && !isHeightLocked) {
                targetResolutionLocked
            } else {
                lockBase.targetResolutionLocked
            },
            lockedTargetMp = if (lockedTargetMp != null || (targetResolutionLocked != null && !isWidthLocked && !isHeightLocked)) {
                if (!isWidthLocked && !isHeightLocked) lockedTargetMp else lockBase.lockedTargetMp
            } else {
                lockBase.lockedTargetMp
            },
            hasManualWidthOverride = nextWOverride,
            hasManualHeightOverride = nextHOverride,
            hasManualSizeOverride = nextWOverride || nextHOverride,
            hasManualGenerationOverrides = false,
            hasUserCustomizedSize = if (!isWidthLocked && !isHeightLocked) false else lockBase.hasUserCustomizedSize,
        ).withResolvedStyleSize(previousState = previousStateForSize).withRecomputedClipSkipLocation()
    }

    companion object {
        private val DISPLAY_ENTRY_REGEX = Regex("""^(.+?)\s*\((-?\d+(?:\.\d+)?)\)$""")

        fun parseDisplayTi(entry: String): ParsedTiSpec? {
            val trimmed = entry.trim()
            if (trimmed.isEmpty()) return null
            val match = DISPLAY_ENTRY_REGEX.matchEntire(trimmed)
            return if (match != null) {
                val name = match.groupValues[1].trim()
                val strength = match.groupValues[2].toFloatOrNull() ?: 1.0f
                if (name.isEmpty()) null else ParsedTiSpec(name = name, strength = strength)
            } else {
                ParsedTiSpec(name = trimmed, strength = 1.0f)
            }
        }

        fun resolveAttachedTis(
            tiArray: JsonArray?,
            existingTis: List<AttachedTi>,
            catalogTis: List<AttachedTi>,
            fallbackBaseModel: String = "SD 1.5",
        ): List<AttachedTi> {
            val specs = LoraVersionResolver.parseTiSpecsFromArray(tiArray)
            if (specs.isEmpty()) return emptyList()
            return resolveAttachedTisFromSpecs(specs, existingTis, catalogTis, fallbackBaseModel)
        }

        fun resolveAttachedTisFromSpecs(
            tiSpecs: List<ParsedTiSpec>,
            existingTis: List<AttachedTi>,
            catalogTis: List<AttachedTi>,
            fallbackBaseModel: String = "SD 1.5",
        ): List<AttachedTi> {
            if (tiSpecs.isEmpty()) return emptyList()
            val pool = existingTis + catalogTis
            val resolved = mutableListOf<AttachedTi>()
            val seenModelIds = mutableSetOf<Long>()
            tiSpecs.forEachIndexed { index, spec ->
                if (resolved.size >= HordeConstants.MAX_ATTACHED_TIS) return@forEachIndexed
                val name = spec.name.trim().ifBlank { return@forEachIndexed }
                val numericId = name.toLongOrNull()?.takeIf { it > 0L }
                val matched = pool.firstOrNull { numericId != null && it.modelId == numericId }
                    ?: pool.firstOrNull { it.name.equals(name, ignoreCase = true) }
                val modelId = matched?.modelId ?: numericId ?: -(index + 1L)
                if (!seenModelIds.add(modelId)) return@forEachIndexed
                val strength = spec.strength
                    .coerceIn(SliderMath.STRENGTH_SLIDER_MIN, SliderMath.STRENGTH_SLIDER_MAX)
                val injectTi = when (spec.injectTi?.lowercase()) {
                    "prompt" -> TiInjectMode.PROMPT
                    "none" -> TiInjectMode.NONE
                    "negprompt" -> TiInjectMode.NEGPROMPT
                    else -> matched?.injectTi ?: TiInjectMode.NEGPROMPT
                }
                resolved += AttachedTi(
                    id = matched?.id ?: "imported_ti_${index}_$name",
                    modelId = modelId,
                    modelVersionId = matched?.modelVersionId ?: 0L,
                    name = matched?.name ?: name,
                    versionLabel = matched?.versionLabel ?: "",
                    strength = strength,
                    injectTi = injectTi,
                    lastTarget = if (injectTi == TiInjectMode.PROMPT) PromptTarget.PROMPT else PromptTarget.NEGPROMPT,
                    baseModel = matched?.baseModel ?: fallbackBaseModel,
                )
            }
            return resolved
        }

        fun resolveAttachedLoras(
            meta: ParsedImageMetadata,
            existingLoras: List<AttachedLora>,
            catalogLoras: List<AttachedLora>,
            fallbackBaseModel: String = "SDXL 1.0",
        ): List<AttachedLora>? {
            val specs: List<ParsedLoraSpec> = when {
                meta.loraSpecs.isNotEmpty() -> meta.loraSpecs
                meta.loras.isNotEmpty() -> meta.loras.mapNotNull(ParsedImageMetadata::parseDisplayLora)
                else -> return null
            }
            if (specs.isEmpty()) return null
            val pool = existingLoras + catalogLoras
            val resolved = mutableListOf<AttachedLora>()
            val seenKeys = mutableSetOf<String>()
            specs.forEachIndexed { index, spec ->
                if (resolved.size >= HordeConstants.MAX_ATTACHED_LORAS) return@forEachIndexed
                val numericId = LoraVersionResolver.parsePositiveLongOrNull(spec.name)
                val useModelId = LoraVersionResolver.shouldUseModelId(
                    useModelIdFlag = spec.useModelId,
                    isVersion = spec.isVersion,
                    isExternalSource = meta.isExternalSource,
                    numericId = numericId,
                )

                val targetVersionId = if (useModelId) {
                    0L
                } else {
                    spec.modelVersionId?.takeIf { it > 0L } ?: numericId ?: 0L
                }
                val targetModelId = if (useModelId) {
                    spec.modelId?.takeIf { it > 0L } ?: numericId ?: 0L
                } else {
                    spec.modelId?.takeIf { it > 0L } ?: 0L
                }

                val matched = LoraVersionResolver.findMatchingLora(
                    pool = pool,
                    useModelId = useModelId,
                    targetModelId = targetModelId,
                    targetVersionId = targetVersionId,
                    fallbackName = spec.name,
                    displayName = spec.displayName,
                )

                val versionId = if (useModelId) {
                    0L
                } else {
                    targetVersionId.takeIf { it > 0L } ?: matched?.modelVersionId ?: 0L
                }
                val modelId = if (useModelId) {
                    targetModelId.takeIf { it > 0L } ?: matched?.modelId ?: 0L
                } else {
                    matched?.modelId?.takeIf { it > 0L } ?: targetModelId
                }

                val dedupeKey = when {
                    useModelId && modelId > 0L -> "m:$modelId"
                    versionId > 0L -> "v:$versionId"
                    modelId > 0L -> "m:$modelId"
                    else -> "n:${spec.name.lowercase()}"
                }
                if (!seenKeys.add(dedupeKey)) return@forEachIndexed

                val matchedVersion = if (versionId > 0L) {
                    matched?.versions?.firstOrNull { it.id == versionId }
                } else {
                    null
                }
                val triggerMode = when (spec.injectTrigger?.lowercase()) {
                    "all" -> LoraTriggerMode.ALL
                    "any" -> LoraTriggerMode.RANDOM
                    null -> matched?.triggerMode ?: LoraTriggerMode.CUSTOM
                    else -> LoraTriggerMode.CUSTOM
                }
                val selectedTriggers = if (!spec.injectTrigger.isNullOrBlank() &&
                    spec.injectTrigger.lowercase() !in setOf("all", "any")
                ) {
                    listOf(spec.injectTrigger)
                } else {
                    matched?.selectedTriggers ?: emptyList()
                }
                val useApiTrigger = !spec.injectTrigger.isNullOrBlank() || (matched?.useApiTrigger == true)
                val triggerTarget = when (spec.injectTriggerTarget?.lowercase()) {
                    "negprompt" -> PromptTarget.NEGPROMPT
                    "prompt" -> PromptTarget.PROMPT
                    else -> matched?.triggerTarget ?: PromptTarget.PROMPT
                }
                val resolvedName = matched?.name?.takeIf { !LoraVersionResolver.isPlaceholderName(it) }
                    ?: spec.displayName?.takeIf { it.isNotBlank() }
                    ?: spec.name
                val resolvedVersionName = LoraVersionResolver.resolveVersionName(
                    useModelId = useModelId,
                    versionId = versionId,
                    matchedVersionName = matchedVersion?.name,
                    existingVersionName = matched?.versionName,
                    fallbackVersionName = spec.versionName,
                    defaultLabel = if (versionId > 0L) "v$versionId" else "Imported",
                )
                val resolvedBaseModel = matchedVersion?.baseModel?.takeIf { it.isNotBlank() }
                    ?: matched?.baseModel?.takeIf { it.isNotBlank() }
                    ?: spec.baseModel?.takeIf { it.isNotBlank() }
                    ?: fallbackBaseModel
                val resolvedTrainedWords = matchedVersion?.trainedWords?.ifEmpty { null }
                    ?: matched?.trainedWords?.ifEmpty { null }
                    ?: spec.trainedWords
                val resolvedPreviews = matchedVersion?.previews?.ifEmpty { null }
                    ?: matched?.previews
                    ?: emptyList()
                val resolvedId = if (matched != null &&
                    matched.modelVersionId == versionId &&
                    matched.useModelId == useModelId
                ) {
                    matched.id
                } else {
                    "imported_lora_${index}_${spec.name}"
                }

                resolved += AttachedLora(
                    id = resolvedId,
                    modelId = modelId,
                    name = resolvedName,
                    versionName = resolvedVersionName,
                    modelVersionId = versionId,
                    strengthModel = spec.strengthModel.coerceIn(SliderMath.STRENGTH_SLIDER_MIN, SliderMath.STRENGTH_SLIDER_MAX),
                    strengthClip = spec.strengthClip.coerceIn(SliderMath.STRENGTH_SLIDER_MIN, SliderMath.STRENGTH_SLIDER_MAX),
                    baseModel = resolvedBaseModel,
                    trainedWords = resolvedTrainedWords,
                    useApiTrigger = useApiTrigger,
                    triggerTarget = triggerTarget,
                    triggerMode = triggerMode,
                    selectedTriggers = selectedTriggers,
                    versions = matched?.versions ?: emptyList(),
                    previews = resolvedPreviews,
                    description = matched?.description ?: "",
                    isNsfw = matched?.isNsfw ?: false,
                    useModelId = useModelId,
                )
            }
            return resolved
        }

        fun shouldMoveClipSkipToAdvanced(
            model: HordeModel,
            clipSkip: Int,
            activeStyle: HordeStyle? = null,
        ): Boolean {
            val classified = ModelBaselines.classifyModel(model)
            val isClipSkip2Baseline = classified == ModelBaselineKind.PONY ||
                classified == ModelBaselineKind.ILLUSTRIOUS ||
                classified == ModelBaselineKind.NOOBAI
            val styleClip = activeStyle?.takeIf { it.id != "none" }?.clipSkip
            val defaultSkip = when {
                styleClip != null -> styleClip
                isClipSkip2Baseline -> 2
                else -> model.defaultClipSkip
            }
            return clipSkip == defaultSkip
        }
    }
}

class MainViewModel internal constructor(
    application: Application,
    repoOverride: HordecraftRepository?,
) : AndroidViewModel(application) {
    constructor(application: Application) : this(application, null)

    private val app = application as HordecraftApp
    private val repo = repoOverride ?: app.container.repository

    val settings: StateFlow<AppSettings> = app.container.settings

    val history: StateFlow<List<PromptRecord>> = repo.historyFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    val savedImages: StateFlow<List<SavedImage>> = repo.savedImagesFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    val activeJobs: StateFlow<List<HordeJob>> = repo.activeJobsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    val studioJobs: StateFlow<List<HordeJob>> = repo.studioJobsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    private val _favoritePreviews = MutableStateFlow<Map<String, List<CivitaiPreview>>>(emptyMap())
    val favoritePreviews: StateFlow<Map<String, List<CivitaiPreview>>> = _favoritePreviews.asStateFlow()
    private val favoritePreviewRequests = mutableSetOf<String>()
    private val favoritePreviewSemaphore = Semaphore(MAX_FAVORITE_PREVIEW_REQUESTS)

    fun setCivitaiPreviewNsfwDisplayMode(mode: GalleryNsfwDisplayMode) {
        viewModelScope.launch { repo.settingsStore.setCivitaiPreviewNsfwDisplayMode(mode) }
    }

    fun hydrateFavoritePreviews(favorites: List<AssetFavorite>) {
        val state = _studio.value
        val immediate = favorites.associate { favorite ->
            val previews = when (favorite) {
                is AssetFavorite.Lora -> AssetFavoritePolicy.resolveLoraDetailTarget(
                    favorite = favorite,
                    attachedLoras = state.loras,
                    catalogLoras = state.civitaiResultsLoras,
                ).previewsForSelectedVersion()
                is AssetFavorite.TextualInversion -> AssetFavoritePolicy.resolveTiDetailTarget(
                    favorite = favorite,
                    attachedTis = state.tis,
                    catalogTis = state.civitaiResultsTis,
                ).previewsForDisplay()
            }
            favorite.id to previews
        }
        val available = immediate.filterValues { it.isNotEmpty() }
        if (available.isNotEmpty()) {
            _favoritePreviews.update { cache -> boundedFavoritePreviews(cache + available) }
        }

        val pending = favorites.filter { favorite ->
            val key = favorite.id
            immediate[key].isNullOrEmpty() &&
                key !in _favoritePreviews.value &&
                synchronized(favoritePreviewRequests) { favoritePreviewRequests.add(key) }
        }
        if (pending.isEmpty()) return

        val pendingIds = pending.mapTo(mutableSetOf()) { it.id }
        viewModelScope.launch {
            try {
                val fetched = coroutineScope {
                    pending.map { favorite ->
                        async {
                            favoritePreviewSemaphore.withPermit {
                                val previews = when (favorite) {
                                    is AssetFavorite.Lora -> runCatchingCancellable {
                                        hydrateLoraDetails(
                                            AssetFavoritePolicy.resolveLoraDetailTarget(
                                                favorite = favorite,
                                                attachedLoras = state.loras,
                                                catalogLoras = state.civitaiResultsLoras,
                                            ),
                                        )
                                    }.getOrNull()?.previewsForSelectedVersion().orEmpty()
                                    is AssetFavorite.TextualInversion -> runCatchingCancellable {
                                        hydrateTiDetails(
                                            AssetFavoritePolicy.resolveTiDetailTarget(
                                                favorite = favorite,
                                                attachedTis = state.tis,
                                                catalogTis = state.civitaiResultsTis,
                                            ),
                                        )
                                    }.getOrNull()?.previewsForDisplay().orEmpty()
                                }
                                // Empty or failed hydration must remain retryable on a later dialog opening.
                                previews.takeIf { it.isNotEmpty() }?.let { favorite.id to it }
                            }
                        }
                    }.awaitAll().filterNotNull()
                }
                _favoritePreviews.update { cache -> boundedFavoritePreviews(cache + fetched) }
            } finally {
                synchronized(favoritePreviewRequests) { favoritePreviewRequests.removeAll(pendingIds) }
            }
        }
    }

    val assetFavorites: StateFlow<List<AssetFavorite>> = repo.assetFavoritesFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    private val _studio = app.container.sharedStudioState
    val studio: StateFlow<StudioUiState> = _studio.asStateFlow()

    val pendingGallerySearchQuery: StateFlow<String?> = app.container.pendingGallerySearchQuery.asStateFlow()
    val pendingOpenNewsModal: StateFlow<Boolean> = app.container.pendingOpenNewsModal.asStateFlow()
    val newsState: StateFlow<net.hordeslop.studio.domain.NewsUiState> = app.container.newsRepository.uiState
    val sharedKeyStatus: StateFlow<net.hordeslop.studio.domain.ActiveSharedKeyStatus> = app.container.sharedKeyManager.status
    val initialSettingsReady: StateFlow<Boolean> = app.container.initialSettingsReady
    val singleActivityDestination: StateFlow<ActivityDestination> = app.container.singleActivityDestination.asStateFlow()
    val singleActivityHistory: StateFlow<List<ActivityDestination>> = app.container.singleActivityHistory.asStateFlow()
    val backgroundCollectorEnabled: StateFlow<Boolean> = app.container.backgroundCollectorEnabled.asStateFlow()
    val collapsibleSections: StateFlow<CollapsibleSectionsState> = app.container.collapsibleSections
    val stylesPickerFilter: StateFlow<StylesPickerFilterState> = app.container.stylesPickerFilter
    val modelsPickerFilter: StateFlow<ModelsPickerFilterState> = app.container.modelsPickerFilter
    val galleryFilter: StateFlow<GalleryFilterPreferences> = app.container.galleryFilter

    private val _imageRelinkState = MutableStateFlow(ImageRelinkUiState())
    val imageRelinkState: StateFlow<ImageRelinkUiState> = _imageRelinkState.asStateFlow()
    private var imageRelinkJob: Job? = null
    private var allWorkersFetchJob: Job? = null
    private var loraSearchJob: Job? = null
    private var tiSearchJob: Job? = null
    private var loraLoadMoreJob: Job? = null
    private var tiLoadMoreJob: Job? = null
    private var activeLoraSearchKey: CivitaiSearchRequestKey? = null
    private var activeTiSearchKey: CivitaiSearchRequestKey? = null
    private val loraSeenPageKeys = mutableSetOf<String>()
    private val tiSeenPageKeys = mutableSetOf<String>()

    init {
        app.container.trackScope(viewModelScope)
        viewModelScope.launch {
            settings.collect { s ->
                _studio.update { state ->
                    state.withResolvedStyleSize(sizeLockEnabled = s.lockStyleSize)
                }
            }
        }
        viewModelScope.launch {
            val cachedModels = runCatchingCancellable { repo.loadCachedModelsSnapshot() }.getOrNull()
            val cachedStyles = runCatchingCancellable { repo.loadCachedStylesSnapshot() }.getOrNull()
            if (!cachedModels.isNullOrEmpty() || !cachedStyles.isNullOrEmpty()) {
                _studio.update { state ->
                    val alreadyHasLiveModels = state.models.any { it.availabilityKnown }
                    val mergedModels = if (!alreadyHasLiveModels && !cachedModels.isNullOrEmpty()) {
                        val cachedKeys = cachedModels.mapTo(HashSet()) {
                            HordeModelAvailability.normalizeModelKey(it.name)
                        }
                        val extra = state.models.filter { cur ->
                            HordeModelAvailability.normalizeModelKey(cur.name) !in cachedKeys
                        }
                        cachedModels + extra
                    } else {
                        state.models
                    }
                    val mergedStyles = if (!cachedStyles.isNullOrEmpty()) {
                        val extra = state.styles.filter { cur ->
                            cur.id != "none" && !PseudoModels.isPseudoStyle(cur) &&
                                cachedStyles.none { it.id.equals(cur.id, ignoreCase = true) }
                        }
                        cachedStyles + extra
                    } else {
                        state.styles
                    }
                    val cleanedStyleIds = state.selectedStyleIds
                        .filterNot { PseudoModels.isPseudoStyleId(it) }
                        .ifEmpty { listOf("none") }
                    val cleanedStyleId = if (PseudoModels.isPseudoStyleId(state.selectedStyleId)) {
                        cleanedStyleIds.firstOrNull() ?: "none"
                    } else {
                        state.selectedStyleId
                    }
                    state.copy(
                        models = mergedModels,
                        modelsAvailabilityStale = if (!alreadyHasLiveModels && !cachedModels.isNullOrEmpty()) true else state.modelsAvailabilityStale,
                        styles = mergedStyles,
                        selectedStyleId = cleanedStyleId,
                        selectedStyleIds = cleanedStyleIds,
                    )
                        .withResolvedStyleSize()
                        .withRecomputedClipSkipLocation()
                }
            }
        }
        viewModelScope.launch {
            repo.modelDefaultsFlow.collect { map ->
                val converted = map.mapValues { (_, d) ->
                    UserModelPreset(
                        steps = d.steps,
                        cfg = null,
                        sampler = d.sampler,
                        scheduler = d.scheduler,
                        clipSkip = d.clipSkip,
                    )
                }
                _studio.update { it.copy(legacyModelDefaults = converted) }
            }
        }
        refreshCatalogs(force = false)
        refreshUserStats()
        refreshQueueTracking()
        if (app.container.backgroundCollectorEnabled.value && !OutsideCollectorService.isRunning) {
            OutsideCollectorService.start(app, requireForeground = true)
        }
    }

    fun clearToast() {
        _studio.update { it.copy(toastMessage = null) }
    }

    fun showToast(message: String) {
        _studio.update { it.copy(toastMessage = message) }
    }

    fun refreshCatalogs(force: Boolean = true) {
        if (!force && app.container.catalogsLoadedOnce) return
        viewModelScope.launch {
            app.container.awaitInitialSettingsLoaded()
            _studio.update { it.copy(loadingModels = true) }
            val (modelsOutcome, fetchedStyles, fetchedSamplers) = coroutineScope {
                val modelsDeferred = async { runCatchingCancellable { repo.fetchModelsOutcome() }.getOrNull() }
                val stylesDeferred = async { runCatchingCancellable { repo.fetchStyles(forceRefresh = force) }.getOrNull() }
                val samplersDeferred = async { runCatchingCancellable { repo.fetchSamplers() }.getOrNull() }
                Triple(modelsDeferred.await(), stylesDeferred.await(), samplersDeferred.await())
            }
            if (modelsOutcome?.hasLiveAvailability == true || (fetchedStyles?.size ?: 0) > 1) {
                app.container.catalogsLoadedOnce = true
            }
            _studio.update { state ->
                val liveSuccess = modelsOutcome != null && modelsOutcome.hasLiveAvailability
                val nextModels = if (liveSuccess) {
                    modelsOutcome!!.models.ifEmpty { state.models }
                } else {
                    val outcomeModels = modelsOutcome?.models.orEmpty()
                    val stateOnlyHasFallbackSeeds = state.models.none { it.availabilityKnown || it.workers > 0 } &&
                        state.models.size <= HordeConstants.FALLBACK_SEED_MODELS.size
                    val basePreserved = if (stateOnlyHasFallbackSeeds && outcomeModels.isNotEmpty()) {
                        outcomeModels
                    } else {
                        state.models
                    }
                    val defaults = modelsOutcome?.savedDefaults.orEmpty()
                    if (defaults.isEmpty()) {
                        basePreserved
                    } else {
                        val defaultsByNorm = defaults.entries.associate { (k, v) ->
                            HordeModelAvailability.normalizeModelKey(k) to v
                        }
                        basePreserved.map { model ->
                            val saved = defaults[model.name]
                                ?: defaultsByNorm[HordeModelAvailability.normalizeModelKey(model.name)]
                                ?: return@map model
                            model.copy(
                                defaultSteps = saved.steps,
                                defaultSampler = saved.sampler,
                                defaultScheduler = saved.scheduler,
                                defaultClipSkip = saved.clipSkip,
                            )
                        }
                    }
                }
                val nextModelsStale = !liveSuccess
                val nextModelsError = if (liveSuccess) {
                    null
                } else {
                    modelsOutcome?.errorMessage ?: "Could not refresh live model worker counts"
                }
                val legacyGroupPseudo = state.selectedModels
                    .firstNotNullOfOrNull { PseudoModels.fromModelName(it) }
                    ?.takeIf { it != PseudoModel.LET_HORDE_DECIDE }
                val nextSelected = when {
                    legacyGroupPseudo != null -> PseudoModels.resolveGroupModels(legacyGroupPseudo, nextModels)
                    state.selectedModels.isEmpty() -> listOf(nextModels.first().name)
                    else -> state.selectedModels
                }
                val nextMultiModel = if (legacyGroupPseudo != null) true else state.multiModelEnabled
                val nextDispatchMode = if (legacyGroupPseudo != null) MultiModelDispatchMode.COMBINED else state.dispatchMode
                val nextStyles = if (fetchedStyles != null) {
                    val preserved = state.styles.filter { cur ->
                        cur.id != "none" &&
                            !PseudoModels.isPseudoStyle(cur) &&
                            (cur.id == state.selectedStyleId || cur.id in state.selectedStyleIds) &&
                            fetchedStyles.none { it.id.equals(cur.id, ignoreCase = true) }
                    }
                    fetchedStyles + preserved
                } else {
                    state.styles
                }
                val cleanedStyleIds = state.selectedStyleIds
                    .filterNot { PseudoModels.isPseudoStyleId(it) }
                    .ifEmpty { listOf("none") }
                val cleanedStyleId = if (PseudoModels.isPseudoStyleId(state.selectedStyleId)) {
                    cleanedStyleIds.firstOrNull() ?: "none"
                } else {
                    state.selectedStyleId
                }
                state.copy(
                    models = nextModels,
                    modelsAvailabilityStale = nextModelsStale,
                    modelsFetchError = nextModelsError,
                    selectedModels = nextSelected,
                    multiModelEnabled = nextMultiModel,
                    dispatchMode = nextDispatchMode,
                    styles = nextStyles,
                    selectedStyleId = cleanedStyleId,
                    selectedStyleIds = cleanedStyleIds,
                    recommendedSamplers = fetchedSamplers?.first ?: state.recommendedSamplers,
                    allSamplers = fetchedSamplers?.second ?: state.allSamplers,
                    loadingModels = false,
                ).withResolvedStyleSize().withRecomputedClipSkipLocation()
            }
        }
    }

    fun refreshUserStats() = refreshUserStatsInternal(overridePublicWorkers = null)

    private fun refreshUserStatsInternal(overridePublicWorkers: Boolean? = null) {
        viewModelScope.launch {
            app.container.awaitInitialSettingsLoaded()
            coroutineScope {
                val userDeferred = async { runCatchingCancellable { repo.fetchUserStats() }.getOrNull() }
                val perfDeferred = async { runCatchingCancellable { repo.fetchPerformance() }.getOrNull() }
                val summary = userDeferred.await()?.let { fetched ->
                    if (overridePublicWorkers != null) {
                        fetched.copy(publicWorkers = overridePublicWorkers)
                    } else {
                        fetched
                    }
                }
                val perf = perfDeferred.await()
                _studio.update {
                    it.copy(
                        userStats = summary ?: it.userStats,
                        hordePerformance = perf ?: it.hordePerformance,
                    )
                }
            }
        }
    }

    fun refreshLiveRemoteGenerations() {
        viewModelScope.launch {
            _studio.update { it.copy(liveRemoteLoading = true, liveRemoteError = null) }
            val res = repo.fetchLiveRemoteGenerations()
            _studio.update {
                it.copy(
                    liveRemoteGenerations = res.items,
                    liveRemoteTextIds = res.textRequestIds,
                    liveRemoteAlchemyIds = res.alchemyRequestIds,
                    liveRemoteAuthMode = res.authMode,
                    liveRemoteLoading = false,
                    liveRemoteError = res.errorMessage,
                    liveRemoteLastUpdatedMillis = System.currentTimeMillis(),
                )
            }
        }
    }

    fun adoptRemoteGeneration(live: LiveRemoteGeneration) {
        viewModelScope.launch {
            runCatchingCancellable { repo.adoptRemoteGeneration(live) }
                .onSuccess {
                    HordeJobService.startPolling(app)
                    _studio.update { state ->
                        state.copy(
                            liveRemoteGenerations = state.liveRemoteGenerations.map {
                                if (it.requestId == live.requestId) it.copy(isTrackedLocally = true) else it
                            },
                            toastMessage = "Tracking request in local Queue",
                        )
                    }
                }
                .onFailure { err ->
                    showToast("Track failed: ${err.message ?: "Unable to track request"}")
                }
        }
    }

    fun cancelRemoteGeneration(requestId: String) {
        viewModelScope.launch {
            val ok = repo.cancelRemoteGeneration(requestId)
            showToast(if (ok) "Cancelled request $requestId" else "Failed to cancel request")
            refreshLiveRemoteGenerations()
        }
    }

    fun applyLiveGenerationParameters(live: LiveRemoteGeneration) {
        _studio.update { state ->
            state.applyingLiveGeneration(live, toastMessage = "Applied live request parameters to Studio")
        }
        hydrateAttachedLoras()
    }

    fun updatePrompt(value: String) = _studio.update { state ->
        state.copy(prompt = value, omittedRequestFields = state.omittedRequestFields - "prompt")
            .enforcingReplacementFilterLimit(previousFilterEnabled = state.replacementFilter)
    }
    fun updateNegativePrompt(value: String) = _studio.update { state ->
        state.copy(
            negativePrompt = value,
            omittedRequestFields = state.omittedRequestFields - "prompt",
        ).enforcingReplacementFilterLimit(previousFilterEnabled = state.replacementFilter)
    }
    fun updateSeed(value: String) = _studio.update {
        it.copy(seed = value, omittedRequestFields = it.omittedRequestFields - "seed")
    }
    fun updateSteps(value: Int) = _studio.update {
        it.copy(steps = value.coerceIn(1, 100), hasManualGenerationOverrides = true, omittedRequestFields = it.omittedRequestFields - "steps")
    }
    fun updateCfg(value: Float) = _studio.update {
        it.copy(cfg = value.coerceIn(1f, 30f), hasManualGenerationOverrides = true, omittedRequestFields = it.omittedRequestFields - "cfg_scale")
    }
    fun updateClipSkip(value: Int) = _studio.update {
        it.copy(clipSkip = value.coerceIn(1, 12), hasManualGenerationOverrides = true, omittedRequestFields = it.omittedRequestFields - "clip_skip")
    }
    fun updateSampler(value: String) = _studio.update {
        it.copy(sampler = value, hasManualGenerationOverrides = true, omittedRequestFields = it.omittedRequestFields - "sampler_name")
    }
    fun updateScheduler(value: String) = _studio.update {
        it.copy(
            scheduler = value,
            hasManualGenerationOverrides = true,
            omittedRequestFields = it.omittedRequestFields - "karras" - "scheduler",
        )
    }
    fun toggleAllSamplers() = _studio.update { it.copy(showAllSamplers = !it.showAllSamplers) }
    fun updateNsfw(value: Boolean) = _studio.update {
        it.copy(nsfw = value, censorNsfw = if (value) false else it.censorNsfw, omittedRequestFields = it.omittedRequestFields - "nsfw")
    }
    fun updateCensorNsfw(value: Boolean) = _studio.update {
        it.copy(nsfw = if (value) false else it.nsfw, censorNsfw = value, omittedRequestFields = it.omittedRequestFields - "censor_nsfw")
    }
    fun updateHiresFix(value: Boolean) = _studio.update {
        it.copy(hiresFix = value, hasManualGenerationOverrides = true, omittedRequestFields = it.omittedRequestFields - "hires_fix")
    }
    fun updateTransparent(value: Boolean) = _studio.update { it.copy(transparent = value) }
    fun updateFaceFixer(value: String?) = _studio.update {
        it.copy(
            faceFixer = value?.trim()?.takeIf { v -> v.isNotEmpty() && !v.equals("None", ignoreCase = true) },
            hasManualGenerationOverrides = true,
            omittedRequestFields = it.omittedRequestFields - "post_processing",
        )
    }
    fun updateFaceFixerStrength(value: Float) = _studio.update {
        it.copy(
            faceFixerStrength = value.coerceIn(0f, 1f),
            hasManualGenerationOverrides = true,
            omittedRequestFields = it.omittedRequestFields - "facefixer_strength",
        )
    }
    fun updateUpscaler(value: String?) = _studio.update {
        it.copy(
            upscaler = value?.trim()?.takeIf { v -> v.isNotEmpty() && !v.equals("None", ignoreCase = true) },
            hasManualGenerationOverrides = true,
            omittedRequestFields = it.omittedRequestFields - "post_processing",
        )
    }
    fun updateStripBackground(value: Boolean) = _studio.update {
        it.copy(
            stripBackground = value,
            hasManualGenerationOverrides = true,
            omittedRequestFields = it.omittedRequestFields - "post_processing",
        )
    }

    fun applyEditedRequestJson(rawJson: String): String? {
        val parsed = StudioJsonSync.parseEdits(rawJson).getOrElse { return it.message ?: "Invalid JSON" }
        _studio.update { st ->
            val hasNonEmptyStyle = st.activeStyles.any { it.id != "none" }
            val nextManualW = parsed.width?.let(SizeMathEngine::snapTo64) ?: st.manualWidth
            val nextManualH = parsed.height?.let(SizeMathEngine::snapTo64) ?: st.manualHeight
            val nextWidthOverride = if (parsed.width != null && hasNonEmptyStyle) true else st.hasManualWidthOverride
            val nextHeightOverride = if (parsed.height != null && hasNonEmptyStyle) true else st.hasManualHeightOverride
            val nextModels = parsed.models?.takeIf { it.isNotEmpty() } ?: st.selectedModels
            val updated = st.copy(
                prompt = parsed.prompt ?: st.prompt,
                negativePrompt = parsed.negativePrompt ?: st.negativePrompt,
                selectedModels = nextModels,
                multiModelEnabled = nextModels.size > 1 || st.multiModelEnabled,
                manualWidth = nextManualW,
                manualHeight = nextManualH,
                hasManualWidthOverride = nextWidthOverride,
                hasManualHeightOverride = nextHeightOverride,
                hasManualSizeOverride = nextWidthOverride || nextHeightOverride,
                hasUserCustomizedSize = st.hasUserCustomizedSize || parsed.width != null || parsed.height != null,
                steps = parsed.steps?.coerceIn(1, 100) ?: st.steps,
                cfg = parsed.cfg?.coerceIn(1f, 30f) ?: st.cfg,
                sampler = parsed.sampler ?: st.sampler,
                scheduler = parsed.scheduler ?: st.scheduler,
                clipSkip = parsed.clipSkip?.coerceIn(1, 12) ?: st.clipSkip,
                seed = parsed.seed ?: st.seed,
                nsfw = parsed.nsfw ?: st.nsfw,
                censorNsfw = parsed.censorNsfw ?: st.censorNsfw,
                hiresFix = parsed.hiresFix ?: st.hiresFix,
                faceFixer = if (parsed.hasFaceFixer) parsed.faceFixer else st.faceFixer,
                faceFixerStrength = parsed.faceFixerStrength?.coerceIn(0f, 1f) ?: st.faceFixerStrength,
                upscaler = if (parsed.hasUpscaler) parsed.upscaler else st.upscaler,
                stripBackground = parsed.stripBackground ?: st.stripBackground,
                hasManualGenerationOverrides = true,
                omittedRequestFields = parsed.omittedFields,
            )
            if (parsed.width != null || parsed.height != null) {
                updated.withResolvedStyleSize().withRecomputedClipSkipLocation()
            } else {
                updated.withRecomputedClipSkipLocation()
            }
        }
        return null
    }
    fun updateTrustedWorkers(value: Boolean) = _studio.update { it.copy(trustedWorkers = value) }
    fun updateSlowWorkers(value: Boolean) = _studio.update { it.copy(slowWorkers = value) }
    fun updateExtraSlowWorkers(value: Boolean) = _studio.update { it.copy(extraSlowWorkers = value) }
    fun updateAllowDowngrade(value: Boolean) = _studio.update { it.copy(allowDowngrade = value) }
    fun updateReplacementFilter(value: Boolean) = _studio.update { state ->
        if (value) {
            val expandedLen = StyleContractEngine.maxExpandedPromptLength(
                prompt = state.prompt,
                negativePrompt = state.negativePrompt,
                activeStyles = state.activeStyles,
                multiStyleEnabled = state.multiStyleEnabled,
            )
            if (expandedLen > HordeConstants.MAX_REPLACEMENT_FILTER_PROMPT_CHARS) {
                return@update state.copy(
                    replacementFilter = false,
                    toastMessage = "Prompt filter disabled automatically (prompt exceeds 7000 characters)",
                )
            }
        }
        state.copy(replacementFilter = value)
    }
    fun updateImageCount(value: Int) = _studio.update { it.copy(imageCount = value.coerceIn(1, 100)) }
    fun updateDispatchMode(mode: MultiModelDispatchMode) = _studio.update { it.copy(dispatchMode = mode) }

    fun setAspectRatioLocked(locked: Boolean) = _studio.update { it.copy(aspectRatioLocked = locked) }
    fun setTargetResolutionLocked(locked: Boolean) = _studio.update { it.copy(targetResolutionLocked = locked) }
    fun setLockedAspectRatio(ratio: Pair<Int, Int>?) = _studio.update { it.copy(lockedAspectRatio = ratio) }
    fun setLockedTargetMp(mp: Double?) = _studio.update { it.copy(lockedTargetMp = mp) }

    fun updateSize(width: Int, height: Int) {
        _studio.update { state ->
            val sizeRes = state.resolveSize()
            if (sizeRes.isLocked) return@update state
            val snappedW = if (sizeRes.isWidthLocked) state.width else SizeMathEngine.snapTo64(width)
            val snappedH = if (sizeRes.isHeightLocked) state.height else SizeMathEngine.snapTo64(height)
            val hasNonEmptyStyle = state.activeStyles.any { it.id != "none" }
            val nextWOverride = if (sizeRes.isWidthLocked) state.hasManualWidthOverride else hasNonEmptyStyle
            val nextHOverride = if (sizeRes.isHeightLocked) state.hasManualHeightOverride else hasNonEmptyStyle
            state.copy(
                manualWidth = snappedW,
                manualHeight = snappedH,
                hasManualWidthOverride = nextWOverride,
                hasManualHeightOverride = nextHOverride,
                hasManualSizeOverride = nextWOverride || nextHOverride,
                hasUserCustomizedSize = true,
                hasManualGenerationOverrides = true,
                omittedRequestFields = state.omittedRequestFields - "width" - "height",
            ).withResolvedStyleSize()
        }
    }

    fun updateWidth(width: Int) {
        _studio.update { state ->
            val sizeRes = state.resolveSize()
            if (sizeRes.isWidthLocked) return@update state
            val snappedW = SizeMathEngine.snapTo64(width)
            val hasNonEmptyStyle = state.activeStyles.any { it.id != "none" }
            state.copy(
                manualWidth = snappedW,
                hasManualWidthOverride = hasNonEmptyStyle,
                hasManualSizeOverride = hasNonEmptyStyle || state.hasManualHeightOverride,
                hasUserCustomizedSize = true,
                hasManualGenerationOverrides = true,
                omittedRequestFields = state.omittedRequestFields - "width",
            ).withResolvedStyleSize()
        }
    }

    fun updateHeight(height: Int) {
        _studio.update { state ->
            val sizeRes = state.resolveSize()
            if (sizeRes.isHeightLocked) return@update state
            val snappedH = SizeMathEngine.snapTo64(height)
            val hasNonEmptyStyle = state.activeStyles.any { it.id != "none" }
            state.copy(
                manualHeight = snappedH,
                hasManualHeightOverride = hasNonEmptyStyle,
                hasManualSizeOverride = state.hasManualWidthOverride || hasNonEmptyStyle,
                hasUserCustomizedSize = true,
                hasManualGenerationOverrides = true,
                omittedRequestFields = state.omittedRequestFields - "height",
            ).withResolvedStyleSize()
        }
    }

    fun setMultiModelEnabled(enabled: Boolean) {
        _studio.update { state ->
            val trimmed = if (!enabled && state.selectedModels.size > 1) {
                listOf(state.selectedModels.first())
            } else {
                state.selectedModels
            }
            state.copy(multiModelEnabled = enabled, selectedModels = trimmed)
        }
    }

    fun toggleModelSelection(modelName: String) {
        var blockedReason: String? = null
        _studio.update { state ->
            val compat = ModelStyleBrowserEngine.activeStyleModelOverrideCompatibility(state.activeStyles)
            if (!compat.isAllowed) {
                blockedReason = when (compat) {
                    ModelOverrideCompatibility.LOCKED_BY_API_STYLE ->
                        "Model is locked by the active API style"
                    ModelOverrideCompatibility.UNSUPPORTED_API_STYLE ->
                        "Active API style does not establish model override compatibility"
                    ModelOverrideCompatibility.ALLOWED -> null
                }
                return@update state
            }
            val pseudo = PseudoModels.fromModelName(modelName)
            if (pseudo != null) {
                return@update applyPseudoModelToState(state, pseudo)
            }
            val cleanedStyleId = if (PseudoModels.isPseudoStyleId(state.selectedStyleId)) "none" else state.selectedStyleId
            val cleanedStyleIds = state.selectedStyleIds
                .filterNot { PseudoModels.isPseudoStyleId(it) }
                .ifEmpty { listOf("none") }
            val currentRealModels = state.selectedModels.filterNot { PseudoModels.isPseudoModelName(it) }
            if (!state.multiModelEnabled) {
                val updated = state.copy(
                    selectedModels = listOf(modelName),
                    selectedStyleId = cleanedStyleId,
                    selectedStyleIds = cleanedStyleIds,
                    hasManualGenerationOverrides = false,
                    omittedRequestFields = state.omittedRequestFields - "models",
                ).withResolvedStyleSize(previousState = state).withRecomputedClipSkipLocation()
                return@update withAutoSuggestedModelSize(previousState = state, nextState = updated)
            }
            val exists = modelName in currentRealModels
            val next = if (exists) {
                if (currentRealModels.size > 1) currentRealModels - modelName else currentRealModels
            } else {
                currentRealModels + modelName
            }
            val updated = state.copy(
                selectedModels = next,
                selectedStyleId = cleanedStyleId,
                selectedStyleIds = cleanedStyleIds,
                hasManualGenerationOverrides = false,
                omittedRequestFields = state.omittedRequestFields - "models",
            ).withResolvedStyleSize(previousState = state).withRecomputedClipSkipLocation()
            withAutoSuggestedModelSize(previousState = state, nextState = updated)
        }
        blockedReason?.let(::showToast)
    }

    /**
     * Selects the given model without overwriting unrelated user settings or defaults.
     * Respects active API style model-override compatibility.
     */
    fun useModelOnly(model: HordeModel) {
        var blockedReason: String? = null
        _studio.update { state ->
            val compat = ModelStyleBrowserEngine.activeStyleModelOverrideCompatibility(state.activeStyles)
            if (!compat.isAllowed) {
                blockedReason = when (compat) {
                    ModelOverrideCompatibility.LOCKED_BY_API_STYLE ->
                        "Model is locked by the active API style"
                    ModelOverrideCompatibility.UNSUPPORTED_API_STYLE ->
                        "Active API style does not establish model override compatibility"
                    ModelOverrideCompatibility.ALLOWED -> null
                }
                return@update state
            }
            val cleanedStyleId = if (PseudoModels.isPseudoStyleId(state.selectedStyleId)) "none" else state.selectedStyleId
            val cleanedStyleIds = state.selectedStyleIds
                .filterNot { PseudoModels.isPseudoStyleId(it) }
                .ifEmpty { listOf("none") }
            val updatedModels = if (state.models.any { it.name == model.name }) state.models else state.models + model
            state.copy(
                models = updatedModels,
                selectedModels = listOf(model.name),
                multiModelEnabled = false,
                selectedStyleId = cleanedStyleId,
                selectedStyleIds = cleanedStyleIds,
                omittedRequestFields = state.omittedRequestFields - "models",
            ).withRecomputedClipSkipLocation()
        }
        blockedReason?.let(::showToast)
    }

    fun applyModelsSelection(modelNames: List<String>, multiEnabled: Boolean) {
        val cleaned = modelNames.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleaned.isEmpty()) return
        var blockedReason: String? = null
        _studio.update { state ->
            val compat = ModelStyleBrowserEngine.activeStyleModelOverrideCompatibility(state.activeStyles)
            if (!compat.isAllowed) {
                blockedReason = when (compat) {
                    ModelOverrideCompatibility.LOCKED_BY_API_STYLE ->
                        "Model is locked by the active API style"
                    ModelOverrideCompatibility.UNSUPPORTED_API_STYLE ->
                        "Active API style does not establish model override compatibility"
                    ModelOverrideCompatibility.ALLOWED -> null
                }
                return@update state
            }
            val singlePseudo = cleaned.singleOrNull()?.let { PseudoModels.fromModelName(it) }
            if (singlePseudo != null) {
                return@update applyPseudoModelToState(state, singlePseudo)
            }
            val realModels = cleaned.filterNot { PseudoModels.isPseudoModelName(it) }.ifEmpty { return@update state }
            val finalModels = if (multiEnabled) realModels else listOf(realModels.first())
            val cleanedStyleId = if (PseudoModels.isPseudoStyleId(state.selectedStyleId)) "none" else state.selectedStyleId
            val cleanedStyleIds = state.selectedStyleIds
                .filterNot { PseudoModels.isPseudoStyleId(it) }
                .ifEmpty { listOf("none") }
            val updated = state.copy(
                selectedModels = finalModels,
                multiModelEnabled = multiEnabled,
                selectedStyleId = cleanedStyleId,
                selectedStyleIds = cleanedStyleIds,
                omittedRequestFields = state.omittedRequestFields - "models",
            ).withResolvedStyleSize(previousState = state).withRecomputedClipSkipLocation()
            withAutoSuggestedModelSize(previousState = state, nextState = updated)
        }
        blockedReason?.let(::showToast)
    }

    fun applyStylesSelection(selectedStyles: List<HordeStyle>, multiEnabled: Boolean) {
        if (selectedStyles.isEmpty()) return
        if (!multiEnabled) {
            selectStyle(selectedStyles.first())
            return
        }
        _studio.update { state ->
            val realStyles = selectedStyles.filter { it.id != "none" && !PseudoModels.isPseudoStyle(it) }
            if (realStyles.isEmpty()) {
                return@update applyRawPromptStyleToState(state).copy(multiStyleEnabled = false)
            }
            val mergedCatalog = state.styles.toMutableList()
            realStyles.forEach { st ->
                if (mergedCatalog.none { it.id == st.id }) mergedCatalog.add(st)
            }
            val nextIds = realStyles.map { it.id }.distinct()
            val lead = realStyles.first()
            state.copy(
                styles = mergedCatalog,
                multiStyleEnabled = true,
                selectedStyleId = nextIds.first(),
                selectedStyleIds = nextIds,
                steps = lead.steps ?: state.steps,
                cfg = lead.cfg ?: state.cfg,
                sampler = lead.sampler ?: state.sampler,
                scheduler = lead.scheduler ?: state.scheduler,
                clipSkip = lead.clipSkip ?: state.clipSkip,
                hasManualGenerationOverrides = false,
            ).withResolvedStyleSize(previousState = state)
                .withRecomputedClipSkipLocation()
                .enforcingReplacementFilterLimit(previousFilterEnabled = state.replacementFilter)
        }
    }

    /**
     * Copies a style's generation parameters into the Studio draft without activating the style
     * or locking any copied values so every parameter remains editable.
     */
    fun applyStyleSettingsWithoutActivation(style: HordeStyle) {
        _studio.update { state ->
            val hasW = style.hasValidWidth()
            val hasH = style.hasValidHeight()
            val nextWidth = if (hasW) style.width!! else state.manualWidth
            val nextHeight = if (hasH) style.height!! else state.manualHeight
            val nextWOverride = if (hasW) true else state.hasManualWidthOverride
            val nextHOverride = if (hasH) true else state.hasManualHeightOverride
            state.copy(
                steps = style.steps ?: state.steps,
                cfg = style.cfg ?: state.cfg,
                sampler = style.sampler?.takeIf { it.isNotBlank() } ?: state.sampler,
                scheduler = style.scheduler?.takeIf { it.isNotBlank() } ?: state.scheduler,
                clipSkip = style.clipSkip ?: state.clipSkip,
                manualWidth = nextWidth,
                manualHeight = nextHeight,
                hasManualWidthOverride = nextWOverride,
                hasManualHeightOverride = nextHOverride,
                hasManualSizeOverride = nextWOverride || nextHOverride,
                hasManualGenerationOverrides = true,
            ).withRecomputedClipSkipLocation()
        }
        showToast("Applied settings from ${style.name}")
    }

    private fun applyPseudoModelToState(state: StudioUiState, pseudo: PseudoModel): StudioUiState =
        Companion.applyPseudoModelToState(state, pseudo)

    fun applyPrimaryModelDefaults(model: HordeModel) {
        val s = settings.value
        _studio.update { state ->
            val preset = ModelPresetResolver.resolvePreset(
                chosenModel = model,
                modelPresets = s.modelPresets,
                categoryPresets = s.categoryPresets,
                legacyModelDefaults = state.legacyModelDefaults,
            )
            state.withModelDefaults(
                steps = preset?.steps ?: model.defaultSteps,
                sampler = preset?.sampler?.ifBlank { model.defaultSampler } ?: model.defaultSampler,
                scheduler = preset?.scheduler?.ifBlank { model.defaultScheduler } ?: model.defaultScheduler,
                clipSkip = preset?.clipSkip ?: model.defaultClipSkip,
                manualWidth = preset?.width ?: model.suggestedWidth,
                manualHeight = preset?.height ?: model.suggestedHeight,
                cfg = preset?.cfg,
            ).copy(hasManualGenerationOverrides = false)
        }
    }

    fun saveDefaultsForModel(modelName: String) {
        val st = _studio.value
        val sizeRes = st.resolveSize()
        viewModelScope.launch {
            repo.saveModelDefaults(modelName, st.steps, st.sampler, st.scheduler, st.clipSkip)
            repo.settingsStore.upsertModelPreset(
                modelName = modelName,
                preset = UserModelPreset(
                    steps = st.steps,
                    cfg = st.cfg,
                    sampler = st.sampler,
                    scheduler = st.scheduler,
                    clipSkip = st.clipSkip,
                    width = sizeRes.width,
                    height = sizeRes.height,
                ),
            )
            refreshCatalogs()
            showToast("Saved defaults for $modelName")
        }
    }

    fun resetDefaultsForModel(modelName: String) {
        viewModelScope.launch {
            repo.resetModelDefaults(modelName)
            repo.settingsStore.deleteModelPreset(modelName)
            refreshCatalogs()
            showToast("Reset defaults for $modelName")
        }
    }

    fun saveCategoryPreset(kind: ModelBaselineKind) {
        val st = _studio.value
        val sizeRes = st.resolveSize()
        viewModelScope.launch {
            repo.settingsStore.upsertCategoryPreset(
                kind = kind,
                preset = UserModelPreset(
                    steps = st.steps,
                    cfg = st.cfg,
                    sampler = st.sampler,
                    scheduler = st.scheduler,
                    clipSkip = st.clipSkip,
                    width = sizeRes.width,
                    height = sizeRes.height,
                ),
            )
            showToast("Saved preset for ${kind.displayLabel}")
        }
    }

    fun resetCategoryPreset(kind: ModelBaselineKind) {
        viewModelScope.launch {
            repo.settingsStore.deleteCategoryPreset(kind)
            showToast("Cleared preset for ${kind.displayLabel}")
        }
    }

    fun deleteModelPreset(modelName: String) {
        viewModelScope.launch {
            repo.settingsStore.deleteModelPreset(modelName)
            showToast("Removed preset for $modelName")
        }
    }

    fun setMultiStyleEnabled(enabled: Boolean) {
        _studio.update { state ->
            val sanitized = state.selectedStyleIds
                .filterNot { PseudoModels.isPseudoStyleId(it) }
                .ifEmpty { listOf("none") }
            val trimmed = if (!enabled && sanitized.size > 1) {
                listOf(sanitized.first())
            } else {
                sanitized
            }
            state.copy(
                multiStyleEnabled = enabled,
                selectedStyleId = trimmed.firstOrNull() ?: "none",
                selectedStyleIds = trimmed,
            ).withResolvedStyleSize(previousState = state)
                .enforcingReplacementFilterLimit(previousFilterEnabled = state.replacementFilter)
        }
    }

    fun toggleStyleSelection(style: HordeStyle) {
        _studio.update { state ->
            PseudoModels.fromStyleId(style.id)?.let { pseudo ->
                return@update applyPseudoModelToState(state, pseudo)
            }
            if (!state.multiStyleEnabled) {
                return@update applySingleStyleToState(state, style)
            }
            if (style.id == "none") {
                return@update applyRawPromptStyleToState(state)
            }
            val currentIds = state.selectedStyleIds.filter { it != "none" && !PseudoModels.isPseudoStyleId(it) }
            val adding = style.id !in currentIds
            val nextIds = if (adding) {
                currentIds + style.id
            } else {
                (currentIds - style.id).ifEmpty { listOf("none") }
            }
            val legacyGroupPseudo = state.activePseudoModel?.takeIf { it != PseudoModel.LET_HORDE_DECIDE }
            val nextModels = if (legacyGroupPseudo != null) {
                PseudoModels.resolveGroupModels(legacyGroupPseudo, state.models)
            } else {
                state.selectedModels
            }
            val updatedStyles = if (state.styles.any { it.id == style.id }) state.styles else state.styles + style
            val hasStyleW = style.hasValidWidth()
            val hasStyleH = style.hasValidHeight()
            val nextWOverride = if (adding && hasStyleW) false else state.hasManualWidthOverride
            val nextHOverride = if (adding && hasStyleH) false else state.hasManualHeightOverride
            state.copy(
                styles = updatedStyles,
                selectedStyleId = nextIds.firstOrNull() ?: "none",
                selectedStyleIds = nextIds,
                selectedModels = nextModels,
                multiModelEnabled = if (legacyGroupPseudo != null) true else state.multiModelEnabled,
                dispatchMode = if (legacyGroupPseudo != null) MultiModelDispatchMode.COMBINED else state.dispatchMode,
                steps = if (adding) style.steps ?: state.steps else state.steps,
                cfg = if (adding) style.cfg ?: state.cfg else state.cfg,
                sampler = if (adding) style.sampler ?: state.sampler else state.sampler,
                scheduler = if (adding) style.scheduler ?: state.scheduler else state.scheduler,
                clipSkip = if (adding) style.clipSkip ?: state.clipSkip else state.clipSkip,
                hasManualWidthOverride = nextWOverride,
                hasManualHeightOverride = nextHOverride,
                hasManualSizeOverride = nextWOverride || nextHOverride,
                hasManualGenerationOverrides = false,
            ).withResolvedStyleSize(previousState = state)
                .withRecomputedClipSkipLocation()
                .enforcingReplacementFilterLimit(previousFilterEnabled = state.replacementFilter)
        }
    }

    private fun applyRawPromptStyleToState(state: StudioUiState): StudioUiState {
        val sdName = state.models.firstOrNull { it.name.equals("stable_diffusion", ignoreCase = true) || it.name.equals("Stable Diffusion", ignoreCase = true) }?.name
            ?: "stable_diffusion"
        val targetModel = state.models.firstOrNull { it.name == sdName }
            ?: HordeModel(
                name = "stable_diffusion",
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
                suggestedHeight = 512,
            )
        val updatedModels = if (targetModel.name !in state.models.map { it.name }) state.models + targetModel else state.models
        return state.copy(
            models = updatedModels,
            selectedStyleId = "none",
            selectedStyleIds = listOf("none"),
            selectedModels = listOf(targetModel.name),
            manualWidth = 512,
            manualHeight = 512,
            hasManualWidthOverride = false,
            hasManualHeightOverride = false,
            hasManualSizeOverride = false,
            steps = targetModel.defaultSteps,
            clipSkip = targetModel.defaultClipSkip,
            sampler = targetModel.defaultSampler,
            scheduler = targetModel.defaultScheduler,
            hasManualGenerationOverrides = false,
        ).withResolvedStyleSize().withRecomputedClipSkipLocation()
    }

    private fun applySingleStyleToState(state: StudioUiState, style: HordeStyle): StudioUiState {
        PseudoModels.fromStyleId(style.id)?.let { pseudo ->
            return applyPseudoModelToState(state, pseudo)
        }
        if (style.id == "none") {
            return applyRawPromptStyleToState(state)
        }
        val explicitStyleModel = style.model?.let { m ->
            state.models.firstOrNull { it.name.equals(m, ignoreCase = true) }?.name?.let(::listOf)
        }
        val legacyGroupPseudo = if (explicitStyleModel == null) {
            state.activePseudoModel?.takeIf { it != PseudoModel.LET_HORDE_DECIDE }
        } else {
            null
        }
        val nextModels = explicitStyleModel
            ?: legacyGroupPseudo?.let { PseudoModels.resolveGroupModels(it, state.models) }
            ?: state.selectedModels
        val updatedStyles = if (state.styles.any { it.id == style.id }) state.styles else state.styles + style
        val nextWOverride = if (style.hasValidWidth()) false else state.hasManualWidthOverride
        val nextHOverride = if (style.hasValidHeight()) false else state.hasManualHeightOverride
        return state.copy(
            styles = updatedStyles,
            selectedStyleId = style.id,
            selectedStyleIds = listOf(style.id),
            selectedModels = nextModels,
            multiModelEnabled = if (legacyGroupPseudo != null) true else state.multiModelEnabled,
            dispatchMode = if (legacyGroupPseudo != null) MultiModelDispatchMode.COMBINED else state.dispatchMode,
            steps = style.steps ?: state.steps,
            cfg = style.cfg ?: state.cfg,
            sampler = style.sampler ?: state.sampler,
            scheduler = style.scheduler ?: state.scheduler,
            clipSkip = style.clipSkip ?: state.clipSkip,
            hasManualWidthOverride = nextWOverride,
            hasManualHeightOverride = nextHOverride,
            hasManualSizeOverride = nextWOverride || nextHOverride,
            hasManualGenerationOverrides = false,
        ).withResolvedStyleSize(previousState = state).withRecomputedClipSkipLocation()
    }

    fun selectStyle(style: HordeStyle) {
        _studio.update { state ->
            applySingleStyleToState(state, style)
                .enforcingReplacementFilterLimit(previousFilterEnabled = state.replacementFilter)
        }
    }

    fun resetAllParametersToDefaults() {
        _studio.update { state ->
            val updated = applyRawPromptStyleToState(state)
            updated.copy(
                prompt = TemplatePrompts.pickRandomTemplatePrompt(exclude = state.prompt),
                negativePrompt = "",
                seed = "",
                hiresFix = false,
                transparent = false,
                faceFixer = null,
                faceFixerStrength = HordeConstants.DEFAULT_FACE_FIXER_STRENGTH,
                upscaler = null,
                stripBackground = false,
                trustedWorkers = false,
                slowWorkers = true,
                extraSlowWorkers = false,
                allowDowngrade = true,
                replacementFilter = true,
                nsfw = false,
                censorNsfw = true,
                imageCount = 1,
                loras = emptyList(),
                tis = emptyList(),
                toastMessage = "Reset all fields",
            )
        }
        updateCollapsibleSections {
            it.copy(
                collapsedLoraIds = emptySet(),
                collapsedTiIds = emptySet(),
            )
        }
    }

    fun resetPromptToTemplate() {
        _studio.update { state ->
            state.copy(
                prompt = TemplatePrompts.pickRandomTemplatePrompt(exclude = state.prompt),
            ).enforcingReplacementFilterLimit(previousFilterEnabled = state.replacementFilter)
        }
    }

    fun applyHistoryRecord(
        record: PromptRecord,
        toastMessage: String? = "Applied prompt from history",
    ) {
        _studio.update { state ->
            state.applyingHistoryRecord(record, toastMessage = toastMessage)
        }
    }

    fun applySavedImageParameters(image: SavedImage) {
        val message = "Sent settings to Studio"
        _studio.update { state ->
            state.applyingSavedImage(image, toastMessage = message)
        }
        showToast(message)
        hydrateAttachedLoras()
    }

    fun applyParsedImageMetadata(meta: ParsedImageMetadata, toastOverride: String? = null) {
        val message = toastOverride ?: "Applied metadata from image to Studio"
        _studio.update { state ->
            state.applyingParsedMetadata(meta, toastMessage = message)
        }
        showToast(message)
        hydrateAttachedLoras()
    }

    fun applyJobParametersToStudio(job: HordeJob) {
        val message = "Sent settings to Studio"
        _studio.update { state ->
            state.applyingJobParameters(job, toastMessage = message)
        }
        showToast(message)
        hydrateAttachedLoras()
    }

    fun applyJobParametersToStudioWithNsfwToggled(job: HordeJob) {
        val (toggledNsfw, toggledCensor) = CensorshipRecoveryPolicy.targetToggledNsfw(job)
        val message = "Sent settings to Studio (NSFW toggled)"
        _studio.update { state ->
            state.applyingJobParameters(
                job = job,
                overrideNsfw = toggledNsfw,
                overrideCensorNsfw = toggledCensor,
                toastMessage = message,
            )
        }
        showToast(message)
        hydrateAttachedLoras()
    }

    fun importExternalImage(uri: Uri, meta: ParsedImageMetadata) {
        viewModelScope.launch {
            runCatchingCancellable {
                repo.importExternalImage(uri, meta)
            }.onSuccess {
                showToast("Added image to gallery")
            }.onFailure { err ->
                showToast("Import failed: ${err.message ?: "Unable to save image"}")
            }
        }
    }

    fun upsertLora(lora: AttachedLora) {
        _studio.update { state ->
            val existingIdx = state.loras.indexOfFirst { existing ->
                existing.id == lora.id ||
                    (lora.modelId > 0L && existing.modelId == lora.modelId && existing.useModelId == lora.useModelId) ||
                    (lora.modelVersionId > 0L && existing.modelVersionId == lora.modelVersionId && !lora.useModelId)
            }
            val nextList = if (existingIdx >= 0) {
                state.loras.toMutableList().apply { set(existingIdx, lora) }
            } else {
                if (state.loras.size >= HordeConstants.MAX_ATTACHED_LORAS) {
                    return@update state.copy(toastMessage = "Max ${HordeConstants.MAX_ATTACHED_LORAS} LoRAs")
                }
                state.loras + lora
            }
            state.copy(loras = nextList)
        }
    }

    fun removeLora(id: String) {
        _studio.update { it.copy(loras = it.loras.filterNot { l -> l.id == id }) }
        updateCollapsibleSections { it.withoutLoraId(id) }
    }

    fun moveLora(index: Int, delta: Int) {
        _studio.update { state ->
            val nextIdx = index + delta
            if (index !in state.loras.indices || nextIdx !in state.loras.indices) return@update state
            val mutable = state.loras.toMutableList()
            val item = mutable.removeAt(index)
            mutable.add(nextIdx, item)
            state.copy(loras = mutable)
        }
    }

    fun updateLoraItem(id: String, transform: (AttachedLora) -> AttachedLora) {
        _studio.update { state ->
            state.copy(loras = state.loras.map { if (it.id == id) transform(it) else it })
        }
    }

    fun attachTi(ti: AttachedTi) {
        upsertTi(ti)
    }

    fun upsertTi(ti: AttachedTi) {
        _studio.update { state ->
            val existingIdx = state.tis.indexOfFirst { it.modelId == ti.modelId }
            val nextList = if (existingIdx >= 0) {
                state.tis.toMutableList().apply { set(existingIdx, ti) }
            } else {
                if (state.tis.size >= HordeConstants.MAX_ATTACHED_TIS) {
                    return@update state.copy(toastMessage = "Max ${HordeConstants.MAX_ATTACHED_TIS} embeddings")
                }
                state.tis + ti
            }
            state.copy(tis = nextList)
        }
    }

    fun removeTi(id: String) {
        _studio.update { it.copy(tis = it.tis.filterNot { t -> t.id == id }) }
        updateCollapsibleSections { it.withoutTiId(id) }
    }

    fun updateTiItem(id: String, transform: (AttachedTi) -> AttachedTi) {
        _studio.update { state ->
            state.copy(tis = state.tis.map { if (it.id == id) transform(it) else it })
        }
    }

    private data class CivitaiSearchRequestKey(
        val query: String,
        val allModels: Boolean,
        val groupIds: Set<String>,
        val nsfwFilter: TriStateNsfwFilter,
    )

    fun searchCivitaiLoras(
        query: String,
        allModels: Boolean,
        groupIds: Set<String>,
        nsfwFilter: TriStateNsfwFilter = TriStateNsfwFilter.BOTH,
    ) {
        val requestKey = CivitaiSearchRequestKey(
            query = query.trim(),
            allModels = allModels,
            groupIds = groupIds.toSet(),
            nsfwFilter = nsfwFilter,
        )
        loraSearchJob?.cancel()
        loraLoadMoreJob?.cancel()
        activeLoraSearchKey = requestKey
        loraSeenPageKeys.clear()
        _studio.update {
            it.copy(
                civitaiResultsLoras = emptyList(),
                civitaiLoading = true,
                civitaiLoraNextToken = null,
                civitaiLoraLoadingMore = false,
                civitaiLoraError = null,
            )
        }
        loraSearchJob = viewModelScope.launch {
            val page = repo.searchCivitaiLorasPaged(
                query = requestKey.query,
                allModels = requestKey.allModels,
                selectedGroupIds = requestKey.groupIds,
                nsfwFilter = requestKey.nsfwFilter,
                pageToken = null,
            )
            if (activeLoraSearchKey != requestKey) return@launch
            val nextToken = page.nextPageToken?.takeIf { it.isValid && it.stableKey !in loraSeenPageKeys }
            _studio.update {
                it.copy(
                    civitaiResultsLoras = page.items,
                    civitaiLoading = false,
                    civitaiLoraNextToken = nextToken,
                    civitaiLoraLoadingMore = false,
                    civitaiLoraError = page.errorMessage,
                )
            }
        }
    }

    fun loadMoreCivitaiLoras() {
        val snapshot = _studio.value
        if (snapshot.civitaiLoading || snapshot.civitaiLoraLoadingMore) return
        val nextToken = snapshot.civitaiLoraNextToken ?: return
        val requestKey = activeLoraSearchKey ?: return
        if (!loraSeenPageKeys.add(nextToken.stableKey)) {
            _studio.update { it.copy(civitaiLoraNextToken = null) }
            return
        }
        _studio.update { it.copy(civitaiLoraLoadingMore = true, civitaiLoraError = null) }
        loraLoadMoreJob = viewModelScope.launch {
            val page = repo.searchCivitaiLorasPaged(
                query = requestKey.query,
                allModels = requestKey.allModels,
                selectedGroupIds = requestKey.groupIds,
                nsfwFilter = requestKey.nsfwFilter,
                pageToken = nextToken,
            )
            if (activeLoraSearchKey != requestKey) return@launch
            if (page.errorMessage != null) {
                loraSeenPageKeys.remove(nextToken.stableKey)
                _studio.update {
                    it.copy(
                        civitaiLoraLoadingMore = false,
                        civitaiLoraError = page.errorMessage,
                    )
                }
                return@launch
            }
            val updatedNextToken = page.nextPageToken?.takeIf { it.isValid && it.stableKey !in loraSeenPageKeys }
            _studio.update { state ->
                val merged = LinkedHashMap<Long, AttachedLora>(state.civitaiResultsLoras.size + page.items.size)
                state.civitaiResultsLoras.forEach { merged[it.modelId] = it }
                page.items.forEach { item ->
                    if (!merged.containsKey(item.modelId)) merged[item.modelId] = item
                }
                state.copy(
                    civitaiResultsLoras = merged.values.toList(),
                    civitaiLoraNextToken = updatedNextToken,
                    civitaiLoraLoadingMore = false,
                    civitaiLoraError = null,
                )
            }
        }
    }

    fun searchCivitaiTis(
        query: String,
        allModels: Boolean,
        groupIds: Set<String>,
        nsfwFilter: TriStateNsfwFilter = TriStateNsfwFilter.BOTH,
    ) {
        val requestKey = CivitaiSearchRequestKey(
            query = query.trim(),
            allModels = allModels,
            groupIds = groupIds.toSet(),
            nsfwFilter = nsfwFilter,
        )
        tiSearchJob?.cancel()
        tiLoadMoreJob?.cancel()
        activeTiSearchKey = requestKey
        tiSeenPageKeys.clear()
        _studio.update {
            it.copy(
                civitaiResultsTis = emptyList(),
                civitaiLoading = true,
                civitaiTiNextToken = null,
                civitaiTiLoadingMore = false,
                civitaiTiError = null,
            )
        }
        tiSearchJob = viewModelScope.launch {
            val page = repo.searchCivitaiTisPaged(
                query = requestKey.query,
                allModels = requestKey.allModels,
                selectedGroupIds = requestKey.groupIds,
                nsfwFilter = requestKey.nsfwFilter,
                pageToken = null,
            )
            if (activeTiSearchKey != requestKey) return@launch
            val nextToken = page.nextPageToken?.takeIf { it.isValid && it.stableKey !in tiSeenPageKeys }
            _studio.update {
                it.copy(
                    civitaiResultsTis = page.items,
                    civitaiLoading = false,
                    civitaiTiNextToken = nextToken,
                    civitaiTiLoadingMore = false,
                    civitaiTiError = page.errorMessage,
                )
            }
        }
    }

    fun loadMoreCivitaiTis() {
        val snapshot = _studio.value
        if (snapshot.civitaiLoading || snapshot.civitaiTiLoadingMore) return
        val nextToken = snapshot.civitaiTiNextToken ?: return
        val requestKey = activeTiSearchKey ?: return
        if (!tiSeenPageKeys.add(nextToken.stableKey)) {
            _studio.update { it.copy(civitaiTiNextToken = null) }
            return
        }
        _studio.update { it.copy(civitaiTiLoadingMore = true, civitaiTiError = null) }
        tiLoadMoreJob = viewModelScope.launch {
            val page = repo.searchCivitaiTisPaged(
                query = requestKey.query,
                allModels = requestKey.allModels,
                selectedGroupIds = requestKey.groupIds,
                nsfwFilter = requestKey.nsfwFilter,
                pageToken = nextToken,
            )
            if (activeTiSearchKey != requestKey) return@launch
            if (page.errorMessage != null) {
                tiSeenPageKeys.remove(nextToken.stableKey)
                _studio.update {
                    it.copy(
                        civitaiTiLoadingMore = false,
                        civitaiTiError = page.errorMessage,
                    )
                }
                return@launch
            }
            val updatedNextToken = page.nextPageToken?.takeIf { it.isValid && it.stableKey !in tiSeenPageKeys }
            _studio.update { state ->
                val merged = LinkedHashMap<Long, AttachedTi>(state.civitaiResultsTis.size + page.items.size)
                state.civitaiResultsTis.forEach { merged[it.modelId] = it }
                page.items.forEach { item ->
                    if (!merged.containsKey(item.modelId)) merged[item.modelId] = item
                }
                state.copy(
                    civitaiResultsTis = merged.values.toList(),
                    civitaiTiNextToken = updatedNextToken,
                    civitaiTiLoadingMore = false,
                    civitaiTiError = null,
                )
            }
        }
    }

    private fun needsLoraHydration(lora: AttachedLora): Boolean {
        val hasLookupId = lora.modelVersionId > 0L || lora.modelId > 0L
        if (!hasLookupId) return false
        val nameIsPlaceholder = lora.name.isBlank() || lora.name.toLongOrNull() != null
        val missingModelId = !lora.useModelId && lora.modelId <= 0L && lora.modelVersionId > 0L
        return nameIsPlaceholder || missingModelId || lora.versions.size <= 1
    }

    fun hydrateAttachedLoras() {
        val snapshot = _studio.value.loras.filter(::needsLoraHydration)
        if (snapshot.isEmpty()) return
        viewModelScope.launch {
            val hydratedPairs = coroutineScope {
                snapshot.map { target ->
                    async { target to runCatchingCancellable { hydrateLoraDetails(target) }.getOrNull() }
                }.mapNotNull { def ->
                    val (orig, updated) = def.await()
                    if (updated != null && updated != orig) orig to updated else null
                }
            }
            if (hydratedPairs.isEmpty()) return@launch
            _studio.update { state ->
                var changed = false
                val nextLoras = state.loras.map { current ->
                    val match = hydratedPairs.firstOrNull { (orig, _) ->
                        current.id == orig.id ||
                            (orig.modelVersionId > 0L && current.modelVersionId == orig.modelVersionId && !current.useModelId) ||
                            (orig.useModelId && orig.modelId > 0L && current.useModelId && current.modelId == orig.modelId)
                    }
                    if (match != null) {
                        val updated = match.second
                        if (current != updated) {
                            changed = true
                            updated.copy(
                                strengthModel = current.strengthModel,
                                strengthClip = current.strengthClip,
                                useApiTrigger = current.useApiTrigger,
                                triggerTarget = current.triggerTarget,
                                triggerMode = current.triggerMode,
                                selectedTriggers = current.selectedTriggers,
                                useModelId = current.useModelId,
                            )
                        } else {
                            current
                        }
                    } else {
                        current
                    }
                }
                if (changed) state.copy(loras = nextLoras) else state
            }
        }
    }

    suspend fun resolveMetadataLoraNames(meta: ParsedImageMetadata): ParsedImageMetadata {
        if (meta.loraSpecs.isEmpty()) return meta
        val pool = _studio.value.loras + _studio.value.civitaiResultsLoras
        var changed = false
        val enrichedSpecs = coroutineScope {
            meta.loraSpecs.map { spec ->
                async {
                    if (!spec.displayName.isNullOrBlank()) return@async spec
                    val numericId = LoraVersionResolver.parsePositiveLongOrNull(spec.name) ?: return@async spec
                    val useModelId = LoraVersionResolver.shouldUseModelId(
                        useModelIdFlag = spec.useModelId,
                        isVersion = spec.isVersion,
                        isExternalSource = meta.isExternalSource,
                        numericId = numericId,
                    )
                    val cached = LoraVersionResolver.findMatchingLora(
                        pool = pool,
                        useModelId = useModelId,
                        targetModelId = if (useModelId) numericId else 0L,
                        targetVersionId = if (useModelId) 0L else numericId,
                    )
                    val resolved = cached ?: runCatchingCancellable {
                        repo.fetchCivitaiLoraById(
                            modelId = if (useModelId) numericId else 0L,
                            preferredVersionId = if (useModelId) null else numericId,
                        )
                    }.getOrNull()
                    if (resolved != null && !LoraVersionResolver.isPlaceholderName(resolved.name)) {
                        changed = true
                        val matchedVer = if (!useModelId) {
                            resolved.versions.firstOrNull { it.id == numericId }
                        } else {
                            null
                        }
                        spec.copy(
                            displayName = resolved.name,
                            versionName = spec.versionName ?: matchedVer?.name ?: resolved.versionName,
                            modelId = spec.modelId ?: resolved.modelId.takeIf { it > 0L },
                            modelVersionId = spec.modelVersionId ?: if (!useModelId) numericId else null,
                        )
                    } else {
                        spec
                    }
                }
            }.map { it.await() }
        }
        if (!changed) return meta
        val updatedLoras = enrichedSpecs.map { spec ->
            val w = NumberFormatters.formatTrimmed(spec.strengthModel, decimals = 2)
            val label = spec.displayName?.takeIf { it.isNotBlank() } ?: spec.name
            "$label ($w)"
        }
        return meta.copy(loraSpecs = enrichedSpecs, loras = updatedLoras)
    }

    suspend fun hydrateLoraDetails(lora: AttachedLora): AttachedLora {
        if (lora.modelVersionId <= 0L && lora.modelId <= 0L) return lora
        if (lora.versions.size > 1 && lora.modelId > 0L && !LoraVersionResolver.isPlaceholderName(lora.name) && lora.previewsForSelectedVersion().isNotEmpty()) {
            return lora
        }
        val fetched = repo.fetchCivitaiLoraById(
            modelId = lora.modelId,
            preferredVersionId = if (lora.useModelId) null else lora.modelVersionId.takeIf { it > 0L },
        ) ?: return lora
        val activeVersion = if (!lora.useModelId && lora.modelVersionId > 0L) {
            fetched.versions.firstOrNull { it.id == lora.modelVersionId } ?: fetched.selectedVersion
        } else {
            null
        }
        val resolvedName = if (LoraVersionResolver.isPlaceholderName(lora.name)) {
            fetched.name.ifBlank { lora.name }
        } else {
            lora.name
        }
        val resolvedModelId = if (lora.modelId > 0L) lora.modelId else fetched.modelId
        val resolvedVersionId = if (lora.useModelId) {
            0L
        } else {
            lora.modelVersionId.takeIf { it > 0L } ?: fetched.modelVersionId
        }
        val resolvedVersionName = LoraVersionResolver.resolveVersionName(
            useModelId = lora.useModelId,
            versionId = resolvedVersionId,
            matchedVersionName = activeVersion?.name,
            existingVersionName = lora.versionName,
            fallbackVersionName = null,
            defaultLabel = fetched.versionName,
        )
        return lora.copy(
            modelId = resolvedModelId,
            name = resolvedName,
            modelVersionId = resolvedVersionId,
            versionName = resolvedVersionName,
            baseModel = activeVersion?.baseModel ?: lora.baseModel.ifBlank { fetched.baseModel },
            trainedWords = lora.trainedWords.ifEmpty { activeVersion?.trainedWords ?: fetched.trainedWords },
            versions = fetched.versions.ifEmpty { lora.versions },
            previews = activeVersion?.previews?.ifEmpty { fetched.previews } ?: lora.previews,
            description = lora.description.ifBlank { fetched.description },
            isNsfw = lora.isNsfw || fetched.isNsfw,
        )
    }

    suspend fun hydrateTiDetails(ti: AttachedTi): AttachedTi {
        if (ti.modelId <= 0L && ti.modelVersionId <= 0L) return ti
        if (ti.versions.size > 1 &&
            ti.description.isNotBlank() &&
            ti.previews.isNotEmpty() &&
            !LoraVersionResolver.isPlaceholderName(ti.name)
        ) {
            return ti
        }
        val fetched = repo.fetchCivitaiTiById(
            modelId = ti.modelId,
            preferredVersionId = ti.modelVersionId.takeIf { it > 0L },
        ) ?: return ti
        val activeVersion = ti.modelVersionId.takeIf { it > 0L }?.let { vid ->
            fetched.versions.firstOrNull { it.id == vid }
        } ?: fetched.selectedVersion
        val resolvedName = if (LoraVersionResolver.isPlaceholderName(ti.name)) {
            fetched.name.ifBlank { ti.name }
        } else {
            ti.name
        }
        return ti.copy(
            modelId = if (ti.modelId > 0L) ti.modelId else fetched.modelId,
            modelVersionId = ti.modelVersionId.takeIf { it > 0L } ?: fetched.modelVersionId,
            name = resolvedName,
            versionLabel = ti.versionLabel.ifBlank { activeVersion?.name ?: fetched.versionLabel },
            baseModel = activeVersion?.baseModel ?: ti.baseModel.ifBlank { fetched.baseModel },
            description = ti.description.ifBlank { fetched.description },
            versions = fetched.versions.ifEmpty { ti.versions },
            previews = ti.previews.ifEmpty { activeVersion?.previews?.ifEmpty { fetched.previews } ?: fetched.previews },
            isNsfw = ti.isNsfw || fetched.isNsfw,
        )
    }

    suspend fun resolveCivitaiPreviewMetadata(
        preview: CivitaiPreview,
        modelVersionId: Long,
    ): CivitaiPreview = when (val result = resolveCivitaiPreviewMetadataResult(preview, modelVersionId)) {
        is CivitaiMetadataFetchResult.Found -> result.preview
        CivitaiMetadataFetchResult.NotAvailable -> preview.copy(metaUnavailable = true)
        is CivitaiMetadataFetchResult.Error -> preview
    }

    suspend fun resolveCivitaiPreviewMetadataResult(
        preview: CivitaiPreview,
        modelVersionId: Long,
    ): CivitaiMetadataFetchResult {
        if (preview.metadata != null) return CivitaiMetadataFetchResult.Found(preview)
        if (preview.metaUnavailable) return CivitaiMetadataFetchResult.NotAvailable
        val fetchResult = repo.fetchCivitaiImageMetadataResult(
            imageId = preview.imageId,
            modelVersionId = modelVersionId,
            imageUrl = preview.url,
        )
        val resolved = when (fetchResult) {
            is CivitaiMetadataFetchResult.Found -> {
                val fetched = fetchResult.preview
                preview.copy(
                    imageId = fetched.imageId ?: preview.imageId,
                    width = fetched.width ?: preview.width,
                    height = fetched.height ?: preview.height,
                    metadata = fetched.metadata,
                    metaUnavailable = fetched.metadata == null,
                )
            }
            CivitaiMetadataFetchResult.NotAvailable -> preview.copy(metaUnavailable = true)
            is CivitaiMetadataFetchResult.Error -> return fetchResult
        }
        _studio.update { st ->
            st.copy(
                civitaiResultsLoras = st.civitaiResultsLoras.map { AssetPreviewUpdater.updateLora(it, preview, resolved) },
                loras = st.loras.map { AssetPreviewUpdater.updateLora(it, preview, resolved) },
                civitaiResultsTis = st.civitaiResultsTis.map { AssetPreviewUpdater.updateTi(it, preview, resolved) },
                tis = st.tis.map { AssetPreviewUpdater.updateTi(it, preview, resolved) },
            )
        }
        return if (resolved.metadata != null) {
            CivitaiMetadataFetchResult.Found(resolved)
        } else {
            CivitaiMetadataFetchResult.NotAvailable
        }
    }

    fun buildCurrentStudioSpec(st: StudioUiState = _studio.value): StudioSubmissionSpec {
        val sizeRes = st.resolveSize()
        val s = settings.value
        return StudioSubmissionSpec(
            prompt = st.prompt,
            negativePrompt = st.negativePrompt,
            selectedModels = st.selectedModels,
            dispatchMode = st.dispatchMode,
            activeStyle = st.activeStyle,
            activeStyles = st.activeStyles,
            seed = st.seed,
            steps = st.steps,
            cfg = st.cfg,
            clipSkip = st.clipSkip,
            width = sizeRes.width,
            height = sizeRes.height,
            sampler = st.sampler,
            scheduler = st.scheduler,
            nsfw = st.nsfw,
            censorNsfw = st.censorNsfw,
            imageCount = st.imageCount,
            loras = st.loras,
            tis = st.tis,
            hiresFix = st.hiresFix,
            transparent = st.transparent,
            faceFixer = st.faceFixer,
            faceFixerStrength = st.faceFixerStrength,
            upscaler = st.upscaler,
            stripBackground = st.stripBackground,
            trustedWorkers = st.trustedWorkers,
            slowWorkers = st.slowWorkers,
            extraSlowWorkers = st.extraSlowWorkers,
            allowDowngrade = st.allowDowngrade,
            replacementFilter = st.replacementFilter,
            sizeLockEnabled = st.sizeLockEnabled,
            hasManualWidthOverride = st.hasManualWidthOverride,
            hasManualHeightOverride = st.hasManualHeightOverride,
            hasManualSizeOverride = st.hasManualSizeOverride,
            availableModels = st.models,
            modelSelectionDispatchMode = s.modelSelectionDispatchMode,
            hasManualGenerationOverrides = st.hasManualGenerationOverrides,
            modelPresets = s.modelPresets,
            categoryPresets = s.categoryPresets,
            legacyModelDefaults = st.legacyModelDefaults,
            lastAppPickedModel = st.lastAppPickedModel,
        )
    }

    fun copyCurrentRequestAsCurl() {
        val st = _studio.value
        val chunks = StyleContractEngine.buildSubmissionChunks(buildCurrentStudioSpec(st))
        val firstPayload = chunks.firstOrNull()?.payload ?: return
        val s = settings.value
        val curl = StyleContractEngine.buildCurlCommand(s.apiBaseUrl, s.hordeApiKey, firstPayload, redactedKeys = setOf(net.hordeslop.studio.BuildConfig.EMBEDDED_SHARED_API_KEY))
        repo.storageManager.copyText("curl command", curl)
        showToast("Copied curl command")
    }

    fun copyJsonRequestAsCurl(requestJsonString: String) {
        val parsed = HordeJson.parseObjectOrNull(requestJsonString)
        if (parsed == null || !LiveGenerationParser.hasMeaningfulRequestJson(parsed)) {
            showToast("Request JSON unavailable")
            return
        }
        val s = settings.value
        val curl = StyleContractEngine.buildCurlCommand(s.apiBaseUrl, s.hordeApiKey, parsed, redactedKeys = setOf(net.hordeslop.studio.BuildConfig.EMBEDDED_SHARED_API_KEY))
        repo.storageManager.copyText("curl command", curl)
        showToast("Copied curl command")
    }

    fun prepareRawSubmissionPayloads(): List<String> {
        val st = _studio.value
        return StyleContractEngine.buildSubmissionChunks(buildCurrentStudioSpec(st))
            .map { it.payloadJsonString }
    }

    fun submitRawGenerationPayloads(rawJsons: List<String>) {
        val st = _studio.value
        val spec = buildCurrentStudioSpec(st)
        viewModelScope.launch {
            runCatchingCancellable {
                repo.submitRawGenerationPayloads(spec, rawJsons)
            }.onSuccess { jobs ->
                if (spec.modelSelectionDispatchMode == ModelSelectionDispatchMode.APP_CHOSEN) {
                    val lastPicked = jobs.lastOrNull()?.modelsJoined
                        ?.split(",")
                        ?.map { it.trim() }
                        ?.lastOrNull { it.isNotBlank() }
                    if (!lastPicked.isNullOrBlank()) {
                        _studio.update { it.copy(lastAppPickedModel = lastPicked) }
                    }
                }
                HordeJobService.startPolling(app)
                showToast("Queued ${jobs.size} request(s)")
            }.onFailure { err ->
                showToast("Request failed: ${err.message ?: "Invalid JSON or network error"}")
            }
        }
    }

    fun submitGenerate() {
        val st = _studio.value
        if (st.prompt.isBlank()) {
            showToast("Enter a prompt first")
            return
        }
        val spec = buildCurrentStudioSpec(st)
        viewModelScope.launch {
            runCatchingCancellable {
                repo.submitGeneration(spec)
            }.onSuccess { jobs ->
                if (spec.modelSelectionDispatchMode == ModelSelectionDispatchMode.APP_CHOSEN) {
                    val lastPicked = jobs.lastOrNull()?.modelsJoined
                        ?.split(",")
                        ?.map { it.trim() }
                        ?.lastOrNull { it.isNotBlank() }
                    if (!lastPicked.isNullOrBlank()) {
                        _studio.update { it.copy(lastAppPickedModel = lastPicked) }
                    }
                }
                HordeJobService.startPolling(app)
                showToast("Queued ${jobs.size} request(s)")
            }.onFailure { err ->
                showToast("Request failed: ${err.message ?: "Network error"}")
            }
        }
    }

    fun rerollImage(image: SavedImage) {
        viewModelScope.launch {
            runCatchingCancellable { repo.enqueueReroll(image) }
                .onSuccess {
                    HordeJobService.startPolling(app)
                    showToast("Queued reroll")
                }
                .onFailure { showToast("Reroll failed: ${it.message}") }
        }
    }

    fun resubmitJob(job: HordeJob, keepSameSeed: Boolean) {
        viewModelScope.launch {
            runCatchingCancellable { repo.resubmitJob(job, keepSameSeed) }
                .onSuccess {
                    HordeJobService.startPolling(app)
                    showToast(
                        if (keepSameSeed) {
                            "Queued resubmission (same seed)"
                        } else {
                            "Queued resubmission (new seed)"
                        },
                    )
                }
                .onFailure { err ->
                    showToast("Resubmit failed: ${err.message ?: "Unable to queue request"}")
                }
        }
    }

    fun resubmitJobWithNsfwToggled(job: HordeJob, keepSameSeed: Boolean) {
        val (toggledNsfw, toggledCensor) = CensorshipRecoveryPolicy.targetToggledNsfw(job)
        viewModelScope.launch {
            runCatchingCancellable {
                repo.resubmitJob(
                    job = job,
                    keepSameSeed = keepSameSeed,
                    overrideNsfw = toggledNsfw,
                    overrideCensorNsfw = toggledCensor,
                )
            }.onSuccess {
                HordeJobService.startPolling(app)
                showToast(
                    if (keepSameSeed) {
                        "Queued resubmission with NSFW toggled (same seed)"
                    } else {
                        "Queued resubmission with NSFW toggled (new seed)"
                    },
                )
            }.onFailure { err ->
                showToast("Resubmit failed: ${err.message ?: "Unable to queue request"}")
            }
        }
    }

    fun rerunJobWithClipSkip2(job: HordeJob) {
        val hasSeed = CensorshipRecoveryPolicy.hasSeed(job)
        viewModelScope.launch {
            runCatchingCancellable {
                repo.resubmitJob(
                    job = job,
                    keepSameSeed = hasSeed,
                    overrideClipSkip = 2,
                )
            }.onSuccess {
                HordeJobService.startPolling(app)
                showToast("Queued rerun with Clip Skip 2")
            }.onFailure { err ->
                showToast("Rerun failed: ${err.message ?: "Unable to queue request"}")
            }
        }
    }

    fun toggleQueuePause() {
        val nextPaused = !_studio.value.queuePaused
        _studio.update { it.copy(queuePaused = nextPaused) }
        if (nextPaused) {
            HordeJobService.sendPause(app)
        } else {
            HordeJobService.sendResume(app)
        }
    }

    fun cancelJob(jobId: String) {
        HordeJobService.cancelJob(app, jobId)
        showToast("Stopping request & saving finished images")
    }

    fun dismissJob(jobId: String) {
        viewModelScope.launch { repo.dismissJob(jobId) }
    }

    fun dismissJobFromStudio(jobId: String) {
        viewModelScope.launch { repo.dismissJobFromStudio(jobId) }
    }

    fun clearCompletedJobs() {
        viewModelScope.launch { repo.clearCompletedJobs() }
    }

    fun refreshQueueTracking() {
        viewModelScope.launch {
            runCatchingCancellable {
                repo.syncDismissedJobs()
                val hasVisiblePending = repo.getTrackedJobsForPolling().any {
                    !it.dismissed && net.hordeslop.studio.domain.JobStatus.fromStorage(it.status).isRunnable
                }
                if (hasVisiblePending) {
                    HordeJobService.startPolling(app)
                }
            }
        }
    }

    fun openRequestInGallery(requestId: String) {
        app.container.pendingGallerySearchQuery.value = requestId
    }

    fun clearPendingGallerySearchQuery() {
        app.container.pendingGallerySearchQuery.value = null
    }

    fun toggleHistoryFavorite(id: String, current: Boolean) {
        viewModelScope.launch { repo.toggleHistoryFavorite(id, !current) }
    }

    fun toggleImageFavorite(id: String, current: Boolean) {
        viewModelScope.launch { repo.toggleImageFavorite(id, !current) }
    }

    fun setSavedImageNsfwOverride(id: String, override: Boolean?) {
        viewModelScope.launch {
            repo.setSavedImageNsfwOverride(id, override)
            showToast(if (override == true) "Marked as NSFW" else "Marked as SFW")
        }
    }

    fun deleteImage(image: SavedImage, deleteFile: Boolean): Job =
        viewModelScope.launch {
            repo.deleteSavedImage(image, deleteFile)
            showToast(if (deleteFile) "Deleted image and file" else "Removed from gallery")
        }

    fun copyText(label: String, text: String) {
        repo.storageManager.copyText(label, text)
        showToast("Copied $label")
    }

    fun copyImage(uriString: String) {
        viewModelScope.launch {
            when (val res = repo.storageManager.copyImageToClipboard(uriString)) {
                is CopyImageResult.Success -> showToast("Copied image to clipboard")
                is CopyImageResult.Failure -> showToast(res.message)
            }
        }
    }

    suspend fun hasEmbeddedMetadata(uriString: String): Boolean =
        repo.storageManager.hasEmbeddedMetadata(uriString)

    suspend fun buildShareIntent(uriString: String): Intent? = repo.storageManager.createShareIntent(uriString)
    suspend fun buildShareIntent(image: SavedImage, action: ShareMetadataAction): Intent? =
        repo.storageManager.createShareIntent(image, action)
    suspend fun buildOpenInIntent(uriString: String): Intent? = repo.storageManager.createOpenInIntent(uriString)
    suspend fun prepareOpenInExternalApp(uriString: String): OpenInAppResult =
        repo.storageManager.prepareOpenInExternalApp(uriString)

    fun encodeParameterShareUrl(
        image: SavedImage,
        format: ShareParameterFormat,
    ): ParameterShareEncodeResult = GenerationShareEncoder.encode(image, format)

    fun encodeParameterShareUrl(
        job: HordeJob,
        format: ShareParameterFormat,
    ): ParameterShareEncodeResult = GenerationShareEncoder.encode(job, format)

    fun buildShareParametersIntent(url: String): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
        }
        return Intent.createChooser(sendIntent, "Share generation parameters")
    }

    fun reportShareFeedback(message: String) {
        showToast(message)
    }

    fun setImageAsWallpaper(uriString: String, whichFlags: Int) {
        viewModelScope.launch {
            val ok = repo.storageManager.setAsWallpaper(uriString, whichFlags)
            showToast(if (ok) "Wallpaper updated" else "Failed to set wallpaper")
        }
    }

    // Settings mutations
    fun saveHordeApiKey(key: String) {
        viewModelScope.launch {
            runCatchingCancellable { app.container.saveHordeApiKey(key) }
                .onSuccess {
                    refreshUserStats()
                    refreshCatalogs(force = true)
                }
                .onFailure { err ->
                    showToast("Failed to save API key: ${err.message ?: "Storage error"}")
                }
        }
    }

    fun saveCivitaiApiKey(key: String) {
        viewModelScope.launch {
            runCatchingCancellable { app.container.saveCivitaiApiKey(key) }
                .onFailure { err ->
                    showToast("Failed to save Civitai key: ${err.message ?: "Storage error"}")
                }
        }
    }

    fun saveApiBaseUrl(url: String) {
        viewModelScope.launch {
            runCatchingCancellable { app.container.saveApiBaseUrl(url) }
                .onSuccess {
                    refreshCatalogs(force = true)
                }
                .onFailure { err ->
                    showToast("Failed to save API URL: ${err.message ?: "Storage error"}")
                }
        }
    }

    fun setNavLayout(mode: NavLayoutMode) {
        viewModelScope.launch { repo.settingsStore.setNavLayout(mode) }
    }

    fun setNavDestinations(destinations: List<ActivityDestination>) {
        viewModelScope.launch { repo.settingsStore.setNavDestinations(destinations) }
    }

    fun setNavItemStyle(style: NavItemStyle) {
        viewModelScope.launch { repo.settingsStore.setNavItemStyle(style) }
    }

    fun setPromptExpandMode(mode: PromptExpandMode) {
        viewModelScope.launch { repo.settingsStore.setPromptExpandMode(mode) }
    }

    fun markPromptExpandTipShown() {
        viewModelScope.launch { repo.settingsStore.setPromptExpandTipShown(true) }
    }

    fun setGenerateButtonPlacement(placement: GenerateButtonPlacement) {
        viewModelScope.launch { repo.settingsStore.setGenerateButtonPlacement(placement) }
    }

    fun setShowModelPreviews(enabled: Boolean) {
        viewModelScope.launch { repo.settingsStore.setShowModelPreviews(enabled) }
    }

    fun setPinNonSdModels(enabled: Boolean) {
        viewModelScope.launch { repo.settingsStore.setPinNonSdModels(enabled) }
    }

    fun setSkipGalleryModalToFullscreen(enabled: Boolean) {
        viewModelScope.launch { repo.settingsStore.setSkipGalleryModalToFullscreen(enabled) }
    }

    fun setAutoClearCompletedQueue(enabled: Boolean) {
        viewModelScope.launch { repo.settingsStore.setAutoClearCompletedQueue(enabled) }
    }

    fun setSingleActivityDestination(destination: ActivityDestination) {
        app.container.pushSingleActivityDestination(destination)
    }

    fun popSingleActivityDestination(): ActivityDestination? {
        return app.container.popSingleActivityDestination()
    }

    fun setUseSeparateActivities(enabled: Boolean) {
        app.container.setUseSeparateActivities(enabled)
        if (!enabled) {
            app.container.pushSingleActivityDestination(ActivityDestination.SETTINGS)
        }
    }

    fun setShowRawRequestReview(enabled: Boolean) {
        viewModelScope.launch { repo.settingsStore.setShowRawRequestReview(enabled) }
    }

    fun setShowGalleryPromptOverlay(enabled: Boolean) {
        viewModelScope.launch { repo.settingsStore.setShowGalleryPromptOverlay(enabled) }
    }

    fun setGalleryColumns(columns: Int) {
        viewModelScope.launch { repo.settingsStore.setGalleryColumns(columns) }
    }

    fun setListDisplayMode(mode: ListDisplayMode) {
        viewModelScope.launch { repo.settingsStore.setListDisplayMode(mode) }
    }

    fun setModelSelectionDispatchMode(mode: ModelSelectionDispatchMode) {
        viewModelScope.launch { repo.settingsStore.setModelSelectionDispatchMode(mode) }
    }

    fun setGalleryPagedMode(enabled: Boolean) {
        viewModelScope.launch { repo.settingsStore.setGalleryPagedMode(enabled) }
    }

    fun setWorkersPagedMode(enabled: Boolean) {
        viewModelScope.launch { repo.settingsStore.setWorkersPagedMode(enabled) }
        _studio.update { state ->
            if (state.workersScope != WorkerDirectoryScope.ALL_WORKERS ||
                state.workersUserLookupResult != null ||
                state.workersPager.cachedPages.isEmpty()
            ) {
                return@update state
            }
            if (enabled) {
                val targetIdx = if (state.workersPager.cachedPages.containsKey(state.workersPager.currentPageIndex)) {
                    state.workersPager.currentPageIndex
                } else {
                    0
                }
                val page = state.workersPager.cachedPages[targetIdx] ?: return@update state
                val refreshedSelected = state.selectedInspectionWorker?.let { sel ->
                    page.workers.firstOrNull { it.id == sel.id } ?: sel
                }
                state.copy(
                    workersDirectoryList = page.workers,
                    workersNextCursor = page.nextCursor,
                    workersTotalCount = if (page.total > 0) page.total else state.workersTotalCount,
                    workersPager = state.workersPager.copy(currentPageIndex = targetIdx),
                    selectedInspectionWorker = refreshedSelected,
                )
            } else {
                val combined = state.workersPager.contiguousLoadedWorkers()
                if (combined.isEmpty()) return@update state
                val nextCursor = state.workersPager.lastContiguousNextCursor()
                val refreshedSelected = state.selectedInspectionWorker?.let { sel ->
                    combined.firstOrNull { it.id == sel.id } ?: sel
                }
                state.copy(
                    workersDirectoryList = combined,
                    workersNextCursor = nextCursor,
                    selectedInspectionWorker = refreshedSelected,
                )
            }
        }
    }

    fun setGalleryNsfwDisplayMode(mode: GalleryNsfwDisplayMode) {
        app.container.updateGalleryFilter { it.withNsfwDisplayMode(null) }
        viewModelScope.launch { repo.settingsStore.setGalleryNsfwDisplayMode(mode) }
    }

    fun setLockStyleSize(enabled: Boolean) {
        app.container.setLockStyleSize(enabled)
        _studio.update { state ->
            state.withResolvedStyleSize(sizeLockEnabled = enabled)
        }
    }

    fun setGlobalRateLimitSeconds(seconds: Int) {
        app.container.setGlobalRateLimitSeconds(seconds)
    }

    fun setMaxConcurrentRequests(maxRequests: Int) {
        app.container.setMaxConcurrentRequests(maxRequests)
    }

    fun setBackgroundCollectorAutoMode(mode: BackgroundCollectorAutoMode) {
        viewModelScope.launch { repo.settingsStore.setBackgroundCollectorAutoMode(mode) }
    }

    fun setBackgroundCollectorEnabled(enabled: Boolean) {
        if (enabled) {
            val started = OutsideCollectorService.start(app, requireForeground = true)
            app.container.setBackgroundCollectorEnabled(started)
            if (started) {
                showToast("Background collector enabled (polling every 30s)")
            } else {
                showToast("Failed to start background collector; check background and notification permissions")
            }
        } else {
            app.container.setBackgroundCollectorEnabled(false)
            OutsideCollectorService.stop(app)
            showToast("Background collector stopped")
        }
    }

    fun saveStylesRepoUrls(urls: List<String>) {
        viewModelScope.launch {
            runCatchingCancellable { app.container.saveStylesRepoUrls(urls) }
                .onSuccess { refreshCatalogs(force = true) }
        }
    }

    fun saveStylesRepository(name: String, url: String, originalUrl: String?) {
        val oldNormalized = originalUrl
            ?.let { net.hordeslop.studio.data.remote.ModelReferenceRepository.normalizeStylesRepoUrl(it) }
            .orEmpty()
        val newNormalized = net.hordeslop.studio.data.remote.ModelReferenceRepository.normalizeStylesRepoUrl(url)
        if (newNormalized.isBlank()) return
        viewModelScope.launch {
            runCatchingCancellable { app.container.saveStylesRepository(name, url, originalUrl) }
                .onSuccess {
                    if (!newNormalized.equals(oldNormalized, ignoreCase = true)) refreshCatalogs(force = true)
                }
        }
    }

    fun resetStylesRepoUrls() {
        viewModelScope.launch {
            runCatchingCancellable { app.container.resetStylesRepoUrls() }
                .onSuccess { refreshCatalogs(force = true) }
        }
    }

    fun resetSettingsToDefaults(
        includeLauncherIcon: Boolean = false,
        includeStorage: Boolean = false,
    ) {
        viewModelScope.launch {
            runCatchingCancellable {
                app.container.resetSettingsToDefaults(
                    includeLauncherIcon = includeLauncherIcon,
                    includeStorage = includeStorage,
                )
            }.onSuccess {
                refreshCatalogs(force = true)
                showToast("Settings reset to defaults")
            }.onFailure {
                showToast("Unable to reset settings")
            }
        }
    }

    fun clearStylesCache(onResult: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            val success = runCatchingCancellable { repo.clearStylesCache() }.getOrDefault(false)
            if (success) {
                showToast("Styles cache cleared")
            } else {
                showToast("Unable to clear styles cache")
            }
            onResult?.invoke(success)
        }
    }

    fun setLauncherIcon(icon: LauncherIconChoice) {
        viewModelScope.launch {
            repo.settingsStore.setLauncherIcon(icon)
            LauncherIconManager.applyLauncherIcon(app, icon)
        }
    }

    fun setStorageDownloads() {
        viewModelScope.launch {
            repo.settingsStore.setStorageDownloads()
            repo.syncNoMediaFiles()
        }
    }

    fun setStorageSafTree(uriString: String, label: String) {
        viewModelScope.launch {
            repo.settingsStore.setStorageSafTree(uriString, label)
            repo.syncNoMediaFiles()
        }
    }

    fun setKeepImagesInInternalStorage(enabled: Boolean) {
        viewModelScope.launch {
            repo.settingsStore.setKeepImagesInInternalStorage(enabled)
            repo.syncNoMediaFiles()
        }
    }

    fun setAppStorageLocation(volumePath: String?, volumeLabel: String?) {
        viewModelScope.launch {
            repo.settingsStore.setAppStorageLocation(volumePath, volumeLabel)
            repo.syncNoMediaFiles()
        }
    }

    fun setPreventMediaIndexing(enabled: Boolean) {
        viewModelScope.launch {
            repo.settingsStore.setPreventMediaIndexing(enabled)
            repo.syncNoMediaFiles()
        }
    }

    fun setEmbedMetadataOnSave(enabled: Boolean) {
        viewModelScope.launch {
            repo.settingsStore.setEmbedMetadataOnSave(enabled)
        }
    }

    fun setShareMetadataPreference(preference: ShareMetadataPreference) {
        viewModelScope.launch {
            repo.settingsStore.setShareMetadataPreference(preference)
        }
    }

    fun setGalleryDeleteImagePreference(preference: GalleryDeleteImagePreference) {
        viewModelScope.launch {
            repo.settingsStore.setGalleryDeleteImagePreference(preference)
        }
    }

    fun setConfirmDeleteGalleryError(enabled: Boolean) {
        viewModelScope.launch {
            repo.settingsStore.setConfirmDeleteGalleryError(enabled)
        }
    }

    fun setCivitaiLinkPreference(preference: CivitaiLinkOpenPreference) {
        viewModelScope.launch {
            repo.settingsStore.setCivitaiLinkPreference(preference)
        }
    }

    fun moveImageToExternalStorage(image: SavedImage) {
        viewModelScope.launch {
            val dest = runCatchingCancellable { repo.moveImageToExternalStorage(image) }.getOrNull()
            showToast(if (dest != null) "Moved to $dest" else "Failed to move image")
        }
    }

    fun moveAllInternalImagesToExternal() {
        viewModelScope.launch {
            val result = runCatchingCancellable { repo.moveAllInternalImagesToExternalStorageReport() }
                .getOrNull()
            val message = when {
                result == null -> "Failed to move images to external storage"
                result.movedCount > 0 && result.failedCount > 0 ->
                    "Moved ${result.movedCount} image(s); ${result.failedCount} failed"
                result.movedCount > 0 -> "Moved ${result.movedCount} image(s) to external storage"
                result.failedCount > 0 -> "Failed to move ${result.failedCount} image(s) to external storage"
                else -> "No internal images to move"
            }
            showToast(message)
        }
    }

    fun updateCollapsibleSections(
        transform: (CollapsibleSectionsState) -> CollapsibleSectionsState,
    ) {
        app.container.updateCollapsibleSections(transform)
    }

    fun toggleSettingsSection(key: SettingsSectionKey) {
        updateCollapsibleSections { it.toggleSettingsSection(key) }
    }

    fun setPersistCollapsedSections(enabled: Boolean) {
        app.container.setPersistCollapsedSections(enabled)
    }

    fun setAdvancedCollapsed(collapsed: Boolean) {
        updateCollapsibleSections { it.copy(studioAdvancedCollapsed = collapsed) }
    }

    fun updateStylesPickerFilter(
        transform: (StylesPickerFilterState) -> StylesPickerFilterState,
    ) {
        app.container.updateStylesPickerFilter(transform)
    }

    fun updateModelsPickerFilter(
        transform: (ModelsPickerFilterState) -> ModelsPickerFilterState,
    ) {
        app.container.updateModelsPickerFilter(transform)
    }

    fun updateGalleryFilter(
        transform: (GalleryFilterPreferences) -> GalleryFilterPreferences,
    ) {
        app.container.updateGalleryFilter(transform)
    }

    fun filterGalleryByModel(modelName: String) {
        val clean = modelName.trim()
        if (clean.isEmpty()) return
        app.container.updateGalleryFilter { it.withModelIdentityFilter(clean) }
    }

    fun filterGalleryByStyle(style: HordeStyle) {
        if (style.id.isBlank()) return
        app.container.updateGalleryFilter { it.withStyleIdentityFilter(style) }
    }

    fun clearGalleryIdentityFilter() {
        app.container.updateGalleryFilter { it.clearIdentityFilter() }
    }

    fun setAiNoticeDismissed(dismissed: Boolean) {
        viewModelScope.launch { repo.settingsStore.setAiNoticeDismissed(dismissed) }
    }

    fun exportDatabase(uri: Uri, includeApiKeys: Boolean = false) {
        viewModelScope.launch {
            runCatchingCancellable { repo.exportDatabaseToUri(uri, includeApiKeys) }
                .onSuccess { counts ->
                    val favNote = if (counts.assetFavoritesCount > 0) ", ${counts.assetFavoritesCount} favorites" else ""
                    val keysNote = if (counts.apiKeysIncluded) " (including API keys)" else ""
                    showToast(
                        "Exported ${counts.promptHistoryCount} prompts, ${counts.savedImagesCount} images, ${counts.modelDefaultsCount} model defaults$favNote$keysNote",
                    )
                }
                .onFailure { err ->
                    showToast("Export failed: ${err.message ?: "Unable to write file"}")
                }
        }
    }

    fun importDatabase(uri: Uri, replaceExisting: Boolean) {
        viewModelScope.launch {
            runCatchingCancellable { repo.importDatabaseFromUri(uri, replaceExisting) }
                .onSuccess { counts ->
                    if (counts.settingsApplied) {
                        app.container.syncSettingsFromStore()
                    }
                    refreshCatalogs(force = true)
                    refreshQueueTracking()
                    if (counts.apiKeysRestored) {
                        refreshUserStats()
                    }
                    val favNote = if (counts.assetFavoritesCount > 0) ", ${counts.assetFavoritesCount} favorites" else ""
                    val settingsNote = if (counts.settingsApplied) ", settings restored" else ""
                    val keysNote = if (counts.apiKeysRestored) ", API keys restored" else ""
                    val importSummary =
                        "Imported ${counts.promptHistoryCount} prompts, ${counts.savedImagesCount} images, ${counts.modelDefaultsCount} model defaults$favNote$settingsNote$keysNote"
                    showToast(importSummary)
                    if (counts.savedImagesCount > 0) {
                        startImageRelink(
                            folderUri = null,
                            folderLabel = null,
                            filenamePrefix = net.hordeslop.studio.domain.ImageFileConventions.SAVED_IMAGE_FILE_PREFIX,
                            importUntracked = false,
                            fromImport = true,
                            importSummaryPrefix = importSummary,
                        )
                    }
                }
                .onFailure { err ->
                    showToast("Import failed: ${err.message ?: "Invalid backup file"}")
                }
        }
    }

    fun startImageRelink(
        folderUri: Uri? = null,
        folderLabel: String? = null,
        filenamePrefix: String = net.hordeslop.studio.domain.ImageFileConventions.SAVED_IMAGE_FILE_PREFIX,
        importUntracked: Boolean = false,
        fromImport: Boolean = false,
        importSummaryPrefix: String? = null,
    ) {
        imageRelinkJob?.cancel()
        _imageRelinkState.value = ImageRelinkUiState(
            isScanning = true,
            progress = ImageRelinkProgress(),
            lastOutcome = null,
            permissionPromptMessage = null,
            lastTriggerWasImport = fromImport,
        )
        val options = ImageRelinkOptions(
            filenamePrefix = filenamePrefix,
            importUntrackedImages = importUntracked,
        )
        imageRelinkJob = viewModelScope.launch {
            try {
                val onProgress: (ImageRelinkProgress) -> Unit = { progress ->
                    _imageRelinkState.update { it.copy(progress = progress) }
                }
                val outcome = if (folderUri != null) {
                    val target = ScanTarget.SafTree(
                        treeUri = folderUri,
                        destinationLabel = folderLabel?.trim()?.takeIf { it.isNotEmpty() } ?: "Selected Folder",
                    )
                    repo.relinkMissingImages(
                        targets = listOf(target),
                        options = options,
                        onProgress = onProgress,
                    )
                } else {
                    repo.relinkDefaultStorage(
                        options = options,
                        onProgress = onProgress,
                    )
                }
                val summary = outcome.summary
                val permissionMessage = buildImageRelinkPermissionMessage(outcome)
                _imageRelinkState.value = ImageRelinkUiState(
                    isScanning = false,
                    progress = ImageRelinkProgress(
                        totalCandidates = summary.scannedCount,
                        scannedCount = summary.scannedCount,
                        relinkedCount = summary.relinkedCount,
                        importedCount = summary.importedCount,
                        skippedCount = summary.skippedCount,
                        errorCount = summary.errorCount,
                    ),
                    lastOutcome = outcome,
                    permissionPromptMessage = permissionMessage,
                    lastTriggerWasImport = fromImport,
                )
                if (summary.relinkedCount > 0 || summary.importedCount > 0) {
                    refreshCatalogs(force = true)
                }
                val msg = buildImageRelinkToastMessage(
                    outcome = outcome,
                    permissionMessage = permissionMessage,
                    fromImport = fromImport,
                    importSummaryPrefix = importSummaryPrefix,
                )
                if (msg != null) {
                    showToast(msg)
                }
            } catch (e: CancellationException) {
                _imageRelinkState.update { it.copy(isScanning = false) }
                if (!fromImport) {
                    showToast("Image scan cancelled")
                }
                throw e
            } catch (t: Throwable) {
                _imageRelinkState.update { it.copy(isScanning = false) }
                val failMsg = "Image relink failed: ${t.message ?: "Storage error"}"
                showToast(
                    if (fromImport && !importSummaryPrefix.isNullOrBlank()) {
                        "$importSummaryPrefix • $failMsg"
                    } else {
                        failMsg
                    },
                )
            }
        }
    }

    fun cancelImageRelink() {
        imageRelinkJob?.cancel()
        imageRelinkJob = null
        _imageRelinkState.update { it.copy(isScanning = false) }
    }

    fun completeOnboarding(keyInput: String) {
        viewModelScope.launch {
            runCatchingCancellable { app.container.completeOnboarding(keyInput) }
                .onSuccess { refreshUserStats() }
                .onFailure { err ->
                    showToast("Failed to save onboarding settings: ${err.message ?: "Storage error"}")
                }
        }
    }

    fun setNotificationPromptShown(shown: Boolean) {
        app.container.setNotificationPromptShown(shown)
    }

    fun refreshNews(force: Boolean = false) {
        viewModelScope.launch {
            runCatchingCancellable { app.container.newsRepository.refresh(force = force) }
        }
    }

    fun dismissNewsItem(itemId: String) {
        app.container.setDismissedNewsItemId(itemId)
    }

    fun setNewsNotificationsEnabled(enabled: Boolean) {
        app.container.setNewsNotificationsEnabled(enabled)
    }

    fun requestOpenNewsModal() {
        app.container.pendingOpenNewsModal.value = true
    }

    fun clearPendingOpenNewsModal() {
        app.container.pendingOpenNewsModal.value = false
    }

    fun saveLoraFavorite(lora: AttachedLora, customName: String? = null) {
        viewModelScope.launch {
            runCatchingCancellable { repo.saveLoraFavorite(lora, customName) }
                .onSuccess { showToast("Saved LoRA favorite '${it.name}'") }
                .onFailure { showToast(it.message ?: "Failed to save favorite") }
        }
    }

    fun saveTiFavorite(ti: AttachedTi, customName: String? = null, triggerText: String? = null) {
        viewModelScope.launch {
            runCatchingCancellable { repo.saveTiFavorite(ti, customName, triggerText) }
                .onSuccess { showToast("Saved embedding favorite '${it.name}'") }
                .onFailure { showToast(it.message ?: "Failed to save favorite") }
        }
    }

    fun toggleLoraFavorite(lora: AttachedLora) {
        viewModelScope.launch {
            val isFav = repo.isAssetFavorite(AssetFavoriteType.LORA, lora.modelId, lora.modelVersionId)
            if (isFav) {
                runCatchingCancellable {
                    repo.deleteAssetFavoriteByAsset(AssetFavoriteType.LORA, lora.modelId, lora.modelVersionId)
                }
                    .onSuccess { showToast("Removed '${lora.name}' from favorites") }
                    .onFailure { showToast("Failed to remove favorite") }
            } else {
                saveLoraFavorite(lora)
            }
        }
    }

    fun toggleTiFavorite(ti: AttachedTi) {
        viewModelScope.launch {
            val isFav = repo.isAssetFavorite(AssetFavoriteType.TEXTUAL_INVERSION, ti.modelId, ti.modelVersionId)
            if (isFav) {
                runCatchingCancellable {
                    repo.deleteAssetFavoriteByAsset(AssetFavoriteType.TEXTUAL_INVERSION, ti.modelId, ti.modelVersionId)
                }
                    .onSuccess { showToast("Removed '${ti.name}' from favorites") }
                    .onFailure { showToast("Failed to remove favorite") }
            } else {
                saveTiFavorite(ti)
            }
        }
    }

    fun updateAssetFavorite(favorite: AssetFavorite) {
        viewModelScope.launch {
            runCatchingCancellable { repo.updateAssetFavorite(favorite) }
                .onSuccess { showToast("Updated favorite '${favorite.name.trim()}'") }
                .onFailure { showToast(it.message ?: "Failed to update favorite") }
        }
    }

    fun moveAssetFavorite(id: String, delta: Int) {
        viewModelScope.launch {
            runCatchingCancellable { repo.moveAssetFavorite(id, delta) }
                .onFailure { showToast("Failed to reorder favorite") }
        }
    }

    fun removeAssetFavorite(id: String) {
        viewModelScope.launch {
            runCatchingCancellable { repo.deleteAssetFavorite(id) }
                .onSuccess { showToast("Removed favorite") }
                .onFailure { showToast("Failed to remove favorite") }
        }
    }

    fun applyAssetFavorite(favorite: AssetFavorite) {
        _studio.update { state -> applyFavoriteToState(state, favorite) }
    }

    companion object {
        private const val MAX_FAVORITE_PREVIEW_REQUESTS = 4
        private const val MAX_FAVORITE_PREVIEW_CACHE = 128

        private fun boundedFavoritePreviews(
            cache: Map<String, List<CivitaiPreview>>,
        ): Map<String, List<CivitaiPreview>> = if (cache.size <= MAX_FAVORITE_PREVIEW_CACHE) {
            cache
        } else {
            cache.entries.toList().takeLast(MAX_FAVORITE_PREVIEW_CACHE).associate { it.key to it.value }
        }

        internal fun withAutoSuggestedModelSize(
            previousState: StudioUiState,
            nextState: StudioUiState,
        ): StudioUiState {
            if (nextState.hasUserCustomizedSize ||
                nextState.hasManualSizeOverride ||
                nextState.hasManualWidthOverride ||
                nextState.hasManualHeightOverride ||
                nextState.aspectRatioLocked ||
                nextState.targetResolutionLocked
            ) {
                return nextState
            }
            val sizeRes = nextState.resolveSize()
            if (sizeRes.isLocked || sizeRes.isWidthLocked || sizeRes.isHeightLocked ||
                sizeRes.hasStyleWidth || sizeRes.hasStyleHeight
            ) {
                return nextState
            }
            val prevModel = previousState.primaryModel ?: return nextState
            val nextModel = nextState.primaryModel ?: return nextState
            if (nextModel.suggestedWidth <= 0 || nextModel.suggestedHeight <= 0) return nextState
            if (prevModel.suggestedWidth == nextModel.suggestedWidth &&
                prevModel.suggestedHeight == nextModel.suggestedHeight
            ) {
                return nextState
            }
            return nextState.copy(
                manualWidth = SizeMathEngine.snapTo64(nextModel.suggestedWidth),
                manualHeight = SizeMathEngine.snapTo64(nextModel.suggestedHeight),
            ).withResolvedStyleSize(previousState = previousState)
        }

        internal fun applyPseudoModelToState(state: StudioUiState, pseudo: PseudoModel): StudioUiState {
            val cleanedStyleIds = state.selectedStyleIds
                .filterNot { PseudoModels.isPseudoStyleId(it) }
                .ifEmpty { listOf("none") }
            val cleanedStyleId = if (PseudoModels.isPseudoStyleId(state.selectedStyleId)) {
                cleanedStyleIds.firstOrNull() ?: "none"
            } else {
                state.selectedStyleId
            }
            return when (pseudo) {
                PseudoModel.LET_HORDE_DECIDE -> {
                    state.copy(
                        multiModelEnabled = false,
                        selectedModels = listOf(pseudo.displayName),
                        selectedStyleId = cleanedStyleId,
                        selectedStyleIds = cleanedStyleIds,
                        hasManualGenerationOverrides = false,
                    ).withResolvedStyleSize(previousState = state).withRecomputedClipSkipLocation()
                }

                PseudoModel.RANDOM_MODEL,
                PseudoModel.SD_15,
                PseudoModel.SD_2X,
                PseudoModel.SDXL,
                PseudoModel.PONY,
                PseudoModel.ILLUSTRIOUS,
                PseudoModel.NOOBAI -> {
                    val defaults = PseudoModels.resolveGroupDefaults(pseudo)
                    val resolvedModels = PseudoModels.resolveGroupModels(pseudo, state.models)
                    val styleCleanedState = state.copy(
                        selectedStyleId = cleanedStyleId,
                        selectedStyleIds = cleanedStyleIds,
                    )
                    styleCleanedState.withModelDefaults(
                        steps = defaults.steps,
                        cfg = defaults.cfg,
                        clipSkip = defaults.clipSkip,
                        sampler = defaults.sampler,
                        scheduler = defaults.scheduler,
                        manualWidth = SizeMathEngine.snapTo64(defaults.width),
                        manualHeight = SizeMathEngine.snapTo64(defaults.height),
                        targetResolutionLocked = defaults.targetResolutionLocked,
                        lockedTargetMp = defaults.lockedTargetMp,
                        multiModelEnabled = true,
                        dispatchMode = MultiModelDispatchMode.COMBINED,
                        selectedModels = resolvedModels,
                        previousStateForSize = state,
                    )
                }
            }
        }

        fun applyFavoriteToState(state: StudioUiState, favorite: AssetFavorite): StudioUiState {
            val validation = AssetFavoritePolicy.validate(favorite)
            val validated = validation.getOrElse { err ->
                return state.copy(toastMessage = err.message ?: "Invalid favorite")
            }
            if (!AssetFavoritePolicy.isAvailableInCatalog(validated, state.civitaiResultsLoras, state.civitaiResultsTis)) {
                return state.copy(toastMessage = "Favorite '${validated.name}' is unavailable and was not applied")
            }
            return when (validated) {
                is AssetFavorite.Lora -> {
                    val existingIdx = state.loras.indexOfFirst { it.modelId == validated.modelId }
                    val nextLoras = if (existingIdx >= 0) {
                        state.loras.mapIndexed { idx, l ->
                            if (idx == existingIdx) {
                                l.copy(
                                    modelVersionId = validated.modelVersionId,
                                    versionName = validated.versionLabel.ifBlank { l.versionName },
                                    baseModel = validated.baseModel.ifBlank { l.baseModel },
                                    strengthModel = validated.strengthModel,
                                    strengthClip = validated.strengthClip,
                                )
                            } else l
                        }
                    } else {
                        if (state.loras.size >= HordeConstants.MAX_ATTACHED_LORAS) {
                            return state.copy(toastMessage = "Max ${HordeConstants.MAX_ATTACHED_LORAS} LoRAs")
                        }
                        val attachedLora = AttachedLora(
                            id = java.util.UUID.randomUUID().toString(),
                            modelId = validated.modelId,
                            name = validated.assetName.ifBlank { validated.name },
                            versionName = validated.versionLabel,
                            modelVersionId = validated.modelVersionId,
                            strengthModel = validated.strengthModel,
                            strengthClip = validated.strengthClip,
                            baseModel = validated.baseModel.ifBlank { "SDXL 1.0" },
                            isNsfw = validated.isNsfw,
                        )
                        state.loras + attachedLora
                    }
                    state.copy(loras = nextLoras, toastMessage = "Applied LoRA favorite '${validated.name}'")
                }
                is AssetFavorite.TextualInversion -> {
                    val existingIdx = state.tis.indexOfFirst { it.modelId == validated.modelId }
                    val nextTis = if (existingIdx >= 0) {
                        state.tis.mapIndexed { idx, t ->
                            if (idx == existingIdx) {
                                t.copy(
                                    modelVersionId = if (validated.modelVersionId > 0L) validated.modelVersionId else t.modelVersionId,
                                    versionLabel = validated.versionLabel.ifBlank { t.versionLabel },
                                    baseModel = validated.baseModel.ifBlank { t.baseModel },
                                    strength = validated.strength,
                                    isNsfw = validated.isNsfw,
                                )
                            } else t
                        }
                    } else {
                        if (state.tis.size >= HordeConstants.MAX_ATTACHED_TIS) {
                            return state.copy(toastMessage = "Max ${HordeConstants.MAX_ATTACHED_TIS} embeddings")
                        }
                        val attachedTi = AttachedTi(
                            id = java.util.UUID.randomUUID().toString(),
                            modelId = validated.modelId,
                            modelVersionId = validated.modelVersionId,
                            name = validated.assetName.ifBlank { validated.name },
                            versionLabel = validated.versionLabel,
                            strength = validated.strength,
                            injectTi = TiInjectMode.PROMPT,
                            baseModel = validated.baseModel.ifBlank { "SD 1.5" },
                            isNsfw = validated.isNsfw,
                        )
                        state.tis + attachedTi
                    }
                    val updatedPrompt = if (validated.triggerText.isNotBlank() && !state.prompt.contains(validated.triggerText)) {
                        TemplatePrompts.appendToken(state.prompt, validated.triggerText)
                    } else {
                        state.prompt
                    }
                    state.copy(
                        tis = nextTis,
                        prompt = updatedPrompt,
                        toastMessage = "Applied embedding favorite '${validated.name}'",
                    ).enforcingReplacementFilterLimit(previousFilterEnabled = state.replacementFilter)
                }
            }
        }
    }

    fun setKudosModalVisible(visible: Boolean, initialRecipient: String? = null) {
        _studio.update {
            it.copy(
                showKudosModal = visible,
                kudosTransferInitialRecipient = if (visible) initialRecipient else null,
                kudosTransferConfirmData = null,
                kudosTransferBusy = false,
            )
        }
    }

    fun openKudosTransferFor(recipient: String) {
        setKudosModalVisible(visible = true, initialRecipient = recipient)
    }

    fun setProfileModalVisible(visible: Boolean) {
        _studio.update { it.copy(showProfileModal = visible) }
        if (visible) refreshUserStats()
    }

    fun setUserLookupModalVisible(visible: Boolean) {
        _studio.update {
            it.copy(
                showUserLookupModal = visible,
                inspectedUserLookupError = if (!visible) null else it.inspectedUserLookupError,
            )
        }
    }

    fun setInspectedUserLookupQuery(query: String) {
        _studio.update { it.copy(inspectedUserLookupQuery = query, inspectedUserLookupError = null) }
    }

    fun clearInspectedUserProfile() {
        _studio.update {
            it.copy(
                inspectedUserLookupQuery = "",
                inspectedUserLookupError = null,
                inspectedUserProfile = null,
                inspectedUserLookupLoading = false,
            )
        }
    }

    fun lookupUserProfileByQuery(rawQuery: String) {
        val trimmed = rawQuery.trim()
        val parsedId = HordeManagementPolicy.parseUserIdLookupQuery(trimmed)
        if (parsedId == null || parsedId <= 0L) {
            _studio.update {
                it.copy(
                    inspectedUserLookupQuery = rawQuery,
                    inspectedUserLookupLoading = false,
                    inspectedUserLookupError = "Enter a valid numeric user ID or username#id",
                )
            }
            return
        }
        viewModelScope.launch {
            val viewerAuth = _studio.value.userStats.authMode
            val ownId = _studio.value.userStats.userId
            _studio.update {
                it.copy(
                    inspectedUserLookupQuery = trimmed,
                    inspectedUserLookupLoading = true,
                    inspectedUserLookupError = null,
                )
            }
            try {
                val profile = repo.lookupUserProfile(
                    userId = parsedId,
                    viewerAuthMode = viewerAuth,
                    ownUserId = ownId,
                )
                _studio.update {
                    it.copy(
                        inspectedUserProfile = profile,
                        inspectedUserLookupLoading = false,
                        inspectedUserLookupError = null,
                    )
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                _studio.update {
                    it.copy(
                        inspectedUserLookupLoading = false,
                        inspectedUserLookupError = t.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "Could not load user #$parsedId",
                    )
                }
            }
        }
    }

    fun openUserProfileByOwner(owner: String) {
        val trimmed = owner.trim()
        val parsedId = HordeManagementPolicy.parseUserIdLookupQuery(trimmed) ?: return
        val normalizedQuery = trimmed.ifBlank { parsedId.toString() }
        _studio.update {
            it.copy(
                showUserLookupModal = true,
                inspectedUserLookupQuery = normalizedQuery,
            )
        }
        lookupUserProfileByQuery(normalizedQuery)
    }

    fun openWorkersForUser(userId: Long, openModal: Boolean = true) {
        if (userId <= 0L) return
        _studio.update {
            it.copy(
                showUserLookupModal = false,
                showProfileModal = false,
                workerInspectionFromModal = false,
                selectedInspectionWorker = null,
            )
        }
        prepareWorkersBrowser(
            scope = WorkerDirectoryScope.ALL_WORKERS,
            typeFilter = WorkerTypeFilter.ALL,
            searchQuery = "#$userId",
            ownerIdFilter = userId,
            openModal = openModal,
            skipInitialFetch = true,
        )
        lookupWorkersByUserId(userId)
    }

    fun setWorkersModalVisible(
        visible: Boolean,
        scope: WorkerDirectoryScope? = null,
        typeFilter: WorkerTypeFilter? = null,
    ) {
        val current = _studio.value
        val requestedScope = scope ?: current.workersScope
        val effectiveScope = if (requestedScope == WorkerDirectoryScope.MY_WORKERS &&
            current.userStats.authMode != AuthMode.USER_KEY
        ) {
            WorkerDirectoryScope.ALL_WORKERS
        } else {
            requestedScope
        }
        val effectiveType = typeFilter ?: current.workersTypeFilter
        _studio.update {
            it.copy(
                showWorkersModal = visible,
                workersScope = effectiveScope,
                workersTypeFilter = effectiveType,
                workersUserLookupResult = if (effectiveScope == WorkerDirectoryScope.MY_WORKERS) null else it.workersUserLookupResult,
                selectedInspectionWorker = if (visible || it.workerInspectionFromModal) it.selectedInspectionWorker else null,
                workerInspectionFromModal = if (visible) false else it.workerInspectionFromModal,
            )
        }
        if (visible) {
            refreshActiveWorkers()
            if (_studio.value.teamsList.isEmpty()) {
                fetchTeams()
            }
        }
    }

    fun prepareWorkersBrowser(
        scope: WorkerDirectoryScope,
        typeFilter: WorkerTypeFilter = WorkerTypeFilter.ALL,
        statusFilter: WorkerFilterChip = WorkerFilterChip.ALL,
        searchQuery: String = "",
        modelFilter: String = "",
        teamIdFilter: String? = null,
        teamNameFilter: String? = null,
        ownerIdFilter: Long? = null,
        sortOption: WorkerSortOption = WorkerSortOption.UPTIME,
        openModal: Boolean? = null,
        skipInitialFetch: Boolean = false,
    ) {
        val effectiveScope = if (scope == WorkerDirectoryScope.MY_WORKERS &&
            _studio.value.userStats.authMode != AuthMode.USER_KEY
        ) {
            WorkerDirectoryScope.ALL_WORKERS
        } else {
            scope
        }
        val cleanModel = modelFilter.trim()
        val cleanTeamId = teamIdFilter?.trim()?.takeIf { it.isNotEmpty() }
        val cleanTeamName = if (cleanTeamId != null) teamNameFilter?.trim()?.takeIf { it.isNotEmpty() } else null
        val cleanOwnerId = ownerIdFilter?.takeIf { it >= 0L }
        _studio.update {
            it.copy(
                showWorkersModal = openModal ?: it.showWorkersModal,
                workersScope = effectiveScope,
                workersTypeFilter = typeFilter,
                workersFilter = statusFilter,
                workersSearchQuery = searchQuery,
                workersModelFilter = cleanModel,
                workersTeamIdFilter = cleanTeamId,
                workersTeamNameFilter = cleanTeamName,
                workersOwnerIdFilter = cleanOwnerId,
                workersSort = sortOption,
                workersUserLookupResult = null,
                selectedInspectionWorker = null,
            )
        }
        if (!skipInitialFetch) {
            if (effectiveScope == WorkerDirectoryScope.ALL_WORKERS) {
                fetchAllWorkers(reset = true)
            } else {
                fetchWorkers()
            }
        }
        if (_studio.value.teamsList.isEmpty()) {
            fetchTeams()
        }
    }

    fun ensureWorkersLoadedForFullscreen() {
        val state = _studio.value
        val needsSwitchToAll = state.workersScope == WorkerDirectoryScope.MY_WORKERS &&
            state.userStats.authMode != AuthMode.USER_KEY
        val effectiveScope = if (needsSwitchToAll) {
            WorkerDirectoryScope.ALL_WORKERS
        } else {
            state.workersScope
        }
        if (needsSwitchToAll) {
            _studio.update { it.copy(workersScope = WorkerDirectoryScope.ALL_WORKERS) }
        }
        if (state.teamsList.isEmpty()) {
            fetchTeams()
        }
        if (state.workersLoading || state.workersLoadingMore) return
        val hasData = when {
            effectiveScope == WorkerDirectoryScope.ALL_WORKERS && state.workersUserLookupResult != null -> true
            effectiveScope == WorkerDirectoryScope.ALL_WORKERS -> state.workersDirectoryList.isNotEmpty()
            else -> state.workersList.isNotEmpty()
        }
        if (!hasData) {
            if (effectiveScope == WorkerDirectoryScope.ALL_WORKERS) {
                fetchAllWorkers(reset = true)
            } else {
                fetchWorkers()
            }
        }
    }

    fun setSharedKeysModalVisible(visible: Boolean, openCreateImmediately: Boolean = false) {
        _studio.update {
            it.copy(
                showSharedKeysModal = visible,
                showCreateSharedKeyDialog = if (visible) openCreateImmediately else false,
                createdSharedKeyBanner = if (visible) it.createdSharedKeyBanner else null,
            )
        }
        if (visible) fetchSharedKeys()
    }

    fun setCreateSharedKeyDialogVisible(visible: Boolean) {
        _studio.update { it.copy(showCreateSharedKeyDialog = visible) }
    }

    fun clearCreatedSharedKeyBanner() {
        _studio.update { it.copy(createdSharedKeyBanner = null) }
    }

    fun setTeamsModalVisible(visible: Boolean) {
        _studio.update {
            it.copy(
                showTeamsModal = visible,
                selectedTeamDetail = if (visible) it.selectedTeamDetail else null,
            )
        }
        if (visible) fetchTeams()
    }

    fun setSelectedInspectionWorker(worker: HordeWorker?) {
        _studio.update {
            it.copy(
                selectedInspectionWorker = worker,
                workerInspectionFromModal = if (worker == null) false else it.workerInspectionFromModal,
            )
        }
        if (worker != null) {
            refreshWorkerDetail(worker.id)
        }
    }

    fun inspectWorkerFromModal(worker: HordeWorker) {
        _studio.update {
            it.copy(
                showWorkersModal = false,
                selectedInspectionWorker = worker,
                workerInspectionFromModal = true,
            )
        }
        refreshWorkerDetail(worker.id)
    }

    fun dismissWorkerInspection() {
        val restoreModal = _studio.value.workerInspectionFromModal
        _studio.update {
            it.copy(
                selectedInspectionWorker = null,
                workerInspectionFromModal = false,
                showWorkersModal = if (restoreModal) true else it.showWorkersModal,
            )
        }
    }

    fun setWorkersFilter(filter: WorkerFilterChip) {
        val previous = _studio.value
        val apiOnlineChanged = previous.workersFilter.onlineApiValue != filter.onlineApiValue
        _studio.update { it.copy(workersFilter = filter) }
        if (previous.workersScope == WorkerDirectoryScope.ALL_WORKERS &&
            previous.workersUserLookupResult == null &&
            (apiOnlineChanged || previous.workersDirectoryList.isEmpty())
        ) {
            fetchAllWorkers(reset = true)
        }
    }

    fun setWorkersSort(sortOption: WorkerSortOption) {
        val previous = _studio.value
        val changed = previous.workersSort != sortOption
        _studio.update { it.copy(workersSort = sortOption) }
        if (changed && previous.workersScope == WorkerDirectoryScope.ALL_WORKERS &&
            previous.workersUserLookupResult == null
        ) {
            fetchAllWorkers(reset = true)
        }
    }

    fun setWorkersModelFilter(model: String) {
        val cleaned = model.trim()
        val previous = _studio.value
        val changed = previous.workersModelFilter != cleaned
        _studio.update { it.copy(workersModelFilter = cleaned) }
        if (changed && previous.workersScope == WorkerDirectoryScope.ALL_WORKERS &&
            previous.workersUserLookupResult == null
        ) {
            fetchAllWorkers(reset = true)
        }
    }

    fun setWorkersTeamFilter(teamId: String?, teamName: String? = null) {
        val cleanedId = teamId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanedName = if (cleanedId != null) teamName?.trim()?.takeIf { it.isNotEmpty() } else null
        val previous = _studio.value
        val changed = previous.workersTeamIdFilter != cleanedId
        _studio.update {
            it.copy(
                workersTeamIdFilter = cleanedId,
                workersTeamNameFilter = cleanedName,
            )
        }
        if (changed && previous.workersScope == WorkerDirectoryScope.ALL_WORKERS &&
            previous.workersUserLookupResult == null
        ) {
            fetchAllWorkers(reset = true)
        }
    }

    fun setWorkersOwnerIdFilter(ownerId: Long?) {
        val cleaned = ownerId?.takeIf { it >= 0L }
        val previous = _studio.value
        val changed = previous.workersOwnerIdFilter != cleaned ||
            (cleaned != null && previous.workersUserLookupResult != null)
        _studio.update {
            it.copy(
                workersOwnerIdFilter = cleaned,
                workersUserLookupResult = if (cleaned != null) null else it.workersUserLookupResult,
            )
        }
        if (changed && previous.workersScope == WorkerDirectoryScope.ALL_WORKERS &&
            _studio.value.workersUserLookupResult == null
        ) {
            fetchAllWorkers(reset = true)
        }
    }

    fun clearWorkersDirectoryFilters() {
        val previous = _studio.value
        val hadApiFilterChange = previous.workersFilter.onlineApiValue != null ||
            previous.workersTypeFilter != WorkerTypeFilter.ALL ||
            previous.workersSearchQuery.isNotBlank() ||
            previous.workersModelFilter.isNotBlank() ||
            previous.workersTeamIdFilter != null ||
            previous.workersOwnerIdFilter != null ||
            previous.workersSort != WorkerSortOption.UPTIME ||
            previous.workersUserLookupResult != null
        _studio.update {
            it.copy(
                workersFilter = WorkerFilterChip.ALL,
                workersTypeFilter = WorkerTypeFilter.ALL,
                workersSearchQuery = "",
                workersModelFilter = "",
                workersTeamIdFilter = null,
                workersTeamNameFilter = null,
                workersOwnerIdFilter = null,
                workersSort = WorkerSortOption.UPTIME,
                workersUserLookupResult = null,
            )
        }
        if (hadApiFilterChange && previous.workersScope == WorkerDirectoryScope.ALL_WORKERS) {
            fetchAllWorkers(reset = true)
        }
    }

    fun setWorkersScope(scope: WorkerDirectoryScope) {
        if (scope == WorkerDirectoryScope.MY_WORKERS &&
            _studio.value.userStats.authMode != AuthMode.USER_KEY
        ) {
            showToast("Add a personal API key in Settings to view your workers")
            return
        }
        val changed = _studio.value.workersScope != scope
        _studio.update {
            it.copy(
                workersScope = scope,
                workersUserLookupResult = if (scope == WorkerDirectoryScope.MY_WORKERS) null else it.workersUserLookupResult,
            )
        }
        if (changed) {
            refreshActiveWorkers()
        }
    }

    fun setWorkersTypeFilter(typeFilter: WorkerTypeFilter) {
        val changed = _studio.value.workersTypeFilter != typeFilter
        _studio.update { it.copy(workersTypeFilter = typeFilter) }
        if (changed && _studio.value.workersScope == WorkerDirectoryScope.ALL_WORKERS &&
            _studio.value.workersUserLookupResult == null
        ) {
            fetchAllWorkers(reset = true)
        }
    }

    fun setWorkersSearchQuery(query: String) {
        val previous = _studio.value
        val clearedLookup = query.isBlank() && previous.workersUserLookupResult != null
        val clearedSearch = query.isBlank() && previous.workersSearchQuery.isNotBlank()
        _studio.update {
            it.copy(
                workersSearchQuery = query,
                workersUserLookupResult = if (clearedLookup) null else it.workersUserLookupResult,
            )
        }
        if ((clearedLookup || clearedSearch) && previous.workersScope == WorkerDirectoryScope.ALL_WORKERS &&
            _studio.value.workersUserLookupResult == null
        ) {
            fetchAllWorkers(reset = true)
        }
    }

    fun submitWorkersSearch() {
        val state = _studio.value
        val parsedUserId = HordeManagementPolicy.parseUserIdLookupQuery(state.workersSearchQuery)
        if (parsedUserId != null) {
            lookupWorkersByUserId(parsedUserId)
            return
        }
        if (state.workersScope == WorkerDirectoryScope.ALL_WORKERS) {
            _studio.update { it.copy(workersUserLookupResult = null) }
            fetchAllWorkers(reset = true)
        }
    }

    fun lookupWorkersByUserId(userId: Long) {
        if (userId <= 0L) return
        allWorkersFetchJob?.cancel()
        viewModelScope.launch {
            _studio.update {
                it.copy(
                    workersScope = WorkerDirectoryScope.ALL_WORKERS,
                    workersLoading = true,
                    workersUserLookupResult = null,
                )
            }
            try {
                val result = repo.fetchWorkersForUserId(userId)
                _studio.update { state ->
                    val refreshedSelected = state.selectedInspectionWorker?.let { sel ->
                        result.workers.firstOrNull { it.id == sel.id } ?: sel
                    }
                    state.copy(
                        workersLoading = false,
                        workersUserLookupResult = result,
                        selectedInspectionWorker = refreshedSelected,
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _studio.update {
                    it.copy(
                        workersLoading = false,
                        toastMessage = e.message ?: "Failed to look up user #$userId workers",
                    )
                }
            }
        }
    }

    fun clearWorkersUserLookup() {
        val hadLookup = _studio.value.workersUserLookupResult != null
        _studio.update {
            it.copy(
                workersUserLookupResult = null,
                workersSearchQuery = "",
                workersOwnerIdFilter = null,
            )
        }
        if (hadLookup && _studio.value.workersScope == WorkerDirectoryScope.ALL_WORKERS) {
            fetchAllWorkers(reset = true)
        }
    }

    fun refreshActiveWorkers() {
        val state = _studio.value
        val lookup = state.workersUserLookupResult
        when {
            lookup != null && state.workersScope == WorkerDirectoryScope.ALL_WORKERS ->
                lookupWorkersByUserId(lookup.userId)
            state.workersScope == WorkerDirectoryScope.ALL_WORKERS ->
                fetchAllWorkers(reset = true)
            else -> fetchWorkers()
        }
    }

    fun clearKudosTransferConfirm() {
        _studio.update { it.copy(kudosTransferConfirmData = null) }
    }

    fun transferKudos(rawRecipient: String, amount: Long, forceConfirm: Boolean = false) {
        val recipientId = HordeManagementPolicy.parseKudosRecipient(rawRecipient)
        if (recipientId.isBlank()) {
            showToast("Please enter a valid recipient username#id or user ID")
            return
        }
        if (amount <= 0L) {
            showToast("Please enter a positive kudos amount")
            return
        }
        val currentKudos = _studio.value.userStats.kudos
        if (!forceConfirm && HordeManagementPolicy.shouldConfirmLargeKudosTransfer(amount, currentKudos)) {
            _studio.update { it.copy(kudosTransferConfirmData = recipientId to amount) }
            return
        }
        viewModelScope.launch {
            _studio.update { it.copy(kudosTransferBusy = true, kudosTransferConfirmData = null) }
            try {
                val transferred = repo.transferKudos(recipientId, amount)
                _studio.update { state ->
                    state.copy(
                        kudosTransferBusy = false,
                        userStats = state.userStats.copy(
                            kudos = (state.userStats.kudos - transferred).coerceAtLeast(0.0),
                        ),
                        toastMessage = "Transferred ${transferred.toLong()} kudos to $recipientId",
                    )
                }
                refreshUserStats()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // Keep modal open on failure (e.g. insufficient balance) and show error toast
                _studio.update {
                    it.copy(
                        kudosTransferBusy = false,
                        showKudosModal = true,
                        kudosTransferConfirmData = null,
                        toastMessage = e.message ?: "Kudos transfer failed",
                    )
                }
            }
        }
    }

    fun updateUserProfileFields(
        username: String? = null,
        contact: String? = null,
        publicWorkers: Boolean? = null,
    ) {
        val snapshot = _studio.value.userStats
        if (snapshot.userId <= 0L) {
            showToast("Personal API key profile not loaded yet")
            return
        }
        val currentBaseUsername = HordeManagementPolicy.extractEditableUsername(snapshot.username, snapshot.userId)
        val cleanUsername = username
            ?.let { HordeManagementPolicy.extractEditableUsername(it, snapshot.userId) }
            ?.takeIf { it != currentBaseUsername }
        val cleanContact = contact?.trim()?.takeIf { it != (snapshot.contact ?: "") }
        val cleanPublicWorkers = publicWorkers?.takeIf { it != snapshot.publicWorkers }
        if (cleanUsername == null && cleanContact == null && cleanPublicWorkers == null) return

        if (cleanUsername != null && (cleanUsername.length < 3 || cleanUsername.length > 100)) {
            showToast("Username must be 3 to 100 characters")
            return
        }
        if (cleanContact != null && cleanContact.isNotEmpty() && (cleanContact.length < 5 || cleanContact.length > 500)) {
            showToast("Contact must be 5 to 500 characters")
            return
        }

        viewModelScope.launch {
            _studio.update { state ->
                state.copy(
                    profileSaving = true,
                    userStats = state.userStats.copy(
                        username = cleanUsername?.let {
                            HordeManagementPolicy.formatUserHandle(it, snapshot.userId)
                        } ?: state.userStats.username,
                        contact = cleanContact ?: state.userStats.contact,
                        publicWorkers = cleanPublicWorkers ?: state.userStats.publicWorkers,
                    ),
                )
            }
            try {
                val result = repo.updateUserProfile(
                    userId = snapshot.userId,
                    username = cleanUsername,
                    contact = cleanContact?.ifEmpty { null },
                    publicWorkers = cleanPublicWorkers,
                )
                val savedPublicWorkers = result.publicWorkers ?: cleanPublicWorkers
                _studio.update { state ->
                    state.copy(
                        profileSaving = false,
                        userStats = state.userStats.copy(
                            username = result.username?.let {
                                HordeManagementPolicy.formatUserHandle(it, snapshot.userId)
                            } ?: state.userStats.username,
                            contact = result.contact ?: state.userStats.contact,
                            publicWorkers = savedPublicWorkers ?: state.userStats.publicWorkers,
                        ),
                        toastMessage = "Profile saved",
                    )
                }
                refreshUserStatsInternal(overridePublicWorkers = savedPublicWorkers)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _studio.update { state ->
                    state.copy(
                        profileSaving = false,
                        userStats = snapshot,
                        toastMessage = e.message ?: "Failed to update profile",
                    )
                }
            }
        }
    }

    fun moderateInspectedUser(
        userId: Long,
        patch: UserModerationPatch,
        onComplete: ((Boolean) -> Unit)? = null,
    ) {
        val viewer = _studio.value.userStats
        if (!HordeManagementPolicy.isModeratorCapable(viewer)) {
            showToast("Moderator permissions with a personal API key are required")
            onComplete?.invoke(false)
            return
        }
        val cleanUsername = patch.username
            ?.let { HordeManagementPolicy.extractEditableUsername(it, userId).trim() }
        val normalizedPatch = patch.copy(
            username = cleanUsername,
            contact = patch.contact?.trim(),
            adminComment = patch.adminComment?.trim(),
        )
        val validationError = HordeManagementPolicy.validateUserModerationPatch(normalizedPatch)
        if (validationError != null) {
            showToast(validationError)
            onComplete?.invoke(false)
            return
        }

        val isOwnTarget = viewer.userId > 0L && viewer.userId == userId
        viewModelScope.launch {
            _studio.update { it.copy(inspectedUserModSaving = true) }
            try {
                val result = repo.moderateUser(
                    userId = userId,
                    patch = normalizedPatch,
                    isOwnUser = isOwnTarget,
                )
                val refreshedProfile = try {
                    repo.lookupUserProfile(
                        userId = userId,
                        viewerAuthMode = viewer.authMode,
                        ownUserId = viewer.userId,
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    null
                }

                val statusMsg = when {
                    normalizedPatch.generateProxyPasskey == true && !result.proxyPasskey.isNullOrBlank() ->
                        "Generated new proxy passkey for #$userId"
                    normalizedPatch.resetSuspicion == true ->
                        "Reset suspicion for #$userId"
                    else -> "Updated moderation settings for #$userId"
                }

                _studio.update { state ->
                    val currentInspected = state.inspectedUserProfile
                    val mergedInspected = when {
                        refreshedProfile != null && currentInspected?.userId == userId -> refreshedProfile
                        currentInspected?.userId == userId -> currentInspected.copy(
                            username = result.username?.let {
                                HordeManagementPolicy.formatUserHandle(it, userId)
                            } ?: currentInspected.username,
                            kudos = result.newKudos ?: currentInspected.kudos,
                            concurrency = result.concurrency ?: currentInspected.concurrency,
                            proxiedConcurrency = result.proxiedConcurrency ?: currentInspected.proxiedConcurrency,
                            usageMultiplier = result.usageMultiplier ?: currentInspected.usageMultiplier,
                            workerInvited = result.workerInvited ?: currentInspected.workerInvited,
                            monthlyKudosAmount = result.monthlyKudos ?: currentInspected.monthlyKudosAmount,
                            publicWorkers = result.publicWorkers ?: currentInspected.publicWorkers,
                            trusted = result.trusted ?: currentInspected.trusted,
                            moderator = result.moderator ?: currentInspected.moderator,
                            customizer = result.customizer ?: currentInspected.customizer,
                            vpn = result.vpn ?: currentInspected.vpn,
                            service = result.service ?: currentInspected.service,
                            education = result.education ?: currentInspected.education,
                            special = result.special ?: currentInspected.special,
                            flagged = result.flagged ?: currentInspected.flagged,
                            suspicious = result.newSuspicion ?: currentInspected.suspicious,
                            contact = result.contact ?: currentInspected.contact,
                            adminComment = result.adminComment ?: currentInspected.adminComment,
                            proxyPasskey = result.proxyPasskey ?: currentInspected.proxyPasskey,
                        )
                        else -> currentInspected
                    }
                    state.copy(
                        inspectedUserModSaving = false,
                        inspectedUserProfile = mergedInspected,
                        toastMessage = statusMsg,
                    )
                }
                if (isOwnTarget) {
                    refreshUserStatsInternal(overridePublicWorkers = result.publicWorkers)
                }
                onComplete?.invoke(true)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _studio.update { state ->
                    state.copy(
                        inspectedUserModSaving = false,
                        toastMessage = e.message ?: "Failed to apply moderation update for #$userId",
                    )
                }
                onComplete?.invoke(false)
            }
        }
    }

    private data class WorkerStateSnapshot(
        val workersList: List<HordeWorker>,
        val workersDirectoryList: List<HordeWorker>,
        val workersUserLookupResult: UserWorkersLookupResult?,
        val selectedInspectionWorker: HordeWorker?,
        val workerInspectionFromModal: Boolean,
        val showWorkersModal: Boolean,
    )

    private fun captureWorkerSnapshot(): WorkerStateSnapshot {
        val snapshot = _studio.value
        return WorkerStateSnapshot(
            workersList = snapshot.workersList,
            workersDirectoryList = snapshot.workersDirectoryList,
            workersUserLookupResult = snapshot.workersUserLookupResult,
            selectedInspectionWorker = snapshot.selectedInspectionWorker,
            workerInspectionFromModal = snapshot.workerInspectionFromModal,
            showWorkersModal = snapshot.showWorkersModal,
        )
    }

    private fun restoreWorkerSnapshot(state: StudioUiState, snapshot: WorkerStateSnapshot): StudioUiState =
        state.copy(
            workersList = snapshot.workersList,
            workersDirectoryList = snapshot.workersDirectoryList,
            workersUserLookupResult = snapshot.workersUserLookupResult,
            selectedInspectionWorker = snapshot.selectedInspectionWorker,
            workerInspectionFromModal = snapshot.workerInspectionFromModal,
            showWorkersModal = snapshot.showWorkersModal,
        )

    private fun <S> runOptimisticMutation(
        snapshot: () -> S,
        applyOptimistic: (StudioUiState) -> StudioUiState,
        mutation: suspend () -> Unit,
        onSuccess: (StudioUiState) -> StudioUiState = { it },
        successToast: String? = null,
        rollback: (StudioUiState, S) -> StudioUiState,
        errorFallbackMessage: String,
        afterSuccess: () -> Unit = {},
    ) {
        val previous = snapshot()
        viewModelScope.launch {
            _studio.update(applyOptimistic)
            try {
                mutation()
                _studio.update { state ->
                    val next = onSuccess(state)
                    if (successToast != null) next.copy(toastMessage = successToast) else next
                }
                afterSuccess()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _studio.update { state ->
                    rollback(state, previous).copy(
                        toastMessage = e.message ?: errorFallbackMessage,
                    )
                }
            }
        }
    }

    private fun applyWorkerTransformToState(
        state: StudioUiState,
        workerId: String,
        transform: (HordeWorker) -> HordeWorker?,
    ): StudioUiState {
        val nextMy = state.workersList.mapNotNull { if (it.id == workerId) transform(it) else it }
        val nextDir = state.workersDirectoryList.mapNotNull { if (it.id == workerId) transform(it) else it }
        val nextLookup = state.workersUserLookupResult?.let { lookup ->
            lookup.copy(
                workers = lookup.workers.mapNotNull { if (it.id == workerId) transform(it) else it },
            )
        }
        val nextSelected = state.selectedInspectionWorker?.let { sel ->
            if (sel.id == workerId) transform(sel) else sel
        }
        val clearedFromModal = state.selectedInspectionWorker != null &&
            nextSelected == null &&
            state.workerInspectionFromModal
        return state.copy(
            workersList = nextMy,
            workersDirectoryList = nextDir,
            workersUserLookupResult = nextLookup,
            selectedInspectionWorker = nextSelected,
            workerInspectionFromModal = if (clearedFromModal) false else state.workerInspectionFromModal,
            showWorkersModal = if (clearedFromModal) true else state.showWorkersModal,
        )
    }

    fun fetchWorkers() {
        viewModelScope.launch {
            _studio.update { it.copy(workersLoading = true) }
            try {
                val workers = repo.fetchMyWorkers()
                _studio.update { state ->
                    val refreshedSelected = state.selectedInspectionWorker?.let { sel ->
                        workers.firstOrNull { it.id == sel.id } ?: sel
                    }
                    state.copy(
                        workersList = workers,
                        workersLoading = false,
                        selectedInspectionWorker = refreshedSelected,
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _studio.update {
                    it.copy(
                        workersLoading = false,
                        toastMessage = e.message ?: "Failed to load workers",
                    )
                }
            }
        }
    }

    fun fetchAllWorkers(reset: Boolean = true) {
        val snapshot = _studio.value
        val cursorToLoad = if (reset) null else snapshot.workersNextCursor
        if (!reset && (snapshot.workersLoading || snapshot.workersLoadingMore || cursorToLoad.isNullOrBlank())) {
            return
        }
        val targetPageIndex = if (reset) {
            0
        } else {
            (snapshot.workersPager.cachedPages.keys.maxOrNull() ?: 0) + 1
        }
        if (reset) {
            allWorkersFetchJob?.cancel()
        }
        val query = HordeManagementPolicy.buildWorkersDirectoryQuery(
            statusChip = snapshot.workersFilter,
            typeFilter = snapshot.workersTypeFilter,
            searchQuery = snapshot.workersSearchQuery,
            modelFilter = snapshot.workersModelFilter,
            teamIdFilter = snapshot.workersTeamIdFilter,
            ownerIdFilter = snapshot.workersOwnerIdFilter,
            sortOption = snapshot.workersSort,
        )
        allWorkersFetchJob = viewModelScope.launch {
            _studio.update {
                if (reset) {
                    it.copy(
                        workersLoading = true,
                        workersLoadingMore = false,
                        workersNextCursor = null,
                        workersPager = WorkerDirectoryPagerState(),
                        workersUserLookupResult = null,
                    )
                } else {
                    it.copy(workersLoadingMore = true)
                }
            }
            try {
                val page = repo.fetchAllWorkersPage(
                    cursor = cursorToLoad,
                    limit = 50,
                    type = query.type,
                    nameContains = query.nameContains,
                    online = query.online,
                    ownerId = query.ownerId,
                    teamId = query.teamId,
                    model = query.model,
                    sort = query.sort,
                )
                _studio.update { state ->
                    val combined = if (reset) {
                        page.workers
                    } else {
                        (state.workersDirectoryList + page.workers).distinctBy { it.id }
                    }
                    val updatedPager = if (reset) {
                        WorkerDirectoryPagerState().withLoadedPage(0, page)
                    } else {
                        state.workersPager
                            .withLoadedPage(targetPageIndex, page)
                            .copy(currentPageIndex = state.workersPager.currentPageIndex)
                    }
                    val refreshedSelected = state.selectedInspectionWorker?.let { sel ->
                        combined.firstOrNull { it.id == sel.id } ?: sel
                    }
                    state.copy(
                        workersDirectoryList = combined,
                        workersNextCursor = page.nextCursor,
                        workersTotalCount = if (reset) page.total else if (page.total > 0) page.total else combined.size,
                        workersPager = updatedPager,
                        workersLoading = false,
                        workersLoadingMore = false,
                        selectedInspectionWorker = refreshedSelected,
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _studio.update {
                    it.copy(
                        workersLoading = false,
                        workersLoadingMore = false,
                        toastMessage = e.message ?: "Failed to load workers directory",
                    )
                }
            }
        }
    }

    fun loadMoreAllWorkers() {
        fetchAllWorkers(reset = false)
    }

    fun goToNextWorkersPage() {
        val snapshot = _studio.value
        if (snapshot.workersScope != WorkerDirectoryScope.ALL_WORKERS ||
            snapshot.workersUserLookupResult != null ||
            snapshot.workersLoading ||
            snapshot.workersLoadingMore
        ) {
            return
        }
        val nextCursor = snapshot.workersNextCursor?.takeIf { it.isNotBlank() } ?: return
        navigateToWorkersPage(
            targetPageIndex = snapshot.workersPager.currentPageIndex + 1,
            cursor = nextCursor,
        )
    }

    fun goToPreviousWorkersPage() {
        val snapshot = _studio.value
        if (snapshot.workersScope != WorkerDirectoryScope.ALL_WORKERS ||
            snapshot.workersUserLookupResult != null ||
            snapshot.workersLoading ||
            snapshot.workersLoadingMore ||
            !snapshot.workersPager.hasPrevious
        ) {
            return
        }
        val targetIdx = snapshot.workersPager.currentPageIndex - 1
        navigateToWorkersPage(
            targetPageIndex = targetIdx,
            cursor = snapshot.workersPager.cursorForPage(targetIdx),
        )
    }

    private fun navigateToWorkersPage(
        targetPageIndex: Int,
        cursor: String?,
    ) {
        if (targetPageIndex < 0) return
        val snapshot = _studio.value
        snapshot.workersPager.cachedPages[targetPageIndex]?.let { cached ->
            _studio.update { state ->
                val refreshedSelected = state.selectedInspectionWorker?.let { sel ->
                    cached.workers.firstOrNull { it.id == sel.id } ?: sel
                }
                state.copy(
                    workersDirectoryList = cached.workers,
                    workersNextCursor = cached.nextCursor,
                    workersTotalCount = if (cached.total > 0) cached.total else state.workersTotalCount,
                    workersPager = state.workersPager.copy(currentPageIndex = targetPageIndex),
                    selectedInspectionWorker = refreshedSelected,
                )
            }
            return
        }
        allWorkersFetchJob?.cancel()
        val query = HordeManagementPolicy.buildWorkersDirectoryQuery(
            statusChip = snapshot.workersFilter,
            typeFilter = snapshot.workersTypeFilter,
            searchQuery = snapshot.workersSearchQuery,
            modelFilter = snapshot.workersModelFilter,
            teamIdFilter = snapshot.workersTeamIdFilter,
            ownerIdFilter = snapshot.workersOwnerIdFilter,
            sortOption = snapshot.workersSort,
        )
        allWorkersFetchJob = viewModelScope.launch {
            _studio.update { it.copy(workersLoading = true, workersLoadingMore = false) }
            try {
                val page = repo.fetchAllWorkersPage(
                    cursor = cursor,
                    limit = 50,
                    type = query.type,
                    nameContains = query.nameContains,
                    online = query.online,
                    ownerId = query.ownerId,
                    teamId = query.teamId,
                    model = query.model,
                    sort = query.sort,
                )
                _studio.update { state ->
                    val refreshedSelected = state.selectedInspectionWorker?.let { sel ->
                        page.workers.firstOrNull { it.id == sel.id } ?: sel
                    }
                    state.copy(
                        workersDirectoryList = page.workers,
                        workersNextCursor = page.nextCursor,
                        workersTotalCount = if (page.total > 0) page.total else state.workersTotalCount,
                        workersPager = state.workersPager.withLoadedPage(targetPageIndex, page),
                        workersLoading = false,
                        workersLoadingMore = false,
                        selectedInspectionWorker = refreshedSelected,
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _studio.update {
                    it.copy(
                        workersLoading = false,
                        workersLoadingMore = false,
                        toastMessage = e.message ?: "Failed to load workers directory",
                    )
                }
            }
        }
    }

    fun refreshWorkerDetail(workerId: String) {
        viewModelScope.launch {
            try {
                val detail = repo.fetchWorkerDetail(workerId)
                _studio.update { state ->
                    applyWorkerTransformToState(state, detail.id) { detail }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                showToast(e.message ?: "Failed to load worker details")
            }
        }
    }

    fun toggleWorkerMaintenance(worker: HordeWorker, maintenance: Boolean) {
        runOptimisticMutation(
            snapshot = ::captureWorkerSnapshot,
            applyOptimistic = { state ->
                val updated = worker.copy(maintenanceMode = maintenance)
                applyWorkerTransformToState(state, worker.id) { updated }
            },
            mutation = { repo.updateWorker(id = worker.id, maintenance = maintenance) },
            successToast = if (maintenance) {
                "${worker.name} put in maintenance"
            } else {
                "${worker.name} resumed from maintenance"
            },
            rollback = ::restoreWorkerSnapshot,
            errorFallbackMessage = "Failed to update maintenance state",
        )
    }

    fun bulkWorkerMaintenance(maintenance: Boolean) {
        if (_studio.value.userStats.authMode != AuthMode.USER_KEY) {
            showToast("Add a personal API key in Settings to manage your workers")
            return
        }
        val currentWorkers = _studio.value.workersList
        if (currentWorkers.isEmpty()) {
            showToast("No personal workers available")
            return
        }
        viewModelScope.launch {
            val previous = currentWorkers
            val previousDir = _studio.value.workersDirectoryList
            val previousLookup = _studio.value.workersUserLookupResult
            val previousSelected = _studio.value.selectedInspectionWorker
            val myIds = currentWorkers.map { it.id }.toSet()
            _studio.update { state ->
                state.copy(
                    workersList = state.workersList.map { it.copy(maintenanceMode = maintenance) },
                    workersDirectoryList = state.workersDirectoryList.map {
                        if (it.id in myIds) it.copy(maintenanceMode = maintenance) else it
                    },
                    workersUserLookupResult = state.workersUserLookupResult?.let { lookup ->
                        lookup.copy(
                            workers = lookup.workers.map {
                                if (it.id in myIds) it.copy(maintenanceMode = maintenance) else it
                            },
                        )
                    },
                    selectedInspectionWorker = state.selectedInspectionWorker?.let { sel ->
                        if (sel.id in myIds) sel.copy(maintenanceMode = maintenance) else sel
                    },
                )
            }
            var failed = 0
            val succeededIds = mutableSetOf<String>()
            for (worker in currentWorkers) {
                try {
                    repo.updateWorker(id = worker.id, maintenance = maintenance)
                    succeededIds += worker.id
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    failed++
                }
            }
            if (failed == 0) {
                showToast(if (maintenance) "All workers put into maintenance" else "All workers resumed from maintenance")
            } else {
                _studio.update { state ->
                    val rolledBack = previous.map { orig ->
                        if (orig.id in succeededIds) orig.copy(maintenanceMode = maintenance) else orig
                    }
                    val selId = previousSelected?.id
                    state.copy(
                        workersList = rolledBack,
                        workersDirectoryList = previousDir.map { orig ->
                            if (orig.id in succeededIds) orig.copy(maintenanceMode = maintenance) else orig
                        },
                        workersUserLookupResult = previousLookup?.let { lookup ->
                            lookup.copy(
                                workers = lookup.workers.map { orig ->
                                    if (orig.id in succeededIds) orig.copy(maintenanceMode = maintenance) else orig
                                },
                            )
                        },
                        selectedInspectionWorker = if (selId != null) {
                            rolledBack.firstOrNull { it.id == selId }
                                ?: previousDir.firstOrNull { it.id == selId }
                                ?: previousSelected
                        } else {
                            null
                        },
                        toastMessage = "Bulk update finished: ${succeededIds.size} updated, $failed failed",
                    )
                }
            }
        }
    }

    fun updateWorkerSettings(
        worker: HordeWorker,
        newName: String?,
        maintenance: Boolean?,
        maintenanceMsg: String?,
        teamId: String?,
        info: String?,
        onSuccess: () -> Unit = {},
    ) {
        val trimmedName = newName?.trim()
        val isRename = trimmedName != null && trimmedName != worker.name
        if (isRename) {
            val validationError = HordeManagementPolicy.validateWorkerRename(trimmedName!!, worker.online)
            if (validationError != null) {
                showToast(validationError)
                return
            }
        }
        val resolvedTeamName = when {
            teamId == null -> worker.teamName
            teamId.isBlank() -> null
            else -> _studio.value.teamsList.firstOrNull { it.id == teamId }?.name ?: teamId
        }
        val optimistic = worker.copy(
            name = if (isRename) trimmedName!! else worker.name,
            maintenanceMode = maintenance ?: worker.maintenanceMode,
            info = info ?: worker.info,
            teamId = when {
                teamId == null -> worker.teamId
                teamId.isBlank() -> null
                else -> teamId
            },
            teamName = resolvedTeamName,
        )
        runOptimisticMutation(
            snapshot = ::captureWorkerSnapshot,
            applyOptimistic = { state -> applyWorkerTransformToState(state, worker.id) { optimistic } },
            mutation = {
                repo.updateWorker(
                    id = worker.id,
                    name = if (isRename) trimmedName else null,
                    maintenance = maintenance,
                    maintenanceMsg = maintenanceMsg?.trim()?.takeIf { it.isNotEmpty() },
                    team = teamId,
                    info = info,
                )
            },
            successToast = if (isRename) {
                "Worker renamed. Update your worker configuration with '${trimmedName}' before restarting."
            } else {
                "Worker settings updated"
            },
            rollback = ::restoreWorkerSnapshot,
            errorFallbackMessage = "Failed to update worker",
            afterSuccess = {
                onSuccess()
                refreshWorkerDetail(worker.id)
            },
        )
    }

    fun deleteWorker(worker: HordeWorker) {
        runOptimisticMutation(
            snapshot = ::captureWorkerSnapshot,
            applyOptimistic = { state -> applyWorkerTransformToState(state, worker.id) { null } },
            mutation = { repo.deleteWorker(worker.id) },
            successToast = "Deleted worker '${worker.name}'",
            rollback = ::restoreWorkerSnapshot,
            errorFallbackMessage = "Failed to delete worker",
            afterSuccess = ::refreshUserStats,
        )
    }

    fun postWorkerMessage(workerId: String, message: String, expiryHours: Int? = 12) {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) {
            showToast("Message cannot be empty")
            return
        }
        viewModelScope.launch {
            try {
                repo.postWorkerMessage(workerId = workerId, message = trimmed, expiryHours = expiryHours)
                showToast("Sent message to worker")
                refreshWorkerDetail(workerId)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                showToast(e.message ?: "Failed to post worker message")
            }
        }
    }

    fun deleteWorkerMessage(messageId: String, workerId: String) {
        if (messageId.isBlank()) return
        viewModelScope.launch {
            try {
                repo.deleteWorkerMessage(messageId)
                showToast("Worker message removed")
                refreshWorkerDetail(workerId)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                showToast(e.message ?: "Failed to delete worker message")
            }
        }
    }

    fun fetchSharedKeys() {
        viewModelScope.launch {
            _studio.update { it.copy(sharedKeysLoading = true) }
            try {
                val ids = _studio.value.userStats.sharedKeyIds.takeIf { it.isNotEmpty() }
                val keys = repo.fetchSharedKeys(ids)
                _studio.update { state ->
                    state.copy(
                        sharedKeysList = keys,
                        sharedKeysLoading = false,
                        userStats = state.userStats.copy(sharedKeyIds = keys.map { it.id }),
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _studio.update {
                    it.copy(
                        sharedKeysLoading = false,
                        toastMessage = e.message ?: "Failed to load shared keys",
                    )
                }
            }
        }
    }

    fun createSharedKey(
        name: String,
        kudos: Long?,
        expiryDays: Int?,
        maxImagePixels: Long?,
        maxImageSteps: Int?,
        maxTextTokens: Int?,
    ) {
        val cleanName = name.trim()
        if (cleanName.length < 3 || cleanName.length > 255) {
            showToast("Shared key name must be 3 to 255 characters")
            return
        }
        viewModelScope.launch {
            try {
                val created = repo.createSharedKey(
                    name = cleanName,
                    kudos = kudos,
                    expiryDays = expiryDays,
                    maxImagePixels = maxImagePixels,
                    maxImageSteps = maxImageSteps,
                    maxTextTokens = maxTextTokens,
                )
                // Show success banner only per user preference
                _studio.update { state ->
                    state.copy(
                        sharedKeysList = listOf(created) + state.sharedKeysList.filterNot { it.id == created.id },
                        createdSharedKeyBanner = created,
                        showCreateSharedKeyDialog = false,
                        userStats = state.userStats.copy(
                            sharedKeyIds = (state.userStats.sharedKeyIds + created.id).distinct(),
                        ),
                    )
                }
                refreshUserStats()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                showToast(e.message ?: "Failed to create shared key")
            }
        }
    }

    fun updateSharedKey(
        id: String,
        name: String?,
        kudos: Long?,
        expiryDays: Int?,
        maxImagePixels: Long?,
        maxImageSteps: Int?,
        maxTextTokens: Int?,
        onSuccess: () -> Unit = {},
    ) {
        val cleanName = name?.trim()
        if (cleanName != null && (cleanName.length < 3 || cleanName.length > 255)) {
            showToast("Shared key name must be 3 to 255 characters")
            return
        }
        viewModelScope.launch {
            try {
                val updated = repo.updateSharedKey(
                    id = id,
                    name = cleanName,
                    kudos = kudos,
                    expiryDays = expiryDays,
                    maxImagePixels = maxImagePixels,
                    maxImageSteps = maxImageSteps,
                    maxTextTokens = maxTextTokens,
                )
                _studio.update { state ->
                    state.copy(
                        sharedKeysList = state.sharedKeysList.map { if (it.id == id) updated else it },
                        toastMessage = "Shared key updated",
                    )
                }
                onSuccess()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                showToast(e.message ?: "Failed to update shared key")
            }
        }
    }

    fun deleteSharedKey(key: HordeSharedKey) {
        runOptimisticMutation(
            snapshot = { _studio.value.sharedKeysList },
            applyOptimistic = { state ->
                state.copy(
                    sharedKeysList = state.sharedKeysList.filterNot { it.id == key.id },
                    createdSharedKeyBanner = if (state.createdSharedKeyBanner?.id == key.id) null else state.createdSharedKeyBanner,
                )
            },
            mutation = { repo.deleteSharedKey(key.id) },
            onSuccess = { state ->
                state.copy(
                    userStats = state.userStats.copy(sharedKeyIds = state.userStats.sharedKeyIds.filterNot { it == key.id }),
                )
            },
            successToast = "Deleted shared key '${key.name}'",
            rollback = { state, previous -> state.copy(sharedKeysList = previous) },
            errorFallbackMessage = "Failed to delete shared key",
            afterSuccess = ::refreshUserStats,
        )
    }

    fun fetchTeams() {
        viewModelScope.launch {
            _studio.update { it.copy(teamsLoading = true) }
            try {
                val teams = repo.fetchTeams()
                _studio.update { it.copy(teamsList = teams, teamsLoading = false) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _studio.update {
                    it.copy(
                        teamsLoading = false,
                        toastMessage = e.message ?: "Failed to load teams",
                    )
                }
            }
        }
    }

    fun selectTeamDetail(team: HordeTeam?) {
        _studio.update { it.copy(selectedTeamDetail = team) }
        if (team != null) {
            viewModelScope.launch {
                runCatchingCancellable { repo.fetchTeamDetail(team.id) }
                    .onSuccess { detailed ->
                        _studio.update { state ->
                            state.copy(
                                selectedTeamDetail = if (state.selectedTeamDetail?.id == detailed.id) detailed else state.selectedTeamDetail,
                                teamsList = state.teamsList.map { if (it.id == detailed.id) detailed else it },
                            )
                        }
                    }
            }
        }
    }

    fun createTeam(name: String, info: String?, onSuccess: () -> Unit = {}) {
        if (_studio.value.userStats.authMode != AuthMode.USER_KEY) {
            showToast("Add a personal API key in Settings to create teams")
            return
        }
        val cleanName = name.trim()
        HordeManagementPolicy.validateTeamName(cleanName)?.let {
            showToast(it)
            return
        }
        val cleanInfo = info?.trim()?.takeIf { it.isNotEmpty() }
        cleanInfo?.let(HordeManagementPolicy::validateTeamInfo)?.let {
            showToast(it)
            return
        }
        viewModelScope.launch {
            try {
                repo.createTeam(cleanName, cleanInfo)
                showToast("Created team '$cleanName'")
                onSuccess()
                fetchTeams()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                showToast(e.message ?: "Failed to create team")
            }
        }
    }

    fun updateTeam(teamId: String, name: String?, info: String?, onSuccess: () -> Unit = {}) {
        val targetTeam = _studio.value.teamsList.firstOrNull { it.id == teamId }
            ?: _studio.value.selectedTeamDetail?.takeIf { it.id == teamId }
        if (targetTeam == null || !HordeManagementPolicy.isTeamOwnedByUser(targetTeam, _studio.value.userStats)) {
            showToast("Only the team creator can edit this team")
            return
        }
        val cleanName = name?.trim()?.takeIf { it.isNotEmpty() }
        cleanName?.let(HordeManagementPolicy::validateTeamName)?.let {
            showToast(it)
            return
        }
        val cleanInfo = info?.trim()?.takeIf { it.isNotEmpty() }
        cleanInfo?.let(HordeManagementPolicy::validateTeamInfo)?.let {
            showToast(it)
            return
        }
        viewModelScope.launch {
            try {
                repo.updateTeam(teamId, cleanName, cleanInfo)
                showToast("Updated team")
                onSuccess()
                fetchTeams()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                showToast(e.message ?: "Failed to update team")
            }
        }
    }

    fun deleteTeam(team: HordeTeam) {
        if (!HordeManagementPolicy.isTeamOwnedByUser(team, _studio.value.userStats)) {
            showToast("Only the team creator can delete this team")
            return
        }
        runOptimisticMutation(
            snapshot = { _studio.value.teamsList },
            applyOptimistic = { state ->
                state.copy(
                    teamsList = state.teamsList.filterNot { it.id == team.id },
                    selectedTeamDetail = if (state.selectedTeamDetail?.id == team.id) null else state.selectedTeamDetail,
                )
            },
            mutation = { repo.deleteTeam(team.id) },
            successToast = "Deleted team '${team.name}'",
            rollback = { state, previous -> state.copy(teamsList = previous) },
            errorFallbackMessage = "Failed to delete team",
        )
    }

    fun saveUserSharedKey(rawKey: String, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            when (val res = app.container.sharedKeyManager.saveUserSharedKey(rawKey)) {
                is SharedKeyValidationResult.Valid -> {
                    onSaved()
                    val label = res.metadata.displayName
                    showToast(
                        if (res.expiringWithin24h) {
                            "Shared key '$label' saved (expires within 24 hours)"
                        } else {
                            "Shared key '$label' saved"
                        },
                    )
                    HordeJobService.startPolling(app)
                }
                is SharedKeyValidationResult.Expired -> showToast(res.reason)
                is SharedKeyValidationResult.Invalidated -> showToast(res.reason)
                is SharedKeyValidationResult.TransientError -> showToast(res.message)
            }
        }
    }

    fun clearUserSharedKey() {
        viewModelScope.launch {
            app.container.sharedKeyManager.clearUserSharedKey()
            showToast("Shared key cleared")
            HordeJobService.startPolling(app)
        }
    }

    fun setSharedKeyEnabled(enabled: Boolean) {
        viewModelScope.launch {
            app.container.sharedKeyManager.setEnabled(enabled)
            showToast(
                if (enabled) {
                    "Shared key enabled for generation"
                } else {
                    "Switched generation to personal/anonymous key"
                },
            )
            HordeJobService.startPolling(app)
        }
    }

    fun setSharedKeyAutoOverflow(enabled: Boolean) {
        viewModelScope.launch {
            app.container.sharedKeyManager.setAutoOverflow(enabled)
            showToast(
                if (enabled) {
                    "Auto-overflow to personal/anonymous enabled"
                } else {
                    "Auto-overflow disabled (excess requests stay queued)"
                },
            )
            if (enabled) {
                HordeJobService.startPolling(app)
            }
        }
    }

    fun refreshSharedKeyStatus() {
        viewModelScope.launch {
            app.container.sharedKeyManager.validateActiveKeyOnStartup()
        }
    }

    fun dismissSharedKeyNotice() {
        viewModelScope.launch {
            app.container.sharedKeyManager.dismissPendingNotice()
        }
    }

    fun respondToEmbeddedSharedKeyOptIn(accept: Boolean) {
        viewModelScope.launch {
            app.container.sharedKeyManager.respondToEmbeddedOptIn(accept)
            if (accept) {
                HordeJobService.startPolling(app)
            }
        }
    }

    fun optInEmbeddedSharedKey() {
        viewModelScope.launch {
            when (val res = app.container.sharedKeyManager.enableEmbeddedSharedKey()) {
                is SharedKeyValidationResult.Valid -> {
                    HordeJobService.startPolling(app)
                    showToast("Included shared key enabled: ${res.metadata.displayName}")
                }
                is SharedKeyValidationResult.Expired -> showToast(res.reason)
                is SharedKeyValidationResult.Invalidated -> showToast(res.reason)
                is SharedKeyValidationResult.TransientError -> {
                    HordeJobService.startPolling(app)
                    showToast("Included shared key enabled (metadata will sync when online)")
                }
                null -> showToast("No eligible included shared key found in this build")
            }
        }
    }

    fun dismissSharedKeyRoutineNotice() {
        app.container.sharedKeyManager.dismissRoutineHealthyNotice()
    }

    override fun onCleared() {
        app.container.untrackScope(viewModelScope)
        super.onCleared()
    }
}
