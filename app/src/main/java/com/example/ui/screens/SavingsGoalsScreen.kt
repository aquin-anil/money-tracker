package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.WalletEntity
import com.example.domain.CurrencyFormatter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FintechCard
import com.example.ui.theme.PennyTrackThemeTokens
import com.example.ui.viewmodel.PennyTrackUiState
import kotlin.math.roundToInt

private val goalColors = listOf(0xFF10D9A0L, 0xFF22D3EEL, 0xFFA78BFA, 0xFFFBBF24L, 0xFFFB7185L)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavingsGoalsScreen(
    state: PennyTrackUiState,
    onBack: () -> Unit,
    onSaveGoal: (id: Long, name: String, target: Double, current: Double, targetDate: Long, colorHex: Long) -> Unit,
    onContribute: (goalId: Long, amount: Double, walletId: Long?) -> Unit,
    onDeleteGoal: (SavingsGoalEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = PennyTrackThemeTokens.colors
    val currency = state.preferences.currency
    val hideBalance = state.preferences.hideBalance

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Active, 1 = Completed
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var contributingGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var deletingGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }

    val displayedGoals = remember(state.savingsGoals, selectedTab) {
        if (selectedTab == 0) state.savingsGoals.filter { !it.isCompleted }
        else state.savingsGoals.filter { it.isCompleted }
    }

    if (showCreateDialog || editingGoal != null) {
        GoalEditorDialog(
            existing = editingGoal,
            currencySymbol = currency.symbol,
            onDismiss = {
                showCreateDialog = false
                editingGoal = null
            },
            onSave = { id, name, target, current, date, color ->
                onSaveGoal(id, name, target, current, date, color)
                showCreateDialog = false
                editingGoal = null
            }
        )
    }

    contributingGoal?.let { goal ->
        ContributeGoalDialog(
            goal = goal,
            wallets = state.wallets,
            currencySymbol = currency.symbol,
            onDismiss = { contributingGoal = null },
            onConfirm = { amt, walletId ->
                onContribute(goal.id, amt, walletId)
                contributingGoal = null
            }
        )
    }

    deletingGoal?.let { goal ->
        AlertDialog(
            onDismissRequest = { deletingGoal = null },
            title = { Text("Delete Savings Goal?") },
            text = { Text("Remove \"${goal.name}\" from your goals?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteGoal(goal)
                        deletingGoal = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingGoal = null }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        modifier = modifier.testTag("savings_goals_screen"),
        topBar = {
            TopAppBar(
                title = { Text("Savings Goals", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_goal_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add savings goal")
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
                val totalSaved = CurrencyFormatter.sumAmounts(state.savingsGoals.map { it.currentAmount })
                val totalTarget = CurrencyFormatter.sumAmounts(state.savingsGoals.map { it.targetAmount })
                FintechCard {
                    Text(
                        text = "Total Saved Towards Goals",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = CurrencyFormatter.format(totalSaved, currency, hideValue = hideBalance),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = tokens.income
                    )
                    if (totalTarget > 0) {
                        Text(
                            text = "of ${CurrencyFormatter.format(totalTarget, currency, hideValue = hideBalance)} combined target",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val activeCount = state.savingsGoals.count { !it.isCompleted }
                    val doneCount = state.savingsGoals.count { it.isCompleted }
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text("Active ($activeCount)") }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text("Completed ($doneCount)") }
                }
            }

            if (displayedGoals.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Savings,
                        title = if (selectedTab == 0) "No active savings goals" else "No completed goals yet",
                        subtitle = if (selectedTab == 0) {
                            "Set targets for an emergency fund, travel, or major purchase and track progress."
                        } else {
                            "Once a goal reaches 100%, it will be celebrated here."
                        },
                        actionLabel = if (selectedTab == 0) "Create Goal" else null,
                        onAction = if (selectedTab == 0) { { showCreateDialog = true } } else null
                    )
                }
            } else {
                items(displayedGoals, key = { it.id }) { goal ->
                    val rawProgress = if (goal.targetAmount > 0) (goal.currentAmount / goal.targetAmount).toFloat() else 0f
                    val animatedProgress by animateFloatAsState(
                        targetValue = rawProgress.coerceIn(0f, 1f),
                        animationSpec = tween(550),
                        label = "goalProgress"
                    )
                    val accent = Color(goal.colorHex)
                    val pct = (rawProgress * 100f).roundToInt().coerceIn(0, 100)

                    FintechCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (goal.isCompleted) Icons.Default.CheckCircle else Icons.Default.Savings,
                                    contentDescription = goal.name,
                                    tint = accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = goal.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Target date: ${CurrencyFormatter.formatDate(goal.targetDateMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { editingGoal = goal }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit goal", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { deletingGoal = goal }, modifier = Modifier.size(48.dp)) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Delete goal",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp)),
                            color = accent,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            strokeCap = StrokeCap.Round
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${CurrencyFormatter.format(goal.currentAmount, currency, hideValue = hideBalance)} / ${CurrencyFormatter.format(goal.targetAmount, currency, hideValue = hideBalance)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "$pct% achieved",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                            if (!goal.isCompleted) {
                                Button(
                                    onClick = { contributingGoal = goal },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add Money")
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun GoalEditorDialog(
    existing: SavingsGoalEntity?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (id: Long, name: String, target: Double, current: Double, targetDate: Long, colorHex: Long) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var targetText by remember {
        mutableStateOf(existing?.targetAmount?.let { CurrencyFormatter.formatEditableAmount(it) } ?: "")
    }
    var currentText by remember {
        mutableStateOf(existing?.currentAmount?.let { CurrencyFormatter.formatEditableAmount(it) } ?: "0")
    }
    var targetDateMillis by remember {
        mutableLongStateOf(existing?.targetDateMillis ?: (System.currentTimeMillis() + 90L * 24 * 60 * 60 * 1000))
    }
    var selectedColor by remember { mutableLongStateOf(existing?.colorHex ?: goalColors.first()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = CurrencyFormatter.localMillisToUtcPickerDate(targetDateMillis)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        targetDateMillis = CurrencyFormatter.utcPickerDateToLocalPreservingTime(it, targetDateMillis)
                    }
                    showDatePicker = false
                }) { Text("Select") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = pickerState) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New Savings Goal" else "Edit Savings Goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorText = null },
                    label = { Text("Goal Name") },
                    placeholder = { Text("e.g., Emergency Fund, New Bike") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it; errorText = null },
                    label = { Text("Target Amount ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = currentText,
                    onValueChange = { currentText = it; errorText = null },
                    label = { Text("Saved So Far ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Target: ${CurrencyFormatter.formatDate(targetDateMillis)}")
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    goalColors.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { selectedColor = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .then(
                                        if (selectedColor == hex) {
                                            Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        } else Modifier
                                    )
                            )
                        }
                    }
                }
                errorText?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        errorText = "Please enter a goal name"
                        return@Button
                    }
                    val targetValid = CurrencyFormatter.validateMonetaryInput(targetText)
                    if (targetValid.isFailure) {
                        errorText = targetValid.exceptionOrNull()?.message
                        return@Button
                    }
                    val currentValid = CurrencyFormatter.validateMonetaryInput(currentText, allowZero = true)
                    if (currentValid.isFailure) {
                        errorText = currentValid.exceptionOrNull()?.message
                        return@Button
                    }
                    onSave(
                        existing?.id ?: 0L,
                        name,
                        targetValid.getOrThrow(),
                        currentValid.getOrThrow(),
                        targetDateMillis,
                        selectedColor
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContributeGoalDialog(
    goal: SavingsGoalEntity,
    wallets: List<WalletEntity>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, walletId: Long?) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var selectedWalletId by remember { mutableStateOf<Long?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Money to ${goal.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorText = null },
                    label = { Text("Contribution ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = errorText != null,
                    supportingText = errorText?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Deduct from wallet (optional)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedWalletId == null,
                        onClick = { selectedWalletId = null },
                        label = { Text("Track Only") }
                    )
                    wallets.forEach { w ->
                        FilterChip(
                            selected = selectedWalletId == w.id,
                            onClick = { selectedWalletId = w.id },
                            label = { Text(w.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val valid = CurrencyFormatter.validateMonetaryInput(amountText)
                    if (valid.isFailure) {
                        errorText = valid.exceptionOrNull()?.message
                        return@Button
                    }
                    onConfirm(valid.getOrThrow(), selectedWalletId)
                }
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
