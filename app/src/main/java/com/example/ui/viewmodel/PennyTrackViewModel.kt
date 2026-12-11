package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.BudgetEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.RecurringTransactionEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPreferences
import com.example.data.local.WalletEntity
import com.example.data.model.AppLanguage
import com.example.data.model.CurrencyOption
import com.example.data.model.PaymentMethod
import com.example.data.model.RecurringFrequency
import com.example.data.model.ReportPeriod
import com.example.data.model.ThemeMode
import com.example.data.model.TransactionType
import com.example.data.model.WalletType
import com.example.data.repository.PennyTrackRepository
import com.example.domain.AnalyticsCalculator
import com.example.domain.AnalyticsReport
import com.example.domain.ChartPeriodPoint
import com.example.domain.CurrencyFormatter
import com.example.domain.ExportManager
import com.example.domain.SecurityHelper
import com.example.domain.SmartInsight
import com.example.domain.SmartInsightsEngine
import com.example.domain.SpendingPrediction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.roundToInt

data class BudgetStatusUi(
    val budget: BudgetEntity,
    val spent: Double,
    val remaining: Double,
    val progress: Float,
    val isApproaching: Boolean,
    val isOverspent: Boolean
)

data class TransactionFilterState(
    val query: String = "",
    val type: TransactionType? = null,
    val categoryId: Long? = null,
    val walletId: Long? = null,
    val startDateMillis: Long? = null,
    val endDateMillis: Long? = null
) {
    val hasActiveFilters: Boolean
        get() = query.isNotBlank() || type != null || categoryId != null || walletId != null ||
            startDateMillis != null || endDateMillis != null
}

data class PennyTrackUiState(
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val preferences: UserPreferences = UserPreferences(),
    val wallets: List<WalletEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val savingsGoals: List<SavingsGoalEntity> = emptyList(),
    val recurringTransactions: List<RecurringTransactionEntity> = emptyList(),
    val totalAvailableBalance: Double = 0.0,
    val currentMonthIncome: Double = 0.0,
    val currentMonthExpense: Double = 0.0,
    val overallMonthlyBudget: BudgetStatusUi? = null,
    val categoryBudgetStatuses: List<BudgetStatusUi> = emptyList(),
    val remainingMonthlyBudget: Double? = null,
    val last6MonthsSeries: List<ChartPeriodPoint> = emptyList(),
    val selectedReportPeriod: ReportPeriod = ReportPeriod.MONTHLY,
    val analyticsReport: AnalyticsReport = AnalyticsReport(
        period = ReportPeriod.MONTHLY,
        totalIncome = 0.0,
        totalExpense = 0.0,
        netSavings = 0.0,
        savingsPercentage = 0.0,
        averageDailyExpense = 0.0,
        previousPeriodExpense = 0.0,
        periodChangePercent = null,
        categoryBreakdown = emptyList(),
        trendSeries = emptyList(),
        filteredTransactions = emptyList()
    ),
    val smartInsights: List<SmartInsight> = emptyList(),
    val spendingPrediction: SpendingPrediction = SpendingPrediction(0.0, 0.0, 0.0, 1, 30, false),
    val filterState: TransactionFilterState = TransactionFilterState(),
    val filteredTransactions: List<TransactionEntity> = emptyList(),
    val isUnlocked: Boolean = true
)

class PennyTrackViewModel(
    private val repository: PennyTrackRepository,
    private val preferencesManager: PreferencesManager
) : ViewModel() {

    private val _selectedPeriod = MutableStateFlow(ReportPeriod.MONTHLY)
    private val _filterState = MutableStateFlow(TransactionFilterState())
    private val _isSubmitting = MutableStateFlow(false)
    private val _isInitialized = MutableStateFlow(false)
    private val _isUnlocked = MutableStateFlow(false)
    private var lastSubmitKey = ""
    private var lastSubmitTime = 0L

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _pendingRestoreJson = MutableStateFlow<String?>(null)
    val pendingRestoreJson: StateFlow<String?> = _pendingRestoreJson.asStateFlow()

    init {
        viewModelScope.launch {
            val initialPrefs = preferencesManager.preferencesFlow.first()
            _isUnlocked.value = !initialPrefs.isAppLockEnabled
            repository.ensureSeeded()
            val posted = repository.processDueRecurring()
            if (posted > 0) {
                _events.tryEmit("Posted $posted due recurring transaction${if (posted > 1) "s" else ""}")
            }
            _isInitialized.value = true
        }
    }

    private val coreDataFlow = combine(
        repository.wallets,
        repository.categories,
        repository.transactions,
        repository.budgets,
        repository.savingsGoals
    ) { wallets, categories, transactions, budgets, goals ->
        CoreData(wallets, categories, transactions, budgets, goals)
    }

    private val metaFlow = combine(
        repository.recurringTransactions,
        preferencesManager.preferencesFlow,
        _selectedPeriod,
        _filterState,
        _isSubmitting
    ) { recurring, prefs, period, filter, submitting ->
        MetaData(recurring, prefs, period, filter, submitting)
    }

    val uiState: StateFlow<PennyTrackUiState> = combine(
        coreDataFlow,
        metaFlow,
        _isInitialized,
        _isUnlocked
    ) { core, meta, initialized, unlocked ->
        val prefs = meta.preferences

        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val curMonth = cal.get(Calendar.MONTH) + 1
        val curYear = cal.get(Calendar.YEAR)

        val currentMonthTx = core.transactions.filter { tx ->
            val txCal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
            (txCal.get(Calendar.MONTH) + 1) == curMonth && txCal.get(Calendar.YEAR) == curYear
        }
        val monthIncome = CurrencyFormatter.roundAmount(
            currentMonthTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        )
        val monthExpense = CurrencyFormatter.roundAmount(
            currentMonthTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        )
        val totalBalance = CurrencyFormatter.roundAmount(core.wallets.sumOf { it.balance })

        val monthBudgets = core.budgets.filter { it.month == curMonth && it.year == curYear }
        val budgetStatuses = monthBudgets.map { budget ->
            val spent = if (budget.categoryId == null) {
                monthExpense
            } else {
                CurrencyFormatter.roundAmount(
                    currentMonthTx
                        .filter { it.type == TransactionType.EXPENSE && it.categoryId == budget.categoryId }
                        .sumOf { it.amount }
                )
            }
            val remaining = CurrencyFormatter.roundAmount(budget.limitAmount - spent)
            val progress = if (budget.limitAmount > 0.0) (spent / budget.limitAmount).toFloat() else 0f
            val pct = (progress * 100f).roundToInt()
            BudgetStatusUi(
                budget = budget,
                spent = spent,
                remaining = remaining,
                progress = progress,
                isApproaching = pct >= budget.alertThresholdPercent && spent <= budget.limitAmount,
                isOverspent = spent > budget.limitAmount
            )
        }

        val overallBudget = budgetStatuses.find { it.budget.categoryId == null }
        val categoryBudgets = budgetStatuses.filter { it.budget.categoryId != null }

        val remainingBudget = overallBudget?.remaining
            ?: if (categoryBudgets.isNotEmpty()) {
                CurrencyFormatter.roundAmount(
                    categoryBudgets.sumOf { it.budget.limitAmount } - categoryBudgets.sumOf { it.spent }
                )
            } else null

        val report = AnalyticsCalculator.calculateReport(
            transactions = core.transactions,
            categories = core.categories,
            period = meta.selectedPeriod,
            nowMillis = now
        )
        val last6Months = AnalyticsCalculator.buildLast6MonthsSeries(core.transactions, now)
        val insights = SmartInsightsEngine.generateInsights(
            transactions = core.transactions,
            budgets = core.budgets,
            recurring = meta.recurring,
            currency = prefs.currency,
            nowMillis = now
        )
        val prediction = SmartInsightsEngine.calculatePrediction(core.transactions, now)

        val filteredTx = applyFilters(core.transactions, meta.filterState)

        PennyTrackUiState(
            isLoading = !initialized,
            isSubmitting = meta.isSubmitting,
            preferences = prefs,
            wallets = core.wallets,
            categories = core.categories,
            transactions = core.transactions,
            budgets = core.budgets,
            savingsGoals = core.goals,
            recurringTransactions = meta.recurring,
            totalAvailableBalance = totalBalance,
            currentMonthIncome = monthIncome,
            currentMonthExpense = monthExpense,
            overallMonthlyBudget = overallBudget,
            categoryBudgetStatuses = categoryBudgets,
            remainingMonthlyBudget = remainingBudget,
            last6MonthsSeries = last6Months,
            selectedReportPeriod = meta.selectedPeriod,
            analyticsReport = report,
            smartInsights = insights,
            spendingPrediction = prediction,
            filterState = meta.filterState,
            filteredTransactions = filteredTx,
            isUnlocked = if (!prefs.isAppLockEnabled) true else unlocked
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PennyTrackUiState()
    )

    private fun applyFilters(
        all: List<TransactionEntity>,
        filter: TransactionFilterState
    ): List<TransactionEntity> {
        val q = filter.query.trim().lowercase()
        return all.filter { tx ->
            val matchesQuery = q.isEmpty() ||
                tx.description.lowercase().contains(q) ||
                tx.categoryName.lowercase().contains(q) ||
                tx.notes.lowercase().contains(q) ||
                tx.paymentMethod.label.lowercase().contains(q)
            val matchesType = filter.type == null || tx.type == filter.type
            val matchesCat = filter.categoryId == null || tx.categoryId == filter.categoryId
            val matchesWallet = filter.walletId == null || tx.walletId == filter.walletId
            val matchesStart = filter.startDateMillis == null || tx.timestamp >= filter.startDateMillis
            val matchesEnd = filter.endDateMillis == null || tx.timestamp <= filter.endDateMillis
            matchesQuery && matchesType && matchesCat && matchesWallet && matchesStart && matchesEnd
        }
    }

    // ---- Transactions ----

    fun saveTransaction(
        context: Context?,
        existingId: Long = 0L,
        amount: Double,
        type: TransactionType,
        category: CategoryEntity,
        walletId: Long,
        paymentMethod: PaymentMethod,
        description: String,
        notes: String,
        timestamp: Long,
        onComplete: () -> Unit = {}
    ) {
        if (_isSubmitting.value) return
        val dedupeKey = "$existingId|$amount|${type.name}|${category.id}|$walletId|${description.trim()}"
        val now = System.currentTimeMillis()
        if (existingId == 0L && dedupeKey == lastSubmitKey && (now - lastSubmitTime) < 2500L) {
            _events.tryEmit("Duplicate submission prevented")
            return
        }

        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                lastSubmitKey = dedupeKey
                lastSubmitTime = now

                val entity = TransactionEntity(
                    id = existingId,
                    amount = CurrencyFormatter.roundAmount(amount),
                    type = type,
                    categoryId = category.id,
                    categoryName = category.name,
                    walletId = walletId,
                    paymentMethod = paymentMethod,
                    description = description.trim().ifBlank { category.name },
                    notes = notes.trim(),
                    timestamp = timestamp
                )
                if (existingId == 0L) {
                    repository.addTransaction(entity)
                    _events.tryEmit("${type.label} added")
                    if (type == TransactionType.EXPENSE && context != null) {
                        checkAndNotifyBudgetAlerts(context, entity)
                    }
                } else {
                    repository.updateTransaction(entity)
                    _events.tryEmit("Transaction updated")
                }
                onComplete()
            } catch (e: Exception) {
                _events.tryEmit("Could not save transaction: ${e.message}")
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    private fun checkAndNotifyBudgetAlerts(context: Context, addedExpense: TransactionEntity) {
        val state = uiState.value
        val prefs = state.preferences
        if (!prefs.budgetAlertsEnabled) return

        val affected = (listOfNotNull(state.overallMonthlyBudget) + state.categoryBudgetStatuses)
            .filter { it.budget.categoryId == null || it.budget.categoryId == addedExpense.categoryId }

        for (status in affected) {
            val projectedSpent = status.spent + addedExpense.amount
            val limit = status.budget.limitAmount
            if (limit <= 0.0) continue
            val pct = ((projectedSpent / limit) * 100.0).roundToInt()
            if (projectedSpent > limit) {
                SecurityHelper.postAlertNotification(
                    context = context,
                    notificationId = status.budget.id.toInt() + 1000,
                    title = "Budget Exceeded: ${status.budget.categoryName}",
                    message = "You've reached $pct% (${CurrencyFormatter.format(projectedSpent, prefs.currency)} / ${CurrencyFormatter.format(limit, prefs.currency)})."
                )
            } else if (pct >= status.budget.alertThresholdPercent) {
                SecurityHelper.postAlertNotification(
                    context = context,
                    notificationId = status.budget.id.toInt() + 2000,
                    title = "Approaching Budget: ${status.budget.categoryName}",
                    message = "You've used $pct% of your ${CurrencyFormatter.format(limit, prefs.currency)} monthly limit."
                )
            }
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repository.deleteTransaction(tx)
            _events.tryEmit("Transaction deleted")
        }
    }

    fun suggestCategoryFor(description: String, type: TransactionType): CategoryEntity? {
        val state = uiState.value
        return SmartInsightsEngine.suggestCategory(description, type, state.categories, state.transactions)
    }

    // ---- Filters & Report Period ----

    fun updateFilter(transform: (TransactionFilterState) -> TransactionFilterState) {
        _filterState.value = transform(_filterState.value)
    }

    fun clearFilters() {
        _filterState.value = TransactionFilterState()
    }

    fun selectReportPeriod(period: ReportPeriod) {
        _selectedPeriod.value = period
    }

    // ---- Wallets ----

    fun saveWallet(
        existingId: Long = 0L,
        name: String,
        type: WalletType,
        balance: Double,
        colorHex: Long
    ) {
        viewModelScope.launch {
            val iconKey = when (type) {
                WalletType.CASH -> "cash"
                WalletType.BANK_ACCOUNT -> "bank"
                WalletType.UPI -> "upi"
                WalletType.DIGITAL_WALLET -> "digital"
                WalletType.CUSTOM -> "wallet"
            }
            repository.upsertWallet(
                WalletEntity(
                    id = existingId,
                    name = name.trim(),
                    type = type,
                    balance = balance,
                    colorHex = colorHex,
                    iconKey = iconKey,
                    isDefault = existingId == 1L
                )
            )
            _events.tryEmit(if (existingId == 0L) "Wallet created" else "Wallet updated")
        }
    }

    fun deleteWallet(wallet: WalletEntity) {
        viewModelScope.launch {
            if (uiState.value.wallets.size <= 1) {
                _events.tryEmit("At least one wallet must remain")
                return@launch
            }
            repository.deleteWallet(wallet)
            _events.tryEmit("Wallet deleted")
        }
    }

    // ---- Budgets ----

    fun saveBudget(
        existingId: Long = 0L,
        categoryId: Long?,
        categoryName: String,
        limitAmount: Double,
        alertThresholdPercent: Int = 80
    ) {
        viewModelScope.launch {
            val cal = Calendar.getInstance()
            val curMonth = cal.get(Calendar.MONTH) + 1
            val curYear = cal.get(Calendar.YEAR)

            // Replace existing budget for same category in current month if adding new
            val matchingExisting = if (existingId == 0L) {
                uiState.value.budgets.find {
                    it.month == curMonth && it.year == curYear && it.categoryId == categoryId
                }?.id ?: 0L
            } else existingId

            repository.upsertBudget(
                BudgetEntity(
                    id = matchingExisting,
                    categoryId = categoryId,
                    categoryName = categoryName,
                    limitAmount = limitAmount,
                    month = curMonth,
                    year = curYear,
                    alertThresholdPercent = alertThresholdPercent.coerceIn(50, 100)
                )
            )
            _events.tryEmit("Budget saved for $categoryName")
        }
    }

    fun deleteBudget(budget: BudgetEntity) {
        viewModelScope.launch {
            repository.deleteBudget(budget)
            _events.tryEmit("Budget removed")
        }
    }

    // ---- Savings Goals ----

    fun saveSavingsGoal(
        existingId: Long = 0L,
        name: String,
        targetAmount: Double,
        currentAmount: Double,
        targetDateMillis: Long,
        colorHex: Long
    ) {
        viewModelScope.launch {
            repository.upsertSavingsGoal(
                SavingsGoalEntity(
                    id = existingId,
                    name = name.trim(),
                    targetAmount = targetAmount,
                    currentAmount = currentAmount,
                    targetDateMillis = targetDateMillis,
                    colorHex = colorHex,
                    isCompleted = currentAmount >= targetAmount
                )
            )
            _events.tryEmit(if (existingId == 0L) "Savings goal created" else "Savings goal updated")
        }
    }

    fun contributeToGoal(goalId: Long, amount: Double, deductWalletId: Long?) {
        viewModelScope.launch {
            repository.contributeToGoal(goalId, amount, deductWalletId)
            _events.tryEmit("Added ${CurrencyFormatter.format(amount, uiState.value.preferences.currency)} to goal")
        }
    }

    fun deleteSavingsGoal(goal: SavingsGoalEntity) {
        viewModelScope.launch {
            repository.deleteSavingsGoal(goal)
            _events.tryEmit("Savings goal deleted")
        }
    }

    // ---- Recurring Transactions ----

    fun saveRecurring(
        existingId: Long = 0L,
        title: String,
        amount: Double,
        type: TransactionType,
        category: CategoryEntity,
        walletId: Long,
        paymentMethod: PaymentMethod,
        frequency: RecurringFrequency,
        nextDueDateMillis: Long,
        notes: String,
        isActive: Boolean = true
    ) {
        viewModelScope.launch {
            repository.upsertRecurring(
                RecurringTransactionEntity(
                    id = existingId,
                    title = title.trim(),
                    amount = amount,
                    type = type,
                    categoryId = category.id,
                    categoryName = category.name,
                    walletId = walletId,
                    paymentMethod = paymentMethod,
                    frequency = frequency,
                    nextDueDateMillis = nextDueDateMillis,
                    notes = notes.trim(),
                    isActive = isActive
                )
            )
            _events.tryEmit(if (existingId == 0L) "Recurring schedule created" else "Schedule updated")
        }
    }

    fun toggleRecurringActive(item: RecurringTransactionEntity) {
        viewModelScope.launch {
            repository.upsertRecurring(item.copy(isActive = !item.isActive))
            _events.tryEmit(if (!item.isActive) "Schedule resumed" else "Schedule paused")
        }
    }

    fun executeRecurringNow(item: RecurringTransactionEntity) {
        viewModelScope.launch {
            repository.executeRecurringNow(item)
            _events.tryEmit("Posted ${item.title}")
        }
    }

    fun deleteRecurring(item: RecurringTransactionEntity) {
        viewModelScope.launch {
            repository.deleteRecurring(item)
            _events.tryEmit("Recurring schedule cancelled")
        }
    }

    // ---- Preferences, Security & Privacy ----

    fun toggleHideBalance() {
        viewModelScope.launch {
            preferencesManager.setHideBalance(!uiState.value.preferences.hideBalance)
        }
    }

    fun setCurrency(currency: CurrencyOption) {
        viewModelScope.launch {
            preferencesManager.setCurrency(currency)
            _events.tryEmit("Currency set to ${currency.displayName}")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesManager.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferencesManager.setLanguage(language)
            _events.tryEmit("Language preference saved: ${language.displayName}")
        }
    }

    fun setHideInAppSwitcher(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setHideInAppSwitcher(enabled) }
    }

    fun setBudgetAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setBudgetAlertsEnabled(enabled) }
    }

    fun setUnusualSpendingAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setUnusualSpendingAlertsEnabled(enabled) }
    }

    fun setRecurringRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setRecurringRemindersEnabled(enabled) }
    }

    fun setPin(pin: String) {
        viewModelScope.launch {
            val salt = SecurityHelper.generateSalt()
            val hash = SecurityHelper.hashPin(pin, salt)
            preferencesManager.setPin(hash, salt)
            _isUnlocked.value = true
            _events.tryEmit("PIN lock enabled")
        }
    }

    fun removePin() {
        viewModelScope.launch {
            preferencesManager.clearPin()
            _isUnlocked.value = true
            _events.tryEmit("PIN lock removed")
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setBiometricEnabled(enabled)
            _isUnlocked.value = true
            _events.tryEmit(
                if (enabled) "Biometric unlock on startup enabled"
                else "Biometric unlock disabled"
            )
        }
    }

    fun emitMessage(message: String) {
        _events.tryEmit(message)
    }

    fun verifyPinAndUnlock(pin: String): Boolean {
        val prefs = uiState.value.preferences
        val ok = SecurityHelper.verifyPin(pin, prefs.pinHash, prefs.pinSalt)
        if (ok) _isUnlocked.value = true
        return ok
    }

    fun unlockViaBiometric() {
        _isUnlocked.value = true
    }

    fun lockAppIfEnabled() {
        if (uiState.value.preferences.isAppLockEnabled) {
            _isUnlocked.value = false
        }
    }

    // ---- Demo Mode ----

    fun enableDemoMode() {
        viewModelScope.launch {
            repository.loadDemoData()
            preferencesManager.setDemoModeActive(true)
            _events.tryEmit("Demo mode loaded with sample Indian finances")
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            repository.clearAllAndResetDefaults()
            preferencesManager.setDemoModeActive(false)
            _events.tryEmit("All data cleared. Fresh wallets ready.")
        }
    }

    // ---- Backup, Restore & Reports Export ----

    fun exportBackupToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val json = repository.exportBackupJson()
                    ExportManager.writeTextToUri(context, uri, json).getOrThrow()
                }
            }
            if (result.isSuccess) {
                _events.tryEmit("JSON backup exported successfully")
            } else {
                _events.tryEmit("Backup failed: ${result.exceptionOrNull()?.message}")
            }
        }
    }

    fun stageBackupRestoreFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val readResult = withContext(Dispatchers.IO) {
                ExportManager.readTextFromUri(context, uri)
            }
            if (readResult.isFailure) {
                _events.tryEmit("Could not read backup file")
                return@launch
            }
            val rawJson = readResult.getOrThrow()
            val validation = ExportManager.parseBackup(rawJson)
            if (validation.isFailure) {
                _events.tryEmit("Invalid backup JSON: ${validation.exceptionOrNull()?.message}")
            } else {
                _pendingRestoreJson.value = rawJson
            }
        }
    }

    fun dismissPendingRestore() {
        _pendingRestoreJson.value = null
    }

    fun confirmRestoreBackup() {
        val json = _pendingRestoreJson.value ?: return
        viewModelScope.launch {
            _pendingRestoreJson.value = null
            val res = withContext(Dispatchers.IO) {
                repository.restoreFromBackupJson(json)
            }
            if (res.isSuccess) {
                preferencesManager.setDemoModeActive(false)
                _events.tryEmit("Restored ${res.getOrDefault(0)} transactions & all wallets/budgets")
            } else {
                _events.tryEmit("Restore failed: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun exportCsvToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val state = uiState.value
            val result = withContext(Dispatchers.IO) {
                val csv = ExportManager.generateCsvReport(
                    transactions = state.analyticsReport.filteredTransactions.ifEmpty { state.transactions },
                    wallets = state.wallets,
                    currency = state.preferences.currency,
                    reportTitle = "PennyTrack ${state.selectedReportPeriod.label} Report"
                )
                ExportManager.writeTextToUri(context, uri, csv)
            }
            if (result.isSuccess) {
                _events.tryEmit("CSV report exported successfully")
            } else {
                _events.tryEmit("CSV export failed: ${result.exceptionOrNull()?.message}")
            }
        }
    }

    fun exportPdfToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val state = uiState.value
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        ExportManager.writePdfReport(
                            outputStream = stream,
                            report = state.analyticsReport,
                            wallets = state.wallets,
                            currency = state.preferences.currency
                        )
                    } ?: throw IllegalStateException("Unable to open PDF output stream")
                }
            }
            if (result.isSuccess) {
                _events.tryEmit("PDF report exported successfully")
            } else {
                _events.tryEmit("PDF export failed: ${result.exceptionOrNull()?.message}")
            }
        }
    }

    private data class CoreData(
        val wallets: List<WalletEntity>,
        val categories: List<CategoryEntity>,
        val transactions: List<TransactionEntity>,
        val budgets: List<BudgetEntity>,
        val goals: List<SavingsGoalEntity>
    )

    private data class MetaData(
        val recurring: List<RecurringTransactionEntity>,
        val preferences: UserPreferences,
        val selectedPeriod: ReportPeriod,
        val filterState: TransactionFilterState,
        val isSubmitting: Boolean
    )

    class Factory(
        private val repository: PennyTrackRepository,
        private val preferencesManager: PreferencesManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PennyTrackViewModel(repository, preferencesManager) as T
        }
    }
}
