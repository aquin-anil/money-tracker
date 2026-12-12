package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.CategoryEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionTemplateEntity
import com.example.data.local.WalletEntity
import com.example.data.model.CurrencyOption
import com.example.data.model.PaymentMethod
import com.example.data.model.TransactionType
import com.example.domain.CurrencyFormatter
import com.example.domain.VoiceTransactionParser
import com.example.ui.theme.PennyTrackThemeTokens
import java.math.BigDecimal
import java.math.RoundingMode

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceEntrySheet(
    categories: List<CategoryEntity>,
    wallets: List<WalletEntity>,
    pastTransactions: List<TransactionEntity>,
    currency: CurrencyOption,
    onDismiss: () -> Unit,
    onConfirmSave: (
        amount: Double,
        type: TransactionType,
        category: CategoryEntity,
        walletId: Long,
        description: String
    ) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tokens = PennyTrackThemeTokens.colors

    var isListening by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("Tap the microphone and speak naturally, e.g. \"I spent 150 rupees on food\"") }
    var spokenText by remember { mutableStateOf("") }

    var parsedType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var parsedAmountText by remember { mutableStateOf("") }
    var parsedDesc by remember { mutableStateOf("") }
    var selectedCategoryName by remember { mutableStateOf("Food") }
    var selectedWalletId by remember { mutableLongStateOf(wallets.firstOrNull()?.id ?: 1L) }
    var amountError by remember { mutableStateOf<String?>(null) }

    fun applyParsedUtterance(text: String) {
        spokenText = text
        val parsed = VoiceTransactionParser.parse(text, categories, pastTransactions)
        parsedType = parsed.type
        parsedAmountText = parsed.amount?.let { CurrencyFormatter.formatEditableAmount(it) } ?: parsedAmountText
        parsedDesc = parsed.description
        parsed.suggestedCategoryName?.let { selectedCategoryName = it }
        amountError = null
    }

    val recognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(recognizer) {
        onDispose { recognizer?.destroy() }
    }

    fun startVoiceRecognition() {
        if (recognizer == null) {
            statusMessage = "Speech recognition service unavailable on this device. You can type or paste your phrase below."
            return
        }
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                statusMessage = "Listening... speak now"
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(error: Int) {
                isListening = false
                statusMessage = "Didn't catch that (code $error). Try again or type below."
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val first = matches?.firstOrNull().orEmpty()
                if (first.isNotBlank()) {
                    applyParsedUtterance(first)
                    statusMessage = "Review details below and confirm to save."
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) spokenText = partial
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        runCatching { recognizer.startListening(intent) }
            .onFailure {
                isListening = false
                statusMessage = "Unable to start speech recognizer. Type phrase manually below."
            }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoiceRecognition()
        else statusMessage = "Microphone permission denied. Type your entry phrase manually below."
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Voice Quick Entry", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(statusMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(if (isListening) tokens.expense else MaterialTheme.colorScheme.primary)
                        .clickable {
                            if (isListening) {
                                recognizer?.stopListening()
                                isListening = false
                            } else {
                                val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) startVoiceRecognition() else audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                        .testTag("voice_mic_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = if (isListening) "Stop listening" else "Start voice input",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            OutlinedTextField(
                value = spokenText,
                onValueChange = { applyParsedUtterance(it) },
                label = { Text("Spoken / Typed Phrase") },
                placeholder = { Text("I spent 150 rupees on food") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("voice_phrase_input")
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TransactionType.entries.forEachIndexed { idx, type ->
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(idx, TransactionType.entries.size),
                        selected = parsedType == type,
                        onClick = { parsedType = type }
                    ) { Text(type.label) }
                }
            }

            OutlinedTextField(
                value = parsedAmountText,
                onValueChange = { parsedAmountText = it; amountError = null },
                label = { Text("Extracted Amount (${currency.symbol})") },
                isError = amountError != null,
                supportingText = amountError?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("voice_amount_input")
            )

            OutlinedTextField(
                value = parsedDesc,
                onValueChange = { parsedDesc = it },
                label = { Text("Extracted Description") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            val matchingCats = categories.filter { it.type == parsedType || it.name.equals("Other", true) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                matchingCats.forEach { cat ->
                    FilterChip(
                        selected = selectedCategoryName.equals(cat.name, true),
                        onClick = { selectedCategoryName = cat.name },
                        label = { Text(cat.name) }
                    )
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                wallets.forEach { w ->
                    FilterChip(
                        selected = selectedWalletId == w.id,
                        onClick = { selectedWalletId = w.id },
                        label = { Text(w.name) }
                    )
                }
            }

            Button(
                onClick = {
                    val res = CurrencyFormatter.validateMonetaryInput(parsedAmountText)
                    if (res.isFailure) {
                        amountError = res.exceptionOrNull()?.message
                        return@Button
                    }
                    val cat = matchingCats.find { it.name.equals(selectedCategoryName, true) }
                        ?: matchingCats.firstOrNull()
                        ?: categories.first()
                    onConfirmSave(
                        res.getOrThrow(),
                        parsedType,
                        cat,
                        selectedWalletId,
                        parsedDesc.ifBlank { cat.name }
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("voice_confirm_save")
            ) {
                Text("Confirm & Save", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuiltInCalculatorSheet(
    currency: CurrencyOption,
    onDismiss: () -> Unit,
    onUseAmount: (amount: Double, type: TransactionType) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var display by remember { mutableStateOf("0") }
    var pendingLeft by remember { mutableStateOf<BigDecimal?>(null) }
    var pendingOp by remember { mutableStateOf<String?>(null) }
    var resetOnNextDigit by remember { mutableStateOf(false) }

    fun currentNumber(): BigDecimal = display.toBigDecimalOrNull() ?: BigDecimal.ZERO

    fun evaluatePending() {
        val left = pendingLeft ?: return
        val op = pendingOp ?: return
        val right = currentNumber()
        val result = when (op) {
            "+" -> left.add(right)
            "-" -> left.subtract(right)
            "×" -> left.multiply(right)
            "÷" -> if (right.compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO else left.divide(right, 2, RoundingMode.HALF_UP)
            else -> right
        }.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
        display = if (result.compareTo(BigDecimal.ZERO) == 0) "0" else result.toPlainString()
        pendingLeft = null
        pendingOp = null
        resetOnNextDigit = true
    }

    fun pressDigit(d: String) {
        if (resetOnNextDigit || display == "0") {
            display = if (d == ".") "0." else d
            resetOnNextDigit = false
        } else if (d != "." || !display.contains(".")) {
            if (display.length < 12) display += d
        }
    }

    fun pressOp(op: String) {
        if (pendingOp != null && !resetOnNextDigit) evaluatePending()
        pendingLeft = currentNumber()
        pendingOp = op
        resetOnNextDigit = true
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Expense Calculator", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, PennyTrackThemeTokens.colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.End) {
                    if (pendingOp != null && pendingLeft != null) {
                        Text(
                            text = "${pendingLeft?.toPlainString()} $pendingOp",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${currency.symbol}$display",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End,
                        modifier = Modifier.testTag("calculator_display")
                    )
                }
            }

            val rows = listOf(
                listOf("C", "⌫", "%", "÷"),
                listOf("7", "8", "9", "×"),
                listOf("4", "5", "6", "-"),
                listOf("1", "2", "3", "+"),
                listOf("00", "0", ".", "=")
            )
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { key ->
                        val isOp = key in listOf("÷", "×", "-", "+", "=")
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isOp) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    when (key) {
                                        "C" -> {
                                            display = "0"; pendingLeft = null; pendingOp = null; resetOnNextDigit = false
                                        }
                                        "⌫" -> {
                                            display = if (display.length <= 1) "0" else display.dropLast(1)
                                        }
                                        "%" -> {
                                            val v = currentNumber().divide(BigDecimal(100), 4, RoundingMode.HALF_UP).stripTrailingZeros()
                                            display = if (v.compareTo(BigDecimal.ZERO) == 0) "0" else v.toPlainString()
                                        }
                                        "=" -> evaluatePending()
                                        "÷", "×", "-", "+" -> pressOp(key)
                                        else -> pressDigit(key)
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (key == "⌫") {
                                    Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace")
                                } else {
                                    Text(key, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            val numericValue = CurrencyFormatter.roundAmount(display.toDoubleOrNull() ?: 0.0)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    enabled = numericValue > 0.0,
                    onClick = { onUseAmount(numericValue, TransactionType.INCOME) },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Log Income") }
                Button(
                    enabled = numericValue > 0.0,
                    onClick = { onUseAmount(numericValue, TransactionType.EXPENSE) },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("calculator_use_expense")
                ) { Text("Log Expense") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickTemplatesSheet(
    templates: List<TransactionTemplateEntity>,
    currency: CurrencyOption,
    onDismiss: () -> Unit,
    onUseTemplate: (TransactionTemplateEntity) -> Unit,
    onDeleteTemplate: (TransactionTemplateEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Quick Templates", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Tap any saved template to log it in one tap, or toggle \"Save as template\" when creating a transaction.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (templates.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.Bolt,
                    title = "No templates yet",
                    subtitle = "Save frequent expenses like Morning Coffee or Metro Pass as quick templates."
                )
            } else {
                templates.forEach { item ->
                    FintechCard(onClick = { onUseTemplate(item); onDismiss() }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${item.categoryName} • ${item.paymentMethod.label} • Used ${item.usageCount}x",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = CurrencyFormatter.format(item.amount, currency),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (item.type == TransactionType.INCOME) PennyTrackThemeTokens.colors.income else PennyTrackThemeTokens.colors.expense
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(onClick = { onDeleteTemplate(item) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete template", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}
