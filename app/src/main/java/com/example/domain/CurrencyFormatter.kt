package com.example.domain

import com.example.data.model.CurrencyOption
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToLong

object CurrencyFormatter {

    private val utcTimeZone: TimeZone = TimeZone.getTimeZone("UTC")

    fun roundAmount(value: Double): Double {
        if (value.isNaN() || value.isInfinite()) return 0.0
        val rounded = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toDouble()
        return if (rounded == 0.0) 0.0 else rounded
    }

    fun toBigDecimal(value: Double): BigDecimal {
        if (value.isNaN() || value.isInfinite()) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP)
    }

    fun sumAmounts(values: Iterable<Double>): Double {
        var total = BigDecimal.ZERO
        for (v in values) {
            total = total.add(toBigDecimal(v))
        }
        return total.setScale(2, RoundingMode.HALF_UP).toDouble().let { if (it == 0.0) 0.0 else it }
    }

    fun addAmounts(a: Double, b: Double): Double =
        toBigDecimal(a).add(toBigDecimal(b)).setScale(2, RoundingMode.HALF_UP).toDouble().let { if (it == 0.0) 0.0 else it }

    fun subtractAmounts(a: Double, b: Double): Double =
        toBigDecimal(a).subtract(toBigDecimal(b)).setScale(2, RoundingMode.HALF_UP).toDouble().let { if (it == 0.0) 0.0 else it }

    fun formatEditableAmount(amount: Double): String {
        val bd = toBigDecimal(amount)
        if (bd.compareTo(BigDecimal.ZERO) == 0) return "0"
        return bd.stripTrailingZeros().toPlainString()
    }

    fun format(
        amount: Double,
        currency: CurrencyOption = CurrencyOption.INR,
        showSign: Boolean = false,
        hideValue: Boolean = false,
        forceDecimals: Boolean = false
    ): String {
        if (hideValue) return "${currency.symbol}••••••"
        val bd = toBigDecimal(amount)
        val isNegative = bd.signum() < 0
        val absBd = bd.abs()
        val parts = absBd.divideAndRemainder(BigDecimal.ONE)
        val wholePart = parts[0].toLong()
        val fracCents = parts[1].movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong().coerceIn(0, 99)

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
            showSign && bd.signum() > 0 -> "+"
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
        val clean = roundAmount(amount)
        val isNegative = clean < 0.0
        val absVal = abs(clean)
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
        val bd = runCatching { BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Invalid amount"))
        if (!allowZero && bd.signum() <= 0) {
            return Result.failure(IllegalArgumentException("Amount must be greater than zero"))
        }
        if (bd > BigDecimal("999999999.99")) {
            return Result.failure(IllegalArgumentException("Amount exceeds maximum supported limit"))
        }
        return Result.success(bd.toDouble())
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

    /**
     * Converts a local epoch millisecond into UTC midnight millis for Material 3 DatePicker state,
     * avoiding +/- 1 day shifts in non-UTC timezones.
     */
    fun localMillisToUtcPickerDate(localMillis: Long): Long {
        val localCal = Calendar.getInstance().apply { timeInMillis = localMillis }
        return Calendar.getInstance(utcTimeZone).apply {
            clear()
            set(
                localCal.get(Calendar.YEAR),
                localCal.get(Calendar.MONTH),
                localCal.get(Calendar.DAY_OF_MONTH),
                0, 0, 0
            )
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    /**
     * Converts UTC midnight millis from Material 3 DatePicker back to local day start (00:00:00.000).
     */
    fun utcPickerDateToLocalDayStart(utcMillis: Long): Long {
        val utcCal = Calendar.getInstance(utcTimeZone).apply { timeInMillis = utcMillis }
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    /**
     * Converts UTC midnight millis from Material 3 DatePicker back to local day end (23:59:59.999).
     */
    fun utcPickerDateToLocalDayEnd(utcMillis: Long): Long {
        val utcCal = Calendar.getInstance(utcTimeZone).apply { timeInMillis = utcMillis }
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    /**
     * Converts UTC midnight millis from Material 3 DatePicker into a local timestamp preserving the
     * hour/minute/second of [referenceLocalMillis] so ordering stays intuitive.
     */
    fun utcPickerDateToLocalPreservingTime(
        utcMillis: Long,
        referenceLocalMillis: Long = System.currentTimeMillis()
    ): Long {
        val utcCal = Calendar.getInstance(utcTimeZone).apply { timeInMillis = utcMillis }
        return Calendar.getInstance().apply {
            timeInMillis = referenceLocalMillis
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }
}
