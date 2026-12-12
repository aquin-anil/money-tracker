package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.TransactionEntity
import com.example.data.model.TransactionType
import com.example.domain.CurrencyFormatter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FintechCard
import com.example.ui.components.TransactionRowItem
import com.example.ui.theme.PennyTrackThemeTokens
import com.example.ui.viewmodel.PennyTrackUiState
import java.util.Calendar

private data class DayTotals(
    val income: Double,
    val expense: Double,
    val transactions: List<TransactionEntity>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpendingCalendarScreen(
    state: PennyTrackUiState,
    onBack: () -> Unit,
    onTransactionClick: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = PennyTrackThemeTokens.colors
    val currency = state.preferences.currency
    val hideBalance = state.preferences.hideBalance
    val nowCal = remember { Calendar.getInstance() }
    var currentMonth by remember { mutableIntStateOf(nowCal.get(Calendar.MONTH) + 1) }
    var currentYear by remember { mutableIntStateOf(nowCal.get(Calendar.YEAR)) }
    var selectedDay by remember { mutableIntStateOf(nowCal.get(Calendar.DAY_OF_MONTH)) }

    val daysInMonth = remember(currentMonth, currentYear) {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, currentYear)
            set(Calendar.MONTH, currentMonth - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
    val firstDayOffset = remember(currentMonth, currentYear) {
        val dow = Calendar.getInstance().apply {
            set(Calendar.YEAR, currentYear)
            set(Calendar.MONTH, currentMonth - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }.get(Calendar.DAY_OF_WEEK)
        dow - Calendar.SUNDAY
    }

    val dailyMap = remember(state.transactions, currentMonth, currentYear) {
        val grouped = mutableMapOf<Int, MutableList<TransactionEntity>>()
        state.transactions.forEach { tx ->
            val c = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
            if ((c.get(Calendar.MONTH) + 1) == currentMonth && c.get(Calendar.YEAR) == currentYear) {
                val d = c.get(Calendar.DAY_OF_MONTH)
                grouped.getOrPut(d) { mutableListOf() }.add(tx)
            }
        }
        grouped.mapValues { (_, list) ->
            DayTotals(
                income = CurrencyFormatter.sumAmounts(list.filter { it.type == TransactionType.INCOME }.map { it.amount }),
                expense = CurrencyFormatter.sumAmounts(list.filter { it.type == TransactionType.EXPENSE }.map { it.amount }),
                transactions = list.sortedByDescending { it.timestamp }
            )
        }
    }

    val maxDailyExpense = remember(dailyMap) {
        (dailyMap.values.maxOfOrNull { it.expense } ?: 0.0).coerceAtLeast(1.0)
    }
    val walletMap = remember(state.wallets) { state.wallets.associate { it.id to it.name } }
    val catColorMap = remember(state.categories) { state.categories.associate { it.id to it.colorHex } }

    val selectedTotals = dailyMap[selectedDay]
    val monthIncome = CurrencyFormatter.sumAmounts(dailyMap.values.map { it.income })
    val monthExpense = CurrencyFormatter.sumAmounts(dailyMap.values.map { it.expense })

    Scaffold(
        modifier = modifier.testTag("spending_calendar_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Spending Calendar", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                FintechCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            if (currentMonth == 1) { currentMonth = 12; currentYear-- } else currentMonth--
                            selectedDay = 1
                        }) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous month")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = CurrencyFormatter.formatMonthYear(currentMonth, currentYear),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "In ${CurrencyFormatter.formatCompact(monthIncome, currency, hideBalance)}  •  Out ${CurrencyFormatter.formatCompact(monthExpense, currency, hideBalance)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            if (currentMonth == 12) { currentMonth = 1; currentYear++ } else currentMonth++
                            selectedDay = 1
                        }) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next month")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                            Text(
                                text = d,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))

                    val totalCells = firstDayOffset + daysInMonth
                    val weeks = (totalCells + 6) / 7
                    for (week in 0 until weeks) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (dow in 0 until 7) {
                                val cellIndex = week * 7 + dow
                                val dayNum = cellIndex - firstDayOffset + 1
                                if (dayNum !in 1..daysInMonth) {
                                    Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                } else {
                                    val totals = dailyMap[dayNum]
                                    val exp = totals?.expense ?: 0.0
                                    val inc = totals?.income ?: 0.0
                                    val ratio = (exp / maxDailyExpense).toFloat().coerceIn(0f, 1f)
                                    val heatBg = when {
                                        exp <= 0.0 -> MaterialTheme.colorScheme.surfaceContainerLow
                                        ratio < 0.25f -> tokens.expense.copy(alpha = 0.14f)
                                        ratio < 0.55f -> tokens.expense.copy(alpha = 0.28f)
                                        ratio < 0.85f -> tokens.expense.copy(alpha = 0.44f)
                                        else -> tokens.expense.copy(alpha = 0.65f)
                                    }
                                    val isSelected = selectedDay == dayNum
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = heatBg,
                                        border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(0.95f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { selectedDay = dayNum }
                                            .testTag("calendar_day_$dayNum")
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize().padding(3.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = dayNum.toString(),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                if (inc > 0.0) Box(Modifier.size(5.dp).clip(CircleShape).background(tokens.income))
                                                if (exp > 0.0) Box(Modifier.size(5.dp).clip(CircleShape).background(tokens.expense))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(tokens.income))
                            Spacer(Modifier.width(4.dp))
                            Text("Income", style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.width(12.dp))
                            Box(Modifier.size(8.dp).clip(CircleShape).background(tokens.expense))
                            Spacer(Modifier.width(4.dp))
                            Text("Expense", style = MaterialTheme.typography.labelSmall)
                        }
                        Text("Heatmap intensity = Daily Spend", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item {
                FintechCard {
                    Text(
                        text = "$selectedDay ${CurrencyFormatter.formatMonthYear(currentMonth, currentYear)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "Income: ${CurrencyFormatter.format(selectedTotals?.income ?: 0.0, currency, hideValue = hideBalance)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.income,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Expense: ${CurrencyFormatter.format(selectedTotals?.expense ?: 0.0, currency, hideValue = hideBalance)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.expense,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            val dayTx = selectedTotals?.transactions.orEmpty()
            if (dayTx.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.CalendarMonth,
                        title = "No transactions on Day $selectedDay",
                        subtitle = "No income or expenses were recorded on this date."
                    )
                }
            } else {
                item {
                    FintechCard {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            dayTx.forEach { tx ->
                                TransactionRowItem(
                                    transaction = tx,
                                    walletName = walletMap[tx.walletId] ?: "Wallet",
                                    categoryColorHex = catColorMap[tx.categoryId] ?: 0xFF94A3B8,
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
    }
}
