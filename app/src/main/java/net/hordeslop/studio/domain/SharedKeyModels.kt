package net.hordeslop.studio.domain

import kotlinx.serialization.Serializable
import net.hordeslop.studio.data.remote.SharedKeyDto
import java.net.URI
import java.security.MessageDigest
import java.util.Locale

/**
 * Lightweight non-secret tag stored on each generation job so individual polling, harvesting,
 * and cancellation requests route with the matching credential source.
 */
enum class JobAuthSource(val storageKey: String) {
    USER("user"),
    SHARED_KEY("shared_key"),
    EMBEDDED_SHARED("embedded_shared"),
    ;

    val isSharedKey: Boolean
        get() = this == SHARED_KEY || this == EMBEDDED_SHARED

    companion object {
        fun fromStorage(raw: String?): JobAuthSource = when (raw?.trim()?.lowercase(Locale.US)) {
            SHARED_KEY.storageKey -> SHARED_KEY
            EMBEDDED_SHARED.storageKey -> EMBEDDED_SHARED
            else -> USER
        }
    }
}

/**
 * Non-secret metadata cached locally for the currently configured shared key.
 * The raw shared key secret is never stored here or exposed to UI state.
 */
@Serializable
data class SharedKeyMetadata(
    val name: String = "",
    val username: String = "",
    val remainingKudos: Long = 0L,
    val totalKudos: Long = 0L,
    val utilized: Long = 0L,
    val expiry: String? = null,
    val maxImagePixels: Long = -1L,
    val maxImageSteps: Int = -1,
    val maxTextTokens: Int = -1,
    val lastValidatedAtMillis: Long = 0L,
) {
    val isUnlimitedKudos: Boolean
        get() = totalKudos < 0L || remainingKudos < 0L

    val displayName: String
        get() = name.trim().ifBlank { "Shared Key" }

    val displayOwner: String
        get() = username.trim().ifBlank { "Unknown owner" }

    val tooltipText: String
        get() {
            val cleanName = name.trim()
            val cleanOwner = username.trim()
            return when {
                cleanName.isNotEmpty() && cleanOwner.isNotEmpty() -> "$cleanName — by $cleanOwner"
                cleanName.isNotEmpty() -> cleanName
                cleanOwner.isNotEmpty() -> "Shared Key — by $cleanOwner"
                else -> "Shared Key active"
            }
        }

    fun remainingKudosDisplay(): String =
        if (isUnlimitedKudos) "Unlimited" else "%,d kudos".format(Locale.US, remainingKudos.coerceAtLeast(0L))

    fun limitationSummaryLines(nowMillis: Long = System.currentTimeMillis()): List<String> {
        val lines = mutableListOf<String>()
        if (maxImagePixels > 0L) {
            val side = kotlin.math.sqrt(maxImagePixels.toDouble()).toInt()
            lines += "Max image pixels: %,d (~%d×%d)".format(Locale.US, maxImagePixels, side, side)
        } else {
            lines += "Max image pixels: Unlimited"
        }
        if (maxImageSteps > 0) {
            lines += "Max image steps: $maxImageSteps"
        } else {
            lines += "Max image steps: Unlimited"
        }
        if (maxTextTokens > 0) {
            lines += "Max text tokens: %,d".format(Locale.US, maxTextTokens)
        } else {
            lines += "Max text tokens: Unlimited"
        }
        lines += "Expiry: ${SharedKeyPolicy.formatExpiryCountdown(expiry, nowMillis)}"
        return lines
    }

    companion object {
        fun fromDto(dto: SharedKeyDto, validatedAtMillis: Long = System.currentTimeMillis()): SharedKeyMetadata {
            val remaining = if (dto.kudos < 0L) -1L else (dto.kudos - dto.utilized).coerceAtLeast(0L)
            return SharedKeyMetadata(
                name = dto.name.trim(),
                username = dto.username.trim(),
                remainingKudos = remaining,
                totalKudos = dto.kudos,
                utilized = dto.utilized,
                expiry = dto.expiry?.trim()?.takeIf { it.isNotEmpty() },
                maxImagePixels = dto.maxImagePixels,
                maxImageSteps = dto.maxImageSteps,
                maxTextTokens = dto.maxTextTokens,
                lastValidatedAtMillis = validatedAtMillis,
            )
        }
    }
}

enum class SharedKeyNoticeType(val storageKey: String) {
    EXPIRED("expired"),
    INVALIDATED("invalidated"),
    EXPIRING_WITHIN_24H("expiring_24h"),
    USE_LIMIT_REACHED("use_limit_reached"),
}

data class SharedKeyNotice(
    val type: SharedKeyNoticeType,
    val title: String,
    val message: String,
    val dismissalKey: String,
    val source: JobAuthSource = JobAuthSource.SHARED_KEY,
)

sealed interface SharedKeyValidationResult {
    data class Valid(
        val metadata: SharedKeyMetadata,
        val expiringWithin24h: Boolean,
    ) : SharedKeyValidationResult

    data class Expired(
        val metadata: SharedKeyMetadata?,
        val reason: String,
    ) : SharedKeyValidationResult

    data class Invalidated(
        val httpCode: Int,
        val reason: String,
    ) : SharedKeyValidationResult

    data class TransientError(
        val message: String,
        val httpCode: Int? = null,
    ) : SharedKeyValidationResult
}

data class SharedKeyLimitViolation(
    val reasons: List<String>,
) {
    val message: String
        get() = if (reasons.isEmpty()) {
            ""
        } else {
            "Current request exceeds shared key limits: ${reasons.joinToString("; ")}."
        }
}

/**
 * Snapshot exposed to UI for active shared key state. Never contains the secret key string.
 */
data class ActiveSharedKeyStatus(
    val hasUserSharedKey: Boolean = false,
    val activeSource: JobAuthSource = JobAuthSource.USER,
    val enabled: Boolean = true,
    val autoOverflow: Boolean = false,
    val isOfficialEndpoint: Boolean = true,
    val metadata: SharedKeyMetadata? = null,
    val isValidating: Boolean = false,
    val lastValidationError: String? = null,
    val pendingNotice: SharedKeyNotice? = null,
    val embeddedLimits: EmbeddedSharedKeyLimits? = null,
    val embeddedUsesCount: Int = 0,
    val pendingEmbeddedOptIn: EmbeddedSharedKeyOptInPrompt? = null,
    val routineHealthyNotice: String? = null,
    val hasBundledEmbeddedKey: Boolean = false,
    val embeddedOptedIn: Boolean = false,
    val embeddedRemoved: Boolean = false,
    val awaitingFirstRunEmbeddedCheck: Boolean = false,
) {
    val isActiveForGeneration: Boolean
        get() = activeSource.isSharedKey

    val isEmbeddedActive: Boolean
        get() = activeSource == JobAuthSource.EMBEDDED_SHARED

    val embeddedRemainingUses: Int?
        get() = embeddedLimits?.remainingUses(embeddedUsesCount)

    val buttonTooltip: String
        get() = when {
            isActiveForGeneration && metadata != null -> metadata.tooltipText
            isActiveForGeneration -> "Shared Key active"
            hasUserSharedKey && !isOfficialEndpoint -> "Shared Key paused (custom server)"
            hasUserSharedKey && !enabled -> "Shared Key disabled — tap to manage"
            hasBundledEmbeddedKey && !embeddedOptedIn && !embeddedRemoved -> "Included shared key available — tap to configure"
            else -> "Configure Shared Key"
        }
}

/**
 * Pure policy helpers for dual-key routing, limit enforcement, expiry evaluation,
 * and endpoint checks. Safe for minSdk 24 (no java.time usage).
 */

/**
 * Per-device app-enforced limits for a build-time embedded shared key.
 * Never applies to anonymous, personal-key, or user-entered shared-key generations.
 */
data class EmbeddedSharedKeyLimits(
    val maxConcurrent: Int = SharedKeyPolicy.DEFAULT_EMBEDDED_MAX_CONCURRENT,
    val maxUses: Int = 0,
) {
    val hasUseLimit: Boolean
        get() = maxUses > 0

    fun remainingUses(usesCount: Int): Int? =
        if (maxUses > 0) (maxUses - usesCount).coerceAtLeast(0) else null

    fun summaryLines(usesCount: Int): List<String> = buildList {
        add("App concurrency cap: $maxConcurrent concurrent request${if (maxConcurrent == 1) "" else "s"}")
        if (maxUses > 0) {
            val left = (maxUses - usesCount).coerceAtLeast(0)
            add("Remaining uses: $left / $maxUses")
        } else {
            add("Remaining uses: Unlimited")
        }
    }
}

/**
 * Non-secret lifecycle state persisted strictly by SHA-256 fingerprint of the embedded key.
 * Rotating the embedded key produces a new fingerprint and resets onboarding/usage state cleanly.
 */
@Serializable
data class EmbeddedSharedKeyFingerprintState(
    val prompted: Boolean = false,
    val optedIn: Boolean = false,
    val everUsed: Boolean = false,
    val usesCount: Int = 0,
    val removed: Boolean = false,
    val removalNotified: Boolean = false,
)

data class EmbeddedSharedKeyOptInPrompt(
    val metadata: SharedKeyMetadata,
    val expiryDaysLabel: String,
    val maxConcurrent: Int,
    val maxUses: Int,
    val remainingUses: Int?,
    val isUpdateForExistingUser: Boolean,
)

object SharedKeyPolicy {
    const val MILLIS_PER_MINUTE: Long = 60_000L
    const val MILLIS_PER_HOUR: Long = 60L * MILLIS_PER_MINUTE
    const val MILLIS_PER_DAY: Long = 24L * MILLIS_PER_HOUR
    const val WARNING_WINDOW_MILLIS: Long = MILLIS_PER_DAY
    const val DEFAULT_EMBEDDED_MAX_CONCURRENT: Int = 5
    const val MIN_EMBEDDED_MAX_CONCURRENT: Int = 1
    const val MAX_EMBEDDED_MAX_CONCURRENT: Int = 30

    fun clampEmbeddedMaxConcurrent(raw: Int): Int =
        raw.coerceIn(MIN_EMBEDDED_MAX_CONCURRENT, MAX_EMBEDDED_MAX_CONCURRENT)

    fun clampEmbeddedMaxUses(raw: Int): Int = raw.coerceAtLeast(0)

    fun sha256Fingerprint(rawKey: String): String {
        val clean = rawKey.trim()
        if (clean.isEmpty()) return ""
        val digest = MessageDigest.getInstance("SHA-256").digest(clean.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(Locale.US, it) }
    }

    fun isDepleted(metadata: SharedKeyMetadata): Boolean =
        !metadata.isUnlimitedKudos && metadata.remainingKudos <= 0L

    fun formatDaysRemaining(isoExpiry: String?, nowMillis: Long = System.currentTimeMillis()): String {
        val raw = isoExpiry?.trim()?.takeIf { it.isNotEmpty() } ?: return "No expiration"
        val parsed = HordeManagementPolicy.parseIsoDateTimeMillis(raw) ?: return raw
        val diff = parsed - nowMillis
        if (diff <= 0L) return "Expired"
        val days = ((diff + MILLIS_PER_DAY - 1L) / MILLIS_PER_DAY).coerceAtLeast(1L)
        return if (days == 1L) "1 day remaining" else "$days days remaining"
    }

    fun buildRoutineHealthyNotice(
        metadata: SharedKeyMetadata?,
        limits: EmbeddedSharedKeyLimits,
        usesCount: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        val parts = mutableListOf<String>()
        parts += formatDaysRemaining(metadata?.expiry, nowMillis)
        parts += "up to ${limits.maxConcurrent} concurrent"
        if (limits.hasUseLimit) {
            val left = (limits.maxUses - usesCount).coerceAtLeast(0)
            parts += "$left/${limits.maxUses} uses left"
        }
        return "Shared key active: ${parts.joinToString(" · ")}"
    }

    fun checkEmbeddedAppLimits(
        limits: EmbeddedSharedKeyLimits?,
        usesCount: Int,
        inFlightEmbeddedCount: Int,
    ): SharedKeyLimitViolation? {
        if (limits == null) return null
        val reasons = mutableListOf<String>()
        if (limits.hasUseLimit && usesCount >= limits.maxUses) {
            reasons += "use limit reached (${limits.maxUses}/${limits.maxUses})"
        }
        if (inFlightEmbeddedCount >= limits.maxConcurrent) {
            reasons += "concurrency cap reached ($inFlightEmbeddedCount/${limits.maxConcurrent} running)"
        }
        return if (reasons.isEmpty()) null else SharedKeyLimitViolation(reasons)
    }

    fun isOfficialEndpoint(apiBaseUrl: String): Boolean {
        val normalized = HordeConstants.normalizeBaseUrl(apiBaseUrl)
        if (normalized.equals(HordeConstants.DEFAULT_API_BASE_URL, ignoreCase = true)) {
            return true
        }
        val host = runCatching { URI(normalized).host?.lowercase(Locale.US) }.getOrNull()
        return host == "aihorde.net" || host == "www.aihorde.net"
    }

    fun isExpired(isoExpiry: String?, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val parsed = HordeManagementPolicy.parseIsoDateTimeMillis(isoExpiry) ?: return false
        return parsed <= nowMillis
    }

    fun isExpiringWithin24Hours(isoExpiry: String?, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val parsed = HordeManagementPolicy.parseIsoDateTimeMillis(isoExpiry) ?: return false
        val diff = parsed - nowMillis
        return diff in 1L..WARNING_WINDOW_MILLIS
    }

    fun formatExpiryCountdown(isoExpiry: String?, nowMillis: Long = System.currentTimeMillis()): String {
        val raw = isoExpiry?.trim()?.takeIf { it.isNotEmpty() } ?: return "No expiration"
        val parsed = HordeManagementPolicy.parseIsoDateTimeMillis(raw) ?: return raw
        val diff = parsed - nowMillis
        if (diff <= 0L) return "Expired"
        val formatted = GalleryTimestampFormatter.formatShort(parsed)
        return when {
            diff < MILLIS_PER_HOUR -> {
                val minutes = ((diff + MILLIS_PER_MINUTE - 1L) / MILLIS_PER_MINUTE).coerceAtLeast(1L)
                "Expires in ${minutes}m ($formatted)"
            }
            diff < MILLIS_PER_DAY -> {
                val hours = diff / MILLIS_PER_HOUR
                val mins = (diff % MILLIS_PER_HOUR) / MILLIS_PER_MINUTE
                if (mins > 0L) "Expires in ${hours}h ${mins}m ($formatted)" else "Expires in ${hours}h ($formatted)"
            }
            else -> {
                val days = ((diff + MILLIS_PER_DAY - 1L) / MILLIS_PER_DAY).coerceAtLeast(1L)
                "Expires in ${days}d ($formatted)"
            }
        }
    }

    fun resolveActiveSource(
        userSharedKey: String?,
        embeddedSharedKey: String?,
        embeddedOptedIn: Boolean,
        enabled: Boolean,
        apiBaseUrl: String,
    ): JobAuthSource {
        if (!enabled || !isOfficialEndpoint(apiBaseUrl)) {
            return JobAuthSource.USER
        }
        val cleanUser = userSharedKey?.trim().orEmpty()
        if (cleanUser.isNotEmpty()) {
            return JobAuthSource.SHARED_KEY
        }
        val cleanEmbedded = embeddedSharedKey?.trim().orEmpty()
        if (embeddedOptedIn && cleanEmbedded.isNotEmpty()) {
            return JobAuthSource.EMBEDDED_SHARED
        }
        return JobAuthSource.USER
    }

    fun checkImageRequestLimits(
        metadata: SharedKeyMetadata?,
        width: Int,
        height: Int,
        steps: Int,
        imageCount: Int = 1,
    ): SharedKeyLimitViolation? {
        if (metadata == null) return null
        val reasons = mutableListOf<String>()
        val pixels = width.toLong().coerceAtLeast(0L) * height.toLong().coerceAtLeast(0L)
        if (metadata.maxImagePixels > 0L && pixels > metadata.maxImagePixels) {
            reasons += "size ${width}×${height} (%,d px) exceeds limit %,d px".format(
                Locale.US,
                pixels,
                metadata.maxImagePixels,
            )
        }
        if (metadata.maxImageSteps > 0 && steps > metadata.maxImageSteps) {
            reasons += "$steps steps exceeds limit ${metadata.maxImageSteps}"
        }
        if (!metadata.isUnlimitedKudos && metadata.remainingKudos == 0L && imageCount > 0) {
            reasons += "0 kudos remaining on shared key"
        }
        return if (reasons.isEmpty()) null else SharedKeyLimitViolation(reasons)
    }

    fun buildDismissalKey(type: SharedKeyNoticeType, metadata: SharedKeyMetadata?): String {
        val expiryPart = metadata?.expiry?.trim().orEmpty()
        val namePart = metadata?.name?.trim().orEmpty()
        return "${type.storageKey}|$namePart|$expiryPart"
    }

    fun resolveDispatchAuthSource(
        activeSource: JobAuthSource,
        violation: SharedKeyLimitViolation?,
        autoOverflow: Boolean,
    ): JobAuthSource? {
        if (!activeSource.isSharedKey) return JobAuthSource.USER
        if (violation == null) return activeSource
        return if (autoOverflow) JobAuthSource.USER else null
    }
}
