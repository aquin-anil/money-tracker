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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ReportType
import com.example.domain.CurrencyFormatter
import com.example.domain.GeneratedReportPreview
import com.example.domain.ReportManager
import com.example.ui.components.FintechCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.PennyTrackThemeTokens
import com.example.ui.viewmodel.PennyTrackUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReportsScreen(
    state: PennyTrackUiState,
    onBack: () -> Unit,
    onExportCsvPreview: (GeneratedReportPreview) -> Unit,
    onExportPdfPreview: (GeneratedReportPreview) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = PennyTrackThemeTokens.colors
    var selectedReportType by remember { mutableStateOf(ReportType.MONTHLY) }
    var customStartMillis by remember {
        mutableLongStateOf(System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L)
    }
    var customEndMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showRangePicker by remember { mutableStateOf(false) }

    val preview = remember(
        selectedReportType,
        state.activeBook,
        state.transactions,
        state.categories,
        state.budgets,
        state.savingsGoals,
        state.preferences.currency,
        customStartMillis,
        customEndMillis
    ) {
        ReportManager.buildPreview(
            reportType = selectedReportType,
            bookName = state.activeBook?.name ?: "Personal",
            transactions = state.transactions,
            categories = state.categories,
            budgets = state.budgets,
            goals = state.savingsGoals,
            currency = state.preferences.currency,
            customStartMillis = customStartMillis,
            customEndMillis = customEndMillis
        )
    }

    if (showRangePicker) {
        val pickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = CurrencyFormatter.localMillisToUtcPickerDate(customStartMillis),
            initialSelectedEndDateMillis = CurrencyFormatter.localMillisToUtcPickerDate(customEndMillis)
        )
        DatePickerDialog(
            onDismissRequest = { showRangePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedStartDateMillis?.let {
                        customStartMillis = CurrencyFormatter.utcPickerDateToLocalPreservingTime(it, customStartMillis)
                    }
                    pickerState.selectedEndDateMillis?.let {
                        customEndMillis = CurrencyFormatter.utcPickerDateToLocalPreservingTime(it, customEndMillis)
                    }
                    showRangePicker = false
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showRangePicker = false }) { Text("Cancel") } }
        ) {
            DateRangePicker(state = pickerState, modifier = Modifier.height(420.dp))
        }
    }

    Scaffold(
        modifier = modifier.testTag("reports_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Financial Reports", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(title = "Report Type")
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReportType.entries.forEach { rt ->
                        FilterChip(
                            selected = selectedReportType == rt,
                            onClick = { selectedReportType = rt },
                            label = { Text(rt.label) },
                            modifier = Modifier.testTag("report_type_${rt.name.lowercase()}")
                        )
                    }
                }
            }

            if (selectedReportType == ReportType.CUSTOM_RANGE) {
                item {
                    OutlinedButton(onClick = { showRangePicker = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("${CurrencyFormatter.formatDate(customStartMillis)} – ${CurrencyFormatter.formatDate(customEndMillis)}")
                    }
                }
            }

            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { onExportCsvPreview(preview) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("report_export_csv")
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export CSV")
                    }
                    OutlinedButton(
                        onClick = { onExportPdfPreview(preview) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("report_export_pdf")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export PDF")
                    }
                }
            }

            item {
                FintechCard(modifier = Modifier.testTag("report_preview_card")) {
                    Text(preview.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(preview.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        maxItemsInEachRow = 2,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        preview.highlights.forEach { (k, v) ->
                            Column(modifier = Modifier.weight(1f)) {
                                Text(k, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(v, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.accentCyan)
                            }
                        }
                    }
                }
            }

            item { SectionHeader(title = "Report Preview (${preview.rows.size} rows)") }

            if (preview.rows.isEmpty()) {
                item {
                    FintechCard {
                        Text("No matching records found for this report window.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(preview.rows) { row ->
                    FintechCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(row.getOrElse(1) { row.firstOrNull().orEmpty() }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val meta = listOfNotNull(row.getOrNull(0), row.getOrNull(2)).filter { it.isNotBlank() }.joinToString(" • ")
                                if (meta.isNotBlank()) {
                                    Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(row.lastOrNull().orEmpty(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f), modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
