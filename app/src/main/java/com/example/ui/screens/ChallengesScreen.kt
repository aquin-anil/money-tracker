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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Savings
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
import com.example.data.local.SavingsChallengeEntity
import com.example.data.local.SpendingChallengeEntity
import com.example.data.model.ChallengeDurationType
import com.example.data.model.SpendingChallengeType
import com.example.domain.CurrencyFormatter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FintechCard
import com.example.ui.theme.PennyTrackThemeTokens
import com.example.ui.viewmodel.PennyTrackUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChallengesScreen(
    state: PennyTrackUiState,
    onBack: () -> Unit,
    onCreateSavingsChallenge: (title: String, durationType: ChallengeDurationType, targetAmount: Double, totalSteps: Int, durationDays: Int) -> Unit,
    onDepositSavingsStep: (Long) -> Unit,
    onDeleteSavingsChallenge: (SavingsChallengeEntity) -> Unit,
    onCreateSpendingChallenge: (title: String, type: SpendingChallengeType, targetAmount: Double, targetDays: Int) -> Unit,
    onCompleteSpendingChallenge: (SpendingChallengeEntity) -> Unit,
    onDeleteSpendingChallenge: (SpendingChallengeEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = PennyTrackThemeTokens.colors
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalance
    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateSavings by remember { mutableStateOf(false) }
    var showCreateSpending by remember { mutableStateOf(false) }

    if (showCreateSavings) {
        CreateSavingsChallengeDialog(
            currencySymbol = currency.symbol,
            onDismiss = { showCreateSavings = false },
            onSave = { t, dur, amt, steps, days ->
                onCreateSavingsChallenge(t, dur, amt, steps, days)
                showCreateSavings = false
            }
        )
    }

    if (showCreateSpending) {
        CreateSpendingChallengeDialog(
            currencySymbol = currency.symbol,
            onDismiss = { showCreateSpending = false },
            onSave = { t, type, amt, days ->
                onCreateSpendingChallenge(t, type, amt, days)
                showCreateSpending = false
            }
        )
    }

    Scaffold(
        modifier = modifier.testTag("challenges_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Money Challenges", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { if (selectedTab == 0) showCreateSavings = true else showCreateSpending = true },
                modifier = Modifier.testTag("add_challenge_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create challenge")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("Savings Challenges", "Spending Challenges").forEachIndexed { idx, label ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, 2),
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx }
                        ) { Text(label) }
                    }
                }
            }

            if (selectedTab == 0) {
                if (state.savingsChallenges.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Savings,
                            title = "No savings challenges yet",
                            subtitle = "Start a 7-day, 30-day, 52-week, or custom savings streak and check off deposits step by step.",
                            actionLabel = "Start Savings Challenge",
                            onAction = { showCreateSavings = true }
                        )
                    }
                } else {
                    items(state.savingsChallenges, key = { it.id }) { ch ->
                        val frac = if (ch.targetAmount > 0.0) (ch.currentAmount / ch.targetAmount).toFloat().coerceIn(0f, 1f) else 0f
                        FintechCard {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ch.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${ch.durationType.label} • ${ch.completedSteps}/${ch.totalSteps} steps • Due ${CurrencyFormatter.formatDate(ch.endDateMillis)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (ch.isCompleted) {
                                    Surface(shape = RoundedCornerShape(8.dp), color = tokens.incomeContainer) {
                                        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = tokens.income, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Done", style = MaterialTheme.typography.labelSmall, color = tokens.income, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                IconButton(onClick = { onDeleteSavingsChallenge(ch) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete challenge", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { frac },
                                color = if (ch.isCompleted) tokens.income else tokens.accentCyan,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${CurrencyFormatter.format(ch.currentAmount, currency, hide)} / ${CurrencyFormatter.format(ch.targetAmount, currency, hide)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (!ch.isCompleted) {
                                    Button(onClick = { onDepositSavingsStep(ch.id) }) {
                                        Text("+ ${CurrencyFormatter.formatCompact(ch.stepAmount, currency)}")
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (state.spendingChallenges.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.EmojiEvents,
                            title = "No spending challenges yet",
                            subtitle = "Track No-Spend Days or daily, weekly, and monthly spending caps automatically from your entries.",
                            actionLabel = "Start Spending Challenge",
                            onAction = { showCreateSpending = true }
                        )
                    }
                } else {
                    items(state.spendingChallenges, key = { it.challenge.id }) { item ->
                        val ch = item.challenge
                        val prog = item.progress
                        FintechCard {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ch.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${ch.type.label} • ${prog.statusText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (prog.isAchieved) {
                                    Icon(Icons.Default.EmojiEvents, contentDescription = "Achieved", tint = tokens.warning)
                                }
                                IconButton(onClick = { onDeleteSpendingChallenge(ch) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete challenge", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { prog.progressFraction },
                                color = if (prog.isAchieved) tokens.income else tokens.warning,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Window spend: ${CurrencyFormatter.format(prog.currentSpendInWindow, currency, hide)} (${(prog.progressFraction * 100).roundToInt()}%)",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                if (!ch.isCompleted) {
                                    OutlinedButton(onClick = { onCompleteSpendingChallenge(ch) }) { Text("Claim Win") }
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
private fun CreateSavingsChallengeDialog(
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (String, ChallengeDurationType, Double, Int, Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var durationType by remember { mutableStateOf(ChallengeDurationType.THIRTY_DAYS) }
    var targetText by remember { mutableStateOf("") }
    var stepsText by remember { mutableStateOf("30") }
    var daysText by remember { mutableStateOf("30") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Savings Challenge") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Challenge Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChallengeDurationType.entries.forEach { d ->
                        FilterChip(
                            selected = durationType == d,
                            onClick = {
                                durationType = d
                                when (d) {
                                    ChallengeDurationType.SEVEN_DAYS -> { stepsText = "7"; daysText = "7" }
                                    ChallengeDurationType.THIRTY_DAYS -> { stepsText = "30"; daysText = "30" }
                                    ChallengeDurationType.FIFTY_TWO_WEEKS -> { stepsText = "52"; daysText = "364" }
                                    ChallengeDurationType.CUSTOM -> {}
                                }
                            },
                            label = { Text(d.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it; error = null },
                    label = { Text("Target Amount ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stepsText,
                        onValueChange = { stepsText = it.filter(Char::isDigit) },
                        label = { Text("Steps") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = daysText,
                        onValueChange = { daysText = it.filter(Char::isDigit) },
                        label = { Text("Days") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val res = CurrencyFormatter.validateMonetaryInput(targetText)
                if (res.isFailure) { error = res.exceptionOrNull()?.message; return@Button }
                onSave(
                    title.ifBlank { "${durationType.label} Saver" },
                    durationType,
                    res.getOrThrow(),
                    stepsText.toIntOrNull()?.coerceAtLeast(1) ?: 10,
                    daysText.toIntOrNull()?.coerceAtLeast(1) ?: 30
                )
            }) { Text("Start") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateSpendingChallengeDialog(
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (String, SpendingChallengeType, Double, Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(SpendingChallengeType.NO_SPEND_DAYS) }
    var limitText by remember { mutableStateOf("500") }
    var daysText by remember { mutableStateOf("7") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Spending Challenge") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Challenge Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SpendingChallengeType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = {
                                type = t
                                if (t == SpendingChallengeType.WEEKLY_LIMIT) daysText = "7"
                                if (t == SpendingChallengeType.MONTHLY_LIMIT) daysText = "30"
                            },
                            label = { Text(t.label) }
                        )
                    }
                }
                if (type != SpendingChallengeType.NO_SPEND_DAYS) {
                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { limitText = it },
                        label = { Text("Max Spend Target ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = daysText,
                    onValueChange = { daysText = it.filter(Char::isDigit) },
                    label = { Text(if (type == SpendingChallengeType.NO_SPEND_DAYS) "Target No-Spend Days" else "Duration (Days)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = if (type == SpendingChallengeType.NO_SPEND_DAYS) 0.0 else (limitText.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 500.0)
                val days = daysText.toIntOrNull()?.coerceAtLeast(1) ?: 7
                onSave(title.ifBlank { type.label }, type, amt, days)
            }) { Text("Start") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
