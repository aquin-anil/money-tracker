package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.data.local.CategoryEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.TransactionType
import com.example.domain.CurrencyFormatter
import com.example.domain.ReceiptParser
import com.example.domain.SmartInsightsEngine
import com.example.ui.components.FintechCard
import com.example.ui.theme.PennyTrackThemeTokens
import com.example.ui.viewmodel.PennyTrackUiState
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReceiptScannerScreen(
    state: PennyTrackUiState,
    onBack: () -> Unit,
    onConfirmSaveReceipt: (
        amount: Double,
        category: CategoryEntity,
        walletId: Long,
        paymentMethod: PaymentMethod,
        merchant: String,
        dateMillis: Long,
        notes: String,
        attachmentPath: String?
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val tokens = PennyTrackThemeTokens.colors
    val currency = state.preferences.currency

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraEnabled by remember { mutableStateOf(hasCameraPermission) }
    var isProcessingOcr by remember { mutableStateOf(false) }
    var ocrError by remember { mutableStateOf<String?>(null) }

    var savedImagePath by remember { mutableStateOf<String?>(null) }
    var rawOcrText by remember { mutableStateOf("") }
    var hasScannedResult by remember { mutableStateOf(false) }

    var merchantText by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var amountError by remember { mutableStateOf<String?>(null) }
    var extractedDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val expenseCategories = remember(state.categories) {
        state.categories.filter { it.type == TransactionType.EXPENSE || it.name.equals("Other", true) }
    }
    var selectedCategory by remember(expenseCategories) {
        mutableStateOf(expenseCategories.firstOrNull())
    }
    var selectedWalletId by remember(state.wallets) {
        mutableLongStateOf(state.wallets.firstOrNull()?.id ?: 1L)
    }
    var selectedPayment by remember { mutableStateOf(PaymentMethod.UPI) }

    val imageCapture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }

    fun runOnDeviceOcr(file: File) {
        isProcessingOcr = true
        ocrError = null
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val inputImage = runCatching { InputImage.fromFilePath(context, Uri.fromFile(file)) }.getOrElse {
            isProcessingOcr = false
            ocrError = "Could not load receipt image."
            return
        }
        recognizer.process(inputImage)
            .addOnSuccessListener { visionText ->
                val text = visionText.text.orEmpty()
                rawOcrText = text
                val parsed = ReceiptParser.parseOcrText(text)
                merchantText = parsed.merchantName
                parsed.amount?.let { amountText = CurrencyFormatter.formatEditableAmount(it) }
                parsed.dateMillis?.let { extractedDateMillis = it }
                SmartInsightsEngine.suggestCategory(
                    description = parsed.merchantName,
                    type = TransactionType.EXPENSE,
                    categories = state.categories,
                    pastTransactions = state.transactions
                )?.let { suggested -> selectedCategory = suggested }
                hasScannedResult = true
                isProcessingOcr = false
                recognizer.close()
            }
            .addOnFailureListener { err ->
                isProcessingOcr = false
                ocrError = "On-device OCR could not read text: ${err.message}. You can enter fields manually below."
                hasScannedResult = true
                recognizer.close()
            }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        cameraEnabled = granted
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingOcr = true
                val copied = withContext(Dispatchers.IO) { copyUriToPrivateReceiptFile(context, uri) }
                if (copied != null) {
                    savedImagePath = copied.absolutePath
                    runOnDeviceOcr(copied)
                } else {
                    isProcessingOcr = false
                    ocrError = "Unable to open selected receipt photo."
                }
            }
        }
    }

    Scaffold(
        modifier = modifier.testTag("receipt_scanner_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Offline Receipt Scanner", fontWeight = FontWeight.Bold) },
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null, tint = tokens.accentCyan)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("100% On-Device OCR", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "Receipts are processed locally on your device using ML Kit and saved only in private app storage. Nothing is uploaded.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Camera Preview or Pick Photo
            item {
                FintechCard {
                    if (cameraEnabled && hasCameraPermission && savedImagePath == null) {
                        val previewView = remember { PreviewView(context) }
                        DisposableEffect(previewView) {
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                            val executor = ContextCompat.getMainExecutor(context)
                            cameraProviderFuture.addListener({
                                runCatching {
                                    val provider = cameraProviderFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    provider.unbindAll()
                                    provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        imageCapture
                                    )
                                }
                            }, executor)
                            onDispose {
                                runCatching { cameraProviderFuture.get().unbindAll() }
                            }
                        }
                        AndroidView(
                            factory = { previewView },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    } else if (savedImagePath != null) {
                        AsyncImage(
                            model = File(savedImagePath!!),
                            contentDescription = "Scanned receipt",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(8.dp))
                                Text("Allow camera or pick a receipt image", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            enabled = !isProcessingOcr,
                            onClick = {
                                if (!hasCameraPermission) {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                } else if (savedImagePath != null) {
                                    savedImagePath = null
                                    cameraEnabled = true
                                } else {
                                    val dir = File(context.filesDir, "receipts").apply { mkdirs() }
                                    val dest = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
                                    val output = ImageCapture.OutputFileOptions.Builder(dest).build()
                                    isProcessingOcr = true
                                    imageCapture.takePicture(
                                        output,
                                        ContextCompat.getMainExecutor(context),
                                        object : ImageCapture.OnImageSavedCallback {
                                            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                                savedImagePath = dest.absolutePath
                                                runOnDeviceOcr(dest)
                                            }
                                            override fun onError(exception: ImageCaptureException) {
                                                isProcessingOcr = false
                                                ocrError = "Capture failed: ${exception.message}"
                                            }
                                        }
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("capture_receipt_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                when {
                                    !hasCameraPermission -> "Enable Camera"
                                    savedImagePath != null -> "Retake"
                                    else -> "Scan Receipt"
                                }
                            )
                        }

                        OutlinedButton(
                            enabled = !isProcessingOcr,
                            onClick = {
                                photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("pick_receipt_photo_button")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("From Gallery")
                        }
                    }

                    if (isProcessingOcr) {
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Extracting merchant, date & total on-device...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    ocrError?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            // Review & Confirm Form
            if (hasScannedResult || savedImagePath != null) {
                item {
                    FintechCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = tokens.income)
                            Spacer(Modifier.width(8.dp))
                            Text("Review Extracted Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(10.dp))

                        OutlinedTextField(
                            value = merchantText,
                            onValueChange = { merchantText = it },
                            label = { Text("Merchant / Description") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("receipt_merchant_input")
                        )
                        Spacer(Modifier.height(10.dp))

                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it; amountError = null },
                            label = { Text("Total Amount (${currency.symbol})") },
                            isError = amountError != null,
                            supportingText = amountError?.let { { Text(it) } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("receipt_amount_input")
                        )
                        Spacer(Modifier.height(10.dp))

                        Text("Date detected: ${CurrencyFormatter.formatDate(extractedDateMillis)}", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(10.dp))

                        Text("Category", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            expenseCategories.forEach { cat ->
                                FilterChip(
                                    selected = selectedCategory?.id == cat.id,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(cat.name) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))

                        Text("Wallet", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.wallets.forEach { w ->
                                FilterChip(
                                    selected = selectedWalletId == w.id,
                                    onClick = { selectedWalletId = w.id },
                                    label = { Text(w.name) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))

                        Text("Payment Method", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PaymentMethod.entries.forEach { pm ->
                                FilterChip(
                                    selected = selectedPayment == pm,
                                    onClick = { selectedPayment = pm },
                                    label = { Text(pm.label) }
                                )
                            }
                        }

                        if (rawOcrText.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Extracted Text Preview: ${rawOcrText.lines().take(3).joinToString(" | ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                val validated = CurrencyFormatter.validateMonetaryInput(amountText)
                                if (validated.isFailure) {
                                    amountError = validated.exceptionOrNull()?.message
                                    return@Button
                                }
                                val cat = selectedCategory ?: expenseCategories.firstOrNull() ?: return@Button
                                onConfirmSaveReceipt(
                                    validated.getOrThrow(),
                                    cat,
                                    selectedWalletId,
                                    selectedPayment,
                                    merchantText.ifBlank { "Scanned Receipt" },
                                    extractedDateMillis,
                                    "Scanned offline receipt",
                                    savedImagePath
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("receipt_confirm_save_button")
                        ) {
                            Text("Confirm & Save Expense", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

private fun copyUriToPrivateReceiptFile(context: Context, uri: Uri): File? {
    return runCatching {
        val dir = File(context.filesDir, "receipts").apply { mkdirs() }
        val dest = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { out -> input.copyTo(out) }
        } ?: return null
        dest
    }.getOrNull()
}
