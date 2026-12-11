package com.example.domain

import com.example.data.model.CurrencyOption
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object CurrencyFormatter {

    fun roundAmount(value: Double): Double {
        if (value.isNaN() || value.isInfinite()) return 0.0
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun format(
        amount: Double,
        currency: CurrencyOption = CurrencyOption.INR,
        showSign: Boolean = false,
        hideValue: Boolean = false,
        forceDecimals: Boolean = false
    ): String {
        if (hideValue) return "${currency.symbol}••••••"
        val rounded = roundAmount(amount)
        val isNegative = rounded < 0.0
        val absVal = abs(rounded)

        val wholePart = absVal.toLong()
        val fracCents = ((absVal - wholePart) * 100.0).roundToLong().coerceIn(0, 99)

        val formattedWhole = if (currency.useIndianGrouping) {
            formatIndianInteger(wholePart)
        } else {
            formatInternationalInteger(wholePart)
        }

        val decimals = when {
            currency == CurrencyOption.JPY -> ""
            forceDecimals || fracCents > 0L -> ".${fracCents.toString().padStart(2, '0')}"
            else -> ""
        }

        val signPrefix = when {
            isNegative -> "-"
            showSign && rounded > 0.0 -> "+"
            else -> ""
        }

        return "$signPrefix${currency.symbol}$formattedWhole$decimals"
    }

    fun formatCompact(
        amount: Double,
        currency: CurrencyOption = CurrencyOption.INR,
        hideValue: Boolean = false
    ): String {
        if (hideValue) return "${currency.symbol}•••"
        val isNegative = amount < 0
        val absVal = abs(amount)
        val prefix = if (isNegative) "-${currency.symbol}" else currency.symbol

        return if (currency.useIndianGrouping) {
            when {
                absVal >= 1_00_00_000.0 -> "$prefix${trimZero(absVal / 1_00_00_000.0)}Cr"
                absVal >= 1_00_000.0 -> "$prefix${trimZero(absVal / 1_00_000.0)}L"
                absVal >= 1_000.0 -> "$prefix${trimZero(absVal / 1_000.0)}K"
                else -> "$prefix${absVal.roundToLong()}"
            }
        } else {
            when {
                absVal >= 1_000_000_000.0 -> "$prefix${trimZero(absVal / 1_000_000_000.0)}B"
                absVal >= 1_000_000.0 -> "$prefix${trimZero(absVal / 1_000_000.0)}M"
                absVal >= 1_000.0 -> "$prefix${trimZero(absVal / 1_000.0)}K"
                else -> "$prefix${absVal.roundToLong()}"
            }
        }
    }

    fun formatIndianInteger(value: Long): String {
        val digits = value.toString()
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val remaining = digits.dropLast(3)
        val groupedRemaining = remaining.reversed().chunked(2).joinToString(",").reversed()
        return "$groupedRemaining,$lastThree"
    }

    private fun formatInternationalInteger(value: Long): String {
        return value.toString().reversed().chunked(3).joinToString(",").reversed()
    }

    private fun trimZero(value: Double): String {
        val formatted = String.format(Locale.US, "%.1f", value)
        return if (formatted.endsWith(".0")) formatted.dropLast(2) else formatted
    }

    fun validateMonetaryInput(raw: String, allowZero: Boolean = false): Result<Double> {
        val cleaned = raw.trim().replace(",", "")
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter an amount"))
        }
        val regex = Regex("^\\d+(\\.\\d{1,2})?$")
        if (!regex.matches(cleaned)) {
            return Result.failure(IllegalArgumentException("Enter a valid positive number (max 2 decimals)"))
        }
        val parsed = cleaned.toDoubleOrNull()
            ?: return Result.failure(IllegalArgumentException("Invalid amount"))
        if (!allowZero && parsed <= 0.0) {
            return Result.failure(IllegalArgumentException("Amount must be greater than zero"))
        }
        if (parsed > 99_99_99_999.99) {
            return Result.failure(IllegalArgumentException("Amount exceeds maximum supported limit"))
        }
        return Result.success(roundAmount(parsed))
    }

    fun formatDate(millis: Long, pattern: String = "dd MMM yyyy"): String {
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
    }

    fun formatShortDate(millis: Long): String = formatDate(millis, "dd MMM")

    fun formatMonthYear(month: Int, year: Int): String {
        val months = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )
        val monthName = months.getOrElse((month - 1).coerceIn(0, 11)) { "Month" }
        return "$monthName $year"
    }
}
