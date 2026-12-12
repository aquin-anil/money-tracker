package com.example.domain

import com.example.data.local.CategoryEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.ReportPeriod
import com.example.data.model.TransactionType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class CategorySpendSlice(
    val categoryId: Long,
    val categoryName: String,
    val amount: Double,
    val percentage: Float,
    val colorHex: Long,
    val transactionCount: Int
)

data class ChartPeriodPoint(
    val label: String,
    val income: Double,
    val expense: Double
)

data class AnalyticsReport(
    val period: ReportPeriod,
    val totalIncome: Double,
    val totalExpense: Double,
    val netSavings: Double,
    val savingsPercentage: Double,
    val averageDailyExpense: Double,
    val previousPeriodExpense: Double,
    val periodChangePercent: Double?,
    val categoryBreakdown: List<CategorySpendSlice>,
    val trendSeries: List<ChartPeriodPoint>,
    val filteredTransactions: List<TransactionEntity>
)

object AnalyticsCalculator {

    fun calculateReport(
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        period: ReportPeriod,
        nowMillis: Long = System.currentTimeMillis()
    ): AnalyticsReport {
        val (startMillis, endMillis, prevStartMillis, prevEndMillis, daysCount) = periodBounds(period, nowMillis)

        val periodTx = transactions.filter { it.timestamp in startMillis..endMillis }
        val prevTx = transactions.filter { it.timestamp in prevStartMillis..prevEndMillis }

        val totalIncome = CurrencyFormatter.sumAmounts(
            periodTx.filter { it.type == TransactionType.INCOME }.map { it.amount }
        )
        val totalExpense = CurrencyFormatter.sumAmounts(
            periodTx.filter { it.type == TransactionType.EXPENSE }.map { it.amount }
        )
        val prevExpense = CurrencyFormatter.sumAmounts(
            prevTx.filter { it.type == TransactionType.EXPENSE }.map { it.amount }
        )
        val netSavings = CurrencyFormatter.subtractAmounts(totalIncome, totalExpense)
        val savingsPct = if (totalIncome > 0.0) {
            ((netSavings / totalIncome) * 100.0).coerceIn(-999.0, 100.0)
        } else {
            0.0
        }
        val avgDailyExpense = if (daysCount > 0) {
            CurrencyFormatter.roundAmount(totalExpense / daysCount.toDouble())
        } else 0.0

        val periodChangePct = if (prevExpense > 0.0) {
            CurrencyFormatter.roundAmount(((totalExpense - prevExpense) / prevExpense) * 100.0)
        } else null

        val categoryColorMap = categories.associate { it.id to it.colorHex }
        val expenseTx = periodTx.filter { it.type == TransactionType.EXPENSE }
        val breakdown = expenseTx
            .groupBy { it.categoryId to it.categoryName }
            .map { (key, list) ->
                val sum = CurrencyFormatter.sumAmounts(list.map { it.amount })
                val pct = if (totalExpense > 0.0) (sum / totalExpense * 100.0).toFloat() else 0f
                CategorySpendSlice(
                    categoryId = key.first,
                    categoryName = key.second,
                    amount = sum,
                    percentage = pct,
                    colorHex = categoryColorMap[key.first] ?: 0xFF94A3B8,
                    transactionCount = list.size
                )
            }
            .sortedByDescending { it.amount }

        val trend = buildTrendSeries(periodTx, period, nowMillis)

        return AnalyticsReport(
            period = period,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netSavings = netSavings,
            savingsPercentage = CurrencyFormatter.roundAmount(savingsPct),
            averageDailyExpense = avgDailyExpense,
            previousPeriodExpense = prevExpense,
            periodChangePercent = periodChangePct,
            categoryBreakdown = breakdown,
            trendSeries = trend,
            filteredTransactions = periodTx
        )
    }

    private data class PeriodBounds(
        val start: Long,
        val end: Long,
        val prevStart: Long,
        val prevEnd: Long,
        val activeDays: Int
    )

    private fun periodBounds(period: ReportPeriod, nowMillis: Long): PeriodBounds {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val end = endOfDay(cal)

        return when (period) {
            ReportPeriod.DAILY -> {
                val start = startOfDay(cal)
                val prevCal = Calendar.getInstance().apply {
                    timeInMillis = start
                    add(Calendar.DAY_OF_YEAR, -1)
                }
                PeriodBounds(start, end, startOfDay(prevCal), endOfDay(prevCal), 1)
            }
            ReportPeriod.WEEKLY -> {
                val startCal = Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, -6)
                }
                val start = startOfDay(startCal)
                val prevEndCal = Calendar.getInstance().apply {
                    timeInMillis = start
                    add(Calendar.MILLISECOND, -1)
                }
                val prevStartCal = Calendar.getInstance().apply {
                    timeInMillis = start
                    add(Calendar.DAY_OF_YEAR, -7)
                }
                PeriodBounds(start, end, startOfDay(prevStartCal), endOfDay(prevEndCal), 7)
            }
            ReportPeriod.MONTHLY -> {
                val startCal = Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val start = startOfDay(startCal)
                val elapsedDays = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
                val prevMonthCal = Calendar.getInstance().apply {
                    timeInMillis = start
                    add(Calendar.MONTH, -1)
                }
                val prevEndCal = Calendar.getInstance().apply {
                    timeInMillis = start
                    add(Calendar.MILLISECOND, -1)
                }
                PeriodBounds(start, end, startOfDay(prevMonthCal), endOfDay(prevEndCal), elapsedDays)
            }
            ReportPeriod.YEARLY -> {
                val startCal = Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    set(Calendar.MONTH, Calendar.JANUARY)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val start = startOfDay(startCal)
                val elapsedDays = cal.get(Calendar.DAY_OF_YEAR).coerceAtLeast(1)
                val prevStartCal = Calendar.getInstance().apply {
                    timeInMillis = start
                    add(Calendar.YEAR, -1)
                }
                val prevEndCal = Calendar.getInstance().apply {
                    timeInMillis = start
                    add(Calendar.MILLISECOND, -1)
                }
                PeriodBounds(start, end, startOfDay(prevStartCal), endOfDay(prevEndCal), elapsedDays)
            }
        }
    }

    private fun buildTrendSeries(
        periodTx: List<TransactionEntity>,
        period: ReportPeriod,
        nowMillis: Long
    ): List<ChartPeriodPoint> {
        return when (period) {
            ReportPeriod.DAILY -> {
                val slots = listOf(0..5 to "12a-6a", 6..11 to "6a-12p", 12..17 to "12p-6p", 18..23 to "6p-12a")
                slots.map { (range, label) ->
                    val matching = periodTx.filter { tx ->
                        val h = Calendar.getInstance().apply { timeInMillis = tx.timestamp }.get(Calendar.HOUR_OF_DAY)
                        h in range
                    }
                    ChartPeriodPoint(
                        label = label,
                        income = CurrencyFormatter.sumAmounts(matching.filter { it.type == TransactionType.INCOME }.map { it.amount }),
                        expense = CurrencyFormatter.sumAmounts(matching.filter { it.type == TransactionType.EXPENSE }.map { it.amount })
                    )
                }
            }
            ReportPeriod.WEEKLY -> {
                val fmt = SimpleDateFormat("EEE", Locale.getDefault())
                (6 downTo 0).map { offset ->
                    val dayCal = Calendar.getInstance().apply {
                        timeInMillis = nowMillis
                        add(Calendar.DAY_OF_YEAR, -offset)
                    }
                    val s = startOfDay(dayCal)
                    val e = endOfDay(dayCal)
                    val matching = periodTx.filter { it.timestamp in s..e }
                    ChartPeriodPoint(
                        label = fmt.format(Date(s)),
                        income = CurrencyFormatter.sumAmounts(matching.filter { it.type == TransactionType.INCOME }.map { it.amount }),
                        expense = CurrencyFormatter.sumAmounts(matching.filter { it.type == TransactionType.EXPENSE }.map { it.amount })
                    )
                }
            }
            ReportPeriod.MONTHLY -> {
                val buckets = listOf(1..6 to "1-6", 7..12 to "7-12", 13..18 to "13-18", 19..24 to "19-24", 25..31 to "25-31")
                buckets.map { (days, label) ->
                    val matching = periodTx.filter { tx ->
                        val d = Calendar.getInstance().apply { timeInMillis = tx.timestamp }.get(Calendar.DAY_OF_MONTH)
                        d in days
                    }
                    ChartPeriodPoint(
                        label = label,
                        income = CurrencyFormatter.sumAmounts(matching.filter { it.type == TransactionType.INCOME }.map { it.amount }),
                        expense = CurrencyFormatter.sumAmounts(matching.filter { it.type == TransactionType.EXPENSE }.map { it.amount })
                    )
                }
            }
            ReportPeriod.YEARLY -> {
                val monthLabels = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
                monthLabels.mapIndexed { idx, label ->
                    val matching = periodTx.filter { tx ->
                        Calendar.getInstance().apply { timeInMillis = tx.timestamp }.get(Calendar.MONTH) == idx
                    }
                    ChartPeriodPoint(
                        label = label,
                        income = CurrencyFormatter.sumAmounts(matching.filter { it.type == TransactionType.INCOME }.map { it.amount }),
                        expense = CurrencyFormatter.sumAmounts(matching.filter { it.type == TransactionType.EXPENSE }.map { it.amount })
                    )
                }
            }
        }
    }

    fun buildLast6MonthsSeries(
        transactions: List<TransactionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ChartPeriodPoint> {
        val fmt = SimpleDateFormat("MMM", Locale.getDefault())
        return (5 downTo 0).map { offset ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, -offset)
            }
            val targetMonth = cal.get(Calendar.MONTH)
            val targetYear = cal.get(Calendar.YEAR)
            val matching = transactions.filter { tx ->
                val c = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
                c.get(Calendar.MONTH) == targetMonth && c.get(Calendar.YEAR) == targetYear
            }
            ChartPeriodPoint(
                label = fmt.format(cal.time),
                income = CurrencyFormatter.sumAmounts(matching.filter { it.type == TransactionType.INCOME }.map { it.amount }),
                expense = CurrencyFormatter.sumAmounts(matching.filter { it.type == TransactionType.EXPENSE }.map { it.amount })
            )
        }
    }

    fun calculateCustomRangeReport(
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        startMillis: Long,
        endMillis: Long
    ): AnalyticsReport {
        val s = minOf(startMillis, endMillis)
        val e = maxOf(startMillis, endMillis)
        val periodTx = transactions.filter { it.timestamp in s..e }
        val totalIncome = CurrencyFormatter.sumAmounts(
            periodTx.filter { it.type == TransactionType.INCOME }.map { it.amount }
        )
        val totalExpense = CurrencyFormatter.sumAmounts(
            periodTx.filter { it.type == TransactionType.EXPENSE }.map { it.amount }
        )
        val netSavings = CurrencyFormatter.subtractAmounts(totalIncome, totalExpense)
        val savingsPct = if (totalIncome > 0.0) {
            ((netSavings / totalIncome) * 100.0).coerceIn(-999.0, 100.0)
        } else 0.0
        val days = (((e - s) / (24L * 60L * 60L * 1000L)) + 1L).coerceAtLeast(1L)
        val avgDaily = CurrencyFormatter.roundAmount(totalExpense / days.toDouble())
        val categoryColorMap = categories.associate { it.id to it.colorHex }
        val breakdown = periodTx.filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.categoryId to it.categoryName }
            .map { (key, list) ->
                val sum = CurrencyFormatter.sumAmounts(list.map { it.amount })
                val pct = if (totalExpense > 0.0) (sum / totalExpense * 100.0).toFloat() else 0f
                CategorySpendSlice(
                    categoryId = key.first,
                    categoryName = key.second,
                    amount = sum,
                    percentage = pct,
                    colorHex = categoryColorMap[key.first] ?: 0xFF94A3B8,
                    transactionCount = list.size
                )
            }
            .sortedByDescending { it.amount }

        return AnalyticsReport(
            period = ReportPeriod.MONTHLY,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netSavings = netSavings,
            savingsPercentage = CurrencyFormatter.roundAmount(savingsPct),
            averageDailyExpense = avgDaily,
            previousPeriodExpense = 0.0,
            periodChangePercent = null,
            categoryBreakdown = breakdown,
            trendSeries = buildLast6MonthsSeries(periodTx, e),
            filteredTransactions = periodTx
        )
    }

    data class CashFlowSummary(
        val totalInflow: Double,
        val totalOutflow: Double,
        val netCashFlow: Double,
        val monthlyBurnRate: Double,
        val runwayMonths: Double?
    )

    fun calculateCashFlow(
        transactions: List<TransactionEntity>,
        currentTotalBalance: Double,
        nowMillis: Long = System.currentTimeMillis()
    ): CashFlowSummary {
        val last90DaysStart = nowMillis - 90L * 24L * 60L * 60L * 1000L
        val recent = transactions.filter { it.timestamp >= last90DaysStart }
        val inflow = CurrencyFormatter.sumAmounts(
            recent.filter { it.type == TransactionType.INCOME }.map { it.amount }
        )
        val outflow = CurrencyFormatter.sumAmounts(
            recent.filter { it.type == TransactionType.EXPENSE }.map { it.amount }
        )
        val net = CurrencyFormatter.subtractAmounts(inflow, outflow)
        val burnRate = CurrencyFormatter.roundAmount(outflow / 3.0)
        val runway = if (burnRate > 0.0 && currentTotalBalance > 0.0) {
            CurrencyFormatter.roundAmount(currentTotalBalance / burnRate)
        } else null
        return CashFlowSummary(
            totalInflow = inflow,
            totalOutflow = outflow,
            netCashFlow = net,
            monthlyBurnRate = burnRate,
            runwayMonths = runway
        )
    }

    private fun startOfDay(cal: Calendar): Long = (cal.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun endOfDay(cal: Calendar): Long = (cal.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis
}
