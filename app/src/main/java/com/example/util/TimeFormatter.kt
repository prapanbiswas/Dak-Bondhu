package com.example.util

import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

object TimeFormatter {

    private val DHAKA_ZONE: ZoneId = ZoneId.of("Asia/Dhaka")
    private val BANGLA_LOCALE: Locale = Locale.forLanguageTag("bn-BD")
    private val DISPLAY_DATE_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.US)
    private val DISPLAY_DATE_FORMATTER_BN: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", BANGLA_LOCALE)
    private val SHORT_NOTIF_DATE_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM h:mm a", Locale.US)

    private val TITLE_UPPER_ABBREVS = setOf("BD", "UK", "US", "USA", "UAE", "EMS", "GPO", "ISC", "PO", "DPO")

    fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Converts "DHAKA AIRPORT SORTING OFFICE" -> "Dhaka Airport Sorting Office"
     * while preserving common postal acronyms like GPO, EMS, BD.
     */
    fun toTitleCaseLocation(raw: String): String {
        val cleaned = raw.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return ""
        return cleaned.split(" ").joinToString(" ") { word ->
            if (word.isEmpty()) {
                word
            } else {
                val stripped = word.trim(',', '.', '(', ')', '-')
                if (stripped.uppercase(Locale.US) in TITLE_UPPER_ABBREVS) {
                    word.uppercase(Locale.US)
                } else {
                    word.lowercase(Locale.US).replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
                    }
                }
            }
        }
    }

    /**
     * Formats epoch milliseconds in Asia/Dhaka as "15 Dec 2026, 6:13 AM" (or localized Bengali).
     */
    fun formatEventDisplayDate(epochMs: Long, fallbackText: String = "", isBangla: Boolean = false): String {
        if (epochMs <= 0L) return fallbackText
        val zoned = Instant.ofEpochMilli(epochMs).atZone(DHAKA_ZONE)
        return if (isBangla) {
            toBanglaDigitsString(DISPLAY_DATE_FORMATTER_BN.format(zoned))
        } else {
            DISPLAY_DATE_FORMATTER.format(zoned)
        }
    }

    /**
     * Formats epoch milliseconds in Asia/Dhaka as "15 Dec 6:13 AM" for notifications.
     */
    fun formatNotificationDate(epochMs: Long, fallbackText: String = ""): String {
        if (epochMs <= 0L) return fallbackText
        val zoned = Instant.ofEpochMilli(epochMs).atZone(DHAKA_ZONE)
        return SHORT_NOTIF_DATE_FORMATTER.format(zoned)
    }

    /**
     * Formats duration gaps > 24 hours, e.g. "2 days 4 hours in this step".
     */
    fun formatStepGap(diffMs: Long, isBangla: Boolean = false): String? {
        if (diffMs <= 24L * 60L * 60L * 1000L) return null
        val totalHours = diffMs / (60L * 60L * 1000L)
        val days = totalHours / 24L
        val remHours = totalHours % 24L

        return if (isBangla) {
            val dStr = "${toBanglaDigits(days)} দিন"
            val hStr = if (remHours > 0) " ${toBanglaDigits(remHours)} ঘণ্টা" else ""
            "এই ধাপে $dStr$hStr"
        } else {
            val dUnit = if (days == 1L) "day" else "days"
            val hPart = when {
                remHours == 0L -> ""
                remHours == 1L -> " 1 hour"
                else -> " $remHours hours"
            }
            "$days $dUnit$hPart in this step"
        }
    }

    fun formatRelativeTime(epochMs: Long, nowMs: Long = System.currentTimeMillis(), isBangla: Boolean = false): String {
        if (epochMs <= 0L) {
            return if (isBangla) "এখনো আপডেট হয়নি" else "Not updated yet"
        }
        val diffMs = (nowMs - epochMs).coerceAtLeast(0L)
        val minutes = diffMs / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L

        return if (isBangla) {
            when {
                minutes < 1 -> "এইমাত্র"
                minutes < 60 -> "${toBanglaDigits(minutes)} মিনিট আগে"
                hours < 24 -> "${toBanglaDigits(hours)} ঘণ্টা আগে"
                days < 7 -> "${toBanglaDigits(days)} দিন আগে"
                else -> toBanglaDigitsString(
                    SimpleDateFormat("d MMM, h:mm a", BANGLA_LOCALE).format(Date(epochMs))
                )
            }
        } else {
            when {
                minutes < 1 -> "Just now"
                minutes == 1L -> "1 min ago"
                minutes < 60 -> "$minutes min ago"
                hours == 1L -> "1 hr ago"
                hours < 24 -> "$hours hr ago"
                days == 1L -> "Yesterday"
                days < 7 -> "$days days ago"
                else -> SimpleDateFormat("d MMM, h:mm a", Locale.US).format(Date(epochMs))
            }
        }
    }

    fun formatClockTime(epochMs: Long, isBangla: Boolean = false): String {
        if (epochMs <= 0L) return "--"
        return if (isBangla) {
            toBanglaDigitsString(SimpleDateFormat("d MMM yyyy, h:mm a", BANGLA_LOCALE).format(Date(epochMs)))
        } else {
            SimpleDateFormat("d MMM yyyy, h:mm a", Locale.US).format(Date(epochMs))
        }
    }

    fun toBanglaDigits(number: Number): String = toBanglaDigitsString(number.toString())

    fun toBanglaDigitsString(text: String): String {
        val map = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        return text.map { ch ->
            if (ch in '0'..'9') map[ch - '0'] else ch
        }.joinToString("")
    }
}
