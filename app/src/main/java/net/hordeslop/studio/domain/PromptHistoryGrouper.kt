package net.hordeslop.studio.domain

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class PromptHistoryGroup(
    val id: String,
    val representative: PromptRecord,
    val exactDuplicates: List<PromptRecord>,
    val variants: List<PromptRecord>,
    val totalCount: Int,
    val isFavorite: Boolean,
    val autoExpandVariants: Boolean = false,
)

object PromptHistoryGrouper {
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val WEIGHT_TOKEN_REGEX = Regex("""[():,\[\]{}]+|\b\d+(?:\.\d+)?\b""")
    private const val MAX_LEVENSHTEIN_LENGTH = 160
    private const val MAX_CLUSTER_COMPARISON_GROUPS = 100
    private const val TOKEN_JACCARD_THRESHOLD = 0.75
    private const val LEVENSHTEIN_SIMILARITY_THRESHOLD = 0.82
    private const val NEGATIVE_JACCARD_THRESHOLD = 0.50

    private data class ExactKey(
        val prompt: String,
        val negativePrompt: String,
    )

    private data class ExactCluster(
        val key: ExactKey,
        val records: List<PromptRecord>,
    ) {
        val representative: PromptRecord =
            records.maxByOrNull { it.timestampMillis } ?: records.first()
        val isFavorite: Boolean = records.any { it.isFavorite }
        val promptTokens: Set<String> = tokenize(key.prompt)
        val negativeTokens: Set<String> = tokenize(key.negativePrompt)
    }

    fun effectivePrompt(record: PromptRecord): String =
        record.rawPrompt?.takeIf { it.isNotBlank() } ?: record.prompt

    fun effectiveNegative(record: PromptRecord): String =
        record.rawNegativePrompt ?: record.negativePrompt

    fun normalizeForExactKey(text: String): String =
        text.trim().replace(WHITESPACE_REGEX, " ").trimEnd(',', ' ').lowercase()

    fun tokenize(text: String): Set<String> {
        if (text.isBlank()) return emptySet()
        return text
            .lowercase()
            .replace(WEIGHT_TOKEN_REGEX, " ")
            .split(WHITESPACE_REGEX)
            .map { it.trim() }
            .filter { it.length >= 2 }
            .toSet()
    }

    fun groupRecords(
        records: List<PromptRecord>,
        favoritesOnly: Boolean = false,
        query: String = "",
    ): List<PromptHistoryGroup> {
        if (records.isEmpty()) return emptyList()
        val scoped = if (favoritesOnly) records.filter { it.isFavorite } else records
        if (scoped.isEmpty()) return emptyList()

        // Step 1: Collapse exact duplicates (same normalized effective prompt + negative prompt).
        val ordered = scoped.sortedByDescending { it.timestampMillis }
        val exactMap = LinkedHashMap<ExactKey, MutableList<PromptRecord>>()
        for (rec in ordered) {
            val key = ExactKey(
                prompt = normalizeForExactKey(effectivePrompt(rec)),
                negativePrompt = normalizeForExactKey(effectiveNegative(rec)),
            )
            exactMap.getOrPut(key) { mutableListOf() }.add(rec)
        }
        val exactClusters = exactMap.map { (key, list) -> ExactCluster(key = key, records = list) }

        // Step 2: Cluster minor variants into expandable groups (bounded for older devices).
        val rawGroups = mutableListOf<MutableList<ExactCluster>>()
        for (cluster in exactClusters) {
            var matchedGroup: MutableList<ExactCluster>? = null
            val limit = min(rawGroups.size, MAX_CLUSTER_COMPARISON_GROUPS)
            for (i in 0 until limit) {
                val anchor = rawGroups[i].first()
                if (areMinorVariants(anchor, cluster)) {
                    matchedGroup = rawGroups[i]
                    break
                }
            }
            if (matchedGroup != null) {
                matchedGroup.add(cluster)
            } else {
                rawGroups.add(mutableListOf(cluster))
            }
        }

        val normalizedQuery = query.trim().lowercase()
        val result = mutableListOf<PromptHistoryGroup>()
        for (groupClusters in rawGroups) {
            val primary = groupClusters.first()
            val variantClusters = groupClusters.drop(1)
            val allExactForPrimary = primary.records
            val variantReps = variantClusters.map { it.representative }
            val totalCount = groupClusters.sumOf { it.records.size }
            val isFavorite = groupClusters.any { it.isFavorite }

            if (normalizedQuery.isBlank()) {
                result.add(
                    PromptHistoryGroup(
                        id = primary.representative.id,
                        representative = primary.representative,
                        exactDuplicates = allExactForPrimary,
                        variants = variantReps,
                        totalCount = totalCount,
                        isFavorite = isFavorite,
                        autoExpandVariants = false,
                    ),
                )
            } else {
                val primaryMatches = primary.records.any { matchesQuery(it, normalizedQuery) }
                val matchingVariants = variantClusters
                    .filter { vc -> vc.records.any { matchesQuery(it, normalizedQuery) } }
                    .map { it.representative }
                if (primaryMatches || matchingVariants.isNotEmpty()) {
                    result.add(
                        PromptHistoryGroup(
                            id = primary.representative.id,
                            representative = primary.representative,
                            exactDuplicates = allExactForPrimary,
                            variants = if (matchingVariants.isNotEmpty()) matchingVariants else variantReps,
                            totalCount = totalCount,
                            isFavorite = isFavorite,
                            autoExpandVariants = matchingVariants.isNotEmpty() && !primaryMatches,
                        ),
                    )
                }
            }
        }
        return result
    }

    private fun matchesQuery(rec: PromptRecord, q: String): Boolean {
        return rec.prompt.lowercase().contains(q) ||
            (rec.rawPrompt?.lowercase()?.contains(q) == true) ||
            rec.negativePrompt.lowercase().contains(q) ||
            (rec.rawNegativePrompt?.lowercase()?.contains(q) == true) ||
            rec.model.lowercase().contains(q) ||
            (rec.title?.lowercase()?.contains(q) == true)
    }

    private fun areMinorVariants(a: ExactCluster, b: ExactCluster): Boolean {
        // Never collapse empty vs. non-empty negative prompts together.
        val aHasNeg = a.key.negativePrompt.isNotBlank()
        val bHasNeg = b.key.negativePrompt.isNotBlank()
        if (aHasNeg != bHasNeg) return false
        if (aHasNeg && a.key.negativePrompt != b.key.negativePrompt) {
            if (a.negativeTokens.isEmpty() || b.negativeTokens.isEmpty() ||
                jaccardSimilarity(a.negativeTokens, b.negativeTokens) < NEGATIVE_JACCARD_THRESHOLD
            ) {
                return false
            }
        }

        val pa = a.key.prompt
        val pb = b.key.prompt
        if (pa.isBlank() || pb.isBlank()) return false

        if (a.promptTokens.isNotEmpty() && b.promptTokens.isNotEmpty()) {
            val tokenSim = jaccardSimilarity(a.promptTokens, b.promptTokens)
            if (tokenSim >= TOKEN_JACCARD_THRESHOLD) return true
        }

        val maxLen = max(pa.length, pb.length)
        if (maxLen <= MAX_LEVENSHTEIN_LENGTH && abs(pa.length - pb.length).toDouble() / maxLen <= 0.25) {
            val dist = levenshteinDistance(pa, pb)
            val sim = 1.0 - (dist.toDouble() / maxLen.toDouble())
            if (sim >= LEVENSHTEIN_SIMILARITY_THRESHOLD) return true
        }
        return false
    }

    internal fun jaccardSimilarity(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() && b.isEmpty()) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val intersection = a.count { it in b }
        val union = a.size + b.size - intersection
        return if (union == 0) 0.0 else intersection.toDouble() / union.toDouble()
    }

    internal fun levenshteinDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            val ca = a[i - 1]
            for (j in 1..b.length) {
                val cost = if (ca == b[j - 1]) 0 else 1
                curr[j] = minOf(
                    curr[j - 1] + 1,
                    prev[j] + 1,
                    prev[j - 1] + cost,
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}
