package com.example.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.TransactionEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.TransactionType
import com.example.domain.CurrencyFormatter
import com.example.domain.GeneratedReportPreview
import com.example.ui.components.AddEditTransactionSheet
import com.example.ui.components.BuiltInCalculatorSheet
import com.example.ui.components.QuickTemplatesSheet
import com.example.ui.components.VoiceEntrySheet
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.BooksCategoriesScreen
import com.example.ui.screens.BudgetsScreen
import com.example.ui.screens.ChallengesScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DebtLoanScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.NetWorthScreen
import com.example.ui.screens.ReceiptScannerScreen
import com.example.ui.screens.RecurringScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SavingsGoalsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpendingCalendarScreen
import com.example.ui.screens.SplitExpensesScreen
import com.example.ui.screens.SubscriptionsScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.WalletsScreen
import com.example.ui.viewmodel.PennyTrackViewModel

object PennyTrackRoutes {
    const val HOME = "home"
    const val TRANSACTIONS = "transactions"
    const val BUDGETS = "budgets"
    const val ANALYTICS = "analytics"
    const val SETTINGS = "settings"
    const val WALLETS = "wallets"
    const val GOALS = "goals"
    const val RECURRING = "recurring"
    const val CALENDAR = "calendar"
    const val SCANNER = "scanner"
    const val SPLIT_EXPENSES = "split_expenses"
    const val CHALLENGES = "challenges"
    const val SUBSCRIPTIONS = "subscriptions"
    const val DEBTS_LOANS = "debts_loans"
    const val NET_WORTH = "net_worth"
    const val REPORTS = "reports"
    const val BOOKS_CATEGORIES = "books_categories"
}

private data class BottomNavTab(val route: String, val label: String, val selectedIcon: ImageVector, val unselectedIcon: ImageVector)

private val primaryTabs = listOf(
    BottomNavTab(PennyTrackRoutes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    BottomNavTab(PennyTrackRoutes.TRANSACTIONS, "Transactions", Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong),
    BottomNavTab(PennyTrackRoutes.BUDGETS, "Budgets", Icons.Filled.PieChart, Icons.Outlined.PieChart),
    BottomNavTab(PennyTrackRoutes.ANALYTICS, "Analytics", Icons.Filled.BarChart, Icons.Outlined.BarChart),
    BottomNavTab(PennyTrackRoutes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
fun PennyTrackApp(
    viewModel: PennyTrackViewModel,
    onSuppressNextAutoLock: () -> Unit = {},
    onRequestBiometricUnlock: (allowDeviceCredentialFallback: Boolean) -> Unit,
    onVerifyBiometricToggle: (enabling: Boolean, onVerified: () -> Unit) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingRestoreJson by viewModel.pendingRestoreJson.collectAsStateWithLifecycle()
    val pendingEncryptedRestore by viewModel.pendingEncryptedRestore.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { viewModel.events.collect { msg -> snackbarHostState.showSnackbar(msg) } }

    if (state.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    if (!state.isUnlocked && state.preferences.isAppLockEnabled) {
        LockScreen(
            isPinEnabled = state.preferences.isPinEnabled,
            biometricEnabled = state.preferences.biometricEnabled,
            failedPinAttempts = state.preferences.failedPinAttempts,
            pinLockoutUntilMillis = state.preferences.pinLockoutUntilMillis,
            onVerifyPin = { viewModel.verifyPinAndUnlock(it) },
            onRequestBiometric = { onRequestBiometricUnlock(!state.preferences.isPinEnabled) }
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: PennyTrackRoutes.HOME
    val isPrimaryDestination = primaryTabs.any { it.route == currentRoute }

    var showTxSheet by remember { mutableStateOf(false) }
    var sheetInitialType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var sheetInitialAmountPrefill by remember { mutableStateOf<Double?>(null) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }

    var showVoiceSheet by remember { mutableStateOf(false) }
    var showCalculatorSheet by remember { mutableStateOf(false) }
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var pendingExportPassphrase by remember { mutableStateOf<String?>(null) }
    var pendingCsvPreview by remember { mutableStateOf<GeneratedReportPreview?>(null) }
    var pendingPdfPreview by remember { mutableStateOf<GeneratedReportPreview?>(null) }

    val exportJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { viewModel.exportBackupToUri(context, it) }
    }
    val exportEncryptedLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val pass = pendingExportPassphrase
        pendingExportPassphrase = null
        if (uri != null && !pass.isNullOrBlank()) viewModel.exportBackupToUri(context, uri, pass)
    }
    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.stageBackupRestoreFromUri(context, it) }
    }
    val exportCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val prev = pendingCsvPreview
        pendingCsvPreview = null
        uri?.let { viewModel.exportCsvToUri(context, it, prev) }
    }
    val exportPdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val prev = pendingPdfPreview
        pendingPdfPreview = null
        uri?.let { viewModel.exportPdfToUri(context, it, prev) }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (pendingEncryptedRestore != null) {
        var pass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { viewModel.dismissEncryptedRestore() },
            title = { Text("Unlock Encrypted Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter the passphrase used when exporting this .ptbak backup.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it },
                        label = { Text("Passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = { Button(onClick = { viewModel.decryptStagedBackup(pass) }) { Text("Decrypt") } },
            dismissButton = { TextButton(onClick = { viewModel.dismissEncryptedRestore() }) { Text("Cancel") } }
        )
    }

    if (pendingRestoreJson != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissPendingRestore() },
            title = { Text("Confirm Backup Restore") },
            text = { Text("Restoring this backup replaces local books, wallets, categories, transactions, budgets, goals, and trackers. Continue?") },
            confirmButton = { Button(onClick = { viewModel.confirmRestoreBackup() }) { Text("Overwrite & Restore") } },
            dismissButton = { TextButton(onClick = { viewModel.dismissPendingRestore() }) { Text("Cancel") } }
        )
    }

    if (showTxSheet) {
        AddEditTransactionSheet(
            existingTransaction = editingTx,
            initialType = sheetInitialType,
            initialAmountPrefill = sheetInitialAmountPrefill,
            categories = state.categories,
            subcategories = state.subcategories,
            wallets = state.wallets,
            currency = state.preferences.currency,
            isSubmitting = state.isSubmitting,
            onSuggestCategory = { desc, type -> viewModel.suggestCategoryFor(desc, type) },
            onCheckDuplicates = { amt, type, desc, ts, exId -> viewModel.checkDuplicates(amt, type, desc, ts, exId) },
            onDismiss = { showTxSheet = false; editingTx = null; sheetInitialAmountPrefill = null },
            onDelete = { tx -> viewModel.deleteTransaction(tx) },
            onSaveSplit = { type, walId, pay, desc, notes, tags, ts, att, parts ->
                viewModel.advanced.saveSplitCategoryTransaction(type, walId, pay, desc, notes, tags, ts, att, parts) {
                    showTxSheet = false; editingTx = null; sheetInitialAmountPrefill = null
                }
            },
            onSave = { id, amt, type, cat, walId, pay, desc, notes, ts, subcat, tags, att, fav, saveTmpl ->
                viewModel.saveTransaction(
                    context = context, existingId = id, amount = amt, type = type, category = cat,
                    walletId = walId, paymentMethod = pay, description = desc, notes = notes, timestamp = ts,
                    subcategoryName = subcat, tagsCsv = tags, attachmentPath = att, isFavorite = fav,
                    saveAsTemplate = saveTmpl,
                    onComplete = { showTxSheet = false; editingTx = null; sheetInitialAmountPrefill = null }
                )
            }
        )
    }

    if (showVoiceSheet) {
        VoiceEntrySheet(
            categories = state.categories,
            wallets = state.wallets,
            pastTransactions = state.transactions,
            currency = state.preferences.currency,
            onDismiss = { showVoiceSheet = false },
            onConfirmSave = { amt, type, cat, walId, desc ->
                viewModel.saveTransaction(
                    context = context, amount = amt, type = type, category = cat, walletId = walId,
                    paymentMethod = PaymentMethod.CASH, description = desc, notes = "Voice entry", timestamp = System.currentTimeMillis(),
                    onComplete = { showVoiceSheet = false }
                )
            }
        )
    }

    if (showCalculatorSheet) {
        BuiltInCalculatorSheet(
            currency = state.preferences.currency,
            onDismiss = { showCalculatorSheet = false },
            onUseAmount = { amt, type ->
                showCalculatorSheet = false
                editingTx = null
                sheetInitialType = type
                sheetInitialAmountPrefill = amt
                showTxSheet = true
            }
        )
    }

    if (showTemplatesSheet) {
        QuickTemplatesSheet(
            templates = state.templates,
            currency = state.preferences.currency,
            onDismiss = { showTemplatesSheet = false },
            onUseTemplate = { viewModel.advanced.postFromTemplate(it) },
            onDeleteTemplate = { viewModel.advanced.deleteTemplate(it) }
        )
    }

    val dateStamp = CurrencyFormatter.formatDate(System.currentTimeMillis(), "yyyyMMdd")

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp
        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail && isPrimaryDestination) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                    primaryTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(tab.route) },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1) },
                            modifier = Modifier.testTag("nav_${tab.route}")
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavRail && isPrimaryDestination) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            primaryTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                                    label = { Text(tab.label, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = PennyTrackRoutes.HOME,
                    modifier = Modifier.fillMaxSize().padding(innerPadding)
                ) {
                    composable(PennyTrackRoutes.HOME) {
                        DashboardScreen(
                            state = state,
                            onToggleHideBalance = { viewModel.toggleHideBalance() },
                            onQuickAddExpense = { editingTx = null; sheetInitialAmountPrefill = null; sheetInitialType = TransactionType.EXPENSE; showTxSheet = true },
                            onQuickAddIncome = { editingTx = null; sheetInitialAmountPrefill = null; sheetInitialType = TransactionType.INCOME; showTxSheet = true },
                            onTransactionClick = { tx -> editingTx = tx; sheetInitialAmountPrefill = null; sheetInitialType = tx.type; showTxSheet = true },
                            onSeeAllTransactions = { navigateToTab(PennyTrackRoutes.TRANSACTIONS) },
                            onOpenWallets = { navController.navigate(PennyTrackRoutes.WALLETS) },
                            onOpenGoals = { navController.navigate(PennyTrackRoutes.GOALS) },
                            onOpenRecurring = { navController.navigate(PennyTrackRoutes.RECURRING) },
                            onOpenBudgets = { navigateToTab(PennyTrackRoutes.BUDGETS) },
                            onOpenAnalytics = { navigateToTab(PennyTrackRoutes.ANALYTICS) },
                            onOpenCalendar = { navController.navigate(PennyTrackRoutes.CALENDAR) },
                            onOpenScanner = { onSuppressNextAutoLock(); navController.navigate(PennyTrackRoutes.SCANNER) },
                            onOpenVoiceEntry = { onSuppressNextAutoLock(); showVoiceSheet = true },
                            onOpenCalculator = { showCalculatorSheet = true },
                            onOpenTemplates = { showTemplatesSheet = true },
                            onOpenSplits = { navController.navigate(PennyTrackRoutes.SPLIT_EXPENSES) },
                            onOpenChallenges = { navController.navigate(PennyTrackRoutes.CHALLENGES) },
                            onOpenSubscriptions = { navController.navigate(PennyTrackRoutes.SUBSCRIPTIONS) },
                            onOpenDebtsLoans = { navController.navigate(PennyTrackRoutes.DEBTS_LOANS) },
                            onOpenNetWorth = { navController.navigate(PennyTrackRoutes.NET_WORTH) },
                            onOpenReports = { navController.navigate(PennyTrackRoutes.REPORTS) },
                            onOpenBooksCategories = { navController.navigate(PennyTrackRoutes.BOOKS_CATEGORIES) },
                            onSwitchBook = { viewModel.advanced.switchBook(it) },
                            onSaveDashboardWidgets = { ord, vis -> viewModel.saveDashboardWidgets(ord, vis) },
                            onEnableDemoMode = { viewModel.enableDemoMode() },
                            onExitDemoMode = { viewModel.resetAllData() }
                        )
                    }

                    composable(PennyTrackRoutes.TRANSACTIONS) {
                        TransactionsScreen(
                            state = state,
                            onFilterChange = { viewModel.updateFilter(it) },
                            onClearFilters = { viewModel.clearFilters() },
                            onAddClick = { editingTx = null; sheetInitialAmountPrefill = null; sheetInitialType = TransactionType.EXPENSE; showTxSheet = true },
                            onTransactionClick = { tx -> editingTx = tx; sheetInitialAmountPrefill = null; sheetInitialType = tx.type; showTxSheet = true }
                        )
                    }

                    composable(PennyTrackRoutes.BUDGETS) {
                        BudgetsScreen(
                            state = state,
                            onSaveBudget = { id, catId, catName, limit, threshold, rollover -> viewModel.saveBudget(id, catId, catName, limit, threshold, rollover) },
                            onDeleteBudget = { viewModel.deleteBudget(it) },
                            onOpenGoals = { navController.navigate(PennyTrackRoutes.GOALS) },
                            onOpenRecurring = { navController.navigate(PennyTrackRoutes.RECURRING) }
                        )
                    }

                    composable(PennyTrackRoutes.ANALYTICS) {
                        AnalyticsScreen(
                            state = state,
                            onSelectPeriod = { viewModel.selectReportPeriod(it) },
                            onExportCsv = { onSuppressNextAutoLock(); pendingCsvPreview = null; exportCsvLauncher.launch("PennyTrack_Report_$dateStamp.csv") },
                            onExportPdf = { onSuppressNextAutoLock(); pendingPdfPreview = null; exportPdfLauncher.launch("PennyTrack_Report_$dateStamp.pdf") },
                            onOpenReports = { navController.navigate(PennyTrackRoutes.REPORTS) },
                            onOpenNetWorth = { navController.navigate(PennyTrackRoutes.NET_WORTH) }
                        )
                    }

                    composable(PennyTrackRoutes.SETTINGS) {
                        SettingsScreen(
                            state = state,
                            onSuppressNextAutoLock = onSuppressNextAutoLock,
                            onSelectCurrency = { viewModel.setCurrency(it) },
                            onSelectTheme = { viewModel.setThemeMode(it) },
                            onSelectAccentPalette = { viewModel.setAccentPalette(it) },
                            onSelectLanguage = { viewModel.setLanguage(it) },
                            onToggleHideBalance = { viewModel.toggleHideBalance() },
                            onToggleHideInSwitcher = { viewModel.setHideInAppSwitcher(it) },
                            onToggleBudgetAlerts = { viewModel.setBudgetAlertsEnabled(it) },
                            onToggleUnusualAlerts = { viewModel.setUnusualSpendingAlertsEnabled(it) },
                            onToggleRecurringReminders = { viewModel.setRecurringRemindersEnabled(it) },
                            onToggleSubscriptionReminders = { viewModel.setSubscriptionRemindersEnabled(it) },
                            onToggleEmiReminders = { viewModel.setEmiRemindersEnabled(it) },
                            onToggleGoalReminders = { viewModel.setSavingsGoalRemindersEnabled(it) },
                            onToggleDailySummary = { viewModel.setDailySummaryEnabled(it) },
                            onSetPin = { viewModel.setPin(it) },
                            onRemovePin = { viewModel.removePin() },
                            onToggleBiometric = { enabling -> onVerifyBiometricToggle(enabling) { viewModel.setBiometricEnabled(enabling) } },
                            onLockAppNow = { viewModel.lockAppIfEnabled() },
                            onExportJsonBackup = { onSuppressNextAutoLock(); exportJsonLauncher.launch("PennyTrack_Backup_$dateStamp.json") },
                            onExportEncryptedBackup = { pass ->
                                onSuppressNextAutoLock()
                                pendingExportPassphrase = pass
                                exportEncryptedLauncher.launch("PennyTrack_Backup_$dateStamp.ptbak")
                            },
                            onImportJsonBackup = { onSuppressNextAutoLock(); importBackupLauncher.launch(arrayOf("*/*")) },
                            onExportCsv = { onSuppressNextAutoLock(); pendingCsvPreview = null; exportCsvLauncher.launch("PennyTrack_Report_$dateStamp.csv") },
                            onExportPdf = { onSuppressNextAutoLock(); pendingPdfPreview = null; exportPdfLauncher.launch("PennyTrack_Report_$dateStamp.pdf") },
                            onEnableDemoMode = { viewModel.enableDemoMode() },
                            onResetAllData = { viewModel.resetAllData() },
                            onOpenWallets = { navController.navigate(PennyTrackRoutes.WALLETS) },
                            onOpenGoals = { navController.navigate(PennyTrackRoutes.GOALS) },
                            onOpenRecurring = { navController.navigate(PennyTrackRoutes.RECURRING) },
                            onOpenBooksCategories = { navController.navigate(PennyTrackRoutes.BOOKS_CATEGORIES) }
                        )
                    }

                    composable(PennyTrackRoutes.WALLETS) {
                        WalletsScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onSaveWallet = { id, name, type, balance, colorHex -> viewModel.saveWallet(id, name, type, balance, colorHex) },
                            onDeleteWallet = { viewModel.deleteWallet(it) },
                            onTransactionClick = { tx -> editingTx = tx; sheetInitialAmountPrefill = null; sheetInitialType = tx.type; showTxSheet = true }
                        )
                    }

                    composable(PennyTrackRoutes.GOALS) {
                        SavingsGoalsScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onSaveGoal = { id, name, target, current, date, color -> viewModel.saveSavingsGoal(id, name, target, current, date, color) },
                            onContribute = { goalId, amount, walletId -> viewModel.contributeToGoal(goalId, amount, walletId) },
                            onDeleteGoal = { viewModel.deleteSavingsGoal(it) }
                        )
                    }

                    composable(PennyTrackRoutes.RECURRING) {
                        RecurringScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onSaveRecurring = { id, title, amt, type, cat, walId, pay, freq, due, notes -> viewModel.saveRecurring(id, title, amt, type, cat, walId, pay, freq, due, notes) },
                            onToggleActive = { viewModel.toggleRecurringActive(it) },
                            onExecuteNow = { viewModel.executeRecurringNow(it) },
                            onDeleteRecurring = { viewModel.deleteRecurring(it) }
                        )
                    }

                    composable(PennyTrackRoutes.CALENDAR) {
                        SpendingCalendarScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onTransactionClick = { tx -> editingTx = tx; sheetInitialAmountPrefill = null; sheetInitialType = tx.type; showTxSheet = true }
                        )
                    }

                    composable(PennyTrackRoutes.SCANNER) {
                        ReceiptScannerScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onConfirmSaveReceipt = { amt, cat, walId, pay, merchant, dateMs, notes, attPath ->
                                viewModel.saveTransaction(
                                    context = context, amount = amt, type = TransactionType.EXPENSE, category = cat,
                                    walletId = walId, paymentMethod = pay, description = merchant, notes = notes,
                                    timestamp = dateMs, attachmentPath = attPath,
                                    onComplete = { navController.popBackStack() }
                                )
                            }
                        )
                    }

                    composable(PennyTrackRoutes.SPLIT_EXPENSES) {
                        SplitExpensesScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onCreateSplit = { t, amt, paidBy, cat, eq, notes, parts -> viewModel.advanced.createSplitExpense(t, amt, paidBy, cat, eq, notes, parts) },
                            onSettleParticipant = { viewModel.advanced.settleParticipant(it) },
                            onDeleteSplit = { viewModel.advanced.deleteSplitExpense(it) }
                        )
                    }

                    composable(PennyTrackRoutes.CHALLENGES) {
                        ChallengesScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onCreateSavingsChallenge = { t, dur, amt, steps, days -> viewModel.advanced.createSavingsChallenge(t, dur, amt, steps, days) },
                            onDepositSavingsStep = { viewModel.advanced.depositSavingsChallengeStep(it) },
                            onDeleteSavingsChallenge = { viewModel.advanced.deleteSavingsChallenge(it) },
                            onCreateSpendingChallenge = { t, type, amt, days -> viewModel.advanced.createSpendingChallenge(t, type, amt, days) },
                            onCompleteSpendingChallenge = { viewModel.advanced.completeSpendingChallenge(it) },
                            onDeleteSpendingChallenge = { viewModel.advanced.deleteSpendingChallenge(it) }
                        )
                    }

                    composable(PennyTrackRoutes.SUBSCRIPTIONS) {
                        SubscriptionsScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onSaveSubscription = { id, name, amt, cycle, ren, wal, pay, cat, remDays, notes ->
                                viewModel.advanced.saveSubscription(id, name, amt, cycle, ren, wal, pay, cat, remDays, notes)
                            },
                            onRenewNow = { viewModel.advanced.renewSubscriptionNow(it) },
                            onToggleStatus = { viewModel.advanced.toggleSubscriptionStatus(it) },
                            onDelete = { viewModel.advanced.deleteSubscription(it) }
                        )
                    }

                    composable(PennyTrackRoutes.DEBTS_LOANS) {
                        DebtLoanScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onSaveDebt = { p, d, amt, due, notes -> viewModel.advanced.saveDebt(p, d, amt, due, notes) },
                            onRecordDebtPayment = { id, amt, note -> viewModel.advanced.recordDebtPayment(id, amt, note) },
                            onDeleteDebt = { viewModel.advanced.deleteDebt(it) },
                            onSaveLoan = { n, l, p, r, m, ce, nd, w, notes -> viewModel.advanced.saveLoan(n, l, p, r, m, ce, nd, w, notes) },
                            onPayLoanInstallment = { viewModel.advanced.payLoanInstallment(it) },
                            onDeleteLoan = { viewModel.advanced.deleteLoan(it) }
                        )
                    }

                    composable(PennyTrackRoutes.NET_WORTH) {
                        NetWorthScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onSyncFromAccounts = { viewModel.advanced.syncNetWorthFromAccounts() },
                            onSaveItem = { n, c, a, notes -> viewModel.advanced.saveNetWorthItem(0L, n, c, a, notes) },
                            onDeleteItem = { viewModel.advanced.deleteNetWorthItem(it) }
                        )
                    }

                    composable(PennyTrackRoutes.REPORTS) {
                        ReportsScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onExportCsvPreview = { prev ->
                                onSuppressNextAutoLock()
                                pendingCsvPreview = prev
                                exportCsvLauncher.launch("PennyTrack_${prev.type.name.lowercase()}_$dateStamp.csv")
                            },
                            onExportPdfPreview = { prev ->
                                onSuppressNextAutoLock()
                                pendingPdfPreview = prev
                                exportPdfLauncher.launch("PennyTrack_${prev.type.name.lowercase()}_$dateStamp.pdf")
                            }
                        )
                    }

                    composable(PennyTrackRoutes.BOOKS_CATEGORIES) {
                        BooksCategoriesScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onSwitchBook = { viewModel.advanced.switchBook(it) },
                            onCreateBook = { n, t, c -> viewModel.advanced.createBook(n, t, c) },
                            onDeleteBook = { viewModel.advanced.deleteBook(it) },
                            onCreateCategory = { n, t, c -> viewModel.advanced.saveCategory(0L, n, t, "category", c) },
                            onDeleteCategory = { viewModel.advanced.deleteCategory(it) },
                            onAddSubcategory = { cid, n -> viewModel.advanced.addSubcategory(cid, n) },
                            onDeleteSubcategory = { viewModel.advanced.deleteSubcategory(it) }
                        )
                    }
                }
            }
        }
    }
}
