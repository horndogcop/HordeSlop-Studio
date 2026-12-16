package net.hordeslop.studio.domain

/**
 * Shared helpers for splitting and joining AI Horde `"positive ### negative"` prompt strings
 * and `"{p}###{np}"` style templates.
 */
object HordePromptFormat {
    const val DELIMITER = "###"

    /**
     * Splits a combined AI Horde prompt into trimmed `(positive, negative)` parts on the first
     * [DELIMITER] occurrence. Returns `"" to ""` when [raw] is null or blank.
     */
    fun splitCombinedPrompt(raw: String?): Pair<String, String> {
        if (raw.isNullOrBlank()) return "" to ""
        val idx = raw.indexOf(DELIMITER)
        return if (idx >= 0) {
            raw.substring(0, idx).trim() to raw.substring(idx + DELIMITER.length).trim()
        } else {
            raw.trim() to ""
        }
    }

    /**
     * Splits a style prompt template (`"{p}###{np}"`) into trimmed `(promptTemplate, negativeTemplate)`
     * parts. Defaults missing negative templates (when [DELIMITER] is absent) to `"{np}"`.
     */
    fun splitPromptTemplate(raw: String?): Pair<String, String> {
        val template = raw?.takeIf { it.isNotBlank() } ?: "{p}$DELIMITER{np}"
        val idx = template.indexOf(DELIMITER)
        return if (idx >= 0) {
            template.substring(0, idx).trim() to template.substring(idx + DELIMITER.length).trim()
        } else {
            template.trim() to "{np}"
        }
    }

    /**
     * Joins [positive] and [negative] prompts into canonical AI Horde `"positive ### negative"`
     * format, omitting [DELIMITER] when [negative] is blank.
     */
    fun joinCombinedPrompt(positive: String, negative: String): String {
        val pos = positive.trim()
        val neg = negative.trim()
        return when {
            pos.isNotEmpty() && neg.isNotEmpty() -> "$pos $DELIMITER $neg"
            pos.isNotEmpty() -> pos
            neg.isNotEmpty() -> "$DELIMITER $neg"
            else -> ""
        }
    }
}
