package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ReportPeriod
import com.example.domain.CurrencyFormatter
import com.example.domain.InsightSeverity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExpenseDonutChart
import com.example.ui.components.FintechCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.VicoIncomeVsExpenseChart
import com.example.ui.components.VicoSpendingTrendChart
import com.example.ui.components.categoryIconFor
import com.example.ui.theme.PennyTrackThemeTokens
import com.example.ui.viewmodel.PennyTrackUiState
import kotlin.math.roundToInt

@Composable
fun AnalyticsScreen(
    state: PennyTrackUiState,
    onSelectPeriod: (ReportPeriod) -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    onOpenReports: () -> Unit = {},
    onOpenNetWorth: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = PennyTrackThemeTokens.colors
    val currency = state.preferences.currency
    val hideBalance = state.preferences.hideBalance
    val report = state.analyticsReport

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("analytics_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Analytics & Reports",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Real insights computed from your stored data",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Period Selector (Daily / Weekly / Monthly / Yearly)
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ReportPeriod.entries.forEachIndexed { index, period ->
                    SegmentedButton(
                        selected = state.selectedReportPeriod == period,
                        onClick = { onSelectPeriod(period) },
                        shape = SegmentedButtonDefaults.itemShape(index, ReportPeriod.entries.size),
                        modifier = Modifier.testTag("period_${period.name.lowercase()}")
                    ) {
                        Text(period.label, maxLines = 1)
                    }
                }
            }
        }

        // Export CSV & PDF Action Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onExportCsv,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_csv_button")
                ) {
                    Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export CSV")
                }
                OutlinedButton(
                    onClick = onExportPdf,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_pdf_button")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export PDF")
                }
            }
        }

        // Open Full Reports & Preview Button + Net Worth Summary
        item {
            OutlinedButton(
                onClick = onOpenReports,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("open_full_reports_button")
            ) {
                Icon(Icons.Default.BarChart, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open Custom Reports & In-App Preview")
            }
        }

        // 90-Day Cash Flow Analysis & Runway
        item {
            val cf = state.cashFlowSummary
            FintechCard(onClick = onOpenNetWorth) {
                SectionHeader(
                    title = "90-Day Cash Flow & Net Worth",
                    actionText = "Net Worth",
                    onActionClick = onOpenNetWorth
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Inflow (90d)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(CurrencyFormatter.formatCompact(cf.totalInflow, currency, hideBalance), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.income)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Outflow (90d)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(CurrencyFormatter.formatCompact(cf.totalOutflow, currency, hideBalance), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.expense)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Burn / Mo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(CurrencyFormatter.formatCompact(cf.monthlyBurnRate, currency, hideBalance), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.warning)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                val runwayText = cf.runwayMonths?.let { "${it.roundToInt()} months runway at current burn" } ?: "Positive net cash flow"
                Text(
                    text = "Net Cash Flow: ${CurrencyFormatter.format(cf.netCashFlow, currency, hideValue = hideBalance)} • $runwayText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 2x2 KPI Summary Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AnalyticsKpiCard(
                        label = "Savings Rate",
                        value = "${report.savingsPercentage.roundToInt()}%",
                        subtext = "Net: ${CurrencyFormatter.formatCompact(report.netSavings, currency, hideBalance)}",
                        accent = if (report.netSavings >= 0) tokens.income else tokens.expense,
                        modifier = Modifier.weight(1f)
                    )
                    AnalyticsKpiCard(
                        label = "Avg Daily Expense",
                        value = CurrencyFormatter.formatCompact(report.averageDailyExpense, currency, hideBalance),
                        subtext = "${report.filteredTransactions.size} transactions",
                        accent = tokens.accentCyan,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val changeText = report.periodChangePercent?.let {
                        val prefix = if (it > 0) "+" else ""
                        "$prefix${it.roundToInt()}%"
                    } ?: "—"
                    val changeColor = when {
                        report.periodChangePercent == null -> MaterialTheme.colorScheme.onSurfaceVariant
                        report.periodChangePercent > 0 -> tokens.expense
                        else -> tokens.income
                    }
                    AnalyticsKpiCard(
                        label = "vs Previous ${report.period.label}",
                        value = changeText,
                        subtext = "Prev: ${CurrencyFormatter.formatCompact(report.previousPeriodExpense, currency, hideBalance)}",
                        accent = changeColor,
                        modifier = Modifier.weight(1f)
                    )
                    val topCat = report.categoryBreakdown.firstOrNull()
                    AnalyticsKpiCard(
                        label = "Highest Category",
                        value = topCat?.categoryName ?: "—",
                        subtext = topCat?.let { CurrencyFormatter.formatCompact(it.amount, currency, hideBalance) } ?: "No expenses",
                        accent = tokens.warning,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Income vs Expense Grouped Bar Chart (Vico)
        item {
            FintechCard {
                SectionHeader(title = "Income vs Expense (${report.period.label})")
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Income: ${CurrencyFormatter.format(report.totalIncome, currency, hideValue = hideBalance)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.income
                    )
                    Text(
                        text = "Expense: ${CurrencyFormatter.format(report.totalExpense, currency, hideValue = hideBalance)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.expense
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                VicoIncomeVsExpenseChart(
                    points = report.trendSeries,
                    currency = currency,
                    hideBalance = hideBalance
                )
            }
        }

        // Spending Trend Chart (Vico)
        item {
            FintechCard {
                SectionHeader(title = "Spending Trend")
                Spacer(modifier = Modifier.height(12.dp))
                VicoSpendingTrendChart(
                    points = report.trendSeries,
                    currency = currency,
                    hideBalance = hideBalance
                )
            }
        }

        // Category-wise Spending Breakdown
        item {
            FintechCard {
                SectionHeader(title = "Category-Wise Spending")
                Spacer(modifier = Modifier.height(14.dp))
                ExpenseDonutChart(
                    slices = report.categoryBreakdown,
                    totalExpense = report.totalExpense,
                    currency = currency,
                    hideBalance = hideBalance
                )
                if (report.categoryBreakdown.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        report.categoryBreakdown.forEach { slice ->
                            val sliceColor = Color(slice.colorHex)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = categoryIconFor(slice.categoryName),
                                        contentDescription = slice.categoryName,
                                        tint = sliceColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${slice.categoryName} (${slice.transactionCount})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${CurrencyFormatter.format(slice.amount, currency, hideValue = hideBalance)} • ${slice.percentage.roundToInt()}%",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (slice.percentage / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = sliceColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    strokeCap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }
        }

        // Smart Spending Insights, Predictions & Financial Tips
        item {
            SectionHeader(title = "Smart Insights & Forecast")
        }

        if (state.spendingPrediction.hasEnoughData) {
            item {
                val pred = state.spendingPrediction
                FintechCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(tokens.accentCyanContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = "Prediction",
                                tint = tokens.accentCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Month-End Projected Expense",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = CurrencyFormatter.format(pred.projectedMonthExpense, currency, hideValue = hideBalance),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = tokens.accentCyan
                            )
                            Text(
                                text = "Based on ${pred.daysElapsed}/${pred.daysInMonth} days elapsed (${CurrencyFormatter.format(pred.dailyAverageThisMonth, currency, hideValue = hideBalance)}/day)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (state.smartInsights.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.BarChart,
                    title = "Insights unlock as you track",
                    subtitle = "Add transactions and budgets so PennyTrack can compute real spending anomalies, forecasts, and savings tips."
                )
            }
        } else {
            items(state.smartInsights, key = { it.id }) { insight ->
                val accent = when (insight.severity) {
                    InsightSeverity.ALERT -> tokens.expense
                    InsightSeverity.WARNING -> tokens.warning
                    InsightSeverity.POSITIVE -> tokens.income
                    InsightSeverity.INFO -> tokens.accentCyan
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = insight.title,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = insight.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                insight.metricBadge?.let { badge ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = accent.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = insight.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}

@Composable
private fun AnalyticsKpiCard(
    label: String,
    value: String,
    subtext: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    FintechCard(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtext,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
