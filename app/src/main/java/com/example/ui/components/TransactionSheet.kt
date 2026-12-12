package com.example.ui.components

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.CategoryEntity
import com.example.data.local.SubcategoryEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.WalletEntity
import com.example.data.model.CurrencyOption
import com.example.data.model.PaymentMethod
import com.example.data.model.TransactionType
import com.example.data.repository.SplitPartInput
import com.example.domain.CurrencyFormatter
import com.example.ui.theme.PennyTrackThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class DraftSplitRow(
    val category: CategoryEntity,
    val amountText: String,
    val description: String
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditTransactionSheet(
    existingTransaction: TransactionEntity?,
    initialType: TransactionType,
    initialAmountPrefill: Double? = null,
    categories: List<CategoryEntity>,
    subcategories: List<SubcategoryEntity> = emptyList(),
    wallets: List<WalletEntity>,
    currency: CurrencyOption,
    isSubmitting: Boolean,
    onSuggestCategory: (String, TransactionType) -> CategoryEntity?,
    onCheckDuplicates: (Double, TransactionType, String, Long, Long?) -> List<TransactionEntity> = { _, _, _, _, _ -> emptyList() },
    onDismiss: () -> Unit,
    onDelete: ((TransactionEntity) -> Unit)? = null,
    onSaveSplit: (
        type: TransactionType,
        walletId: Long,
        paymentMethod: PaymentMethod,
        baseDescription: String,
        notes: String,
        tagsCsv: String,
        timestamp: Long,
        attachmentPath: String?,
        parts: List<SplitPartInput>
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onSave: (
        existingId: Long,
        amount: Double,
        type: TransactionType,
        category: CategoryEntity,
        walletId: Long,
        paymentMethod: PaymentMethod,
        description: String,
        notes: String,
        timestamp: Long,
        subcategoryName: String,
        tagsCsv: String,
        attachmentPath: String?,
        isFavorite: Boolean,
        saveAsTemplate: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tokens = PennyTrackThemeTokens.colors

    var txType by remember { mutableStateOf(existingTransaction?.type ?: initialType) }
    var amountText by remember {
        mutableStateOf(
            existingTransaction?.let { CurrencyFormatter.formatEditableAmount(it.amount) }
                ?: initialAmountPrefill?.let { CurrencyFormatter.formatEditableAmount(it) }
                ?: ""
        )
    }
    var description by remember { mutableStateOf(existingTransaction?.description ?: "") }
    var notes by remember { mutableStateOf(existingTransaction?.notes ?: "") }
    var subcategoryName by remember { mutableStateOf(existingTransaction?.subcategoryName ?: "") }
    var tagsCsv by remember { mutableStateOf(existingTransaction?.tagsCsv ?: "") }
    var attachmentPath by remember { mutableStateOf(existingTransaction?.attachmentPath) }
    var isFavorite by remember { mutableStateOf(existingTransaction?.isFavorite ?: false) }
    var saveAsTemplate by remember { mutableStateOf(false) }

    var selectedDateMillis by remember {
        mutableLongStateOf(existingTransaction?.timestamp ?: System.currentTimeMillis())
    }
    var selectedPayment by remember {
        mutableStateOf(existingTransaction?.paymentMethod ?: PaymentMethod.UPI)
    }
    var selectedWalletId by remember(wallets) {
        val candidate = existingTransaction?.walletId
        val valid = if (candidate != null && wallets.any { it.id == candidate }) candidate
        else wallets.firstOrNull()?.id ?: 1L
        mutableLongStateOf(valid)
    }

    val availableCategories = remember(categories, txType) {
        categories.filter { it.type == txType || it.name.equals("Other", ignoreCase = true) }
    }
    var selectedCategory by remember(txType) {
        mutableStateOf(
            existingTransaction?.let { tx -> availableCategories.find { it.id == tx.categoryId } }
                ?: availableCategories.firstOrNull()
                ?: categories.firstOrNull()
        )
    }

    var isSplitAcrossCategories by remember { mutableStateOf(false) }
    val splitRows = remember { mutableStateListOf<DraftSplitRow>() }

    var suggestedCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var duplicateMatches by remember { mutableStateOf<List<TransactionEntity>>(emptyList()) }
    var pendingConfirmedSave by remember { mutableStateOf<(() -> Unit)?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val path = withContext(Dispatchers.IO) { copyAttachmentToPrivateStorage(context, uri) }
                if (path != null) attachmentPath = path
            }
        }
    }

    LaunchedEffect(description, txType) {
        if (existingTransaction == null && description.length >= 2) {
            val suggestion = onSuggestCategory(description, txType)
            suggestedCategory = if (suggestion != null && suggestion.id != selectedCategory?.id) suggestion else null
        } else {
            suggestedCategory = null
        }
    }

    if (duplicateMatches.isNotEmpty() && pendingConfirmedSave != null) {
        AlertDialog(
            onDismissRequest = { duplicateMatches = emptyList(); pendingConfirmedSave = null },
            title = { Text("Possible Duplicate Entry") },
            text = {
                val first = duplicateMatches.first()
                Text("A similar ${first.type.label.lowercase()} of ${CurrencyFormatter.format(first.amount, currency)} (\"${first.description}\") was logged recently. Save anyway?")
            },
            confirmButton = {
                Button(onClick = {
                    val action = pendingConfirmedSave
                    duplicateMatches = emptyList()
                    pendingConfirmedSave = null
                    action?.invoke()
                }) { Text("Save Anyway") }
            },
            dismissButton = {
                TextButton(onClick = { duplicateMatches = emptyList(); pendingConfirmedSave = null }) { Text("Review") }
            }
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = CurrencyFormatter.localMillisToUtcPickerDate(selectedDateMillis)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { utcMillis ->
                        selectedDateMillis = CurrencyFormatter.utcPickerDateToLocalPreservingTime(utcMillis, selectedDateMillis)
                    }
                    showDatePicker = false
                }) { Text("Select") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = datePickerState) }
    }

    if (showDeleteConfirm && existingTransaction != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Transaction?") },
            text = { Text("This will remove \"${existingTransaction.description}\" and revert its wallet balance.") },
            confirmButton = {
                Button(
                    onClick = { showDeleteConfirm = false; onDelete(existingTransaction); onDismiss() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingTransaction == null) "New Transaction" else "Edit Transaction",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Row {
                    IconButton(onClick = { isFavorite = !isFavorite }) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Favourite",
                            tint = if (isFavorite) tokens.warning else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (existingTransaction != null && onDelete != null) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("delete_transaction_button")
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete transaction", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TransactionType.entries.forEachIndexed { index, type ->
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(index, TransactionType.entries.size),
                        selected = txType == type,
                        onClick = { txType = type },
                        modifier = Modifier.testTag("tx_type_${type.name.lowercase()}")
                    ) { Text(type.label) }
                }
            }

            if (existingTransaction == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Split across multiple categories", style = MaterialTheme.typography.labelLarge)
                    Switch(
                        checked = isSplitAcrossCategories,
                        onCheckedChange = { enabled ->
                            isSplitAcrossCategories = enabled
                            if (enabled && splitRows.isEmpty() && availableCategories.isNotEmpty()) {
                                splitRows.add(DraftSplitRow(availableCategories.first(), "", ""))
                                splitRows.add(DraftSplitRow(availableCategories.getOrElse(1) { availableCategories.first() }, "", ""))
                            }
                        }
                    )
                }
            }

            if (!isSplitAcrossCategories) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; amountError = null },
                    label = { Text("Amount (${currency.symbol})") },
                    placeholder = { Text("0.00") },
                    prefix = {
                        Text(
                            text = currency.symbol,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (txType == TransactionType.INCOME) tokens.income else tokens.expense
                        )
                    },
                    isError = amountError != null,
                    supportingText = amountError?.let { { Text(it) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("tx_amount_input")
                )
            } else {
                Text("Category Split Parts", style = MaterialTheme.typography.labelLarge)
                splitRows.forEachIndexed { idx, row ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, tokens.cardBorder)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                availableCategories.forEach { cat ->
                                    FilterChip(
                                        selected = row.category.id == cat.id,
                                        onClick = { splitRows[idx] = row.copy(category = cat) },
                                        label = { Text(cat.name) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = row.amountText,
                                    onValueChange = { splitRows[idx] = row.copy(amountText = it); amountError = null },
                                    label = { Text("Amount") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = row.description,
                                    onValueChange = { splitRows[idx] = row.copy(description = it) },
                                    label = { Text("Item label") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.2f)
                                )
                                if (splitRows.size > 2) {
                                    IconButton(onClick = { splitRows.removeAt(idx) }) {
                                        Icon(Icons.Default.Close, contentDescription = "Remove part")
                                    }
                                }
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        availableCategories.firstOrNull()?.let { splitRows.add(DraftSplitRow(it, "", "")) }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Category Part")
                }
                amountError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description") },
                placeholder = { Text("e.g., Swiggy lunch, Metro recharge, Salary") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("tx_description_input")
            )

            suggestedCategory?.let { suggestion ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tokens.accentCyanContainer,
                    border = BorderStroke(1.dp, tokens.accentCyan.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth().clickable { selectedCategory = suggestion; suggestedCategory = null }
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = tokens.accentCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Suggested: ${suggestion.name}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        Text("Apply", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = tokens.accentCyan)
                    }
                }
            }

            if (!isSplitAcrossCategories) {
                Text("Category", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    availableCategories.forEach { cat ->
                        val isSelected = selectedCategory?.id == cat.id
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.name) },
                            leadingIcon = {
                                Icon(
                                    imageVector = categoryIconFor(cat.name),
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else Color(cat.colorHex),
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer)
                        )
                    }
                }

                val catSubs = remember(subcategories, selectedCategory) {
                    subcategories.filter { it.categoryId == selectedCategory?.id }
                }
                if (catSubs.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        catSubs.forEach { sub ->
                            FilterChip(
                                selected = subcategoryName.equals(sub.name, true),
                                onClick = { subcategoryName = if (subcategoryName.equals(sub.name, true)) "" else sub.name },
                                label = { Text(sub.name) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = subcategoryName,
                    onValueChange = { subcategoryName = it },
                    label = { Text("Subcategory (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text("Wallet", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                wallets.forEach { wallet ->
                    FilterChip(
                        selected = selectedWalletId == wallet.id,
                        onClick = { selectedWalletId = wallet.id },
                        label = { Text(wallet.name) },
                        leadingIcon = { Icon(walletIconFor(wallet.type), contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
            }

            Text("Payment Method", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PaymentMethod.entries.forEach { method ->
                    FilterChip(selected = selectedPayment == method, onClick = { selectedPayment = method }, label = { Text(method.label) })
                }
            }

            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Date: ${CurrencyFormatter.formatDate(selectedDateMillis)}")
            }

            OutlinedTextField(
                value = tagsCsv,
                onValueChange = { tagsCsv = it },
                label = { Text("Tags (comma separated, e.g. travel,work)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Local Attachment via Photo Picker
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (attachmentPath == null) "Attach Receipt Photo" else "Change Attachment")
                }
                if (attachmentPath != null) {
                    IconButton(onClick = { attachmentPath = null }) {
                        Icon(Icons.Default.Close, contentDescription = "Remove attachment")
                    }
                }
            }
            attachmentPath?.let { path ->
                val f = File(path)
                if (f.exists()) {
                    AsyncImage(
                        model = f,
                        contentDescription = "Receipt attachment",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(12.dp))
                    )
                }
            }

            if (existingTransaction == null && !isSplitAcrossCategories) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { saveAsTemplate = !saveAsTemplate },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = saveAsTemplate, onCheckedChange = { saveAsTemplate = it })
                    Text("Save as 1-tap quick template", style = MaterialTheme.typography.bodyMedium)
                }
            }

            Button(
                enabled = !isSubmitting,
                onClick = {
                    val resolvedWalletId = if (wallets.any { it.id == selectedWalletId }) selectedWalletId else wallets.firstOrNull()?.id ?: selectedWalletId
                    if (isSplitAcrossCategories) {
                        val parsedParts = mutableListOf<SplitPartInput>()
                        for (row in splitRows) {
                            val res = CurrencyFormatter.validateMonetaryInput(row.amountText)
                            if (res.isFailure) {
                                amountError = "Enter valid amounts for all split parts"
                                return@Button
                            }
                            parsedParts += SplitPartInput(
                                categoryId = row.category.id,
                                categoryName = row.category.name,
                                amount = res.getOrThrow(),
                                description = row.description.ifBlank { description.ifBlank { row.category.name } }
                            )
                        }
                        onSaveSplit(txType, resolvedWalletId, selectedPayment, description, notes, tagsCsv, selectedDateMillis, attachmentPath, parsedParts)
                        return@Button
                    }

                    val validated = CurrencyFormatter.validateMonetaryInput(amountText)
                    if (validated.isFailure) {
                        amountError = validated.exceptionOrNull()?.message
                        return@Button
                    }
                    val amt = validated.getOrThrow()
                    val cat = selectedCategory ?: availableCategories.firstOrNull() ?: return@Button
                    val desc = description.ifBlank { cat.name }
                    val executeSave = {
                        onSave(
                            existingTransaction?.id ?: 0L, amt, txType, cat, resolvedWalletId, selectedPayment,
                            desc, notes, selectedDateMillis, subcategoryName, tagsCsv, attachmentPath, isFavorite, saveAsTemplate
                        )
                    }
                    if (existingTransaction == null) {
                        val dupes = onCheckDuplicates(amt, txType, desc, selectedDateMillis, null)
                        if (dupes.isNotEmpty()) {
                            duplicateMatches = dupes
                            pendingConfirmedSave = executeSave
                            return@Button
                        }
                    }
                    executeSave()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_transaction_button")
            ) {
                Text(
                    text = if (isSubmitting) "Saving..." else if (isSplitAcrossCategories) "Save Split Categories" else if (existingTransaction == null) "Save ${txType.label}" else "Update Transaction",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun copyAttachmentToPrivateStorage(context: Context, uri: Uri): String? {
    return runCatching {
        val dir = File(context.filesDir, "attachments").apply { mkdirs() }
        val dest = File(dir, "att_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { out -> input.copyTo(out) }
        } ?: return null
        dest.absolutePath
    }.getOrNull()
}
