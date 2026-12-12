package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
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
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.TransactionEntity
import com.example.data.model.TransactionType
import com.example.domain.CurrencyFormatter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FintechCard
import com.example.ui.components.TransactionRowItem
import com.example.ui.theme.PennyTrackThemeTokens
import com.example.ui.viewmodel.PennyTrackUiState
import com.example.ui.viewmodel.TransactionFilterState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    state: PennyTrackUiState,
    onFilterChange: ((TransactionFilterState) -> TransactionFilterState) -> Unit,
    onClearFilters: () -> Unit,
    onAddClick: () -> Unit,
    onTransactionClick: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = PennyTrackThemeTokens.colors
    val currency = state.preferences.currency
    val hideBalance = state.preferences.hideBalance
    val filter = state.filterState

    val walletNameMap = remember(state.wallets) { state.wallets.associate { it.id to it.name } }
    val categoryColorMap = remember(state.categories) { state.categories.associate { it.id to it.colorHex } }

    var showCategoryDialog by remember { mutableStateOf(false) }
    var showDateRangeDialog by remember { mutableStateOf(false) }

    val filteredIncome = remember(state.filteredTransactions) {
        CurrencyFormatter.sumAmounts(
            state.filteredTransactions.filter { it.type == TransactionType.INCOME }.map { it.amount }
        )
    }
    val filteredExpense = remember(state.filteredTransactions) {
        CurrencyFormatter.sumAmounts(
            state.filteredTransactions.filter { it.type == TransactionType.EXPENSE }.map { it.amount }
        )
    }
    val grouped = remember(state.filteredTransactions) {
        state.filteredTransactions.groupBy { CurrencyFormatter.formatDate(it.timestamp, "dd MMM yyyy") }
    }

    if (showCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showCategoryDialog = false },
            title = { Text("Filter by Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            onFilterChange { it.copy(categoryId = null) }
                            showCategoryDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("All Categories")
                    }
                    state.categories.forEach { cat ->
                        TextButton(
                            onClick = {
                                onFilterChange { it.copy(categoryId = cat.id) }
                                showCategoryDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = cat.name,
                                fontWeight = if (filter.categoryId == cat.id) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCategoryDialog = false }) { Text("Close") }
            }
        )
    }

    if (showDateRangeDialog) {
        val rangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = filter.startDateMillis?.let {
                CurrencyFormatter.localMillisToUtcPickerDate(it)
            },
            initialSelectedEndDateMillis = filter.endDateMillis?.let {
                CurrencyFormatter.localMillisToUtcPickerDate(it)
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangeDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val utcStart = rangeState.selectedStartDateMillis
                        val utcEnd = rangeState.selectedEndDateMillis ?: utcStart
                        val start = utcStart?.let { CurrencyFormatter.utcPickerDateToLocalDayStart(it) }
                        val end = utcEnd?.let { CurrencyFormatter.utcPickerDateToLocalDayEnd(it) }
                        onFilterChange { it.copy(startDateMillis = start, endDateMillis = end) }
                        showDateRangeDialog = false
                    }
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = {
                    onFilterChange { it.copy(startDateMillis = null, endDateMillis = null) }
                    showDateRangeDialog = false
                }) { Text("Clear") }
            }
        ) {
            DateRangePicker(
                state = rangeState,
                modifier = Modifier.height(420.dp)
            )
        }
    }

    Scaffold(
        modifier = modifier.testTag("transactions_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("transactions_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add transaction")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Transactions",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            // Search Bar
            item {
                OutlinedTextField(
                    value = filter.query,
                    onValueChange = { q -> onFilterChange { it.copy(query = q) } },
                    placeholder = { Text("Search description, category, UPI, notes...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                    trailingIcon = {
                        if (filter.query.isNotEmpty()) {
                            IconButton(onClick = { onFilterChange { it.copy(query = "") } }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transactions_search_input")
                )
            }

            // Filter Chips Row
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = filter.type == null,
                        onClick = { onFilterChange { it.copy(type = null) } },
                        label = { Text("All") }
                    )
                    FilterChip(
                        selected = filter.type == TransactionType.EXPENSE,
                        onClick = {
                            onFilterChange {
                                it.copy(type = if (it.type == TransactionType.EXPENSE) null else TransactionType.EXPENSE)
                            }
                        },
                        label = { Text("Expenses") }
                    )
                    FilterChip(
                        selected = filter.type == TransactionType.INCOME,
                        onClick = {
                            onFilterChange {
                                it.copy(type = if (it.type == TransactionType.INCOME) null else TransactionType.INCOME)
                            }
                        },
                        label = { Text("Income") }
                    )

                    val selectedCatName = state.categories.find { it.id == filter.categoryId }?.name
                    FilterChip(
                        selected = filter.categoryId != null,
                        onClick = { showCategoryDialog = true },
                        label = { Text(selectedCatName ?: "Category") },
                        leadingIcon = {
                            Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    )

                    val hasDate = filter.startDateMillis != null || filter.endDateMillis != null
                    FilterChip(
                        selected = hasDate,
                        onClick = { showDateRangeDialog = true },
                        label = {
                            Text(
                                if (hasDate && filter.startDateMillis != null && filter.endDateMillis != null) {
                                    "${CurrencyFormatter.formatShortDate(filter.startDateMillis)} - ${CurrencyFormatter.formatShortDate(filter.endDateMillis)}"
                                } else "Date Range"
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    )

                    FilterChip(
                        selected = filter.favoritesOnly,
                        onClick = { onFilterChange { it.copy(favoritesOnly = !it.favoritesOnly) } },
                        label = { Text("Favourites") }
                    )

                    if (filter.hasActiveFilters) {
                        TextButton(onClick = onClearFilters) {
                            Text("Reset")
                        }
                    }
                }
            }

            // Filtered Totals Strip
            item {
                FintechCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Showing ${state.filteredTransactions.size} items",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "In: ${CurrencyFormatter.format(filteredIncome, currency, hideValue = hideBalance)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = tokens.income
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Net Flow",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Out: ${CurrencyFormatter.format(filteredExpense, currency, hideValue = hideBalance)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = tokens.expense
                            )
                        }
                    }
                }
            }

            if (state.filteredTransactions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        title = if (filter.hasActiveFilters) "No matching transactions" else "No transaction history",
                        subtitle = if (filter.hasActiveFilters) {
                            "Try adjusting your search query or active date/category filters."
                        } else {
                            "Tap the + button to add your first income or expense."
                        },
                        actionLabel = if (filter.hasActiveFilters) "Clear Filters" else "Add Transaction",
                        onAction = if (filter.hasActiveFilters) onClearFilters else onAddClick
                    )
                }
            } else {
                grouped.forEach { (dateHeader, dayTx) ->
                    item(key = "header_$dateHeader") {
                        Text(
                            text = dateHeader,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                        )
                    }
                    item(key = "group_$dateHeader") {
                        FintechCard {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                dayTx.forEach { tx ->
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

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }
}
