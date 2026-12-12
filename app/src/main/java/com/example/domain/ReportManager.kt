package com.example.domain

import com.example.data.local.BudgetEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.WalletEntity
import com.example.data.model.CurrencyOption
import com.example.data.model.ReportPeriod
import com.example.data.model.ReportType
import com.example.data.model.TransactionType
import java.io.OutputStream
import java.util.Calendar
import kotlin.math.roundToInt

data class GeneratedReportPreview(
    val type: ReportType,
    val title: String,
    val subtitle: String,
    val bookName: String,
    val analyticsReport: AnalyticsReport,
    val highlights: List<Pair<String, String>>,
    val rows: List<List<String>>
)

object ReportManager {

    fun buildPreview(
        reportType: ReportType,
        bookName: String,
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        budgets: List<BudgetEntity>,
        goals: List<SavingsGoalEntity>,
        currency: CurrencyOption,
        customStartMillis: Long,
        customEndMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): GeneratedReportPreview {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val curMonth = cal.get(Calendar.MONTH) + 1
        val curYear = cal.get(Calendar.YEAR)

        val analytics = when (reportType) {
            ReportType.ANNUAL -> AnalyticsCalculator.calculateReport(transactions, categories, ReportPeriod.YEARLY, nowMillis)
            ReportType.CUSTOM_RANGE -> AnalyticsCalculator.calculateCustomRangeReport(transactions, categories, customStartMillis, customEndMillis)
            else -> AnalyticsCalculator.calculateReport(transactions, categories, ReportPeriod.MONTHLY, nowMillis)
        }

        val highlights = mutableListOf<Pair<String, String>>()
        val rows = mutableListOf<List<String>>()

        when (reportType) {
            ReportType.MONTHLY, ReportType.ANNUAL, ReportType.CUSTOM_RANGE -> {
                highlights += "Income" to CurrencyFormatter.format(analytics.totalIncome, currency)
                highlights += "Expenses" to CurrencyFormatter.format(analytics.totalExpense, currency)
                highlights += "Net Savings" to CurrencyFormatter.format(analytics.netSavings, currency)
                highlights += "Savings Rate" to "${analytics.savingsPercentage.roundToInt()}%"
                highlights += "Avg Daily Spend" to CurrencyFormatter.format(analytics.averageDailyExpense, currency)
                analytics.filteredTransactions.take(40).forEach { tx ->
                    rows += listOf(
                        CurrencyFormatter.formatDate(tx.timestamp, "dd MMM yy"),
                        tx.description,
                        tx.categoryName,
                        CurrencyFormatter.format(if (tx.type == TransactionType.EXPENSE) -tx.amount else tx.amount, currency, showSign = true)
                    )
                }
            }
            ReportType.CATEGORY -> {
                highlights += "Categories Active" to "${analytics.categoryBreakdown.size}"
                highlights += "Top Category" to (analytics.categoryBreakdown.firstOrNull()?.categoryName ?: "None")
                highlights += "Total Spend" to CurrencyFormatter.format(analytics.totalExpense, currency)
                analytics.categoryBreakdown.forEach { slice ->
                    rows += listOf(
                        slice.categoryName,
                        "${slice.transactionCount} txns",
                        "${slice.percentage.roundToInt()}%",
                        CurrencyFormatter.format(slice.amount, currency)
                    )
                }
            }
            ReportType.TRANSACTION -> {
                val filtered = transactions.sortedByDescending { it.timestamp }
                highlights += "Total Count" to "${filtered.size}"
                highlights += "Total Inflow" to CurrencyFormatter.format(
                    CurrencyFormatter.sumAmounts(filtered.filter { it.type == TransactionType.INCOME }.map { it.amount }),
                    currency
                )
                highlights += "Total Outflow" to CurrencyFormatter.format(
                    CurrencyFormatter.sumAmounts(filtered.filter { it.type == TransactionType.EXPENSE }.map { it.amount }),
                    currency
                )
                filtered.take(60).forEach { tx ->
                    rows += listOf(
                        CurrencyFormatter.formatDate(tx.timestamp, "dd MMM yy"),
                        tx.description,
                        tx.paymentMethod.label,
                        CurrencyFormatter.format(if (tx.type == TransactionType.EXPENSE) -tx.amount else tx.amount, currency, showSign = true)
                    )
                }
            }
            ReportType.BUDGET -> {
                val monthBudgets = budgets.filter { it.month == curMonth && it.year == curYear }
                val totalLimit = CurrencyFormatter.sumAmounts(monthBudgets.map { BudgetRolloverCalculator.effectiveLimit(it) })
                highlights += "Active Budgets" to "${monthBudgets.size}"
                highlights += "Combined Limit" to CurrencyFormatter.format(totalLimit, currency)
                highlights += "Month Spend" to CurrencyFormatter.format(analytics.totalExpense, currency)
                monthBudgets.forEach { b ->
                    val effLimit = BudgetRolloverCalculator.effectiveLimit(b)
                    val spent = CurrencyFormatter.sumAmounts(
                        analytics.filteredTransactions
                            .filter { it.type == TransactionType.EXPENSE && (b.categoryId == null || it.categoryId == b.categoryId) }
                            .map { it.amount }
                    )
                    val rem = CurrencyFormatter.subtractAmounts(effLimit, spent)
                    rows += listOf(
                        b.categoryName,
                        "Limit ${CurrencyFormatter.format(effLimit, currency)}",
                        "Spent ${CurrencyFormatter.format(spent, currency)}",
                        "Left ${CurrencyFormatter.format(rem, currency)}"
                    )
                }
            }
            ReportType.SAVINGS -> {
                val targetTotal = CurrencyFormatter.sumAmounts(goals.map { it.targetAmount })
                val savedTotal = CurrencyFormatter.sumAmounts(goals.map { it.currentAmount })
                highlights += "Goals Count" to "${goals.size}"
                highlights += "Saved Total" to CurrencyFormatter.format(savedTotal, currency)
                highlights += "Target Total" to CurrencyFormatter.format(targetTotal, currency)
                goals.forEach { g ->
                    val pct = if (g.targetAmount > 0.0) ((g.currentAmount / g.targetAmount) * 100.0).roundToInt() else 0
                    rows += listOf(
                        g.name,
                        "$pct%",
                        CurrencyFormatter.format(g.currentAmount, currency),
                        CurrencyFormatter.format(g.targetAmount, currency)
                    )
                }
            }
        }

        val subtitle = when (reportType) {
            ReportType.CUSTOM_RANGE -> "${CurrencyFormatter.formatDate(customStartMillis)} – ${CurrencyFormatter.formatDate(customEndMillis)}"
            ReportType.ANNUAL -> "Year $curYear Summary"
            else -> CurrencyFormatter.formatMonthYear(curMonth, curYear)
        }

        return GeneratedReportPreview(
            type = reportType,
            title = "${reportType.label} Report",
            subtitle = "$bookName • $subtitle",
            bookName = bookName,
            analyticsReport = analytics,
            highlights = highlights,
            rows = rows
        )
    }

    fun exportPreviewCsv(
        preview: GeneratedReportPreview,
        wallets: List<WalletEntity>,
        currency: CurrencyOption
    ): String {
        return when (preview.type) {
            ReportType.CATEGORY, ReportType.BUDGET, ReportType.SAVINGS -> {
                val sb = StringBuilder()
                sb.appendLine("# PennyTrack - ${preview.title}")
                sb.appendLine("# ${preview.subtitle}")
                preview.highlights.forEach { (k, v) -> sb.appendLine("# $k: $v") }
                preview.rows.forEach { row -> sb.appendLine(row.joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" }) }
                sb.toString()
            }
            else -> ExportManager.generateCsvReport(
                transactions = preview.analyticsReport.filteredTransactions,
                wallets = wallets,
                currency = currency,
                reportTitle = "${preview.title} (${preview.subtitle})"
            )
        }
    }

    fun exportPreviewPdf(
        outputStream: OutputStream,
        preview: GeneratedReportPreview,
        wallets: List<WalletEntity>,
        currency: CurrencyOption
    ) {
        ExportManager.writePdfReport(
            outputStream = outputStream,
            report = preview.analyticsReport,
            wallets = wallets,
            currency = currency
        )
    }
}
