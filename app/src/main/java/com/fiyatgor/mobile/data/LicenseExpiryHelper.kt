package com.fiyatgor.mobile.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

object LicenseExpiryHelper {

    const val WARNING_DAYS_THRESHOLD = 15

    fun daysUntilExpiry(expiresAt: String): Int? {
        if (expiresAt.isBlank()) return null
        val expiryMillis = parseExpiryMillis(expiresAt) ?: return null
        val diffMs = expiryMillis - System.currentTimeMillis()
        if (diffMs <= 0L) return 0
        return ((diffMs + DAY_MS - 1) / DAY_MS).toInt()
    }

    fun shouldShowWarning(expiresAt: String): Boolean {
        val days = daysUntilExpiry(expiresAt) ?: return false
        return days in 0..WARNING_DAYS_THRESHOLD
    }

    fun warningMessage(expiresAt: String): String? {
        val days = daysUntilExpiry(expiresAt) ?: return null
        if (days !in 0..WARNING_DAYS_THRESHOLD) return null
        return when (days) {
            0 -> "Lisansınız bugün bitiyor"
            1 -> "Lisansınız bitiyor, son 1 gün"
            else -> "Lisansınız bitiyor, son $days gün"
        }
    }

    private fun parseExpiryMillis(expiresAt: String): Long? {
        val trimmed = expiresAt.trim()

        trimmed.toLongOrNull()?.let { epoch ->
            return if (epoch < 1_000_000_000_000L) epoch * 1000L else epoch
        }

        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd",
        )

        for (pattern in patterns) {
            try {
                val formatter = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = formatter.parse(trimmed) ?: continue
                val calendar = Calendar.getInstance().apply {
                    time = parsed
                    if (pattern == "yyyy-MM-dd") {
                        set(Calendar.HOUR_OF_DAY, 23)
                        set(Calendar.MINUTE, 59)
                        set(Calendar.SECOND, 59)
                        set(Calendar.MILLISECOND, 999)
                    }
                }
                return calendar.timeInMillis
            } catch (_: Exception) {
                // Sonraki formatı dene.
            }
        }

        return null
    }

    private const val DAY_MS = 24L * 60 * 60 * 1000
}
