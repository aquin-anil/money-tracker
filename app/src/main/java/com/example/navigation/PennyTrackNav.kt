package com.example.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.TransactionEntity
import com.example.data.model.TransactionType
import com.example.domain.CurrencyFormatter
import com.example.ui.components.AddEditTransactionSheet
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.BudgetsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.RecurringScreen
import com.example.ui.screens.SavingsGoalsScreen
import com.example.ui.screens.SettingsScreen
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
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val primaryTabs = listOf(
    BottomNavTab(PennyTrackRoutes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    BottomNavTab(PennyTrackRoutes.TRANSACTIONS, "Transactions", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
    BottomNavTab(PennyTrackRoutes.BUDGETS, "Budgets", Icons.Filled.PieChart, Icons.Outlined.PieChart),
    BottomNavTab(PennyTrackRoutes.ANALYTICS, "Analytics", Icons.Filled.BarChart, Icons.Outlined.BarChart),
    BottomNavTab(PennyTrackRoutes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
fun PennyTrackApp(
    viewModel: PennyTrackViewModel,
    onRequestBiometricUnlock: (allowDeviceCredentialFallback: Boolean) -> Unit,
    onVerifyBiometricToggle: (enabling: Boolean, onVerified: () -> Unit) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingRestoreJson by viewModel.pendingRestoreJson.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (state.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (!state.isUnlocked && state.preferences.isAppLockEnabled) {
        LockScreen(
            isPinEnabled = state.preferences.isPinEnabled,
            biometricEnabled = state.preferences.biometricEnabled,
            onVerifyPin = { pin -> viewModel.verifyPinAndUnlock(pin) },
            onRequestBiometric = {
                onRequestBiometricUnlock(!state.preferences.isPinEnabled)
            }
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: PennyTrackRoutes.HOME
    val isPrimaryDestination = primaryTabs.any { it.route == currentRoute }

    // Transaction Bottom Sheet state
    var showTxSheet by remember { mutableStateOf(false) }
    var sheetInitialType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }

    // Storage Access Framework (SAF) zero-permission launchers for Backup / Restore / CSV / PDF
    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { viewModel.exportBackupToUri(context, it) } }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.stageBackupRestoreFromUri(context, it) } }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let { viewModel.exportCsvToUri(context, it) } }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { viewModel.exportPdfToUri(context, it) } }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Confirm before overwriting existing data during JSON backup restore
    if (pendingRestoreJson != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissPendingRestore() },
            title = { Text("Confirm Backup Restore") },
            text = {
                Text("Restoring this JSON backup will overwrite your existing local wallets, categories, transactions, budgets, goals, and recurring schedules. Continue?")
            },
            confirmButton = {
                Button(onClick = { viewModel.confirmRestoreBackup() }) {
                    Text("Overwrite & Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPendingRestore() }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showTxSheet) {
        AddEditTransactionSheet(
            existingTransaction = editingTx,
            initialType = sheetInitialType,
            categories = state.categories,
            wallets = state.wallets,
            currency = state.preferences.currency,
            isSubmitting = state.isSubmitting,
            onSuggestCategory = { desc, type -> viewModel.suggestCategoryFor(desc, type) },
            onDismiss = {
                showTxSheet = false
                editingTx = null
            },
            onDelete = { tx -> viewModel.deleteTransaction(tx) },
            onSave = { id, amt, type, cat, walId, pay, desc, notes, ts ->
                viewModel.saveTransaction(
                    context = context,
                    existingId = id,
                    amount = amt,
                    type = type,
                    category = cat,
                    walletId = walId,
                    paymentMethod = pay,
                    description = desc,
                    notes = notes,
                    timestamp = ts,
                    onComplete = {
                        showTxSheet = false
                        editingTx = null
                    }
                )
            }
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
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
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
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            primaryTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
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
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable(PennyTrackRoutes.HOME) {
                        DashboardScreen(
                            state = state,
                            onToggleHideBalance = { viewModel.toggleHideBalance() },
                            onQuickAddExpense = {
                                editingTx = null
                                sheetInitialType = TransactionType.EXPENSE
                                showTxSheet = true
                            },
                            onQuickAddIncome = {
                                editingTx = null
                                sheetInitialType = TransactionType.INCOME
                                showTxSheet = true
                            },
                            onTransactionClick = { tx ->
                                editingTx = tx
                                sheetInitialType = tx.type
                                showTxSheet = true
                            },
                            onSeeAllTransactions = { navigateToTab(PennyTrackRoutes.TRANSACTIONS) },
                            onOpenWallets = { navController.navigate(PennyTrackRoutes.WALLETS) },
                            onOpenGoals = { navController.navigate(PennyTrackRoutes.GOALS) },
                            onOpenRecurring = { navController.navigate(PennyTrackRoutes.RECURRING) },
                            onOpenBudgets = { navigateToTab(PennyTrackRoutes.BUDGETS) },
                            onOpenAnalytics = { navigateToTab(PennyTrackRoutes.ANALYTICS) },
                            onEnableDemoMode = { viewModel.enableDemoMode() },
                            onExitDemoMode = { viewModel.resetAllData() }
                        )
                    }

                    composable(PennyTrackRoutes.TRANSACTIONS) {
                        TransactionsScreen(
                            state = state,
                            onFilterChange = { viewModel.updateFilter(it) },
                            onClearFilters = { viewModel.clearFilters() },
                            onAddClick = {
                                editingTx = null
                                sheetInitialType = TransactionType.EXPENSE
                                showTxSheet = true
                            },
                            onTransactionClick = { tx ->
                                editingTx = tx
                                sheetInitialType = tx.type
                                showTxSheet = true
                            }
                        )
                    }

                    composable(PennyTrackRoutes.BUDGETS) {
                        BudgetsScreen(
                            state = state,
                            onSaveBudget = { id, catId, catName, limit, threshold ->
                                viewModel.saveBudget(id, catId, catName, limit, threshold)
                            },
                            onDeleteBudget = { viewModel.deleteBudget(it) },
                            onOpenGoals = { navController.navigate(PennyTrackRoutes.GOALS) },
                            onOpenRecurring = { navController.navigate(PennyTrackRoutes.RECURRING) }
                        )
                    }

                    composable(PennyTrackRoutes.ANALYTICS) {
                        AnalyticsScreen(
                            state = state,
                            onSelectPeriod = { viewModel.selectReportPeriod(it) },
                            onExportCsv = { exportCsvLauncher.launch("PennyTrack_Report_$dateStamp.csv") },
                            onExportPdf = { exportPdfLauncher.launch("PennyTrack_Report_$dateStamp.pdf") }
                        )
                    }

                    composable(PennyTrackRoutes.SETTINGS) {
                        SettingsScreen(
                            state = state,
                            onSelectCurrency = { viewModel.setCurrency(it) },
                            onSelectTheme = { viewModel.setThemeMode(it) },
                            onSelectLanguage = { viewModel.setLanguage(it) },
                            onToggleHideBalance = { viewModel.toggleHideBalance() },
                            onToggleHideInSwitcher = { viewModel.setHideInAppSwitcher(it) },
                            onToggleBudgetAlerts = { viewModel.setBudgetAlertsEnabled(it) },
                            onToggleUnusualAlerts = { viewModel.setUnusualSpendingAlertsEnabled(it) },
                            onToggleRecurringReminders = { viewModel.setRecurringRemindersEnabled(it) },
                            onSetPin = { viewModel.setPin(it) },
                            onRemovePin = { viewModel.removePin() },
                            onToggleBiometric = { enabling ->
                                onVerifyBiometricToggle(enabling) {
                                    viewModel.setBiometricEnabled(enabling)
                                }
                            },
                            onLockAppNow = { viewModel.lockAppIfEnabled() },
                            onExportJsonBackup = { exportJsonLauncher.launch("PennyTrack_Backup_$dateStamp.json") },
                            onImportJsonBackup = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            onExportCsv = { exportCsvLauncher.launch("PennyTrack_Report_$dateStamp.csv") },
                            onExportPdf = { exportPdfLauncher.launch("PennyTrack_Report_$dateStamp.pdf") },
                            onEnableDemoMode = { viewModel.enableDemoMode() },
                            onResetAllData = { viewModel.resetAllData() },
                            onOpenWallets = { navController.navigate(PennyTrackRoutes.WALLETS) },
                            onOpenGoals = { navController.navigate(PennyTrackRoutes.GOALS) },
                            onOpenRecurring = { navController.navigate(PennyTrackRoutes.RECURRING) }
                        )
                    }

                    composable(PennyTrackRoutes.WALLETS) {
                        WalletsScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onSaveWallet = { id, name, type, balance, colorHex ->
                                viewModel.saveWallet(id, name, type, balance, colorHex)
                            },
                            onDeleteWallet = { viewModel.deleteWallet(it) },
                            onTransactionClick = { tx ->
                                editingTx = tx
                                sheetInitialType = tx.type
                                showTxSheet = true
                            }
                        )
                    }

                    composable(PennyTrackRoutes.GOALS) {
                        SavingsGoalsScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onSaveGoal = { id, name, target, current, date, color ->
                                viewModel.saveSavingsGoal(id, name, target, current, date, color)
                            },
                            onContribute = { goalId, amount, walletId ->
                                viewModel.contributeToGoal(goalId, amount, walletId)
                            },
                            onDeleteGoal = { viewModel.deleteSavingsGoal(it) }
                        )
                    }

                    composable(PennyTrackRoutes.RECURRING) {
                        RecurringScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onSaveRecurring = { id, title, amt, type, cat, walId, pay, freq, due, notes ->
                                viewModel.saveRecurring(id, title, amt, type, cat, walId, pay, freq, due, notes)
                            },
                            onToggleActive = { viewModel.toggleRecurringActive(it) },
                            onExecuteNow = { viewModel.executeRecurringNow(it) },
                            onDeleteRecurring = { viewModel.deleteRecurring(it) }
                        )
                    }
                }
            }
        }
    }
}
