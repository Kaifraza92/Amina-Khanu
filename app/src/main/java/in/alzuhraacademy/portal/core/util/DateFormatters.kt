package `in`.alzuhraacademy.portal.core.util

import `in`.alzuhraacademy.portal.core.config.AppConfig
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DateFormatters {
    private val istTimeZone: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    /**
     * Parses MySQL timestamps (YYYY-MM-DD HH:MM:SS or ISO-8601) strictly in Asia/Kolkata (+05:30)
     * to match cache.js behavior across Android API 24–36.
     */
    fun parseServerTimestampMs(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val cleaned = raw.trim().replace("T", " ").substringBefore(".").substringBefore("Z")
        val patterns = listOf(
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "yyyy-MM-dd"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = istTimeZone
                    isLenient = false
                }
                val parsed = sdf.parse(cleaned)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return raw.toLongOrNull()?.let { if (it < 10_000_000_000L) it * 1000L else it } ?: 0L
    }

    fun formatMessageTime(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        val sdf = SimpleDateFormat("hh:mm a", Locale.US).apply {
            timeZone = istTimeZone
        }
        return sdf.format(Date(timestampMs))
    }

    fun getWhatsAppDateLabel(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (timestampMs <= 0L) return ""
        val msgCal = Calendar.getInstance(istTimeZone).apply { timeInMillis = timestampMs }
        val nowCal = Calendar.getInstance(istTimeZone).apply { timeInMillis = nowMs }

        if (isSameDay(msgCal, nowCal)) return "TODAY"

        val yesterdayCal = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        if (isSameDay(msgCal, yesterdayCal)) return "YESTERDAY"

        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.US).apply {
            timeZone = istTimeZone
        }
        return sdf.format(Date(timestampMs)).uppercase(Locale.US)
    }

    fun getDayKey(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = istTimeZone
        }
        return sdf.format(Date(timestampMs))
    }

    fun formatListPreviewTime(raw: String?, nowMs: Long = System.currentTimeMillis()): String {
        val ms = parseServerTimestampMs(raw)
        if (ms <= 0L) return ""
        val msgCal = Calendar.getInstance(istTimeZone).apply { timeInMillis = ms }
        val nowCal = Calendar.getInstance(istTimeZone).apply { timeInMillis = nowMs }
        if (isSameDay(msgCal, nowCal)) return formatMessageTime(ms)
        val yesterdayCal = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        if (isSameDay(msgCal, yesterdayCal)) return "Yesterday"
        val sdf = SimpleDateFormat("dd MMM", Locale.US).apply { timeZone = istTimeZone }
        return sdf.format(Date(ms))
    }

    fun canStudentDeleteMessage(
        isOwnMessage: Boolean,
        createdAtMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!isOwnMessage || createdAtMs <= 0L) return false
        val ageMs = nowMs - createdAtMs
        return ageMs in 0L..AppConfig.STUDENT_DELETE_WINDOW_MS
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatDuration(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }

    fun nowMySqlIst(nowMs: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
            timeZone = istTimeZone
        }
        return sdf.format(Date(nowMs))
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }
}
