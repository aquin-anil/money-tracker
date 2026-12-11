package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TransactionEntity
import com.example.data.model.ReportPeriod
import com.example.data.model.TransactionType
import com.example.domain.AnalyticsCalculator
import com.example.domain.CurrencyFormatter
import com.example.domain.InsightSeverity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExpenseDonutChart
import com.example.ui.components.FintechCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TransactionRowItem
import com.example.ui.components.VicoSpendingTrendChart
import com.example.ui.theme.PennyTrackThemeTokens
import com.example.ui.viewmodel.PennyTrackUiState

@Composable
fun DashboardScreen(
    state: PennyTrackUiState,
    onToggleHideBalance: () -> Unit,
    onQuickAddExpense: () -> Unit,
    onQuickAddIncome: () -> Unit,
    onTransactionClick: (TransactionEntity) -> Unit,
    onSeeAllTransactions: () -> Unit,
    onOpenWallets: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onEnableDemoMode: () -> Unit,
    onExitDemoMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = PennyTrackThemeTokens.colors
    val currency = state.preferences.currency
    val hideBalance = state.preferences.hideBalance

    val walletNameMap = remember(state.wallets) { state.wallets.associate { it.id to it.name } }
    val categoryColorMap = remember(state.categories) { state.categories.associate { it.id to it.colorHex } }
    val monthlyBreakdownReport = remember(state.transactions, state.categories) {
        AnalyticsCalculator.calculateReport(state.transactions, state.categories, ReportPeriod.MONTHLY)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "PennyTrack",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Personal Money Manager • ${currency.code}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, tokens.cardBorder.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenWallets)
                        .testTag("dashboard_wallets_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = "Wallets",
                            tint = tokens.accentCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${state.wallets.size} Wallets",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Optional Demo Mode Banner
        if (state.preferences.demoModeActive) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.accentCyanContainer,
                    border = BorderStroke(1.dp, tokens.accentCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Science,
                            contentDescription = "Demo mode",
                            tint = tokens.accentCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Demo Mode — Sample data active",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onExitDemoMode) {
                            Text("Reset", color = tokens.accentCyan, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Hero Balance Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(tokens.heroStart, tokens.heroMid, tokens.heroEnd)
                        )
                    )
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0x3310D9A0), Color.Transparent),
                                center = Offset(size.width * 0.88f, size.height * 0.15f),
                                radius = size.width * 0.52f
                            ),
                            radius = size.width * 0.52f,
                            center = Offset(size.width * 0.88f, size.height * 0.15f)
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0x2A22D3EE), Color.Transparent),
                                center = Offset(size.width * 0.12f, size.height * 0.92f),
                                radius = size.width * 0.45f
                            ),
                            radius = size.width * 0.45f,
                            center = Offset(size.width * 0.12f, size.height * 0.92f)
                        )
                    }
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Total Available Balance",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFB4C5E4)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = CurrencyFormatter.format(
                                    amount = state.totalAvailableBalance,
                                    currency = currency,
                                    hideValue = hideBalance
                                ),
                                style = MaterialTheme.typography.displayMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.testTag("hero_total_balance")
                            )
                        }
                        IconButton(
                            onClick = onToggleHideBalance,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                                .testTag("toggle_balance_visibility")
                        ) {
                            Icon(
                                imageVector = if (hideBalance) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (hideBalance) "Show balances" else "Hide balances",
                                tint = Color.White
                            )
                        }
                    }

                    // Monthly Summary Row inside Hero Card
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HeroMetricTile(
                            label = "Income",
                            value = CurrencyFormatter.formatCompact(state.currentMonthIncome, currency, hideBalance),
                            icon = Icons.Default.ArrowDownward,
                            accent = Color(0xFF10D9A0),
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetricTile(
                            label = "Expenses",
                            value = CurrencyFormatter.formatCompact(state.currentMonthExpense, currency, hideBalance),
                            icon = Icons.Default.ArrowUpward,
                            accent = Color(0xFFFB7185),
                            modifier = Modifier.weight(1f)
                        )
                        val remaining = state.remainingMonthlyBudget
                        HeroMetricTile(
                            label = "Budget Left",
                            value = if (remaining != null) {
                                CurrencyFormatter.formatCompact(remaining, currency, hideBalance)
                            } else "Set Budget",
                            icon = Icons.Default.Savings,
                            accent = if (remaining != null && remaining < 0) Color(0xFFFB7185) else Color(0xFF22D3EE),
                            onClick = onOpenBudgets,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Quick Add Expense & Add Income Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onQuickAddExpense,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.expenseContainer,
                        contentColor = tokens.expense
                    ),
                    border = BorderStroke(1.dp, tokens.expense.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("quick_add_expense_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Expense", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onQuickAddIncome,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.incomeContainer,
                        contentColor = tokens.income
                    ),
                    border = BorderStroke(1.dp, tokens.income.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("quick_add_income_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Income", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Quick Module Shortcuts: Wallets, Savings Goals, Recurring
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickModuleCard(
                    title = "Wallets",
                    subtitle = "${state.wallets.size} accounts",
                    icon = Icons.Default.AccountBalanceWallet,
                    accent = tokens.accentCyan,
                    onClick = onOpenWallets,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shortcut_wallets")
                )
                val activeGoals = state.savingsGoals.count { !it.isCompleted }
                QuickModuleCard(
                    title = "Goals",
                    subtitle = "$activeGoals active",
                    icon = Icons.Default.Savings,
                    accent = tokens.income,
                    onClick = onOpenGoals,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shortcut_goals")
                )
                val activeRecurring = state.recurringTransactions.count { it.isActive }
                QuickModuleCard(
                    title = "Recurring",
                    subtitle = "$activeRecurring active",
                    icon = Icons.Default.EventRepeat,
                    accent = tokens.warning,
                    onClick = onOpenRecurring,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shortcut_recurring")
                )
            }
        }

        // Smart Insight Preview (only when real stored data produces insights)
        if (state.smartInsights.isNotEmpty()) {
            item {
                val topInsight = state.smartInsights.first()
                val badgeColor = when (topInsight.severity) {
                    InsightSeverity.ALERT -> tokens.expense
                    InsightSeverity.WARNING -> tokens.warning
                    InsightSeverity.POSITIVE -> tokens.income
                    InsightSeverity.INFO -> tokens.accentCyan
                }
                FintechCard(onClick = onOpenAnalytics) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(badgeColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Smart insight",
                                tint = badgeColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = topInsight.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = topInsight.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Expense Breakdown Donut Chart
        item {
            FintechCard {
                SectionHeader(
                    title = "Expense Breakdown (This Month)",
                    actionText = "Analytics",
                    onActionClick = onOpenAnalytics
                )
                Spacer(modifier = Modifier.height(14.dp))
                ExpenseDonutChart(
                    slices = monthlyBreakdownReport.categoryBreakdown,
                    totalExpense = monthlyBreakdownReport.totalExpense,
                    currency = currency,
                    hideBalance = hideBalance
                )
            }
        }

        // Monthly Spending Graph (Vico)
        item {
            FintechCard {
                SectionHeader(
                    title = "Monthly Spending Trend",
                    actionText = "Reports",
                    onActionClick = onOpenAnalytics
                )
                Spacer(modifier = Modifier.height(12.dp))
                VicoSpendingTrendChart(
                    points = state.last6MonthsSeries,
                    currency = currency,
                    hideBalance = hideBalance
                )
            }
        }

        // Recent Transactions Header
        item {
            SectionHeader(
                title = "Recent Transactions",
                actionText = if (state.transactions.isNotEmpty()) "See all" else null,
                onActionClick = onSeeAllTransactions
            )
        }

        if (state.transactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.ReceiptLong,
                    title = "No transactions yet",
                    subtitle = "Start logging your expenses or income, or load optional Demo Mode to explore charts and budgets.",
                    actionLabel = "Try Demo Mode",
                    onAction = onEnableDemoMode
                )
            }
        } else {
            item {
                FintechCard {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        state.transactions.take(6).forEach { tx ->
                            TransactionRowItem(
                                transaction = tx,
                                walletName = walletNameMap[tx.walletId] ?: "Wallet",
                                categoryColorHex = categoryColorMap[tx.categoryId] ?: 0xFF94A3B8,
                                currency = currency,
                                hideBalance = hideBalance,
                                onClick = { onTransactionClick(tx) }
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun HeroMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val clickableMod = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    Column(
        modifier = clickableMod
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFB4C5E4),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickModuleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FintechCard(onClick = onClick, modifier = modifier) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
