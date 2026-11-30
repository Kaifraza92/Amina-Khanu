package `in`.alzuhraacademy.portal.core.util

object ArabicTypography {
    // Covers full Arabic, Arabic Supplement, Arabic Extended-A, Urdu extensions, and Presentation Forms A/B
    private val ARABIC_URDU_REGEX = Regex("[\\u0600-\\u06FF\\u0750-\\u077F\\u08A0-\\u08FF\\uFB50-\\uFDFF\\uFE70-\\uFEFF]")
    val LINK_REGEX = Regex("(https?://[^\\s]+|mailto:[^\\s]+)", RegexOption.IGNORE_CASE)

    const val COLLAPSE_CHAR_LIMIT = 340
    const val COLLAPSE_MAX_NEWLINES = 7

    fun containsArabic(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        return ARABIC_URDU_REGEX.containsMatchIn(text)
    }

    fun shouldCollapseMessage(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        if (text.length > COLLAPSE_CHAR_LIMIT) return true
        val newlineCount = text.count { it == '\n' }
        return newlineCount >= COLLAPSE_MAX_NEWLINES
    }

    fun collapsedPreviewText(text: String): String {
        if (!shouldCollapseMessage(text)) return text
        val lines = text.split('\n')
        val lineTrimmed = if (lines.size > COLLAPSE_MAX_NEWLINES) {
            lines.take(COLLAPSE_MAX_NEWLINES).joinToString("\n")
        } else {
            text
        }
        val base = if (lineTrimmed.length > COLLAPSE_CHAR_LIMIT) {
            val rough = lineTrimmed.substring(0, COLLAPSE_CHAR_LIMIT)
            val lastBreak = rough.lastIndexOfAny(charArrayOf(' ', '\n', '\t'))
            if (lastBreak > COLLAPSE_CHAR_LIMIT - 60) rough.substring(0, lastBreak) else rough
        } else {
            lineTrimmed
        }
        return base.trimEnd() + "…"
    }

    fun searchMatchesBeyondCollapse(text: String, searchQuery: String): Boolean {
        val q = searchQuery.trim()
        if (q.isEmpty() || !shouldCollapseMessage(text)) return false
        val preview = collapsedPreviewText(text).removeSuffix("…")
        val fullIdx = text.indexOf(q, ignoreCase = true)
        if (fullIdx < 0) return false
        return fullIdx + q.length > preview.length
    }

    data class TextMatchRange(val start: Int, val end: Int, val url: String)

    fun findLinks(text: String): List<TextMatchRange> {
        if (text.isBlank()) return emptyList()
        return LINK_REGEX.findAll(text).map { match ->
            val raw = match.value.trimEnd('.', ',', ';', ')', ']')
            TextMatchRange(
                start = match.range.first,
                end = match.range.first + raw.length,
                url = raw
            )
        }.toList()
    }
}
