package com.example.utils

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DateFormatter {
    private val karachiTz = TimeZone.getTimeZone("Asia/Karachi")

    private val isoFormats = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSSSSXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSSSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd HH:mm:ss"
    )

    fun parseIsoMillis(isoString: String?): Long? {
        if (isoString.isNullOrBlank()) return null
        // Normalize +00:00 or fractional digits beyond 3 for SimpleDateFormat compatibility
        val normalized = normalizeIso(isoString.trim())
        for (pattern in isoFormats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                    isLenient = true
                }
                val parsed = sdf.parse(normalized)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun normalizeIso(raw: String): String {
        var s = raw
        // Trim microseconds to 3 digits if present
        val dotIndex = s.indexOf('.')
        if (dotIndex != -1) {
            val tzStart = s.indexOfAny(charArrayOf('Z', '+', '-'), startIndex = dotIndex)
            if (tzStart != -1) {
                val frac = s.substring(dotIndex + 1, tzStart).take(3).padEnd(3, '0')
                s = s.substring(0, dotIndex + 1) + frac + s.substring(tzStart)
            }
        }
        if (s.endsWith("+00:00")) {
            s = s.removeSuffix("+00:00") + "Z"
        }
        return s
    }

    fun formatKarachiDateTime(isoString: String?): String {
        val millis = parseIsoMillis(isoString) ?: return isoString.orEmpty()
        val out = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).apply {
            timeZone = karachiTz
        }
        return "${out.format(Date(millis))} PKT"
    }

    fun formatKarachiShortDate(isoString: String?): String {
        val millis = parseIsoMillis(isoString) ?: return isoString.orEmpty()
        val out = SimpleDateFormat("dd MMM", Locale.US).apply {
            timeZone = karachiTz
        }
        return out.format(Date(millis))
    }

    fun formatDisplayIdGrouped(displayId: String?): String {
        val clean = displayId?.trim().orEmpty()
        if (clean.length == 18) {
            return "${clean.substring(0, 8)}-${clean.substring(8, 13)}-${clean.substring(13)}"
        }
        return clean
    }

    fun formatCnic(rawDigits: String): String {
        val d = rawDigits.filter { it.isDigit() }.take(13)
        return buildString {
            d.forEachIndexed { i, c ->
                if (i == 5 || i == 12) append('-')
                append(c)
            }
        }
    }

    /**
     * Payout wallets (Easypaisa/JazzCash/UPaisa) require 11 digits starting with 03.
     */
    fun isValidPakistanMobile11(input: String): Boolean {
        val d = input.filter { it.isDigit() }
        return d.length == 11 && d.startsWith("03")
    }

    /**
     * Signup mobile input uses +92 country code + exactly 10 local digits starting with 3 (e.g. 3001234567).
     */
    fun isValidSignupLocal10(input: String): Boolean {
        val d = input.filter { it.isDigit() }
        return d.length == 10 && d.startsWith("3")
    }

    fun normalizePhoneLocal10(input: String): String {
        val d = input.filter { it.isDigit() }
        return when {
            d.length == 10 && d.startsWith("3") -> d
            d.length == 11 && d.startsWith("03") -> d.drop(1)
            d.length == 12 && d.startsWith("923") -> d.drop(2)
            else -> d.takeLast(10)
        }
    }

    fun maskPhoneNumber(number: String): String {
        val d = number.filter { it.isDigit() }
        return if (d.length >= 7) {
            "${d.take(2)}•• •••${d.takeLast(4)}"
        } else {
            "••••"
        }
    }

    fun maskCnic(rawDigits: String): String {
        val d = rawDigits.filter { it.isDigit() }
        return if (d.length == 13) {
            "${d.take(5)}-•••••••-${d.last()}"
        } else {
            "•••••-•••••••-•"
        }
    }
}
