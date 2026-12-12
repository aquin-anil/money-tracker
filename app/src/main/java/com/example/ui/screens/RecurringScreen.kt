package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.CategoryEntity
import com.example.data.local.RecurringTransactionEntity
import com.example.data.local.WalletEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.RecurringFrequency
import com.example.data.model.TransactionType
import com.example.domain.CurrencyFormatter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FintechCard
import com.example.ui.components.categoryIconFor
import com.example.ui.theme.PennyTrackThemeTokens
import com.example.ui.viewmodel.PennyTrackUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringScreen(
    state: PennyTrackUiState,
    onBack: () -> Unit,
    onSaveRecurring: (
        id: Long,
        title: String,
        amount: Double,
        type: TransactionType,
        category: CategoryEntity,
        walletId: Long,
        paymentMethod: PaymentMethod,
        frequency: RecurringFrequency,
        nextDueDate: Long,
        notes: String
    ) -> Unit,
    onToggleActive: (RecurringTransactionEntity) -> Unit,
    onExecuteNow: (RecurringTransactionEntity) -> Unit,
    onDeleteRecurring: (RecurringTransactionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = PennyTrackThemeTokens.colors
    val currency = state.preferences.currency
    val hideBalance = state.preferences.hideBalance
    val walletNames = remember(state.wallets) { state.wallets.associate { it.id to it.name } }

    var showDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<RecurringTransactionEntity?>(null) }
    var deletingItem by remember { mutableStateOf<RecurringTransactionEntity?>(null) }

    val upcoming = remember(state.recurringTransactions) {
        val sevenDaysAhead = System.currentTimeMillis() + 7L * 24 * 60 * 60 * 1000
        state.recurringTransactions.filter { it.isActive && it.nextDueDateMillis <= sevenDaysAhead }
    }

    if (showDialog || editingItem != null) {
        RecurringEditorDialog(
            existing = editingItem,
            categories = state.categories,
            wallets = state.wallets,
            currencySymbol = currency.symbol,
            onDismiss = {
                showDialog = false
                editingItem = null
            },
            onSave = { id, title, amt, type, cat, walId, pay, freq, due, notes ->
                onSaveRecurring(id, title, amt, type, cat, walId, pay, freq, due, notes)
                showDialog = false
                editingItem = null
            }
        )
    }

    deletingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingItem = null },
            title = { Text("Cancel Recurring Schedule?") },
            text = { Text("Stop and delete \"${item.title}\"? Previously posted transactions won't be affected.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRecurring(item)
                        deletingItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Cancel Schedule") }
            },
            dismissButton = { TextButton(onClick = { deletingItem = null }) { Text("Keep") } }
        )
    }

    Scaffold(
        modifier = modifier.testTag("recurring_screen"),
        topBar = {
            TopAppBar(
                title = { Text("Recurring Schedules", fontWeight = FontWeight.Bold) },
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
                onClick = { showDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_recurring_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add recurring transaction")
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
            if (upcoming.isNotEmpty()) {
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
                                Icons.Default.NotificationsActive,
                                contentDescription = "Upcoming reminder",
                                tint = tokens.warning,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "${upcoming.size} Upcoming Payment Reminder${if (upcoming.size > 1) "s" else ""}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.warning
                                )
                                Text(
                                    text = upcoming.joinToString(", ") { "${it.title} (${CurrencyFormatter.formatShortDate(it.nextDueDateMillis)})" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            if (state.recurringTransactions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.EventRepeat,
                        title = "No recurring schedules",
                        subtitle = "Automate rent, SIPs, broadband bills, or monthly salary credits on daily, weekly, monthly, or yearly cycles.",
                        actionLabel = "Add Schedule",
                        onAction = { showDialog = true }
                    )
                }
            } else {
                items(state.recurringTransactions, key = { it.id }) { item ->
                    val isIncome = item.type == TransactionType.INCOME
                    val accent = if (isIncome) tokens.income else tokens.expense

                    FintechCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = categoryIconFor(item.categoryName),
                                    contentDescription = item.categoryName,
                                    tint = accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${item.frequency.label} • ${item.categoryName} • ${walletNames[item.walletId] ?: "Wallet"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (item.isActive) {
                                        "Next due: ${CurrencyFormatter.formatDate(item.nextDueDateMillis)}"
                                    } else "Paused",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.isActive) tokens.accentCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = CurrencyFormatter.format(
                                    if (isIncome) item.amount else -item.amount,
                                    currency,
                                    showSign = true,
                                    hideValue = hideBalance
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onExecuteNow(item) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Post Now", style = MaterialTheme.typography.labelMedium)
                            }
                            Row {
                                IconButton(onClick = { onToggleActive(item) }) {
                                    Icon(
                                        imageVector = if (item.isActive) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (item.isActive) "Pause schedule" else "Resume schedule"
                                    )
                                }
                                IconButton(onClick = { editingItem = item }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit schedule")
                                }
                                IconButton(onClick = { deletingItem = item }) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Cancel schedule",
                                        tint = MaterialTheme.colorScheme.error
                                    )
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
private fun RecurringEditorDialog(
    existing: RecurringTransactionEntity?,
    categories: List<CategoryEntity>,
    wallets: List<WalletEntity>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        title: String,
        amount: Double,
        type: TransactionType,
        category: CategoryEntity,
        walletId: Long,
        paymentMethod: PaymentMethod,
        frequency: RecurringFrequency,
        nextDueDate: Long,
        notes: String
    ) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var amountText by remember {
        mutableStateOf(existing?.amount?.let { CurrencyFormatter.formatEditableAmount(it) } ?: "")
    }
    var type by remember { mutableStateOf(existing?.type ?: TransactionType.EXPENSE) }
    var frequency by remember { mutableStateOf(existing?.frequency ?: RecurringFrequency.MONTHLY) }
    var paymentMethod by remember { mutableStateOf(existing?.paymentMethod ?: PaymentMethod.UPI) }
    var walletId by remember {
        val initialWallet = existing?.walletId?.takeIf { id -> wallets.any { it.id == id } }
            ?: wallets.firstOrNull()?.id
            ?: 1L
        mutableLongStateOf(initialWallet)
    }
    var dueDateMillis by remember {
        mutableLongStateOf(existing?.nextDueDateMillis ?: (System.currentTimeMillis() + 7L * 24 * 60 * 60 * 1000))
    }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val availableCats = remember(categories, type) {
        categories.filter { it.type == type || it.name.equals("Other", true) }
    }
    var selectedCategory by remember(type, existing?.id) {
        val matchingExisting = existing?.let { e -> availableCats.find { it.id == e.categoryId } }
        mutableStateOf(matchingExisting ?: availableCats.firstOrNull())
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = CurrencyFormatter.localMillisToUtcPickerDate(dueDateMillis)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        dueDateMillis = CurrencyFormatter.utcPickerDateToLocalPreservingTime(it, dueDateMillis)
                    }
                    showDatePicker = false
                }) { Text("Select") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = pickerState) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New Recurring Schedule" else "Edit Schedule") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    TransactionType.entries.forEachIndexed { idx, t ->
                        SegmentedButton(
                            selected = type == t,
                            onClick = { type = t },
                            shape = SegmentedButtonDefaults.itemShape(idx, TransactionType.entries.size)
                        ) { Text(t.label) }
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorText = null },
                    label = { Text("Title") },
                    placeholder = { Text("e.g., House Rent, Monthly Salary") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorText = null },
                    label = { Text("Amount ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Frequency", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RecurringFrequency.entries.forEach { freq ->
                        FilterChip(
                            selected = frequency == freq,
                            onClick = { frequency = freq },
                            label = { Text(freq.label) }
                        )
                    }
                }
                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    availableCats.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory?.id == cat.id,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.name) }
                        )
                    }
                }
                Text("Wallet", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    wallets.forEach { w ->
                        FilterChip(
                            selected = walletId == w.id,
                            onClick = { walletId = w.id },
                            label = { Text(w.name) }
                        )
                    }
                }
                Text("Payment Method", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentMethod.entries.forEach { method ->
                        FilterChip(
                            selected = paymentMethod == method,
                            onClick = { paymentMethod = method },
                            label = { Text(method.label) }
                        )
                    }
                }
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Next Due: ${CurrencyFormatter.formatDate(dueDateMillis)}")
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                errorText?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().isEmpty()) {
                        errorText = "Please enter a schedule title"
                        return@Button
                    }
                    val valid = CurrencyFormatter.validateMonetaryInput(amountText)
                    if (valid.isFailure) {
                        errorText = valid.exceptionOrNull()?.message
                        return@Button
                    }
                    val cat = selectedCategory ?: availableCats.firstOrNull() ?: return@Button
                    onSave(existing?.id ?: 0L, title, valid.getOrThrow(), type, cat, walletId, paymentMethod, frequency, dueDateMillis, notes)
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
