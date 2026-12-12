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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DashboardCustomize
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.data.model.DashboardWidgetId
import com.example.data.model.ReportPeriod
import com.example.domain.AnalyticsCalculator
import com.example.domain.CurrencyFormatter
import com.example.domain.InsightSeverity
import com.example.ui.components.BookSwitcherDialog
import com.example.ui.components.CustomizeDashboardWidgetsDialog
import com.example.ui.components.DashboardBudgetProgressPreviewCard
import com.example.ui.components.DashboardSavingsGoalsPreviewCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExpenseDonutChart
import com.example.ui.components.FinanceHubGridCard
import com.example.ui.components.FintechCard
import com.example.ui.components.QuickSmartActionsStrip
import com.example.ui.components.SafeToSpendCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SpendingCalendarPreviewCard
import com.example.ui.components.TransactionRowItem
import com.example.ui.components.UpcomingBillsAndRenewalsCard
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
    onOpenCalendar: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenVoiceEntry: () -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenSplits: () -> Unit,
    onOpenChallenges: () -> Unit,
    onOpenSubscriptions: () -> Unit,
    onOpenDebtsLoans: () -> Unit,
    onOpenNetWorth: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenBooksCategories: () -> Unit,
    onSwitchBook: (Long) -> Unit,
    onSaveDashboardWidgets: (List<DashboardWidgetId>, Set<DashboardWidgetId>) -> Unit,
    onEnableDemoMode: () -> Unit,
    onExitDemoMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = PennyTrackThemeTokens.colors
    val currency = state.preferences.currency
    val hideBalance = state.preferences.hideBalance

    var showBookDialog by remember { mutableStateOf(false) }
    var showCustomizeDialog by remember { mutableStateOf(false) }

    val walletNameMap = remember(state.wallets) { state.wallets.associate { it.id to it.name } }
    val categoryColorMap = remember(state.categories) { state.categories.associate { it.id to it.colorHex } }
    val monthlyBreakdownReport = remember(state.transactions, state.categories) {
        AnalyticsCalculator.calculateReport(state.transactions, state.categories, ReportPeriod.MONTHLY)
    }
    val activeWidgets = remember(state.preferences.widgetOrderCsv, state.preferences.visibleWidgetsCsv) {
        val visible = state.preferences.visibleWidgets
        state.preferences.orderedWidgets.filter { it in visible }
    }

    if (showBookDialog) {
        BookSwitcherDialog(
            books = state.books,
            activeBookId = state.preferences.activeBookId,
            onSelectBook = onSwitchBook,
            onManageBooks = onOpenBooksCategories,
            onDismiss = { showBookDialog = false }
        )
    }

    if (showCustomizeDialog) {
        CustomizeDashboardWidgetsDialog(
            currentOrder = state.preferences.orderedWidgets,
            currentVisible = state.preferences.visibleWidgets,
            onSave = onSaveDashboardWidgets,
            onDismiss = { showCustomizeDialog = false }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row with Book Switcher, Customize, Wallets
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PennyTrack",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showBookDialog = true }
                            .testTag("dashboard_book_switcher")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${state.activeBook?.name ?: "Personal"} • ${currency.code}",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.accentCyan,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Switch book", tint = tokens.accentCyan, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = { showCustomizeDialog = true },
                        modifier = Modifier.size(48.dp).testTag("dashboard_customize_button")
                    ) {
                        Icon(Icons.Default.DashboardCustomize, contentDescription = "Customize dashboard widgets")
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
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = "Wallets", tint = tokens.accentCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("${state.wallets.size}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Demo Mode Banner
        if (state.preferences.demoModeActive) {
            item(key = "demo_banner") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.accentCyanContainer,
                    border = BorderStroke(1.dp, tokens.accentCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Science, contentDescription = "Demo mode", tint = tokens.accentCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Demo Mode — Sample data active", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        TextButton(onClick = onExitDemoMode) { Text("Reset", color = tokens.accentCyan, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }

        // Hero Balance Card
        item(key = "hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(colors = listOf(tokens.heroStart, tokens.heroMid, tokens.heroEnd)))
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
                            Text("Total Available Balance", style = MaterialTheme.typography.labelLarge, color = Color(0xFFB4C5E4))
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = CurrencyFormatter.format(state.totalAvailableBalance, currency, hideValue = hideBalance),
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

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            value = if (remaining != null) CurrencyFormatter.formatCompact(remaining, currency, hideBalance) else "Set Budget",
                            icon = Icons.Default.Savings,
                            accent = if (remaining != null && remaining < 0) Color(0xFFFB7185) else Color(0xFF22D3EE),
                            onClick = onOpenBudgets,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Primary Add Expense / Income Buttons
        item(key = "primary_actions") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onQuickAddExpense,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.expenseContainer, contentColor = tokens.expense),
                    border = BorderStroke(1.dp, tokens.expense.copy(alpha = 0.35f)),
                    modifier = Modifier.weight(1f).height(52.dp).testTag("quick_add_expense_button")
                ) {
                    Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Expense", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onQuickAddIncome,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.incomeContainer, contentColor = tokens.income),
                    border = BorderStroke(1.dp, tokens.income.copy(alpha = 0.35f)),
                    modifier = Modifier.weight(1f).height(52.dp).testTag("quick_add_income_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Income", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Finance Hub Shortcuts Grid
        item(key = "finance_hub") {
            FinanceHubGridCard(
                onOpenCalendar = onOpenCalendar,
                onOpenSplits = onOpenSplits,
                onOpenChallenges = onOpenChallenges,
                onOpenSubscriptions = onOpenSubscriptions,
                onOpenDebtsLoans = onOpenDebtsLoans,
                onOpenNetWorth = onOpenNetWorth,
                onOpenReports = onOpenReports,
                onOpenBooksCategories = onOpenBooksCategories
            )
        }

        // Smart Insight Preview
        if (state.smartInsights.isNotEmpty()) {
            item(key = "smart_insight") {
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
                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(badgeColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "Smart insight", tint = badgeColor, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(topInsight.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(topInsight.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Customizable Ordered Dashboard Widgets
        items(activeWidgets, key = { it.name }) { widgetId ->
            when (widgetId) {
                DashboardWidgetId.SAFE_TO_SPEND -> SafeToSpendCard(state = state, onClickBudgets = onOpenBudgets)
                DashboardWidgetId.QUICK_ACTIONS -> QuickSmartActionsStrip(
                    onScanReceipt = onOpenScanner,
                    onVoiceEntry = onOpenVoiceEntry,
                    onCalculator = onOpenCalculator,
                    onTemplates = onOpenTemplates
                )
                DashboardWidgetId.CALENDAR_PREVIEW -> SpendingCalendarPreviewCard(state = state, onOpenCalendar = onOpenCalendar)
                DashboardWidgetId.UPCOMING_BILLS -> UpcomingBillsAndRenewalsCard(
                    state = state,
                    onOpenRecurring = onOpenRecurring,
                    onOpenSubscriptions = onOpenSubscriptions,
                    onOpenLoans = onOpenDebtsLoans
                )
                DashboardWidgetId.BUDGET_PROGRESS -> DashboardBudgetProgressPreviewCard(state = state, onOpenBudgets = onOpenBudgets)
                DashboardWidgetId.SAVINGS_GOALS -> DashboardSavingsGoalsPreviewCard(state = state, onOpenGoals = onOpenGoals)
                DashboardWidgetId.SPENDING_GRAPH -> FintechCard {
                    SectionHeader(title = "Monthly Spending Trend", actionText = "Reports", onActionClick = onOpenReports)
                    Spacer(Modifier.height(12.dp))
                    VicoSpendingTrendChart(points = state.last6MonthsSeries, currency = currency, hideBalance = hideBalance)
                }
                DashboardWidgetId.EXPENSE_BREAKDOWN -> FintechCard {
                    SectionHeader(title = "Expense Breakdown (This Month)", actionText = "Analytics", onActionClick = onOpenAnalytics)
                    Spacer(Modifier.height(14.dp))
                    ExpenseDonutChart(slices = monthlyBreakdownReport.categoryBreakdown, totalExpense = monthlyBreakdownReport.totalExpense, currency = currency, hideBalance = hideBalance)
                }
                DashboardWidgetId.RECENT_TRANSACTIONS -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            title = "Recent Transactions",
                            actionText = if (state.transactions.isNotEmpty()) "See all" else null,
                            onActionClick = onSeeAllTransactions
                        )
                        if (state.transactions.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                                title = "No transactions yet",
                                subtitle = "Start logging your expenses or income, or load optional Demo Mode to explore charts, calendars, budgets, and goals.",
                                actionLabel = "Try Demo Mode",
                                onAction = onEnableDemoMode
                            )
                        } else {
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
                }
            }
        }

        item(key = "bottom_spacer") { Spacer(Modifier.height(16.dp)) }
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
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFB4C5E4), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
