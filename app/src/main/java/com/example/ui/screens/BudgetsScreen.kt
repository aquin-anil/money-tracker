package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.BudgetEntity
import com.example.data.local.CategoryEntity
import com.example.data.model.TransactionType
import com.example.domain.CurrencyFormatter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FintechCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.categoryIconFor
import com.example.ui.theme.PennyTrackThemeTokens
import com.example.ui.viewmodel.BudgetStatusUi
import com.example.ui.viewmodel.PennyTrackUiState
import java.util.Calendar
import kotlin.math.roundToInt

@Composable
fun BudgetsScreen(
    state: PennyTrackUiState,
    onSaveBudget: (id: Long, categoryId: Long?, categoryName: String, limit: Double, threshold: Int, rolloverEnabled: Boolean) -> Unit,
    onDeleteBudget: (BudgetEntity) -> Unit,
    onOpenGoals: () -> Unit,
    onOpenRecurring: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = PennyTrackThemeTokens.colors
    val currency = state.preferences.currency
    val hideBalance = state.preferences.hideBalance
    val cal = remember { Calendar.getInstance() }
    val monthTitle = CurrencyFormatter.formatMonthYear(cal.get(Calendar.MONTH) + 1, cal.get(Calendar.YEAR))

    var showBudgetDialog by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<BudgetEntity?>(null) }
    var budgetToDelete by remember { mutableStateOf<BudgetEntity?>(null) }

    val allStatuses = remember(state.overallMonthlyBudget, state.categoryBudgetStatuses) {
        listOfNotNull(state.overallMonthlyBudget) + state.categoryBudgetStatuses
    }
    val overspentList = remember(allStatuses) { allStatuses.filter { it.isOverspent } }
    val approachingList = remember(allStatuses) { allStatuses.filter { it.isApproaching } }

    if (showBudgetDialog || editingBudget != null) {
        BudgetEditorDialog(
            existing = editingBudget,
            expenseCategories = state.categories.filter { it.type == TransactionType.EXPENSE },
            currencySymbol = currency.symbol,
            onDismiss = {
                showBudgetDialog = false
                editingBudget = null
            },
            onSave = { id, catId, catName, limit, threshold, rollover ->
                onSaveBudget(id, catId, catName, limit, threshold, rollover)
                showBudgetDialog = false
                editingBudget = null
            }
        )
    }

    budgetToDelete?.let { budget ->
        AlertDialog(
            onDismissRequest = { budgetToDelete = null },
            title = { Text("Delete Budget?") },
            text = { Text("Remove the monthly budget for ${budget.categoryName}?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteBudget(budget)
                        budgetToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { budgetToDelete = null }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        modifier = modifier.testTag("budgets_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showBudgetDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_budget_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add budget")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Budgets & Planning",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = monthTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Planning Tools Shortcuts
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenGoals,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("budgets_open_goals")
                    ) {
                        Icon(Icons.Default.Savings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Savings Goals (${state.savingsGoals.size})")
                    }
                    OutlinedButton(
                        onClick = onOpenRecurring,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("budgets_open_recurring")
                    ) {
                        Icon(Icons.Default.EventRepeat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Recurring (${state.recurringTransactions.size})")
                    }
                }
            }

            // Overspending Alert Banner
            if (overspentList.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = tokens.expenseContainer,
                        border = BorderStroke(1.dp, tokens.expense.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.WarningAmber,
                                contentDescription = "Overspending alert",
                                tint = tokens.expense,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Overspending Alert",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.expense
                                )
                                Text(
                                    text = "${overspentList.joinToString(", ") { it.budget.categoryName }} exceeded planned monthly spending.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Approaching Limit Warning Banner
            if (approachingList.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = tokens.warningContainer,
                        border = BorderStroke(1.dp, tokens.warning.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.WarningAmber,
                                contentDescription = "Budget warning",
                                tint = tokens.warning,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Approaching Budget Limit",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.warning
                                )
                                Text(
                                    text = "${approachingList.joinToString(", ") { "${it.budget.categoryName} (${(it.progress * 100).roundToInt()}%)" }} nearing monthly cap.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Overall Monthly Budget Card
            item {
                val overall = state.overallMonthlyBudget
                if (overall != null) {
                    BudgetProgressCard(
                        status = overall,
                        currency = currency,
                        hideBalance = hideBalance,
                        isPrimary = true,
                        onEdit = { editingBudget = overall.budget },
                        onDelete = { budgetToDelete = overall.budget }
                    )
                } else {
                    FintechCard(onClick = { showBudgetDialog = true }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Set Overall Monthly Budget",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Track total monthly spending against your target cap.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { showBudgetDialog = true }) {
                                Text("Set Limit", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Category Budgets Section
            item {
                SectionHeader(
                    title = "Category Budgets (${state.categoryBudgetStatuses.size})",
                    actionText = "+ Add",
                    onActionClick = { showBudgetDialog = true }
                )
            }

            if (state.categoryBudgetStatuses.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.PieChart,
                        title = "No category budgets yet",
                        subtitle = "Create category limits (e.g., Food, Shopping, Bills) to compare planned vs actual spending.",
                        actionLabel = "Create Budget",
                        onAction = { showBudgetDialog = true }
                    )
                }
            } else {
                items(state.categoryBudgetStatuses, key = { it.budget.id }) { status ->
                    BudgetProgressCard(
                        status = status,
                        currency = currency,
                        hideBalance = hideBalance,
                        isPrimary = false,
                        onEdit = { editingBudget = status.budget },
                        onDelete = { budgetToDelete = status.budget }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun BudgetProgressCard(
    status: BudgetStatusUi,
    currency: com.example.data.model.CurrencyOption,
    hideBalance: Boolean,
    isPrimary: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val tokens = PennyTrackThemeTokens.colors
    val animatedProgress by animateFloatAsState(
        targetValue = status.progress.coerceIn(0f, 1f),
        animationSpec = tween(550),
        label = "budgetProgress"
    )
    val barColor = when {
        status.isOverspent -> tokens.expense
        status.isApproaching -> tokens.warning
        else -> if (isPrimary) tokens.accentCyan else tokens.income
    }
    val pct = (status.progress * 100f).roundToInt()

    FintechCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(barColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPrimary) Icons.Default.PieChart else categoryIconFor(status.budget.categoryName),
                    contentDescription = status.budget.categoryName,
                    tint = barColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = status.budget.categoryName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (status.isOverspent) {
                        "Over by ${CurrencyFormatter.format(-status.remaining, currency, hideValue = hideBalance)}"
                    } else {
                        "${CurrencyFormatter.format(status.remaining, currency, hideValue = hideBalance)} remaining"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (status.isOverspent) tokens.expense else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit budget", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Delete budget",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp)),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Actual: ${CurrencyFormatter.format(status.spent, currency, hideValue = hideBalance)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$pct% of ${CurrencyFormatter.format(status.effectiveLimit, currency, hideValue = hideBalance)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = barColor
            )
        }
        if (status.budget.rolloverEnabled) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Rollover ON • Carried over: ${CurrencyFormatter.format(status.budget.carriedOverAmount, currency, hideValue = hideBalance)}",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.accentCyan
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BudgetEditorDialog(
    existing: BudgetEntity?,
    expenseCategories: List<CategoryEntity>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (id: Long, categoryId: Long?, categoryName: String, limit: Double, threshold: Int, rolloverEnabled: Boolean) -> Unit
) {
    var selectedCategoryId by remember { mutableStateOf(existing?.categoryId) }
    var selectedCategoryName by remember { mutableStateOf(existing?.categoryName ?: "Overall Monthly") }
    var limitText by remember {
        mutableStateOf(existing?.limitAmount?.let { CurrencyFormatter.formatEditableAmount(it) } ?: "")
    }
    var threshold by remember { mutableFloatStateOf((existing?.alertThresholdPercent ?: 80).toFloat()) }
    var rolloverEnabled by remember { mutableStateOf(existing?.rolloverEnabled ?: false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Create Monthly Budget" else "Edit Budget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Scope", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = selectedCategoryId == null,
                        onClick = {
                            selectedCategoryId = null
                            selectedCategoryName = "Overall Monthly"
                        },
                        label = { Text("Overall Monthly") }
                    )
                    expenseCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = {
                                selectedCategoryId = cat.id
                                selectedCategoryName = cat.name
                            },
                            label = { Text(cat.name) }
                        )
                    }
                }

                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it; errorText = null },
                    label = { Text("Monthly Limit ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = errorText != null,
                    supportingText = errorText?.let { { Text(it) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_limit_input")
                )

                Column {
                    Text(
                        text = "Alert me at ${threshold.roundToInt()}% usage",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = threshold,
                        onValueChange = { threshold = it },
                        valueRange = 50f..100f
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Roll over unused budget", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "Carry unspent funds from last month forward",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    androidx.compose.material3.Switch(
                        checked = rolloverEnabled,
                        onCheckedChange = { rolloverEnabled = it },
                        modifier = Modifier.testTag("budget_rollover_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val valid = CurrencyFormatter.validateMonetaryInput(limitText)
                    if (valid.isFailure) {
                        errorText = valid.exceptionOrNull()?.message
                        return@Button
                    }
                    onSave(
                        existing?.id ?: 0L,
                        selectedCategoryId,
                        selectedCategoryName,
                        valid.getOrThrow(),
                        threshold.roundToInt(),
                        rolloverEnabled
                    )
                },
                modifier = Modifier.testTag("save_budget_button")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
