package com.example.util

import java.util.Locale

sealed class ValidationResult {
    data class Valid(
        val normalizedId: String,
        val servicePrefix: String,
        val sendingCountryCode: String
    ) : ValidationResult()

    data class Invalid(
        val reason: ValidationError
    ) : ValidationResult()
}

enum class ValidationError {
    EMPTY,
    WRONG_LENGTH,
    INVALID_PREFIX_LETTERS,
    INVALID_MIDDLE_DIGITS,
    INVALID_COUNTRY_SUFFIX,
    INVALID_FORMAT
}

object TrackingIdValidator {

    private val S10_REGEX = Regex("^[A-Z]{2}[0-9]{9}[A-Z]{2}$")

    /**
     * Normalizes user input by trimming whitespace, removing internal spaces/hyphens,
     * and uppercasing.
     */
    fun normalize(raw: String): String {
        return raw.trim()
            .replace(" ", "")
            .replace("-", "")
            .uppercase(Locale.US)
    }

    /**
     * Validates a UPU S10 international tracking ID:
     * exactly 13 characters -> 2 letters + 9 digits + 2 letters (e.g., RR123456789BD).
     */
    fun validate(raw: String): ValidationResult {
        val cleaned = raw.trim().uppercase(Locale.US)
        if (cleaned.isEmpty()) {
            return ValidationResult.Invalid(ValidationError.EMPTY)
        }
        if (cleaned.length != 13) {
            return ValidationResult.Invalid(ValidationError.WRONG_LENGTH)
        }
        if (!cleaned.substring(0, 2).all { it in 'A'..'Z' }) {
            return ValidationResult.Invalid(ValidationError.INVALID_PREFIX_LETTERS)
        }
        if (!cleaned.substring(2, 11).all { it in '0'..'9' }) {
            return ValidationResult.Invalid(ValidationError.INVALID_MIDDLE_DIGITS)
        }
        if (!cleaned.substring(11, 13).all { it in 'A'..'Z' }) {
            return ValidationResult.Invalid(ValidationError.INVALID_COUNTRY_SUFFIX)
        }
        if (!S10_REGEX.matches(cleaned)) {
            return ValidationResult.Invalid(ValidationError.INVALID_FORMAT)
        }
        return ValidationResult.Valid(
            normalizedId = cleaned,
            servicePrefix = cleaned.substring(0, 2),
            sendingCountryCode = cleaned.substring(11, 13)
        )
    }

    fun deriveSendingCountry(trackingId: String): String {
        val normalized = trackingId.trim().uppercase(Locale.US)
        return if (normalized.length == 13 && normalized.substring(11, 13).all { it in 'A'..'Z' }) {
            normalized.substring(11, 13)
        } else {
            "BD"
        }
    }

    fun describeServicePrefix(prefix: String, isBangla: Boolean = false): String {
        return if (isBangla) {
            when (prefix.uppercase(Locale.US).firstOrNull()) {
                'R' -> "রেজিস্টার্ড ডাক"
                'E' -> "ইএমএস এক্সপ্রেস"
                'C' -> "পার্সেল"
                'L' -> "ট্র্যাকড প্যাকেট"
                'U' -> "ছোট প্যাকেট"
                'D' -> "দেশীয় ডাক"
                else -> "সাধারণ ডাক"
            }
        } else {
            when (prefix.uppercase(Locale.US).firstOrNull()) {
                'R' -> "Registered"
                'E' -> "EMS Express"
                'C' -> "Parcel"
                'L' -> "Tracked Packet"
                'U' -> "Untracked / Small Packet"
                'D' -> "Domestic Post"
                else -> "International Mail"
            }
        }
    }
}
