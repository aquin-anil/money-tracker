package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CreditScore
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.GroupWork
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FinancialBookEntity
import com.example.data.model.CurrencyOption
import com.example.data.model.DashboardWidgetId
import com.example.data.model.SubscriptionStatus
import com.example.data.model.TransactionType
import com.example.domain.CurrencyFormatter
import com.example.ui.theme.PennyTrackThemeTokens
import com.example.ui.viewmodel.PennyTrackUiState
import java.util.Calendar
import kotlin.math.roundToInt

@Composable
fun SafeToSpendCard(
    state: PennyTrackUiState,
    onClickBudgets: () -> Unit
) {
    val tokens = PennyTrackThemeTokens.colors
    val s = state.safeToSpend
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalance
    val safeColor = if (s.safeToSpend >= 0) tokens.income else tokens.expense

    FintechCard(
        onClick = onClickBudgets,
        modifier = Modifier.testTag("safe_to_spend_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Safe to Spend This Month",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Balance minus planned bills & unspent budgets",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = safeColor.copy(alpha = 0.16f)
            ) {
                Text(
                    text = CurrencyFormatter.format(s.safeToSpend, currency, hideValue = hide),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = safeColor,
                    modifier = Modifier
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("safe_to_spend_amount")
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SafeChip("Planned Bills", CurrencyFormatter.formatCompact(s.totalPlannedExpenses, currency, hide), tokens.warning, Modifier.weight(1f))
            SafeChip("Budget Reserve", CurrencyFormatter.formatCompact(s.remainingBudgetCommitments, currency, hide), tokens.accentCyan, Modifier.weight(1f))
            SafeChip("Wallets", CurrencyFormatter.formatCompact(s.currentBalance, currency, hide), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SafeChip(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.10f))
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun QuickSmartActionsStrip(
    onScanReceipt: () -> Unit,
    onVoiceEntry: () -> Unit,
    onCalculator: () -> Unit,
    onTemplates: () -> Unit
) {
    val tokens = PennyTrackThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SmartActionChip("Scan Receipt", Icons.Default.DocumentScanner, tokens.accentCyan, "action_scan_receipt", onScanReceipt)
        SmartActionChip("Voice Entry", Icons.Default.Mic, tokens.income, "action_voice_entry", onVoiceEntry)
        SmartActionChip("Calculator", Icons.Default.Calculate, tokens.warning, "action_calculator", onCalculator)
        SmartActionChip("Templates", Icons.Default.Bolt, MaterialTheme.colorScheme.primary, "action_templates", onTemplates)
    }
}

@Composable
private fun SmartActionChip(
    label: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, PennyTrackThemeTokens.colors.cardBorder),
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun SpendingCalendarPreviewCard(
    state: PennyTrackUiState,
    onOpenCalendar: () -> Unit
) {
    val tokens = PennyTrackThemeTokens.colors
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalance
    val daySummaries = remember(state.transactions) {
        val cal = Calendar.getInstance()
        (6 downTo 0).map { offset ->
            val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val year = c.get(Calendar.YEAR)
            val doy = c.get(Calendar.DAY_OF_YEAR)
            val label = listOf("S", "M", "T", "W", "T", "F", "S")[c.get(Calendar.DAY_OF_WEEK) - 1]
            val dayTx = state.transactions.filter {
                val tc = Calendar.getInstance().apply { timeInMillis = it.timestamp }
                tc.get(Calendar.YEAR) == year && tc.get(Calendar.DAY_OF_YEAR) == doy
            }
            val exp = CurrencyFormatter.sumAmounts(dayTx.filter { it.type == TransactionType.EXPENSE }.map { it.amount })
            val inc = CurrencyFormatter.sumAmounts(dayTx.filter { it.type == TransactionType.INCOME }.map { it.amount })
            Triple(label, exp, inc)
        }
    }
    val maxExp = (daySummaries.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1.0)
    val weekSpend = CurrencyFormatter.sumAmounts(daySummaries.map { it.second })

    FintechCard(
        onClick = onOpenCalendar,
        modifier = Modifier.testTag("calendar_preview_card")
    ) {
        SectionHeader(
            title = "7-Day Spending Pulse",
            actionText = "Calendar",
            onActionClick = onOpenCalendar
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Last 7 days outflow: ${CurrencyFormatter.format(weekSpend, currency, hideValue = hide)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            daySummaries.forEach { (dayLabel, exp, inc) ->
                val ratio = (exp / maxExp).toFloat().coerceIn(0f, 1f)
                val bg = if (exp <= 0.0) MaterialTheme.colorScheme.surfaceContainerLow
                else tokens.expense.copy(alpha = 0.16f + (ratio * 0.45f))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg)
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(dayLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        if (inc > 0) Box(Modifier.size(5.dp).clip(CircleShape).background(tokens.income))
                        if (exp > 0) Box(Modifier.size(5.dp).clip(CircleShape).background(tokens.expense))
                        if (inc == 0.0 && exp == 0.0) Box(Modifier.size(5.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun UpcomingBillsAndRenewalsCard(
    state: PennyTrackUiState,
    onOpenRecurring: () -> Unit,
    onOpenSubscriptions: () -> Unit,
    onOpenLoans: () -> Unit
) {
    val tokens = PennyTrackThemeTokens.colors
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalance
    val now = System.currentTimeMillis()
    val horizon = now + 14L * 24L * 60L * 60L * 1000L

    data class DueItem(val title: String, val amount: Double, val dateMillis: Long, val tag: String, val onClick: () -> Unit)

    val dueItems = remember(state.recurringTransactions, state.subscriptions, state.loans) {
        val list = mutableListOf<DueItem>()
        state.recurringTransactions.filter { it.isActive && it.nextDueDateMillis <= horizon }.forEach {
            list += DueItem(it.title, it.amount, it.nextDueDateMillis, "Recurring", onOpenRecurring)
        }
        state.subscriptions.filter { it.status == SubscriptionStatus.ACTIVE && it.nextRenewalMillis <= horizon }.forEach {
            list += DueItem(it.name, it.amount, it.nextRenewalMillis, "Subscription", onOpenSubscriptions)
        }
        state.loans.map { it.loan }.filter { !it.isCompleted && it.nextDueDateMillis <= horizon }.forEach {
            list += DueItem("${it.name} EMI", it.emiAmount, it.nextDueDateMillis, "EMI", onOpenLoans)
        }
        list.sortedBy { it.dateMillis }.take(4)
    }

    FintechCard {
        SectionHeader(
            title = "Upcoming Bills, Renewals & EMIs",
            actionText = "Subscriptions",
            onActionClick = onOpenSubscriptions
        )
        Spacer(Modifier.height(8.dp))
        if (dueItems.isEmpty()) {
            Text(
                "No upcoming bills or renewals in the next 14 days.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                dueItems.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = item.onClick)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("${item.tag} • Due ${CurrencyFormatter.formatDate(item.dateMillis)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            CurrencyFormatter.format(item.amount, currency, hideValue = hide),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = tokens.warning
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardBudgetProgressPreviewCard(
    state: PennyTrackUiState,
    onOpenBudgets: () -> Unit
) {
    val tokens = PennyTrackThemeTokens.colors
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalance
    val primary = state.overallMonthlyBudget ?: state.categoryBudgetStatuses.firstOrNull()

    FintechCard(onClick = onOpenBudgets) {
        SectionHeader(title = "Budget Progress", actionText = "Manage", onActionClick = onOpenBudgets)
        Spacer(Modifier.height(8.dp))
        if (primary == null) {
            Text("No monthly budget configured yet. Tap to set your limit.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val pct = (primary.progress * 100f).roundToInt()
            val color = when {
                primary.isOverspent -> tokens.expense
                primary.isApproaching -> tokens.warning
                else -> tokens.income
            }
            Text(
                "${primary.budget.categoryName} • $pct% used (${CurrencyFormatter.format(primary.spent, currency, hideValue = hide)} / ${CurrencyFormatter.format(primary.effectiveLimit, currency, hideValue = hide)})",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { primary.progress.coerceIn(0f, 1f) },
                color = color,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
            )
        }
    }
}

@Composable
fun DashboardSavingsGoalsPreviewCard(
    state: PennyTrackUiState,
    onOpenGoals: () -> Unit
) {
    val tokens = PennyTrackThemeTokens.colors
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalance
    FintechCard(onClick = onOpenGoals) {
        SectionHeader(title = "Savings Goals (${state.savingsGoals.size})", actionText = "Goals", onActionClick = onOpenGoals)
        Spacer(Modifier.height(8.dp))
        if (state.savingsGoals.isEmpty()) {
            Text("Track emergency funds or dream purchases offline.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.savingsGoals.take(2).forEach { goal ->
                    val frac = if (goal.targetAmount > 0.0) (goal.currentAmount / goal.targetAmount).toFloat().coerceIn(0f, 1f) else 0f
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(goal.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Text("${(frac * 100).roundToInt()}% • ${CurrencyFormatter.formatCompact(goal.currentAmount, currency, hide)}", style = MaterialTheme.typography.labelSmall, color = tokens.income)
                        }
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { frac },
                            color = Color(goal.colorHex),
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FinanceHubGridCard(
    onOpenCalendar: () -> Unit,
    onOpenSplits: () -> Unit,
    onOpenChallenges: () -> Unit,
    onOpenSubscriptions: () -> Unit,
    onOpenDebtsLoans: () -> Unit,
    onOpenNetWorth: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenBooksCategories: () -> Unit
) {
    val tokens = PennyTrackThemeTokens.colors
    FintechCard {
        SectionHeader(title = "Finance Hub")
        Spacer(Modifier.height(10.dp))
        FlowRow(
            maxItemsInEachRow = 4,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            HubShortcut("Calendar", Icons.Default.CalendarMonth, tokens.accentCyan, "hub_calendar", onOpenCalendar, Modifier.weight(1f))
            HubShortcut("Split Bills", Icons.Default.GroupWork, tokens.warning, "hub_splits", onOpenSplits, Modifier.weight(1f))
            HubShortcut("Challenges", Icons.Default.EmojiEvents, tokens.income, "hub_challenges", onOpenChallenges, Modifier.weight(1f))
            HubShortcut("Subs", Icons.Default.Subscriptions, MaterialTheme.colorScheme.primary, "hub_subscriptions", onOpenSubscriptions, Modifier.weight(1f))
            HubShortcut("Debts/EMI", Icons.Default.CreditScore, tokens.expense, "hub_debts_loans", onOpenDebtsLoans, Modifier.weight(1f))
            HubShortcut("Net Worth", Icons.Default.AccountBalance, tokens.income, "hub_net_worth", onOpenNetWorth, Modifier.weight(1f))
            HubShortcut("Reports", Icons.Default.Assessment, tokens.accentCyan, "hub_reports", onOpenReports, Modifier.weight(1f))
            HubShortcut("Books", Icons.AutoMirrored.Filled.LibraryBooks, tokens.warning, "hub_books", onOpenBooksCategories, Modifier.weight(1f))
        }
    }
}

@Composable
private fun HubShortcut(
    label: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 2.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun BookSwitcherDialog(
    books: List<FinancialBookEntity>,
    activeBookId: Long,
    onSelectBook: (Long) -> Unit,
    onManageBooks: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Switch Financial Book") },
        text = {
            Column {
                books.forEach { book ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectBook(book.id); onDismiss() }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = book.id == activeBookId, onClick = { onSelectBook(book.id); onDismiss() })
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(book.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(book.type.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onManageBooks() }) { Text("Manage Books") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun CustomizeDashboardWidgetsDialog(
    currentOrder: List<DashboardWidgetId>,
    currentVisible: Set<DashboardWidgetId>,
    onSave: (List<DashboardWidgetId>, Set<DashboardWidgetId>) -> Unit,
    onDismiss: () -> Unit
) {
    val ordered = remember { mutableStateListOf<DashboardWidgetId>().apply { addAll(currentOrder) } }
    var visible by remember { mutableStateOf(currentVisible) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customize Dashboard") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                ordered.forEachIndexed { idx, widget ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = widget in visible,
                            onCheckedChange = { checked ->
                                visible = if (checked) visible + widget else (visible - widget).ifEmpty { visible }
                            }
                        )
                        Text(widget.title, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        IconButton(enabled = idx > 0, onClick = {
                            ordered.add(idx - 1, ordered.removeAt(idx))
                        }) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                        }
                        IconButton(enabled = idx < ordered.lastIndex, onClick = {
                            ordered.add(idx + 1, ordered.removeAt(idx))
                        }) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(ordered.toList(), visible); onDismiss() }) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
