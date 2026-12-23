package net.hordeslop.studio.data.remote

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.SettingsDataStore
import net.hordeslop.studio.domain.ActiveSharedKeyStatus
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
 * expiry/invalidation notices, limit checks, and per-job key routing.
 *
 * Designed for direct reuse by build-time embedded shared keys (#529) via [embeddedKeyProvider]
 * and [embeddedOptedInProvider]. The raw shared key secret is never exposed in [status].
 */
class SharedKeyManager(
    private val settingsStore: SettingsDataStore,
    private val hordeApi: HordeApiService,
    private val json: Json = HordeJson.lenient,
    private val embeddedKeyProvider: suspend () -> String? = { null },
    private val embeddedOptedInProvider: suspend () -> Boolean = { false },
    private val onEmbeddedKeyInvalidated: suspend (String) -> Unit = {},
    private val onInvalidateCacheCategory: (String) -> Unit = {},
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
) {
    private val mutex = Mutex()

    @Volatile
    private var cachedUserSharedKey: String? = null

    @Volatile
    private var userSharedKeyLoaded: Boolean = false

    private val _status = MutableStateFlow(ActiveSharedKeyStatus())
    val status: StateFlow<ActiveSharedKeyStatus> = _status.asStateFlow()

    private suspend fun readUserSharedKey(): String? {
        if (!userSharedKeyLoaded) {
            cachedUserSharedKey = settingsStore.getUserSharedKey()
            userSharedKeyLoaded = true
        }
        return cachedUserSharedKey?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun decodeMetadata(raw: String): SharedKeyMetadata? {
        if (raw.isBlank()) return null
        return runCatching {
            json.decodeFromString(SharedKeyMetadata.serializer(), raw)
        }.getOrNull()
    }

    private fun encodeMetadata(metadata: SharedKeyMetadata?): String =
        if (metadata == null) "" else json.encodeToString(SharedKeyMetadata.serializer(), metadata)

    suspend fun onSettingsChanged(settings: AppSettings) {
        val userKey = readUserSharedKey()
        val embeddedKey = embeddedKeyProvider()?.trim()?.takeIf { it.isNotEmpty() }
        val embeddedOptedIn = embeddedOptedInProvider()
        val activeSource = SharedKeyPolicy.resolveActiveSource(
            userSharedKey = userKey,
            embeddedSharedKey = embeddedKey,
            embeddedOptedIn = embeddedOptedIn,
            enabled = settings.sharedKeyEnabled,
            apiBaseUrl = settings.apiBaseUrl,
        )
        val cachedMeta = decodeMetadata(settings.sharedKeyMetadataJson)
        _status.update { prev ->
            prev.copy(
                hasUserSharedKey = userKey != null,
                activeSource = activeSource,
                enabled = settings.sharedKeyEnabled,
                autoOverflow = settings.sharedKeyAutoOverflow,
                isOfficialEndpoint = SharedKeyPolicy.isOfficialEndpoint(settings.apiBaseUrl),
                metadata = if (userKey != null || (embeddedOptedIn && embeddedKey != null)) {
                    cachedMeta ?: prev.metadata
                } else {
                    null
                },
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
        val embeddedKey = embeddedKeyProvider()?.trim()?.takeIf { it.isNotEmpty() }
        val embeddedOptedIn = embeddedOptedInProvider()
        val source = SharedKeyPolicy.resolveActiveSource(
            userSharedKey = userKey,
            embeddedSharedKey = embeddedKey,
            embeddedOptedIn = embeddedOptedIn,
            enabled = settings.sharedKeyEnabled,
            apiBaseUrl = settings.apiBaseUrl,
        )
        val key = when (source) {
            JobAuthSource.USER -> null
            JobAuthSource.SHARED_KEY -> userKey
            JobAuthSource.EMBEDDED_SHARED -> embeddedKey
        }
        return source to key
    }

    suspend fun resolveDispatchAuthSource(
        width: Int,
        height: Int,
        steps: Int,
        imageCount: Int = 1,
    ): Triple<JobAuthSource, String?, SharedKeyLimitViolation?> {
        val settings = settingsStore.settings.first()
        val (activeSource, key) = resolveActiveGenerationAuth()
        if (!activeSource.isSharedKey || key == null) {
            return Triple(JobAuthSource.USER, null, null)
        }
        val metadata = _status.value.metadata ?: decodeMetadata(settings.sharedKeyMetadataJson)
        val violation = SharedKeyPolicy.checkImageRequestLimits(
            metadata = metadata,
            width = width,
            height = height,
            steps = steps,
            imageCount = imageCount,
        )
        val target = SharedKeyPolicy.resolveDispatchAuthSource(
            activeSource = activeSource,
            violation = violation,
            autoOverflow = settings.sharedKeyAutoOverflow,
        ) ?: return Triple(activeSource, null, violation)
        return Triple(target, if (target.isSharedKey) key else null, violation)
    }

    fun checkLimits(
        width: Int,
        height: Int,
        steps: Int,
        imageCount: Int = 1,
    ): SharedKeyLimitViolation? {
        val st = _status.value
        if (!st.isActiveForGeneration) return null
        return SharedKeyPolicy.checkImageRequestLimits(
            metadata = st.metadata,
            width = width,
            height = height,
            steps = steps,
            imageCount = imageCount,
        )
    }

    suspend fun validateActiveKeyOnStartup(): SharedKeyValidationResult? = mutex.withLock {
        val settings = settingsStore.settings.first()
        val userKey = readUserSharedKey()
        val embeddedKey = embeddedKeyProvider()?.trim()?.takeIf { it.isNotEmpty() }
        val embeddedOptedIn = embeddedOptedInProvider()
        val isOfficial = SharedKeyPolicy.isOfficialEndpoint(settings.apiBaseUrl)

        val candidate: Pair<JobAuthSource, String>? = when {
            userKey != null -> JobAuthSource.SHARED_KEY to userKey
            embeddedOptedIn && embeddedKey != null -> JobAuthSource.EMBEDDED_SHARED to embeddedKey
            else -> null
        }

        if (candidate == null) {
            onSettingsChanged(settings)
            return@withLock null
        }
        if (!isOfficial) {
            onSettingsChanged(settings)
            return@withLock null
        }

        val (source, key) = candidate
        validateKeyInternal(source = source, rawKey = key, settings = settings, persistUserKeyOnValid = false)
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
            val embeddedKey = embeddedKeyProvider()?.trim()?.takeIf { it.isNotEmpty() }
            val embeddedOptedIn = embeddedOptedInProvider()
            val activeSource = SharedKeyPolicy.resolveActiveSource(
                userSharedKey = userKey,
                embeddedSharedKey = embeddedKey,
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
                    pendingNotice = notice ?: it.pendingNotice,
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

        // Preserve any existing valid key & cached metadata on transient errors (offline/timeout/429/5xx).
        val message = err?.message?.takeIf { it.isNotBlank() } ?: "Unable to reach AI Horde to validate shared key."
        _status.update {
            it.copy(
                isValidating = false,
                lastValidationError = message,
            )
        }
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
        val embeddedKey = embeddedKeyProvider()?.trim()?.takeIf { it.isNotEmpty() }
        val embeddedOptedIn = embeddedOptedInProvider()
        val nextSource = SharedKeyPolicy.resolveActiveSource(
            userSharedKey = userKey,
            embeddedSharedKey = embeddedKey,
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
        // If user key was cleared/expired and an opted-in embedded key can resume, validate it.
        if (source == JobAuthSource.SHARED_KEY &&
            nextSource == JobAuthSource.EMBEDDED_SHARED &&
            embeddedKey != null &&
            SharedKeyPolicy.isOfficialEndpoint(settings.apiBaseUrl)
        ) {
            validateKeyInternal(
                source = JobAuthSource.EMBEDDED_SHARED,
                rawKey = embeddedKey,
                settings = settings,
                persistUserKeyOnValid = false,
            )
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
        val embeddedKey = embeddedKeyProvider()?.trim()?.takeIf { it.isNotEmpty() }
        val embeddedOptedIn = embeddedOptedInProvider()
        val nextSource = SharedKeyPolicy.resolveActiveSource(
            userSharedKey = null,
            embeddedSharedKey = embeddedKey,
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
                pendingNotice = null,
            )
        }
        if (nextSource == JobAuthSource.EMBEDDED_SHARED &&
            embeddedKey != null &&
            SharedKeyPolicy.isOfficialEndpoint(settings.apiBaseUrl)
        ) {
            validateKeyInternal(
                source = JobAuthSource.EMBEDDED_SHARED,
                rawKey = embeddedKey,
                settings = settings,
                persistUserKeyOnValid = false,
            )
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
}
