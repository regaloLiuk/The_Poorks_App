package com.rankly.app.domain

import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Formattazione dei punteggi in italiano (virgola decimale), coerente in tutta l'app.
 */
object ScoreFormat {
    private val locale: Locale = Locale.ITALIAN

    /** Punteggio con un decimale, es. "8,5". */
    fun score(value: Double): String = String.format(locale, "%.1f", value)

    /** Numero senza decimali superflui, es. 10.0 → "10", 0.5 → "0,5". */
    fun number(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString() else String.format(locale, "%.1f", value)

    /** Valore di un bonus con segno, es. "+1". */
    fun signed(value: Double): String = "+" + number(value)

    /** Percentuale intera, es. 0.8 → "80%". */
    fun percent(fraction: Double): String = "${(fraction * 100).roundToInt()}%"
}

/**
 * Date relative per il Social Notes Wall ("adesso", "2 ore fa", "ieri", …).
 */
object RelativeTime {
    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ITALIAN)

    fun format(
        isoTimestamp: String?,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): String? {
        val instant = parse(isoTimestamp) ?: return null
        val minutes = Duration.between(instant, now).toMinutes().coerceAtLeast(0)
        return when {
            minutes < 1 -> "adesso"
            minutes < 60 -> "$minutes min fa"
            minutes < 24 * 60 -> {
                val hours = minutes / 60
                if (hours == 1L) "1 ora fa" else "$hours ore fa"
            }
            else -> {
                val days = ChronoUnit.DAYS.between(
                    instant.atZone(zone).toLocalDate(),
                    now.atZone(zone).toLocalDate()
                )
                when {
                    days <= 1L -> "ieri"
                    days < 7L -> "$days giorni fa"
                    else -> dateFormatter.format(instant.atZone(zone))
                }
            }
        }
    }

    /** Supabase restituisce timestamp ISO-8601 con offset (es. "2026-12-11T14:53:15.123+00:00"). */
    private fun parse(value: String?): Instant? {
        if (value.isNullOrBlank()) return null
        return runCatching { OffsetDateTime.parse(value).toInstant() }.getOrNull()
            ?: runCatching { Instant.parse(value) }.getOrNull()
    }
}
