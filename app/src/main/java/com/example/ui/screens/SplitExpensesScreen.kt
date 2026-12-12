package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GroupWork
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.SplitExpenseEntity
import com.example.data.repository.SplitParticipantInput
import com.example.domain.CurrencyFormatter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FintechCard
import com.example.ui.theme.PennyTrackThemeTokens
import com.example.ui.viewmodel.PennyTrackUiState
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitExpensesScreen(
    state: PennyTrackUiState,
    onBack: () -> Unit,
    onCreateSplit: (
        title: String,
        totalAmount: Double,
        paidBy: String,
        categoryName: String,
        isEqualSplit: Boolean,
        notes: String,
        participants: List<SplitParticipantInput>
    ) -> Unit,
    onSettleParticipant: (Long) -> Unit,
    onDeleteSplit: (SplitExpenseEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = PennyTrackThemeTokens.colors
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalance
    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val visibleItems = remember(state.splitExpenses, selectedTab) {
        if (selectedTab == 0) state.splitExpenses.filter { !it.expense.isSettled }
        else state.splitExpenses.filter { it.expense.isSettled }
    }

    val totalOwedToYou = remember(state.splitExpenses) {
        CurrencyFormatter.sumAmounts(
            state.splitExpenses.flatMap { item ->
                if (!item.expense.paidBy.equals("You", true)) emptyList()
                else item.participants.filter { !it.isSettled && !it.personName.equals("You", true) }.map { it.shareAmount - it.paidAmount }
            }
        )
    }

    if (showCreateDialog) {
        CreateSplitExpenseDialog(
            currencySymbol = currency.symbol,
            categoryNames = state.categories.map { it.name }.distinct(),
            onDismiss = { showCreateDialog = false },
            onCreate = { title, total, paidBy, cat, equal, notes, parts ->
                onCreateSplit(title, total, paidBy, cat, equal, notes, parts)
                showCreateDialog = false
            }
        )
    }

    Scaffold(
        modifier = modifier.testTag("split_expenses_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Split Bills", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier.testTag("add_split_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "New split expense")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                FintechCard {
                    Text("Pending Reimbursements", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = CurrencyFormatter.format(totalOwedToYou, currency, hideValue = hide),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.income
                    )
                    Text(
                        text = "Manual friend & roommate bill splitting — 100% offline, no payment links.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("Pending", "Settled").forEachIndexed { idx, label ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, 2),
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx }
                        ) { Text(label) }
                    }
                }
            }

            if (visibleItems.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.GroupWork,
                        title = if (selectedTab == 0) "No pending split bills" else "No settled bills yet",
                        subtitle = "Tap + to divide dinner, rent, or trip expenses equally or by custom percentages.",
                        actionLabel = if (selectedTab == 0) "Split a Bill" else null,
                        onAction = if (selectedTab == 0) ({ showCreateDialog = true }) else null
                    )
                }
            } else {
                items(visibleItems, key = { it.expense.id }) { item ->
                    val exp = item.expense
                    FintechCard {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exp.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Paid by ${exp.paidBy} • ${exp.categoryName} • ${CurrencyFormatter.formatDate(exp.dateMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                CurrencyFormatter.format(exp.totalAmount, currency, hideValue = hide),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = tokens.accentCyan
                            )
                            IconButton(onClick = { onDeleteSplit(exp) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete split", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Spacer(Modifier.height(8.dp))

                        item.participants.forEach { p ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (p.personName.equals(exp.paidBy, true)) "${p.personName} (Payer)" else "${p.personName} owes ${exp.paidBy}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "${p.sharePercent.toInt()}% • ${CurrencyFormatter.format(p.shareAmount, currency, hideValue = hide)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (p.isSettled) {
                                    Surface(shape = RoundedCornerShape(8.dp), color = tokens.incomeContainer) {
                                        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = tokens.income, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Settled", style = MaterialTheme.typography.labelSmall, color = tokens.income, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { onSettleParticipant(p.id) },
                                        modifier = Modifier.testTag("settle_participant_${p.id}")
                                    ) {
                                        Text("Mark Paid", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

private data class DraftParticipant(val name: String, val percentText: String)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateSplitExpenseDialog(
    currencySymbol: String,
    categoryNames: List<String>,
    onDismiss: () -> Unit,
    onCreate: (String, Double, String, String, Boolean, String, List<SplitParticipantInput>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var paidBy by remember { mutableStateOf("You") }
    var categoryName by remember { mutableStateOf("Food") }
    var isEqualSplit by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("") }
    val participants = remember {
        mutableStateListOf(DraftParticipant("You", "50"), DraftParticipant("Alex", "50"))
    }
    var newPerson by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Split Expense") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Bill Title") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("split_title_input"))
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorText = null },
                    label = { Text("Total Amount ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("split_amount_input")
                )
                OutlinedTextField(value = paidBy, onValueChange = { paidBy = it }, label = { Text("Paid By") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categoryNames.take(5).forEach { cat ->
                        FilterChip(selected = categoryName == cat, onClick = { categoryName = cat }, label = { Text(cat) })
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Equal Split", style = MaterialTheme.typography.labelLarge)
                    Switch(checked = isEqualSplit, onCheckedChange = { isEqualSplit = it })
                }

                participants.forEachIndexed { idx, p ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = p.name,
                            onValueChange = { participants[idx] = p.copy(name = it) },
                            label = { Text("Person") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        if (!isEqualSplit) {
                            OutlinedTextField(
                                value = p.percentText,
                                onValueChange = { participants[idx] = p.copy(percentText = it); errorText = null },
                                label = { Text("%") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                        if (participants.size > 2) {
                            IconButton(onClick = { participants.removeAt(idx) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove person")
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newPerson,
                        onValueChange = { newPerson = it },
                        label = { Text("Add person") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = {
                        if (newPerson.isNotBlank()) {
                            participants.add(DraftParticipant(newPerson.trim(), "0"))
                            newPerson = ""
                        }
                    }) { Text("Add") }
                }

                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                errorText?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amtRes = CurrencyFormatter.validateMonetaryInput(amountText)
                    if (amtRes.isFailure) {
                        errorText = amtRes.exceptionOrNull()?.message
                        return@Button
                    }
                    val total = amtRes.getOrThrow()
                    val cleanPeople = participants.filter { it.name.isNotBlank() }
                    if (cleanPeople.size < 2) {
                        errorText = "Add at least 2 participants"
                        return@Button
                    }
                    val finalInputs = if (isEqualSplit) {
                        val sharePct = 100.0 / cleanPeople.size
                        val shareAmt = CurrencyFormatter.roundAmount(total / cleanPeople.size)
                        cleanPeople.map { p ->
                            SplitParticipantInput(
                                personName = p.name.trim(),
                                shareAmount = shareAmt,
                                sharePercent = sharePct,
                                isPayer = p.name.trim().equals(paidBy.trim(), true)
                            )
                        }
                    } else {
                        val pcts = cleanPeople.map { it.percentText.toDoubleOrNull() ?: -1.0 }
                        if (pcts.any { it < 0.0 } || abs(pcts.sum() - 100.0) > 0.5) {
                            errorText = "Custom percentages must sum to 100%"
                            return@Button
                        }
                        cleanPeople.mapIndexed { idx, p ->
                            val pct = pcts[idx]
                            SplitParticipantInput(
                                personName = p.name.trim(),
                                shareAmount = CurrencyFormatter.roundAmount(total * pct / 100.0),
                                sharePercent = pct,
                                isPayer = p.name.trim().equals(paidBy.trim(), true)
                            )
                        }
                    }
                    onCreate(title, total, paidBy, categoryName, isEqualSplit, notes, finalInputs)
                },
                modifier = Modifier.testTag("save_split_button")
            ) { Text("Save Split") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
