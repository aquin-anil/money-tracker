package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.SubscriptionEntity
import com.example.data.local.WalletEntity
import com.example.data.model.BillingCycle
import com.example.data.model.PaymentMethod
import com.example.data.model.SubscriptionStatus
import com.example.domain.CurrencyFormatter
import com.example.domain.NetWorthCalculator
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FintechCard
import com.example.ui.theme.PennyTrackThemeTokens
import com.example.ui.viewmodel.PennyTrackUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsScreen(
    state: PennyTrackUiState,
    onBack: () -> Unit,
    onSaveSubscription: (
        existingId: Long,
        name: String,
        amount: Double,
        cycle: BillingCycle,
        nextRenewalMillis: Long,
        walletId: Long,
        paymentMethod: PaymentMethod,
        categoryName: String,
        reminderDaysBefore: Int,
        notes: String
    ) -> Unit,
    onRenewNow: (SubscriptionEntity) -> Unit,
    onToggleStatus: (SubscriptionEntity) -> Unit,
    onDelete: (SubscriptionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = PennyTrackThemeTokens.colors
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalance
    var selectedTab by remember { mutableIntStateOf(0) }
    var showDialog by remember { mutableStateOf(false) }

    val monthlyCost = remember(state.subscriptions) { NetWorthCalculator.monthlySubscriptionCost(state.subscriptions) }
    val annualCost = remember(state.subscriptions) { NetWorthCalculator.annualSubscriptionCost(state.subscriptions) }
    val filtered = remember(state.subscriptions, selectedTab) {
        if (selectedTab == 0) state.subscriptions.filter { it.status == SubscriptionStatus.ACTIVE }
        else state.subscriptions.filter { it.status == SubscriptionStatus.CANCELLED }
    }

    if (showDialog) {
        AddSubscriptionDialog(
            wallets = state.wallets,
            currencySymbol = currency.symbol,
            onDismiss = { showDialog = false },
            onSave = { name, amt, cycle, renewal, walId, pay, cat, remDays, notes ->
                onSaveSubscription(0L, name, amt, cycle, renewal, walId, pay, cat, remDays, notes)
                showDialog = false
            }
        )
    }

    Scaffold(
        modifier = modifier.testTag("subscriptions_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Subscriptions", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showDialog = true },
                modifier = Modifier.testTag("add_subscription_fab")
            ) { Icon(Icons.Default.Add, contentDescription = "Add subscription") }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FintechCard(modifier = Modifier.weight(1f)) {
                        Text("Monthly Total", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text(CurrencyFormatter.format(monthlyCost, currency, hide), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = tokens.accentCyan)
                    }
                    FintechCard(modifier = Modifier.weight(1f)) {
                        Text("Annual Cost", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text(CurrencyFormatter.format(annualCost, currency, hide), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = tokens.warning)
                    }
                }
            }

            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("Active", "Cancelled").forEachIndexed { idx, label ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, 2),
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx }
                        ) { Text(label) }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Subscriptions,
                        title = if (selectedTab == 0) "No active subscriptions" else "No cancelled subscriptions",
                        subtitle = "Log streaming, cloud storage, gym, or music memberships manually to track renewal reminders and yearly burn.",
                        actionLabel = if (selectedTab == 0) "Add Subscription" else null,
                        onAction = if (selectedTab == 0) ({ showDialog = true }) else null
                    )
                }
            } else {
                items(filtered, key = { it.id }) { sub ->
                    val isUpcoming = sub.status == SubscriptionStatus.ACTIVE &&
                        sub.nextRenewalMillis <= System.currentTimeMillis() + sub.reminderDaysBefore * 24L * 60L * 60L * 1000L
                    FintechCard {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(sub.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    if (isUpcoming) {
                                        Surface(shape = RoundedCornerShape(6.dp), color = tokens.warningContainer) {
                                            Text("Renewing soon", style = MaterialTheme.typography.labelSmall, color = tokens.warning, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    }
                                }
                                Text(
                                    "${sub.billingCycle.label} • Next: ${CurrencyFormatter.formatDate(sub.nextRenewalMillis)} • ${sub.paymentMethod.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(CurrencyFormatter.format(sub.amount, currency, hide), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { onDelete(sub) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (sub.status == SubscriptionStatus.ACTIVE) {
                                Button(onClick = { onRenewNow(sub) }, modifier = Modifier.weight(1f)) { Text("Log Renewal") }
                                OutlinedButton(onClick = { onToggleStatus(sub) }) { Text("Cancel") }
                            } else {
                                OutlinedButton(onClick = { onToggleStatus(sub) }, modifier = Modifier.fillMaxWidth()) { Text("Reactivate") }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddSubscriptionDialog(
    wallets: List<WalletEntity>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (String, Double, BillingCycle, Long, Long, PaymentMethod, String, Int, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var cycle by remember { mutableStateOf(BillingCycle.MONTHLY) }
    var nextRenewal by remember { mutableLongStateOf(System.currentTimeMillis() + 7L * 24L * 60L * 60L * 1000L) }
    var walletId by remember { mutableLongStateOf(wallets.firstOrNull()?.id ?: 1L) }
    var payment by remember { mutableStateOf(PaymentMethod.UPI) }
    var reminderDays by remember { mutableStateOf("3") }
    var notes by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    if (showDatePicker) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = CurrencyFormatter.localMillisToUtcPickerDate(nextRenewal))
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { nextRenewal = CurrencyFormatter.utcPickerDateToLocalPreservingTime(it, nextRenewal) }
                    showDatePicker = false
                }) { Text("Select") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = dpState) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Subscription") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Service Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = { Text("Amount ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BillingCycle.entries.forEach { c ->
                        FilterChip(selected = cycle == c, onClick = { cycle = c }, label = { Text(c.label) })
                    }
                }
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Next Renewal: ${CurrencyFormatter.formatDate(nextRenewal)}")
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    wallets.forEach { w -> FilterChip(selected = walletId == w.id, onClick = { walletId = w.id }, label = { Text(w.name) }) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentMethod.entries.take(4).forEach { pm -> FilterChip(selected = payment == pm, onClick = { payment = pm }, label = { Text(pm.label) }) }
                }
                OutlinedTextField(
                    value = reminderDays,
                    onValueChange = { reminderDays = it.filter(Char::isDigit) },
                    label = { Text("Remind days before") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val res = CurrencyFormatter.validateMonetaryInput(amountText)
                if (res.isFailure) { error = res.exceptionOrNull()?.message; return@Button }
                onSave(name.ifBlank { "Subscription" }, res.getOrThrow(), cycle, nextRenewal, walletId, payment, "Bills", reminderDays.toIntOrNull() ?: 3, notes)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
