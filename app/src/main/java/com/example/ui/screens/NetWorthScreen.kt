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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.NetWorthItemEntity
import com.example.data.model.NetWorthCategory
import com.example.domain.CurrencyFormatter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FintechCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.PennyTrackThemeTokens
import com.example.ui.viewmodel.PennyTrackUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetWorthScreen(
    state: PennyTrackUiState,
    onBack: () -> Unit,
    onSyncFromAccounts: () -> Unit,
    onSaveItem: (name: String, category: NetWorthCategory, amount: Double, notes: String) -> Unit,
    onDeleteItem: (NetWorthItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = PennyTrackThemeTokens.colors
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalance
    val summary = state.netWorthSummary
    var showAddDialog by remember { mutableStateOf(false) }

    val assets = remember(state.netWorthItems) { state.netWorthItems.filter { it.category.isAsset } }
    val liabilities = remember(state.netWorthItems) { state.netWorthItems.filter { !it.category.isAsset } }

    if (showAddDialog) {
        AddNetWorthItemDialog(
            currencySymbol = currency.symbol,
            onDismiss = { showAddDialog = false },
            onSave = { name, cat, amt, notes ->
                onSaveItem(name, cat, amt, notes)
                showAddDialog = false
            }
        )
    }

    Scaffold(
        modifier = modifier.testTag("net_worth_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Net Worth Calculator", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("add_net_worth_fab")
            ) { Icon(Icons.Default.Add, contentDescription = "Add asset or liability") }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                val netColor = if (summary.netWorth >= 0) tokens.income else tokens.expense
                FintechCard {
                    Text("Total Net Worth (Assets − Liabilities)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = CurrencyFormatter.format(summary.netWorth, currency, hideValue = hide),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = netColor,
                        modifier = Modifier.testTag("net_worth_total")
                    )
                    summary.monthlyChangeAmount?.let { delta ->
                        val sign = if (delta >= 0) "+" else ""
                        Text(
                            text = "Monthly change: $sign${CurrencyFormatter.format(delta, currency, hideValue = hide)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (delta >= 0) tokens.income else tokens.expense
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FintechCard(modifier = Modifier.weight(1f)) {
                            Text("Total Assets", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(CurrencyFormatter.formatCompact(summary.totalAssets, currency, hide), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.income)
                        }
                        FintechCard(modifier = Modifier.weight(1f)) {
                            Text("Liabilities", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(CurrencyFormatter.formatCompact(summary.totalLiabilities, currency, hide), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.expense)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onSyncFromAccounts,
                        modifier = Modifier.fillMaxWidth().testTag("sync_net_worth_button")
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sync Wallets, Debts & EMIs")
                    }
                }
            }

            if (state.netWorthItems.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.AccountBalance,
                        title = "No assets or liabilities tracked yet",
                        subtitle = "Tap Sync Wallets or + to record cash, investments, property, and loans.",
                        actionLabel = "Add Item",
                        onAction = { showAddDialog = true }
                    )
                }
            } else {
                item { SectionHeader(title = "Assets (${assets.size})") }
                items(assets, key = { it.id }) { item ->
                    NetWorthRowCard(item = item, accent = tokens.income, currency = currency, hide = hide, onDelete = { onDeleteItem(item) })
                }

                item { SectionHeader(title = "Liabilities (${liabilities.size})") }
                items(liabilities, key = { it.id }) { item ->
                    NetWorthRowCard(item = item, accent = tokens.expense, currency = currency, hide = hide, onDelete = { onDeleteItem(item) })
                }
            }

            if (state.netWorthSnapshots.isNotEmpty()) {
                item { SectionHeader(title = "Monthly Snapshots") }
                items(state.netWorthSnapshots.take(6), key = { it.id }) { snap ->
                    FintechCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(CurrencyFormatter.formatMonthYear(snap.month, snap.year), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                CurrencyFormatter.format(snap.netWorth, currency, hideValue = hide),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (snap.netWorth >= 0) tokens.income else tokens.expense
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun NetWorthRowCard(
    item: NetWorthItemEntity,
    accent: androidx.compose.ui.graphics.Color,
    currency: com.example.data.model.CurrencyOption,
    hide: Boolean,
    onDelete: () -> Unit
) {
    FintechCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(item.category.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(CurrencyFormatter.format(item.amount, currency, hideValue = hide), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = accent)
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddNetWorthItemDialog(
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (String, NetWorthCategory, Double, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(NetWorthCategory.INVESTMENTS) }
    var amountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Asset or Liability") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NetWorthCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text("${cat.label} (${if (cat.isAsset) "Asset" else "Debt"})") }
                        )
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Account / Item Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = { Text("Value ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val res = CurrencyFormatter.validateMonetaryInput(amountText)
                if (res.isFailure) { error = res.exceptionOrNull()?.message; return@Button }
                onSave(name.ifBlank { category.label }, category, res.getOrThrow(), notes)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
