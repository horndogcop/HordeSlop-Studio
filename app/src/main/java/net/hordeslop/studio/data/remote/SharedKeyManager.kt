package net.hordeslop.studio.data.remote

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import java.net.SocketTimeoutException
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.SettingsDataStore
import net.hordeslop.studio.domain.ActiveSharedKeyStatus
import net.hordeslop.studio.domain.EmbeddedSharedKeyFingerprintState
import net.hordeslop.studio.domain.EmbeddedSharedKeyLimits
import net.hordeslop.studio.domain.EmbeddedSharedKeyOptInPrompt
import net.hordeslop.studio.domain.HordeJson
import net.hordeslop.studio.domain.JobAuthSource
import net.hordeslop.studio.domain.SharedKeyLimitViolation
import net.hordeslop.studio.domain.SharedKeyMetadata
import net.hordeslop.studio.domain.SharedKeyNotice
import net.hordeslop.studio.domain.SharedKeyNoticeType
import net.hordeslop.studio.domain.SharedKeyPolicy
import net.hordeslop.studio.domain.SharedKeyValidationResult
import net.hordeslop.studio.domain.runCatchingCancellable
import retrofit2.HttpException

/**
 * Centralized manager for dual-key shared key storage, write-only validation, metadata caching,
 * expiry/invalidation notices, limit checks, per-job key routing, and build-time embedded
 * shared key lifecycle state keyed strictly by SHA-256 fingerprint (#529).
 *
 * The raw shared key secret (user-entered or embedded) is never exposed in [status] or persisted
 * in portable preferences/backups.
 */
class SharedKeyManager(
    private val settingsStore: SettingsDataStore,
    private val hordeApi: HordeApiService,
    private val json: Json = HordeJson.lenient,
    private val embeddedKeyProvider: suspend () -> String? = { null },
    private val embeddedOptedInProvider: (suspend () -> Boolean)? = null,
    private val embeddedLimits: EmbeddedSharedKeyLimits? = null,
    private val onEmbeddedKeyInvalidated: suspend (String) -> Unit = {},
    private val onInvalidateCacheCategory: (String) -> Unit = {},
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
) {
    private val mutex = Mutex()

    @Volatile
    private var cachedUserSharedKey: String? = null

    @Volatile
    private var userSharedKeyLoaded: Boolean = false

    @Volatile
    private var startupCheckSettled: Boolean = false

    @Volatile
    private var retryEmbeddedStartupOnForeground: Boolean = false

    private val _status = MutableStateFlow(ActiveSharedKeyStatus())
    val status: StateFlow<ActiveSharedKeyStatus> = _status.asStateFlow()

    private val fpMapSerializer = MapSerializer(String.serializer(), EmbeddedSharedKeyFingerprintState.serializer())

    private suspend fun readUserSharedKey(): String? {
        if (!userSharedKeyLoaded) {
            cachedUserSharedKey = settingsStore.getUserSharedKey()
            userSharedKeyLoaded = true
        }
        return cachedUserSharedKey?.trim()?.takeIf { it.isNotEmpty() }
    }

    private suspend fun readEmbeddedKeyAndFingerprint(): Pair<String, String>? {
        val raw = embeddedKeyProvider()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return raw to SharedKeyPolicy.sha256Fingerprint(raw)
    }

    private suspend fun loadFingerprintMap(): LinkedHashMap<String, EmbeddedSharedKeyFingerprintState> {
        val raw = settingsStore.getEmbeddedSharedKeyStatesJson()
        if (raw.isBlank()) return LinkedHashMap()
        val parsed = runCatching { json.decodeFromString(fpMapSerializer, raw) }.getOrNull().orEmpty()
        return LinkedHashMap(parsed)
    }

    private suspend fun saveFingerprintState(
        fingerprint: String,
        state: EmbeddedSharedKeyFingerprintState,
    ) {
        if (fingerprint.isBlank()) return
        val map = loadFingerprintMap()
        map.remove(fingerprint)
        map[fingerprint] = state
        while (map.size > MAX_TRACKED_FINGERPRINTS) {
            val firstKey = map.entries.firstOrNull()?.key ?: break
            map.remove(firstKey)
        }
        settingsStore.setEmbeddedSharedKeyStatesJson(json.encodeToString(fpMapSerializer, map))
    }

    private suspend fun getFingerprintState(fingerprint: String): EmbeddedSharedKeyFingerprintState {
        if (fingerprint.isBlank()) return EmbeddedSharedKeyFingerprintState()
        return loadFingerprintMap()[fingerprint] ?: EmbeddedSharedKeyFingerprintState()
    }

    private suspend fun isEmbeddedEligibleAndOptedIn(
        embeddedPair: Pair<String, String>?,
    ): Boolean {
        if (embeddedPair == null) return false
        val override = embeddedOptedInProvider
        if (override != null) {
            return override()
        }
        val fpState = getFingerprintState(embeddedPair.second)
        if (!fpState.optedIn || fpState.removed) return false
        val limits = embeddedLimits
        if (limits != null && limits.hasUseLimit && fpState.usesCount >= limits.maxUses) {
            return false
        }
        return true
    }

    private fun decodeMetadata(raw: String): SharedKeyMetadata? {
        if (raw.isBlank()) return null
        return runCatching {
            json.decodeFromString(SharedKeyMetadata.serializer(), raw)
        }.getOrNull()
    }

    private fun encodeMetadata(metadata: SharedKeyMetadata?): String =
        if (metadata == null) "" else json.encodeToString(SharedKeyMetadata.serializer(), metadata)

    private fun isEmbeddedPermanentlyRemoved(fpState: EmbeddedSharedKeyFingerprintState?): Boolean {
        if (fpState == null) return false
        if (fpState.removed) return true
        val limits = embeddedLimits
        return limits != null && limits.hasUseLimit && fpState.usesCount >= limits.maxUses
    }

    private fun shouldAwaitFirstRunEmbeddedCheck(
        userKey: String?,
        embeddedPair: Pair<String, String>?,
        fpState: EmbeddedSharedKeyFingerprintState?,
        isOfficial: Boolean,
    ): Boolean = !startupCheckSettled &&
        embeddedOptedInProvider == null &&
        userKey == null &&
        embeddedPair != null &&
        fpState != null &&
        !isEmbeddedPermanentlyRemoved(fpState) &&
        !fpState.prompted &&
        isOfficial

    suspend fun onSettingsChanged(settings: AppSettings) {
        val userKey = readUserSharedKey()
        val embeddedPair = readEmbeddedKeyAndFingerprint()
        val embeddedOptedIn = isEmbeddedEligibleAndOptedIn(embeddedPair)
        val fpState = embeddedPair?.let { getFingerprintState(it.second) }
        val isOfficial = SharedKeyPolicy.isOfficialEndpoint(settings.apiBaseUrl)
        val activeSource = SharedKeyPolicy.resolveActiveSource(
            userSharedKey = userKey,
            embeddedSharedKey = embeddedPair?.first,
            embeddedOptedIn = embeddedOptedIn,
            enabled = settings.sharedKeyEnabled,
            apiBaseUrl = settings.apiBaseUrl,
        )
        val cachedMeta = decodeMetadata(settings.sharedKeyMetadataJson)
        val awaitingCheck = shouldAwaitFirstRunEmbeddedCheck(
            userKey = userKey,
            embeddedPair = embeddedPair,
            fpState = fpState,
            isOfficial = isOfficial,
        )
        _status.update { prev ->
            prev.copy(
                hasUserSharedKey = userKey != null,
                activeSource = activeSource,
                enabled = settings.sharedKeyEnabled,
                autoOverflow = settings.sharedKeyAutoOverflow,
                isOfficialEndpoint = isOfficial,
                metadata = if (userKey != null || (embeddedOptedIn && embeddedPair != null)) {
                    cachedMeta ?: prev.metadata
                } else {
                    null
                },
                embeddedLimits = if (activeSource == JobAuthSource.EMBEDDED_SHARED) embeddedLimits else null,
                embeddedUsesCount = fpState?.usesCount ?: 0,
                hasBundledEmbeddedKey = embeddedPair != null,
                embeddedOptedIn = embeddedOptedIn,
                embeddedRemoved = isEmbeddedPermanentlyRemoved(fpState),
                awaitingFirstRunEmbeddedCheck = awaitingCheck,
            )
        }
    }

    suspend fun resolveApiKeyForJob(authSource: JobAuthSource): String? = when (authSource) {
        JobAuthSource.USER -> null
        JobAuthSource.SHARED_KEY -> readUserSharedKey()
        JobAuthSource.EMBEDDED_SHARED -> embeddedKeyProvider()?.trim()?.takeIf { it.isNotEmpty() }
    }

    suspend fun resolveActiveGenerationAuth(): Pair<JobAuthSource, String?> {
        val settings = settingsStore.settings.first()
        val userKey = readUserSharedKey()
        val embeddedPair = readEmbeddedKeyAndFingerprint()
        val embeddedOptedIn = isEmbeddedEligibleAndOptedIn(embeddedPair)
        val source = SharedKeyPolicy.resolveActiveSource(
            userSharedKey = userKey,
            embeddedSharedKey = embeddedPair?.first,
            embeddedOptedIn = embeddedOptedIn,
            enabled = settings.sharedKeyEnabled,
            apiBaseUrl = settings.apiBaseUrl,
        )
        val key = when (source) {
            JobAuthSource.USER -> null
            JobAuthSource.SHARED_KEY -> userKey
            JobAuthSource.EMBEDDED_SHARED -> embeddedPair?.first
        }
        return source to key
    }

    suspend fun resolveDispatchAuthSource(
        width: Int,
        height: Int,
        steps: Int,
        imageCount: Int = 1,
        inFlightEmbeddedCount: Int = 0,
    ): Triple<JobAuthSource, String?, SharedKeyLimitViolation?> {
        val settings = settingsStore.settings.first()
        val (activeSource, key) = resolveActiveGenerationAuth()
        if (!activeSource.isSharedKey || key == null) {
            return Triple(JobAuthSource.USER, null, null)
        }
        val metadata = _status.value.metadata ?: decodeMetadata(settings.sharedKeyMetadataJson)
        val serverViolation = SharedKeyPolicy.checkImageRequestLimits(
            metadata = metadata,
            width = width,
            height = height,
            steps = steps,
            imageCount = imageCount,
        )

        var combinedViolation = serverViolation
        if (activeSource == JobAuthSource.EMBEDDED_SHARED && embeddedLimits != null) {
            val embeddedPair = readEmbeddedKeyAndFingerprint()
            val fpState = embeddedPair?.let { getFingerprintState(it.second) } ?: EmbeddedSharedKeyFingerprintState()
            if (embeddedLimits.hasUseLimit && fpState.usesCount >= embeddedLimits.maxUses) {
                if (!fpState.removalNotified && embeddedPair != null) {
                    val exhaustedState = fpState.copy(removed = true, removalNotified = true)
                    saveFingerprintState(embeddedPair.second, exhaustedState)
                    emitUseLimitReachedNotice(metadata, embeddedLimits.maxUses)
                }
                return Triple(JobAuthSource.USER, null, null)
            }
            val appViolation = SharedKeyPolicy.checkEmbeddedAppLimits(
                limits = embeddedLimits,
                usesCount = fpState.usesCount,
                inFlightEmbeddedCount = inFlightEmbeddedCount,
            )
            if (appViolation != null) {
                val mergedReasons = (serverViolation?.reasons.orEmpty() + appViolation.reasons).distinct()
                combinedViolation = SharedKeyLimitViolation(mergedReasons)
            }
        }

        val target = SharedKeyPolicy.resolveDispatchAuthSource(
            activeSource = activeSource,
            violation = combinedViolation,
            autoOverflow = settings.sharedKeyAutoOverflow,
        ) ?: return Triple(activeSource, null, combinedViolation)
        return Triple(target, if (target.isSharedKey) key else null, combinedViolation)
    }

    /**
     * Atomically record a successful generation dispatch made with the embedded shared key.
     * Increments [EmbeddedSharedKeyFingerprintState.usesCount], marks `everUsed = true`, and
     * transitions off the embedded key with a one-time modal once `maxUses` is reached.
     */
    suspend fun recordEmbeddedKeyDispatched() = mutex.withLock {
        val embeddedPair = readEmbeddedKeyAndFingerprint() ?: return@withLock
        val (_, fingerprint) = embeddedPair
        val current = getFingerprintState(fingerprint)
        val nextUses = current.usesCount + 1
        val exhausted = embeddedLimits != null && embeddedLimits.hasUseLimit && nextUses >= embeddedLimits.maxUses
        val nextState = current.copy(
            everUsed = true,
            usesCount = nextUses,
            removed = current.removed || exhausted,
            removalNotified = if (exhausted) true else current.removalNotified,
        )
        saveFingerprintState(fingerprint, nextState)

        val settings = settingsStore.settings.first()
        val metadata = _status.value.metadata ?: decodeMetadata(settings.sharedKeyMetadataJson)
        if (exhausted && !current.removalNotified) {
            emitUseLimitReachedNotice(metadata, embeddedLimits!!.maxUses)
            _status.update {
                it.copy(
                    activeSource = if (it.hasUserSharedKey) JobAuthSource.SHARED_KEY else JobAuthSource.USER,
                    embeddedUsesCount = nextUses,
                    routineHealthyNotice = null,
                )
            }
        } else {
            val notice = if (embeddedLimits != null && _status.value.activeSource == JobAuthSource.EMBEDDED_SHARED) {
                SharedKeyPolicy.buildRoutineHealthyNotice(metadata, embeddedLimits, nextUses, clockMillis())
            } else {
                _status.value.routineHealthyNotice
            }
            _status.update {
                it.copy(
                    embeddedUsesCount = nextUses,
                    routineHealthyNotice = notice,
                )
            }
        }
    }

    private fun emitUseLimitReachedNotice(metadata: SharedKeyMetadata?, maxUses: Int) {
        val label = metadata?.displayName ?: "Embedded Shared Key"
        val dismissalKey = "${SharedKeyNoticeType.USE_LIMIT_REACHED.storageKey}|$label|$maxUses"
        _status.update {
            it.copy(
                pendingNotice = SharedKeyNotice(
                    type = SharedKeyNoticeType.USE_LIMIT_REACHED,
                    title = "Shared key use limit reached",
                    message = "You have used all $maxUses included generations for \"$label\". Future requests will use your personal or anonymous key.",
                    dismissalKey = dismissalKey,
                    source = JobAuthSource.EMBEDDED_SHARED,
                ),
            )
        }
    }

    fun checkLimits(
        width: Int,
        height: Int,
        steps: Int,
        imageCount: Int = 1,
        inFlightEmbeddedCount: Int = 0,
    ): SharedKeyLimitViolation? {
        val st = _status.value
        if (!st.isActiveForGeneration) return null
        val serverViolation = SharedKeyPolicy.checkImageRequestLimits(
            metadata = st.metadata,
            width = width,
            height = height,
            steps = steps,
            imageCount = imageCount,
        )
        if (!st.isEmbeddedActive) return serverViolation
        val appViolation = SharedKeyPolicy.checkEmbeddedAppLimits(
            limits = st.embeddedLimits,
            usesCount = st.embeddedUsesCount,
            inFlightEmbeddedCount = inFlightEmbeddedCount,
        )
        val merged = (serverViolation?.reasons.orEmpty() + appViolation?.reasons.orEmpty()).distinct()
        return if (merged.isEmpty()) null else SharedKeyLimitViolation(merged)
    }

    suspend fun validateActiveKeyOnStartup(): SharedKeyValidationResult? = mutex.withLock {
        try {
            val settings = settingsStore.settings.first()
            val userKey = readUserSharedKey()
            val embeddedPair = readEmbeddedKeyAndFingerprint()
            val isOfficial = SharedKeyPolicy.isOfficialEndpoint(settings.apiBaseUrl)

            if (!isOfficial) {
                retryEmbeddedStartupOnForeground = false
                onSettingsChanged(settings)
                return@withLock null
            }

            // User-entered shared key always takes priority over the embedded shared key.
            if (userKey != null) {
                retryEmbeddedStartupOnForeground = false
                return@withLock validateKeyInternal(
                    source = JobAuthSource.SHARED_KEY,
                    rawKey = userKey,
                    settings = settings,
                    persistUserKeyOnValid = false,
                )
            }

            if (embeddedPair != null) {
                return@withLock validateEmbeddedKeyOnStartupInternal(embeddedPair, settings)
            }

            retryEmbeddedStartupOnForeground = false
            onSettingsChanged(settings)
            null
        } finally {
            startupCheckSettled = true
            _status.update { it.copy(awaitingFirstRunEmbeddedCheck = false) }
        }
    }

    suspend fun retryPendingEmbeddedPromptIfNeeded(): SharedKeyValidationResult? {
        if (!retryEmbeddedStartupOnForeground) return null
        return validateActiveKeyOnStartup()
    }

    suspend fun enableEmbeddedSharedKey(): SharedKeyValidationResult? = mutex.withLock {
        val embeddedPair = readEmbeddedKeyAndFingerprint() ?: return@withLock null
        val (rawKey, fingerprint) = embeddedPair
        val current = getFingerprintState(fingerprint)
        if (isEmbeddedPermanentlyRemoved(current)) {
            onSettingsChanged(settingsStore.settings.first())
            return@withLock null
        }
        val next = current.copy(prompted = true, optedIn = true)
        saveFingerprintState(fingerprint, next)
        retryEmbeddedStartupOnForeground = false
        val settings = settingsStore.settings.first()
        if (!SharedKeyPolicy.isOfficialEndpoint(settings.apiBaseUrl)) {
            onSettingsChanged(settings)
            return@withLock SharedKeyValidationResult.TransientError(
                message = "Shared keys are only active on the official AI Horde server (aihorde.net).",
            )
        }
        return@withLock validateEmbeddedKeyOnStartupInternal(embeddedPair, settings).also {
            startupCheckSettled = true
            _status.update { st -> st.copy(awaitingFirstRunEmbeddedCheck = false, pendingEmbeddedOptIn = null) }
            if (it is SharedKeyValidationResult.TransientError) {
                val activeSource = SharedKeyPolicy.resolveActiveSource(
                    userSharedKey = readUserSharedKey(),
                    embeddedSharedKey = rawKey,
                    embeddedOptedIn = true,
                    enabled = settings.sharedKeyEnabled,
                    apiBaseUrl = settings.apiBaseUrl,
                )
                _status.update { st ->
                    st.copy(
                        activeSource = activeSource,
                        hasBundledEmbeddedKey = true,
                        embeddedOptedIn = true,
                        embeddedLimits = if (activeSource == JobAuthSource.EMBEDDED_SHARED) {
                            embeddedLimits ?: EmbeddedSharedKeyLimits()
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }

    private suspend fun validateEmbeddedKeyOnStartupInternal(
        embeddedPair: Pair<String, String>,
        settings: AppSettings,
    ): SharedKeyValidationResult? {
        val (rawKey, fingerprint) = embeddedPair
        val fpState = getFingerprintState(fingerprint)
        val useExternalOptIn = embeddedOptedInProvider != null

        // Already known dead and handled.
        if (!useExternalOptIn && fpState.removed) {
            retryEmbeddedStartupOnForeground = false
            onSettingsChanged(settings)
            return null
        }
        // User explicitly declined this fingerprint -> stay quiet.
        if (!useExternalOptIn && fpState.prompted && !fpState.optedIn) {
            retryEmbeddedStartupOnForeground = false
            onSettingsChanged(settings)
            return null
        }
        // External opt-in hook (used when caller manages opt-in state outside DataStore).
        if (useExternalOptIn && !embeddedOptedInProvider.invoke()) {
            retryEmbeddedStartupOnForeground = false
            onSettingsChanged(settings)
            return null
        }

        val now = clockMillis()
        _status.update {
            it.copy(
                isValidating = true,
                lastValidationError = null,
                hasBundledEmbeddedKey = true,
            )
        }
        val fetchTimeoutMs = if (!useExternalOptIn && !fpState.prompted) FIRST_RUN_FETCH_TIMEOUT_MS else 0L
        val apiResult = if (fetchTimeoutMs > 0L) {
            try {
                withTimeout(fetchTimeoutMs) {
                    runCatchingCancellable {
                        hordeApi.getSharedKeyWithKey(id = rawKey, apiKey = rawKey, bypassCache = "1")
                    }
                }
            } catch (_: TimeoutCancellationException) {
                Result.failure(SocketTimeoutException("Timed out checking included shared key."))
            }
        } else {
            runCatchingCancellable {
                hordeApi.getSharedKeyWithKey(id = rawKey, apiKey = rawKey, bypassCache = "1")
            }
        }

        val dto = apiResult.getOrNull()
        if (dto != null) {
            val metadata = SharedKeyMetadata.fromDto(dto, validatedAtMillis = now)
            val expired = SharedKeyPolicy.isExpired(metadata.expiry, now)
            val depleted = SharedKeyPolicy.isDepleted(metadata)
            if (expired || depleted) {
                val reason = if (expired) {
                    "The embedded shared key \"${metadata.displayName}\" has expired."
                } else {
                    "The embedded shared key \"${metadata.displayName}\" has no remaining kudos."
                }
                handleEmbeddedKeyDead(
                    fingerprint = fingerprint,
                    fpState = fpState,
                    metadata = metadata,
                    noticeType = SharedKeyNoticeType.EXPIRED,
                    reason = reason,
                )
                return SharedKeyValidationResult.Expired(metadata = metadata, reason = reason)
            }

            settingsStore.setSharedKeyMetadataJson(encodeMetadata(metadata))
            val limits = embeddedLimits ?: EmbeddedSharedKeyLimits()

            // First-run prompt (before onboarding login/API key step) OR new fingerprint update prompt.
            if (!useExternalOptIn && !fpState.prompted) {
                val prompt = EmbeddedSharedKeyOptInPrompt(
                    metadata = metadata,
                    expiryDaysLabel = SharedKeyPolicy.formatDaysRemaining(metadata.expiry, now),
                    maxConcurrent = limits.maxConcurrent,
                    maxUses = limits.maxUses,
                    remainingUses = limits.remainingUses(fpState.usesCount),
                    isUpdateForExistingUser = settings.onboardingCompleted,
                )
                _status.update {
                    it.copy(
                        hasUserSharedKey = false,
                        activeSource = JobAuthSource.USER,
                        enabled = settings.sharedKeyEnabled,
                        autoOverflow = settings.sharedKeyAutoOverflow,
                        isOfficialEndpoint = true,
                        metadata = metadata,
                        isValidating = false,
                        lastValidationError = null,
                        embeddedLimits = limits,
                        embeddedUsesCount = fpState.usesCount,
                        pendingEmbeddedOptIn = prompt,
                        hasBundledEmbeddedKey = true,
                        embeddedOptedIn = false,
                        embeddedRemoved = false,
                        awaitingFirstRunEmbeddedCheck = false,
                    )
                }
                retryEmbeddedStartupOnForeground = false
                return SharedKeyValidationResult.Valid(
                    metadata = metadata,
                    expiringWithin24h = SharedKeyPolicy.isExpiringWithin24Hours(metadata.expiry, now),
                )
            }

            // Opted-in embedded key: check maxUses cutoff first.
            if (!useExternalOptIn && limits.hasUseLimit && fpState.usesCount >= limits.maxUses) {
                if (!fpState.removalNotified) {
                    saveFingerprintState(fingerprint, fpState.copy(removed = true, removalNotified = true))
                    emitUseLimitReachedNotice(metadata, limits.maxUses)
                }
                _status.update {
                    it.copy(
                        activeSource = JobAuthSource.USER,
                        metadata = metadata,
                        isValidating = false,
                        embeddedLimits = limits,
                        embeddedUsesCount = fpState.usesCount,
                        routineHealthyNotice = null,
                    )
                }
                return SharedKeyValidationResult.Valid(metadata = metadata, expiringWithin24h = false)
            }

            val expiringSoon = SharedKeyPolicy.isExpiringWithin24Hours(metadata.expiry, now)
            val dismissalKey = SharedKeyPolicy.buildDismissalKey(SharedKeyNoticeType.EXPIRING_WITHIN_24H, metadata)
            val alreadyDismissed = settings.sharedKeyNoticeDismissedKey == dismissalKey
            val urgentNotice = if (expiringSoon && !alreadyDismissed) {
                SharedKeyNotice(
                    type = SharedKeyNoticeType.EXPIRING_WITHIN_24H,
                    title = "Shared key expiring soon",
                    message = "Your shared key \"${metadata.displayName}\" expires soon (${SharedKeyPolicy.formatExpiryCountdown(metadata.expiry, now)}).",
                    dismissalKey = dismissalKey,
                    source = JobAuthSource.EMBEDDED_SHARED,
                )
            } else {
                null
            }
            val routineNotice = if (!expiringSoon && settings.sharedKeyEnabled) {
                SharedKeyPolicy.buildRoutineHealthyNotice(metadata, limits, fpState.usesCount, now)
            } else {
                null
            }
            val activeSource = SharedKeyPolicy.resolveActiveSource(
                userSharedKey = null,
                embeddedSharedKey = rawKey,
                embeddedOptedIn = true,
                enabled = settings.sharedKeyEnabled,
                apiBaseUrl = settings.apiBaseUrl,
            )
            _status.update {
                it.copy(
                    hasUserSharedKey = false,
                    activeSource = activeSource,
                    enabled = settings.sharedKeyEnabled,
                    autoOverflow = settings.sharedKeyAutoOverflow,
                    isOfficialEndpoint = true,
                    metadata = metadata,
                    isValidating = false,
                    lastValidationError = null,
                    embeddedLimits = limits,
                    embeddedUsesCount = fpState.usesCount,
                    pendingNotice = urgentNotice ?: it.pendingNotice,
                    routineHealthyNotice = routineNotice,
                    hasBundledEmbeddedKey = true,
                    embeddedOptedIn = true,
                    embeddedRemoved = false,
                    awaitingFirstRunEmbeddedCheck = false,
                )
            }
            retryEmbeddedStartupOnForeground = false
            return SharedKeyValidationResult.Valid(metadata = metadata, expiringWithin24h = expiringSoon)
        }

        val err = apiResult.exceptionOrNull()
        if (err is CancellationException) throw err
        val code = (err as? HttpException)?.code()
        if (code == 401 || code == 403 || code == 404) {
            retryEmbeddedStartupOnForeground = false
            val reason = "The embedded shared key is no longer available on AI Horde (HTTP $code)."
            handleEmbeddedKeyDead(
                fingerprint = fingerprint,
                fpState = fpState,
                metadata = _status.value.metadata,
                noticeType = SharedKeyNoticeType.INVALIDATED,
                reason = reason,
            )
            return SharedKeyValidationResult.Invalidated(httpCode = code, reason = reason)
        }

        // Preserve existing state on transient errors (offline/timeout/429/5xx).
        retryEmbeddedStartupOnForeground = !useExternalOptIn && !fpState.prompted && !fpState.removed
        val message = err?.message?.takeIf { it.isNotBlank() } ?: "Unable to reach AI Horde to validate shared key."
        _status.update {
            it.copy(
                isValidating = false,
                lastValidationError = message,
                hasBundledEmbeddedKey = true,
                awaitingFirstRunEmbeddedCheck = false,
            )
        }
        return SharedKeyValidationResult.TransientError(message = message, httpCode = code)
    }

    private suspend fun handleEmbeddedKeyDead(
        fingerprint: String,
        fpState: EmbeddedSharedKeyFingerprintState,
        metadata: SharedKeyMetadata?,
        noticeType: SharedKeyNoticeType,
        reason: String,
    ) {
        val shouldNotify = fpState.everUsed && !fpState.removalNotified
        if (embeddedOptedInProvider == null) {
            saveFingerprintState(
                fingerprint,
                fpState.copy(
                    removed = true,
                    removalNotified = fpState.removalNotified || shouldNotify,
                ),
            )
        }
        onEmbeddedKeyInvalidated(reason)
        val dismissalKey = SharedKeyPolicy.buildDismissalKey(noticeType, metadata)
        val notice = if (shouldNotify) {
            SharedKeyNotice(
                type = noticeType,
                title = if (noticeType == SharedKeyNoticeType.EXPIRED) {
                    "Shared key expired"
                } else {
                    "Shared key invalidated"
                },
                message = "$reason Future requests will use your personal or anonymous key.",
                dismissalKey = dismissalKey,
                source = JobAuthSource.EMBEDDED_SHARED,
            )
        } else {
            null
        }
        _status.update {
            it.copy(
                activeSource = if (it.hasUserSharedKey) JobAuthSource.SHARED_KEY else JobAuthSource.USER,
                isValidating = false,
                pendingEmbeddedOptIn = null,
                routineHealthyNotice = null,
                pendingNotice = notice ?: it.pendingNotice,
            )
        }
    }

    suspend fun respondToEmbeddedOptIn(accept: Boolean) = mutex.withLock {
        val embeddedPair = readEmbeddedKeyAndFingerprint() ?: run {
            _status.update { it.copy(pendingEmbeddedOptIn = null) }
            return@withLock
        }
        val (rawKey, fingerprint) = embeddedPair
        val current = getFingerprintState(fingerprint)
        val next = current.copy(prompted = true, optedIn = accept)
        saveFingerprintState(fingerprint, next)

        val settings = settingsStore.settings.first()
        val metadata = _status.value.metadata ?: decodeMetadata(settings.sharedKeyMetadataJson)
        val limits = embeddedLimits ?: EmbeddedSharedKeyLimits()
        val now = clockMillis()

        val activeSource = if (accept) {
            SharedKeyPolicy.resolveActiveSource(
                userSharedKey = readUserSharedKey(),
                embeddedSharedKey = rawKey,
                embeddedOptedIn = true,
                enabled = settings.sharedKeyEnabled,
                apiBaseUrl = settings.apiBaseUrl,
            )
        } else {
            if (readUserSharedKey() != null && settings.sharedKeyEnabled && SharedKeyPolicy.isOfficialEndpoint(settings.apiBaseUrl)) {
                JobAuthSource.SHARED_KEY
            } else {
                JobAuthSource.USER
            }
        }

        val expiringSoon = accept && metadata != null && SharedKeyPolicy.isExpiringWithin24Hours(metadata.expiry, now)
        val urgentNotice = if (expiringSoon && metadata != null) {
            SharedKeyNotice(
                type = SharedKeyNoticeType.EXPIRING_WITHIN_24H,
                title = "Shared key expiring soon",
                message = "Your shared key \"${metadata.displayName}\" expires soon (${SharedKeyPolicy.formatExpiryCountdown(metadata.expiry, now)}).",
                dismissalKey = SharedKeyPolicy.buildDismissalKey(SharedKeyNoticeType.EXPIRING_WITHIN_24H, metadata),
                source = JobAuthSource.EMBEDDED_SHARED,
            )
        } else {
            null
        }
        val routineNotice = if (accept && !expiringSoon && activeSource == JobAuthSource.EMBEDDED_SHARED) {
            SharedKeyPolicy.buildRoutineHealthyNotice(metadata, limits, next.usesCount, now)
        } else {
            null
        }

        _status.update {
            it.copy(
                activeSource = activeSource,
                pendingEmbeddedOptIn = null,
                embeddedLimits = if (activeSource == JobAuthSource.EMBEDDED_SHARED) limits else null,
                embeddedUsesCount = next.usesCount,
                pendingNotice = urgentNotice ?: it.pendingNotice,
                routineHealthyNotice = routineNotice,
                hasBundledEmbeddedKey = true,
                embeddedOptedIn = accept,
                embeddedRemoved = isEmbeddedPermanentlyRemoved(next),
                awaitingFirstRunEmbeddedCheck = false,
            )
        }
    }

    /**
     * Validate and save a user-entered shared key (write-only).
     * Never exposes the entered key string in returned state or UI.
     */
    suspend fun saveUserSharedKey(rawInput: String): SharedKeyValidationResult = mutex.withLock {
        val cleanKey = rawInput.trim()
        if (cleanKey.isEmpty()) {
            return@withLock SharedKeyValidationResult.Invalidated(
                httpCode = 0,
                reason = "Enter a shared key ID.",
            )
        }
        val settings = settingsStore.settings.first()
        if (!SharedKeyPolicy.isOfficialEndpoint(settings.apiBaseUrl)) {
            return@withLock SharedKeyValidationResult.TransientError(
                message = "Shared keys are only validated against the official AI Horde server (aihorde.net).",
            )
        }
        validateKeyInternal(
            source = JobAuthSource.SHARED_KEY,
            rawKey = cleanKey,
            settings = settings,
            persistUserKeyOnValid = true,
        )
    }

    private suspend fun validateKeyInternal(
        source: JobAuthSource,
        rawKey: String,
        settings: AppSettings,
        persistUserKeyOnValid: Boolean,
    ): SharedKeyValidationResult {
        _status.update { it.copy(isValidating = true, lastValidationError = null) }
        val now = clockMillis()
        val apiResult = runCatchingCancellable {
            hordeApi.getSharedKeyWithKey(id = rawKey, apiKey = rawKey, bypassCache = "1")
        }

        val dto = apiResult.getOrNull()
        if (dto != null) {
            val metadata = SharedKeyMetadata.fromDto(dto, validatedAtMillis = now)
            if (SharedKeyPolicy.isExpired(metadata.expiry, now)) {
                val reason = "Shared key \"${metadata.displayName}\" has expired."
                handleKeyRemoved(source, reason, SharedKeyNoticeType.EXPIRED, metadata)
                return SharedKeyValidationResult.Expired(metadata = metadata, reason = reason)
            }

            if (persistUserKeyOnValid && source == JobAuthSource.SHARED_KEY) {
                settingsStore.setUserSharedKey(rawKey)
                cachedUserSharedKey = rawKey
                userSharedKeyLoaded = true
                settingsStore.setSharedKeyEnabled(true)
                settingsStore.setSharedKeyNoticeDismissedKey("")
                onInvalidateCacheCategory("sharedkeys")
            }
            settingsStore.setSharedKeyMetadataJson(encodeMetadata(metadata))

            val expiringSoon = SharedKeyPolicy.isExpiringWithin24Hours(metadata.expiry, now)
            val dismissalKey = SharedKeyPolicy.buildDismissalKey(SharedKeyNoticeType.EXPIRING_WITHIN_24H, metadata)
            val alreadyDismissed = !persistUserKeyOnValid && settings.sharedKeyNoticeDismissedKey == dismissalKey
            val notice = if (expiringSoon && !alreadyDismissed) {
                SharedKeyNotice(
                    type = SharedKeyNoticeType.EXPIRING_WITHIN_24H,
                    title = "Shared key expiring soon",
                    message = "Your shared key \"${metadata.displayName}\" expires soon (${SharedKeyPolicy.formatExpiryCountdown(metadata.expiry, now)}).",
                    dismissalKey = dismissalKey,
                    source = source,
                )
            } else {
                null
            }

            val updatedSettings = settingsStore.settings.first()
            val userKey = readUserSharedKey()
            val embeddedPair = readEmbeddedKeyAndFingerprint()
            val embeddedOptedIn = isEmbeddedEligibleAndOptedIn(embeddedPair)
            val activeSource = SharedKeyPolicy.resolveActiveSource(
                userSharedKey = userKey,
                embeddedSharedKey = embeddedPair?.first,
                embeddedOptedIn = embeddedOptedIn,
                enabled = updatedSettings.sharedKeyEnabled,
                apiBaseUrl = updatedSettings.apiBaseUrl,
            )

            _status.update {
                it.copy(
                    hasUserSharedKey = userKey != null,
                    activeSource = activeSource,
                    enabled = updatedSettings.sharedKeyEnabled,
                    autoOverflow = updatedSettings.sharedKeyAutoOverflow,
                    isOfficialEndpoint = SharedKeyPolicy.isOfficialEndpoint(updatedSettings.apiBaseUrl),
                    metadata = metadata,
                    isValidating = false,
                    lastValidationError = null,
                    embeddedLimits = if (activeSource == JobAuthSource.EMBEDDED_SHARED) embeddedLimits else null,
                    pendingNotice = notice ?: it.pendingNotice,
                    routineHealthyNotice = null,
                )
            }
            return SharedKeyValidationResult.Valid(metadata = metadata, expiringWithin24h = expiringSoon)
        }

        val err = apiResult.exceptionOrNull()
        if (err is CancellationException) throw err
        val code = (err as? HttpException)?.code()
        if (code == 401 || code == 403 || code == 404) {
            val reason = if (persistUserKeyOnValid) {
                "Shared key was rejected by AI Horde (HTTP $code)."
            } else {
                "Your shared key is no longer valid on AI Horde (HTTP $code) and has been deactivated."
            }
            if (!persistUserKeyOnValid) {
                handleKeyRemoved(source, reason, SharedKeyNoticeType.INVALIDATED, _status.value.metadata)
            } else {
                _status.update { it.copy(isValidating = false, lastValidationError = reason) }
            }
            return SharedKeyValidationResult.Invalidated(httpCode = code, reason = reason)
        }

        val message = err?.message?.takeIf { it.isNotBlank() } ?: "Unable to reach AI Horde to validate shared key."
        _status.update { it.copy(isValidating = false, lastValidationError = message) }
        return SharedKeyValidationResult.TransientError(message = message, httpCode = code)
    }

    private suspend fun handleKeyRemoved(
        source: JobAuthSource,
        reason: String,
        noticeType: SharedKeyNoticeType,
        metadata: SharedKeyMetadata?,
    ) {
        if (source == JobAuthSource.SHARED_KEY) {
            settingsStore.clearUserSharedKey()
            cachedUserSharedKey = null
            userSharedKeyLoaded = true
            settingsStore.setSharedKeyMetadataJson("")
            onInvalidateCacheCategory("sharedkeys")
        } else if (source == JobAuthSource.EMBEDDED_SHARED) {
            onEmbeddedKeyInvalidated(reason)
        }
        val settings = settingsStore.settings.first()
        val userKey = readUserSharedKey()
        val embeddedPair = readEmbeddedKeyAndFingerprint()
        val embeddedOptedIn = isEmbeddedEligibleAndOptedIn(embeddedPair)
        val nextSource = SharedKeyPolicy.resolveActiveSource(
            userSharedKey = userKey,
            embeddedSharedKey = embeddedPair?.first,
            embeddedOptedIn = embeddedOptedIn,
            enabled = settings.sharedKeyEnabled,
            apiBaseUrl = settings.apiBaseUrl,
        )
        val dismissalKey = SharedKeyPolicy.buildDismissalKey(noticeType, metadata)
        _status.update {
            it.copy(
                hasUserSharedKey = userKey != null,
                activeSource = nextSource,
                metadata = if (nextSource.isSharedKey) it.metadata else null,
                isValidating = false,
                lastValidationError = null,
                embeddedLimits = if (nextSource == JobAuthSource.EMBEDDED_SHARED) embeddedLimits else null,
                pendingNotice = SharedKeyNotice(
                    type = noticeType,
                    title = if (noticeType == SharedKeyNoticeType.EXPIRED) {
                        "Shared key expired"
                    } else {
                        "Shared key invalidated"
                    },
                    message = reason,
                    dismissalKey = dismissalKey,
                    source = source,
                ),
            )
        }
        if (source == JobAuthSource.SHARED_KEY &&
            embeddedPair != null &&
            SharedKeyPolicy.isOfficialEndpoint(settings.apiBaseUrl)
        ) {
            validateEmbeddedKeyOnStartupInternal(embeddedPair, settings)
        }
    }

    suspend fun clearUserSharedKey() = mutex.withLock {
        settingsStore.clearUserSharedKey()
        cachedUserSharedKey = null
        userSharedKeyLoaded = true
        settingsStore.setSharedKeyMetadataJson("")
        settingsStore.setSharedKeyNoticeDismissedKey("")
        onInvalidateCacheCategory("sharedkeys")

        val settings = settingsStore.settings.first()
        val embeddedPair = readEmbeddedKeyAndFingerprint()
        val embeddedOptedIn = isEmbeddedEligibleAndOptedIn(embeddedPair)
        val nextSource = SharedKeyPolicy.resolveActiveSource(
            userSharedKey = null,
            embeddedSharedKey = embeddedPair?.first,
            embeddedOptedIn = embeddedOptedIn,
            enabled = settings.sharedKeyEnabled,
            apiBaseUrl = settings.apiBaseUrl,
        )
        _status.update {
            it.copy(
                hasUserSharedKey = false,
                activeSource = nextSource,
                metadata = null,
                lastValidationError = null,
                embeddedLimits = if (nextSource == JobAuthSource.EMBEDDED_SHARED) embeddedLimits else null,
                pendingNotice = null,
                routineHealthyNotice = null,
            )
        }
        if (embeddedPair != null && SharedKeyPolicy.isOfficialEndpoint(settings.apiBaseUrl)) {
            validateEmbeddedKeyOnStartupInternal(embeddedPair, settings)
        }
    }

    suspend fun setEnabled(enabled: Boolean) {
        settingsStore.setSharedKeyEnabled(enabled)
        val settings = settingsStore.settings.first().copy(sharedKeyEnabled = enabled)
        onSettingsChanged(settings)
    }

    suspend fun setAutoOverflow(enabled: Boolean) {
        settingsStore.setSharedKeyAutoOverflow(enabled)
        val settings = settingsStore.settings.first().copy(sharedKeyAutoOverflow = enabled)
        onSettingsChanged(settings)
    }

    suspend fun dismissPendingNotice() {
        val current = _status.value.pendingNotice
        if (current != null && current.type == SharedKeyNoticeType.EXPIRING_WITHIN_24H) {
            settingsStore.setSharedKeyNoticeDismissedKey(current.dismissalKey)
        }
        _status.update { it.copy(pendingNotice = null) }
    }

    fun dismissRoutineHealthyNotice() {
        _status.update { it.copy(routineHealthyNotice = null) }
    }

    companion object {
        private const val MAX_TRACKED_FINGERPRINTS = 16
        private const val FIRST_RUN_FETCH_TIMEOUT_MS = 5_000L
    }
}
