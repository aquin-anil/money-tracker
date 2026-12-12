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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreditScore
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.DebtRecordEntity
import com.example.data.local.LoanEmiEntity
import com.example.data.local.WalletEntity
import com.example.data.model.DebtDirection
import com.example.domain.CurrencyFormatter
import com.example.domain.LoanAmortizationCalculator
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FintechCard
import com.example.ui.theme.PennyTrackThemeTokens
import com.example.ui.viewmodel.PennyTrackUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtLoanScreen(
    state: PennyTrackUiState,
    onBack: () -> Unit,
    onSaveDebt: (personName: String, direction: DebtDirection, totalAmount: Double, dueDateMillis: Long?, notes: String) -> Unit,
    onRecordDebtPayment: (debtId: Long, amount: Double, note: String) -> Unit,
    onDeleteDebt: (DebtRecordEntity) -> Unit,
    onSaveLoan: (name: String, lenderName: String, principalAmount: Double, annualInterestRate: Double, totalInstallments: Int, customEmi: Double?, nextDueDateMillis: Long, walletId: Long, notes: String) -> Unit,
    onPayLoanInstallment: (loanId: Long) -> Unit,
    onDeleteLoan: (LoanEmiEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = PennyTrackThemeTokens.colors
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalance
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddDebt by remember { mutableStateOf(false) }
    var showAddLoan by remember { mutableStateOf(false) }
    var repayTargetDebt by remember { mutableStateOf<DebtRecordEntity?>(null) }

    val totalLent = remember(state.debts) {
        CurrencyFormatter.sumAmounts(state.debts.map { it.debt }.filter { !it.isSettled && it.direction == DebtDirection.LENT }.map { it.remainingAmount })
    }
    val totalBorrowed = remember(state.debts) {
        CurrencyFormatter.sumAmounts(state.debts.map { it.debt }.filter { !it.isSettled && it.direction == DebtDirection.BORROWED }.map { it.remainingAmount })
    }

    if (showAddDebt) {
        AddDebtDialog(
            currencySymbol = currency.symbol,
            onDismiss = { showAddDebt = false },
            onSave = { person, dir, amt, due, notes ->
                onSaveDebt(person, dir, amt, due, notes)
                showAddDebt = false
            }
        )
    }

    if (showAddLoan) {
        AddLoanDialog(
            wallets = state.wallets,
            currencySymbol = currency.symbol,
            onDismiss = { showAddLoan = false },
            onSave = { name, lender, principal, rate, months, customEmi, nextDue, walletId, notes ->
                onSaveLoan(name, lender, principal, rate, months, customEmi, nextDue, walletId, notes)
                showAddLoan = false
            }
        )
    }

    repayTargetDebt?.let { debt ->
        RecordDebtRepaymentDialog(
            debt = debt,
            currencySymbol = currency.symbol,
            onDismiss = { repayTargetDebt = null },
            onConfirm = { amt, note ->
                onRecordDebtPayment(debt.id, amt, note)
                repayTargetDebt = null
            }
        )
    }

    Scaffold(
        modifier = modifier.testTag("debt_loan_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Debts & Loan EMIs", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { if (selectedTab == 0) showAddDebt = true else showAddLoan = true },
                modifier = Modifier.testTag("add_debt_loan_fab")
            ) { Icon(Icons.Default.Add, contentDescription = "Add entry") }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("Personal Debts", "Loans & EMIs").forEachIndexed { idx, label ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, 2),
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx }
                        ) { Text(label) }
                    }
                }
            }

            if (selectedTab == 0) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FintechCard(modifier = Modifier.weight(1f)) {
                            Text("Owed to You", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(CurrencyFormatter.format(totalLent, currency, hide), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = tokens.income)
                        }
                        FintechCard(modifier = Modifier.weight(1f)) {
                            Text("You Owe", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(CurrencyFormatter.format(totalBorrowed, currency, hide), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = tokens.expense)
                        }
                    }
                }

                if (state.debts.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.CreditScore,
                            title = "No debt records",
                            subtitle = "Track money lent to friends or borrowed personally with partial repayment history.",
                            actionLabel = "Add Debt Record",
                            onAction = { showAddDebt = true }
                        )
                    }
                } else {
                    items(state.debts, key = { it.debt.id }) { item ->
                        val debt = item.debt
                        val repaid = (debt.totalAmount - debt.remainingAmount).coerceAtLeast(0.0)
                        val frac = if (debt.totalAmount > 0.0) (repaid / debt.totalAmount).toFloat().coerceIn(0f, 1f) else 1f
                        val accent = if (debt.direction == DebtDirection.LENT) tokens.income else tokens.expense

                        FintechCard {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(debt.personName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${debt.direction.label} • Remaining ${CurrencyFormatter.format(debt.remainingAmount, currency, hide)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = accent
                                    )
                                }
                                IconButton(onClick = { onDeleteDebt(debt) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete debt", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { frac },
                                color = accent,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                            )
                            if (item.payments.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                val lastPay = item.payments.first()
                                Text(
                                    "Last payment: ${CurrencyFormatter.format(lastPay.amount, currency, hide)} on ${CurrencyFormatter.formatDate(lastPay.paidAtMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!debt.isSettled) {
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(onClick = { repayTargetDebt = debt }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Record Partial Repayment")
                                }
                            }
                        }
                    }
                }
            } else {
                if (state.loans.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.CreditScore,
                            title = "No active loans or EMIs",
                            subtitle = "Track home, auto, education, or device EMIs manually with principal & interest breakdown.",
                            actionLabel = "Add Loan / EMI",
                            onAction = { showAddLoan = true }
                        )
                    }
                } else {
                    items(state.loans, key = { it.loan.id }) { item ->
                        val loan = item.loan
                        val paidCount = (loan.totalInstallments - loan.remainingInstallments).coerceAtLeast(0)
                        val frac = if (loan.totalInstallments > 0) (paidCount.toFloat() / loan.totalInstallments.toFloat()).coerceIn(0f, 1f) else 1f
                        FintechCard {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(loan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${loan.lenderName} • ${loan.annualInterestRate}% p.a. • EMI ${CurrencyFormatter.format(loan.emiAmount, currency, hide)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteLoan(loan) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete loan", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { frac },
                                color = if (loan.isCompleted) tokens.income else tokens.accentCyan,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "$paidCount / ${loan.totalInstallments} EMIs paid • Next ${CurrencyFormatter.formatDate(loan.nextDueDateMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!loan.isCompleted) {
                                    Button(onClick = { onPayLoanInstallment(loan.id) }) { Text("Pay EMI") }
                                }
                            }
                            if (item.payments.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                val last = item.payments.first()
                                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                                    Text(
                                        text = "Last: Principal ${CurrencyFormatter.format(last.principalComponent, currency, hide)} + Interest ${CurrencyFormatter.format(last.interestComponent, currency, hide)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddDebtDialog(
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (String, DebtDirection, Double, Long?, String) -> Unit
) {
    var person by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf(DebtDirection.LENT) }
    var amountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Debt Record") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DebtDirection.entries.forEach { d ->
                        FilterChip(selected = direction == d, onClick = { direction = d }, label = { Text(d.label) })
                    }
                }
                OutlinedTextField(value = person, onValueChange = { person = it }, label = { Text("Person Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = { Text("Amount ($currencySymbol)") },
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
                onSave(person.ifBlank { "Friend" }, direction, res.getOrThrow(), null, notes)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RecordDebtRepaymentDialog(
    debt: DebtRecordEntity,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (Double, String) -> Unit
) {
    var amountText by remember { mutableStateOf(CurrencyFormatter.formatEditableAmount(debt.remainingAmount)) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Repayment for ${debt.personName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = { Text("Repayment ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val res = CurrencyFormatter.validateMonetaryInput(amountText)
                if (res.isFailure) { error = res.exceptionOrNull()?.message; return@Button }
                onConfirm(res.getOrThrow(), note)
            }) { Text("Record") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddLoanDialog(
    wallets: List<WalletEntity>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, Double, Int, Double?, Long, Long, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var lender by remember { mutableStateOf("") }
    var principalText by remember { mutableStateOf("") }
    var rateText by remember { mutableStateOf("9.5") }
    var monthsText by remember { mutableStateOf("24") }
    var walletId by remember { mutableLongStateOf(wallets.firstOrNull()?.id ?: 1L) }
    var error by remember { mutableStateOf<String?>(null) }

    val previewEmi = remember(principalText, rateText, monthsText) {
        val p = principalText.toDoubleOrNull() ?: 0.0
        val r = rateText.toDoubleOrNull() ?: 0.0
        val m = monthsText.toIntOrNull() ?: 0
        if (p > 0 && m > 0) LoanAmortizationCalculator.calculateMonthlyEmi(p, r, m) else 0.0
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Loan / EMI") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Loan Name (e.g. Car Loan)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = lender, onValueChange = { lender = it }, label = { Text("Lender Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = principalText,
                    onValueChange = { principalText = it; error = null },
                    label = { Text("Principal ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text("Interest % p.a.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = monthsText,
                        onValueChange = { monthsText = it.filter(Char::isDigit) },
                        label = { Text("Months") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (previewEmi > 0.0) {
                    Text("Calculated EMI: $currencySymbol${CurrencyFormatter.formatEditableAmount(previewEmi)} / mo", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    wallets.forEach { w -> FilterChip(selected = walletId == w.id, onClick = { walletId = w.id }, label = { Text(w.name) }) }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val pRes = CurrencyFormatter.validateMonetaryInput(principalText)
                if (pRes.isFailure) { error = pRes.exceptionOrNull()?.message; return@Button }
                val nextDue = System.currentTimeMillis() + 15L * 24L * 60L * 60L * 1000L
                onSave(name.ifBlank { "Loan EMI" }, lender.ifBlank { "Lender" }, pRes.getOrThrow(), rateText.toDoubleOrNull() ?: 0.0, monthsText.toIntOrNull()?.coerceAtLeast(1) ?: 12, null, nextDue, walletId, "")
            }) { Text("Save Loan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
