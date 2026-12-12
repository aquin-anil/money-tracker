package com.example.ui.screens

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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.TransactionEntity
import com.example.data.local.WalletEntity
import com.example.data.model.WalletType
import com.example.domain.CurrencyFormatter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FintechCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TransactionRowItem
import com.example.ui.components.walletIconFor
import com.example.ui.viewmodel.PennyTrackUiState

private val walletColorOptions = listOf(
    0xFF10D9A0L, 0xFF22D3EEL, 0xFFFBBF24L, 0xFFA78BFA, 0xFFFB7185L, 0xFF38BDF8L
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WalletsScreen(
    state: PennyTrackUiState,
    onBack: () -> Unit,
    onSaveWallet: (id: Long, name: String, type: WalletType, balance: Double, colorHex: Long) -> Unit,
    onDeleteWallet: (WalletEntity) -> Unit,
    onTransactionClick: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = state.preferences.currency
    val hideBalance = state.preferences.hideBalance
    val categoryColorMap = remember(state.categories) { state.categories.associate { it.id to it.colorHex } }

    var selectedWalletId by remember(state.wallets) {
        mutableStateOf(state.wallets.firstOrNull()?.id)
    }
    var editingWallet by remember { mutableStateOf<WalletEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var walletToDelete by remember { mutableStateOf<WalletEntity?>(null) }

    val selectedWallet = state.wallets.find { it.id == selectedWalletId }
    val walletTransactions = remember(state.transactions, selectedWalletId) {
        state.transactions.filter { it.walletId == selectedWalletId }
    }

    if (showAddDialog || editingWallet != null) {
        WalletEditorDialog(
            existing = editingWallet,
            currencySymbol = currency.symbol,
            onDismiss = {
                showAddDialog = false
                editingWallet = null
            },
            onSave = { id, name, type, balance, colorHex ->
                onSaveWallet(id, name, type, balance, colorHex)
                showAddDialog = false
                editingWallet = null
            }
        )
    }

    walletToDelete?.let { wallet ->
        AlertDialog(
            onDismissRequest = { walletToDelete = null },
            title = { Text("Delete Wallet?") },
            text = { Text("Delete \"${wallet.name}\"? Existing transactions and recurring schedules linked to this wallet will be reassigned to another wallet.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteWallet(wallet)
                        walletToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { walletToDelete = null }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        modifier = modifier.testTag("wallets_screen"),
        topBar = {
            TopAppBar(
                title = { Text("Wallets & Accounts", fontWeight = FontWeight.Bold) },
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
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_wallet_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add wallet")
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
                FintechCard {
                    Text(
                        text = "Combined Balance Across ${state.wallets.size} Wallets",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = CurrencyFormatter.format(state.totalAvailableBalance, currency, hideValue = hideBalance),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            items(state.wallets, key = { it.id }) { wallet ->
                val isSelected = wallet.id == selectedWalletId
                val accent = Color(wallet.colorHex)
                FintechCard(
                    onClick = { selectedWalletId = wallet.id },
                    modifier = if (isSelected) {
                        Modifier.border(1.5.dp, accent, RoundedCornerShape(20.dp))
                    } else Modifier
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = walletIconFor(wallet.type),
                                contentDescription = wallet.type.label,
                                tint = accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = wallet.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = wallet.type.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = CurrencyFormatter.format(wallet.balance, currency, hideValue = hideBalance),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row {
                                IconButton(
                                    onClick = { editingWallet = wallet },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Edit wallet",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (state.wallets.size > 1) {
                                    IconButton(
                                        onClick = { walletToDelete = wallet },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Delete wallet",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            selectedWallet?.let { wallet ->
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    SectionHeader(title = "${wallet.name} History (${walletTransactions.size})")
                }
                if (walletTransactions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.AccountBalanceWallet,
                            title = "No activity in ${wallet.name}",
                            subtitle = "Transactions using ${wallet.name} will appear here automatically."
                        )
                    }
                } else {
                    item {
                        FintechCard {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                walletTransactions.forEach { tx ->
                                    TransactionRowItem(
                                        transaction = tx,
                                        walletName = wallet.name,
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

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WalletEditorDialog(
    existing: WalletEntity?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (id: Long, name: String, type: WalletType, balance: Double, colorHex: Long) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var type by remember { mutableStateOf(existing?.type ?: WalletType.CUSTOM) }
    var balanceText by remember {
        mutableStateOf(existing?.balance?.let { CurrencyFormatter.formatEditableAmount(it) } ?: "0")
    }
    var selectedColor by remember { mutableLongStateOf(existing?.colorHex ?: walletColorOptions.first()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Create Wallet" else "Edit Wallet") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorText = null },
                    label = { Text("Wallet Name") },
                    placeholder = { Text("e.g., SBI Savings, GPay UPI") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it; errorText = null },
                    label = { Text("Current Balance ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Wallet Type", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WalletType.entries.forEach { wt ->
                        FilterChip(
                            selected = type == wt,
                            onClick = { type = wt },
                            label = { Text(wt.label) }
                        )
                    }
                }
                Text("Accent Color", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    walletColorOptions.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { selectedColor = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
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
                        errorText = "Please enter a wallet name"
                        return@Button
                    }
                    val validBal = CurrencyFormatter.validateMonetaryInput(balanceText, allowZero = true)
                    if (validBal.isFailure) {
                        errorText = validBal.exceptionOrNull()?.message
                        return@Button
                    }
                    onSave(existing?.id ?: 0L, name, type, validBal.getOrThrow(), selectedColor)
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
