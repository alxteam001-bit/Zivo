package com.example.utils

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object CurrencyUtils {
    private val symbols = DecimalFormatSymbols(Locale.US)
    private val wholeFormat = DecimalFormat("#,##0", symbols)
    private val decimalFormat = DecimalFormat("#,##0.00", symbols)

    fun paisaToPkrDouble(paisa: Long): Double = paisa / 100.0

    fun formatPkr(paisa: Long, showDecimals: Boolean = true, prefix: String = "Rs "): String {
        val amount = paisaToPkrDouble(paisa)
        val formatted = if (!showDecimals && paisa % 100L == 0L) {
            wholeFormat.format(amount)
        } else {
            decimalFormat.format(amount)
        }
        return "$prefix$formatted"
    }

    fun formatPkrCompact(paisa: Long): String {
        val amount = paisaToPkrDouble(paisa)
        return when {
            amount >= 1_000_000 -> String.format(Locale.US, "Rs %.1fM", amount / 1_000_000.0)
            amount >= 10_000 -> String.format(Locale.US, "Rs %.1fK", amount / 1_000.0)
            else -> formatPkr(paisa, showDecimals = false)
        }
    }

    fun pkrInputToPaisa(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd <= BigDecimal.ZERO) return null
            bd.multiply(BigDecimal(100))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (_: Exception) {
            null
        }
    }
}
