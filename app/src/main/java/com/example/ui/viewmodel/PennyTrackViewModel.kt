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
import com.example.data.model.AccentPalette
import com.example.data.model.AppLanguage
import com.example.data.model.CurrencyOption
import com.example.data.model.DashboardWidgetId
import com.example.data.model.PaymentMethod
import com.example.data.model.RecurringFrequency
import com.example.data.model.ReportPeriod
import com.example.data.model.ThemeMode
import com.example.data.model.TransactionType
import com.example.data.model.WalletType
import com.example.data.repository.PennyTrackRepository
import com.example.domain.AnalyticsCalculator
import com.example.domain.BackupCrypto
import com.example.domain.BudgetRolloverCalculator
import com.example.domain.CurrencyFormatter
import com.example.domain.DuplicateDetector
import com.example.domain.ExportManager
import com.example.domain.GeneratedReportPreview
import com.example.domain.LocalReminderScheduler
import com.example.domain.NetWorthCalculator
import com.example.domain.ReportManager
import com.example.domain.SafeToSpendCalculator
import com.example.domain.SecurityHelper
import com.example.domain.SmartInsightsEngine
import com.example.domain.SpendingChallengeEvaluator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.roundToInt

@OptIn(ExperimentalCoroutinesApi::class)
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

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _pendingRestoreJson = MutableStateFlow<String?>(null)
    val pendingRestoreJson: StateFlow<String?> = _pendingRestoreJson.asStateFlow()

    private val _pendingEncryptedRestore = MutableStateFlow<String?>(null)
    val pendingEncryptedRestore: StateFlow<String?> = _pendingEncryptedRestore.asStateFlow()

    val advanced: AdvancedFinanceController = AdvancedFinanceController(
        scope = viewModelScope,
        repo = repository.advanced,
        prefsManager = preferencesManager,
        emitEvent = { _events.tryEmit(it) },
        activeBookIdProvider = { uiState.value.preferences.activeBookId }
    )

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

    private val activeBookIdFlow: Flow<Long> = preferencesManager.preferencesFlow
        .map { it.activeBookId }
        .distinctUntilChanged()

    private val coreBookDataFlow = activeBookIdFlow.flatMapLatest { bookId ->
        combine(
            repository.observeWallets(bookId),
            repository.observeCategories(bookId),
            repository.observeTransactions(bookId),
            repository.observeBudgets(bookId),
            repository.observeSavingsGoals(bookId)
        ) { wallets, categories, transactions, budgets, goals ->
            CoreData(wallets, categories, transactions, budgets, goals)
        }
    }

    private val extraBookDataFlow = activeBookIdFlow.flatMapLatest { bookId ->
        combine(
            combine(
                repository.observeRecurring(bookId),
                repository.advanced.observeSubcategories(bookId),
                repository.advanced.observeTemplates(bookId),
                repository.advanced.observeSplitExpenses(bookId),
                repository.advanced.allSplitParticipants
            ) { rec, subs, tmpl, splits, parts ->
                ExtraPartA(rec, subs, tmpl, splits, parts)
            },
            combine(
                repository.advanced.observeSavingsChallenges(bookId),
                repository.advanced.observeSubscriptions(bookId),
                repository.advanced.observeDebts(bookId),
                repository.advanced.allDebtPayments,
                repository.advanced.observeLoans(bookId)
            ) { sChal, subscriptions, debts, debtPay, loans ->
                ExtraPartB(sChal, subscriptions, debts, debtPay, loans)
            },
            combine(
                repository.advanced.allLoanPayments,
                repository.advanced.observeSpendingChallenges(bookId),
                repository.advanced.observeNetWorthItems(bookId),
                repository.advanced.observeNetWorthSnapshots(bookId),
                repository.advanced.books
            ) { loanPay, spChal, nwItems, nwSnaps, books ->
                ExtraPartC(loanPay, spChal, nwItems, nwSnaps, books)
            }
        ) { a, b, c -> ExtraData(a, b, c) }
    }

    private val metaFlow = combine(
        preferencesManager.preferencesFlow,
        _selectedPeriod,
        _filterState,
        _isSubmitting
    ) { prefs, period, filter, submitting ->
        MetaData(prefs, period, filter, submitting)
    }

    val uiState: StateFlow<PennyTrackUiState> = combine(
        coreBookDataFlow,
        extraBookDataFlow,
        metaFlow,
        _isInitialized,
        _isUnlocked
    ) { core, extra, meta, initialized, unlocked ->
        buildUiState(core, extra, meta, initialized, unlocked)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PennyTrackUiState()
    )

    private fun buildUiState(
        core: CoreData,
        extra: ExtraData,
        meta: MetaData,
        initialized: Boolean,
        unlocked: Boolean
    ): PennyTrackUiState {
        val prefs = meta.preferences
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val curMonth = cal.get(Calendar.MONTH) + 1
        val curYear = cal.get(Calendar.YEAR)

        val currentMonthTx = core.transactions.filter { tx ->
            val txCal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
            (txCal.get(Calendar.MONTH) + 1) == curMonth && txCal.get(Calendar.YEAR) == curYear
        }
        val monthIncome = CurrencyFormatter.sumAmounts(currentMonthTx.filter { it.type == TransactionType.INCOME }.map { it.amount })
        val monthExpense = CurrencyFormatter.sumAmounts(currentMonthTx.filter { it.type == TransactionType.EXPENSE }.map { it.amount })
        val totalBalance = CurrencyFormatter.sumAmounts(core.wallets.map { it.balance })

        val monthBudgets = core.budgets.filter { it.month == curMonth && it.year == curYear }
        val budgetStatuses = monthBudgets.map { budget ->
            val spent = if (budget.categoryId == null) monthExpense
            else CurrencyFormatter.sumAmounts(currentMonthTx.filter { it.type == TransactionType.EXPENSE && it.categoryId == budget.categoryId }.map { it.amount })
            val effLimit = BudgetRolloverCalculator.effectiveLimit(budget)
            val remaining = CurrencyFormatter.subtractAmounts(effLimit, spent)
            val progress = if (effLimit > 0.0) (spent / effLimit).toFloat() else 0f
            val pct = (progress * 100f).roundToInt()
            BudgetStatusUi(
                budget = budget,
                spent = spent,
                effectiveLimit = effLimit,
                remaining = remaining,
                progress = progress,
                isApproaching = pct >= budget.alertThresholdPercent && spent <= effLimit,
                isOverspent = spent > effLimit
            )
        }
        val overallBudget = budgetStatuses.find { it.budget.categoryId == null }
        val categoryBudgets = budgetStatuses.filter { it.budget.categoryId != null }
        val remainingBudget = overallBudget?.remaining
            ?: if (categoryBudgets.isNotEmpty()) {
                CurrencyFormatter.subtractAmounts(
                    CurrencyFormatter.sumAmounts(categoryBudgets.map { it.effectiveLimit }),
                    CurrencyFormatter.sumAmounts(categoryBudgets.map { it.spent })
                )
            } else null

        val safeToSpend = SafeToSpendCalculator.calculate(
            wallets = core.wallets,
            transactions = core.transactions,
            budgets = core.budgets,
            recurring = extra.a.recurring,
            subscriptions = extra.b.subscriptions,
            loans = extra.b.loans,
            nowMillis = now
        )
        val cashFlow = AnalyticsCalculator.calculateCashFlow(core.transactions, totalBalance, now)
        val report = AnalyticsCalculator.calculateReport(core.transactions, core.categories, meta.selectedPeriod, now)
        val last6Months = AnalyticsCalculator.buildLast6MonthsSeries(core.transactions, now)
        val insights = SmartInsightsEngine.generateInsights(
            transactions = core.transactions, budgets = core.budgets, recurring = extra.a.recurring,
            currency = prefs.currency, nowMillis = now,
            budgetAlertsEnabled = prefs.budgetAlertsEnabled,
            unusualSpendingAlertsEnabled = prefs.unusualSpendingAlertsEnabled,
            recurringRemindersEnabled = prefs.recurringRemindersEnabled
        )
        val prediction = SmartInsightsEngine.calculatePrediction(core.transactions, now)
        val filteredTx = applyFilters(core.transactions, meta.filterState)

        val partsBySplit = extra.a.participants.groupBy { it.splitExpenseId }
        val splitItems = extra.a.splits.map { SplitExpenseWithParticipants(it, partsBySplit[it.id].orEmpty()) }
        val paymentsByDebt = extra.b.debtPayments.groupBy { it.debtId }
        val debtItems = extra.b.debts.map { DebtWithPayments(it, paymentsByDebt[it.id].orEmpty()) }
        val paymentsByLoan = extra.c.loanPayments.groupBy { it.loanId }
        val loanItems = extra.b.loans.map { LoanWithPayments(it, paymentsByLoan[it.id].orEmpty()) }
        val spendingChallengeItems = extra.c.spendingChallenges.map {
            SpendingChallengeWithProgress(it, SpendingChallengeEvaluator.evaluate(it, core.transactions, now))
        }
        val netWorthSummary = NetWorthCalculator.summarize(extra.c.netWorthItems, extra.c.netWorthSnapshots)
        val activeBook = extra.c.books.find { it.id == prefs.activeBookId } ?: extra.c.books.firstOrNull()

        return PennyTrackUiState(
            isLoading = !initialized,
            isSubmitting = meta.isSubmitting,
            preferences = prefs,
            books = extra.c.books,
            activeBook = activeBook,
            wallets = core.wallets,
            categories = core.categories,
            subcategories = extra.a.subcategories,
            transactions = core.transactions,
            templates = extra.a.templates,
            budgets = core.budgets,
            savingsGoals = core.goals,
            recurringTransactions = extra.a.recurring,
            splitExpenses = splitItems,
            savingsChallenges = extra.b.savingsChallenges,
            subscriptions = extra.b.subscriptions,
            debts = debtItems,
            loans = loanItems,
            spendingChallenges = spendingChallengeItems,
            netWorthItems = extra.c.netWorthItems,
            netWorthSnapshots = extra.c.netWorthSnapshots,
            netWorthSummary = netWorthSummary,
            totalAvailableBalance = totalBalance,
            currentMonthIncome = monthIncome,
            currentMonthExpense = monthExpense,
            safeToSpend = safeToSpend,
            cashFlowSummary = cashFlow,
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
    }

    private fun applyFilters(all: List<TransactionEntity>, filter: TransactionFilterState): List<TransactionEntity> {
        val q = filter.query.trim().lowercase()
        val tagQ = filter.tagQuery.trim().lowercase()
        return all.filter { tx ->
            val matchesQuery = q.isEmpty() || tx.description.lowercase().contains(q) ||
                tx.categoryName.lowercase().contains(q) || tx.subcategoryName.lowercase().contains(q) ||
                tx.notes.lowercase().contains(q) || tx.tagsCsv.lowercase().contains(q) ||
                tx.paymentMethod.label.lowercase().contains(q)
            val matchesTag = tagQ.isEmpty() || tx.tagsCsv.lowercase().contains(tagQ)
            val matchesFav = !filter.favoritesOnly || tx.isFavorite
            val matchesType = filter.type == null || tx.type == filter.type
            val matchesCat = filter.categoryId == null || tx.categoryId == filter.categoryId
            val matchesWallet = filter.walletId == null || tx.walletId == filter.walletId
            val matchesStart = filter.startDateMillis == null || tx.timestamp >= filter.startDateMillis
            val matchesEnd = filter.endDateMillis == null || tx.timestamp <= filter.endDateMillis
            matchesQuery && matchesTag && matchesFav && matchesType && matchesCat && matchesWallet && matchesStart && matchesEnd
        }
    }

    fun checkDuplicates(amount: Double, type: TransactionType, description: String, timestamp: Long, excludeId: Long? = null): List<TransactionEntity> =
        DuplicateDetector.findPotentialDuplicates(amount, type, description, timestamp, uiState.value.transactions, excludeId)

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
        subcategoryName: String = "",
        tagsCsv: String = "",
        attachmentPath: String? = null,
        isFavorite: Boolean = false,
        saveAsTemplate: Boolean = false,
        onComplete: () -> Unit = {}
    ) {
        if (_isSubmitting.value) return
        val dedupeKey = "$existingId|$amount|${type.name}|${category.id}|$walletId|${description.trim()}"
        val now = System.currentTimeMillis()
        if (existingId == 0L && dedupeKey == lastSubmitKey && (now - lastSubmitTime) < 2000L) {
            _events.tryEmit("Duplicate submission prevented")
            return
        }
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                lastSubmitKey = dedupeKey
                lastSubmitTime = now
                val bookId = uiState.value.preferences.activeBookId
                val entity = TransactionEntity(
                    id = existingId, amount = CurrencyFormatter.roundAmount(amount), type = type,
                    categoryId = category.id, categoryName = category.name, walletId = walletId,
                    paymentMethod = paymentMethod, description = description.trim().ifBlank { category.name },
                    notes = notes.trim(), timestamp = timestamp, bookId = bookId,
                    subcategoryName = subcategoryName.trim(), tagsCsv = tagsCsv.trim(),
                    attachmentPath = attachmentPath, isFavorite = isFavorite
                )
                if (existingId == 0L) {
                    repository.addTransaction(entity)
                    if (saveAsTemplate) {
                        advanced.saveTemplate(entity.description, entity.amount, entity.type, category, subcategoryName, walletId, paymentMethod, notes, tagsCsv)
                    }
                    _events.tryEmit("${type.label} added")
                    if (type == TransactionType.EXPENSE && context != null) checkAndNotifyBudgetAlerts(context, entity)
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

    private suspend fun checkAndNotifyBudgetAlerts(context: Context, addedExpense: TransactionEntity) {
        val state = uiState.value
        val prefs = state.preferences
        if (!prefs.budgetAlertsEnabled) return
        val nowCal = Calendar.getInstance()
        val curMonth = nowCal.get(Calendar.MONTH) + 1
        val curYear = nowCal.get(Calendar.YEAR)
        val txCal = Calendar.getInstance().apply { timeInMillis = addedExpense.timestamp }
        if ((txCal.get(Calendar.MONTH) + 1) != curMonth || txCal.get(Calendar.YEAR) != curYear) return

        val affected = (listOfNotNull(state.overallMonthlyBudget) + state.categoryBudgetStatuses)
            .filter { it.budget.categoryId == null || it.budget.categoryId == addedExpense.categoryId }

        for (status in affected) {
            val actualSpent = repository.getMonthSpent(status.budget.categoryId, curMonth, curYear, prefs.activeBookId)
            val limit = status.effectiveLimit
            if (limit <= 0.0) continue
            val pct = ((actualSpent / limit) * 100.0).roundToInt()
            if (actualSpent > limit) {
                SecurityHelper.postAlertNotification(context, status.budget.id.toInt() + 1000, "Budget Exceeded: ${status.budget.categoryName}", "Reached $pct% (${CurrencyFormatter.format(actualSpent, prefs.currency)} / ${CurrencyFormatter.format(limit, prefs.currency)}).")
            } else if (pct >= status.budget.alertThresholdPercent) {
                SecurityHelper.postAlertNotification(context, status.budget.id.toInt() + 2000, "Approaching Budget: ${status.budget.categoryName}", "Used $pct% of your ${CurrencyFormatter.format(limit, prefs.currency)} monthly limit.")
            }
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch { repository.deleteTransaction(tx); _events.tryEmit("Transaction deleted") }
    }

    fun suggestCategoryFor(description: String, type: TransactionType): CategoryEntity? =
        SmartInsightsEngine.suggestCategory(description, type, uiState.value.categories, uiState.value.transactions)

    fun updateFilter(transform: (TransactionFilterState) -> TransactionFilterState) { _filterState.value = transform(_filterState.value) }
    fun clearFilters() { _filterState.value = TransactionFilterState() }
    fun selectReportPeriod(period: ReportPeriod) { _selectedPeriod.value = period }

    fun saveWallet(existingId: Long = 0L, name: String, type: WalletType, balance: Double, colorHex: Long) {
        viewModelScope.launch {
            val iconKey = when (type) {
                WalletType.CASH -> "cash"; WalletType.BANK_ACCOUNT -> "bank"; WalletType.UPI -> "upi"
                WalletType.DIGITAL_WALLET -> "digital"; WalletType.CUSTOM -> "wallet"
            }
            val existingIsDefault = uiState.value.wallets.find { it.id == existingId }?.isDefault ?: false
            repository.upsertWallet(WalletEntity(existingId, name.trim(), type, balance, colorHex, iconKey, existingIsDefault, bookId = uiState.value.preferences.activeBookId))
            _events.tryEmit(if (existingId == 0L) "Wallet created" else "Wallet updated")
        }
    }

    fun deleteWallet(wallet: WalletEntity) {
        viewModelScope.launch {
            if (repository.deleteWallet(wallet)) _events.tryEmit("Wallet deleted") else _events.tryEmit("At least one wallet must remain")
        }
    }

    fun saveBudget(existingId: Long = 0L, categoryId: Long?, categoryName: String, limitAmount: Double, alertThresholdPercent: Int = 80, rolloverEnabled: Boolean = false) {
        viewModelScope.launch {
            val cal = Calendar.getInstance()
            val curMonth = cal.get(Calendar.MONTH) + 1
            val curYear = cal.get(Calendar.YEAR)
            val matchingExisting = if (existingId == 0L) {
                uiState.value.budgets.find { it.month == curMonth && it.year == curYear && it.categoryId == categoryId }?.id ?: 0L
            } else existingId
            repository.upsertBudget(
                BudgetEntity(
                    id = matchingExisting, categoryId = categoryId, categoryName = categoryName,
                    limitAmount = limitAmount, month = curMonth, year = curYear,
                    alertThresholdPercent = alertThresholdPercent.coerceIn(50, 100),
                    bookId = uiState.value.preferences.activeBookId, rolloverEnabled = rolloverEnabled
                )
            )
            _events.tryEmit("Budget saved for $categoryName")
        }
    }

    fun deleteBudget(budget: BudgetEntity) { viewModelScope.launch { repository.deleteBudget(budget); _events.tryEmit("Budget removed") } }

    fun saveSavingsGoal(existingId: Long = 0L, name: String, targetAmount: Double, currentAmount: Double, targetDateMillis: Long, colorHex: Long) {
        viewModelScope.launch {
            repository.upsertSavingsGoal(SavingsGoalEntity(existingId, name.trim(), targetAmount, currentAmount, targetDateMillis, colorHex = colorHex, isCompleted = currentAmount >= targetAmount, bookId = uiState.value.preferences.activeBookId))
            _events.tryEmit(if (existingId == 0L) "Savings goal created" else "Savings goal updated")
        }
    }

    fun contributeToGoal(goalId: Long, amount: Double, deductWalletId: Long?) {
        viewModelScope.launch {
            repository.contributeToGoal(goalId, amount, deductWalletId)
            _events.tryEmit("Added ${CurrencyFormatter.format(amount, uiState.value.preferences.currency)} to goal")
        }
    }

    fun deleteSavingsGoal(goal: SavingsGoalEntity) { viewModelScope.launch { repository.deleteSavingsGoal(goal); _events.tryEmit("Savings goal deleted") } }

    fun saveRecurring(existingId: Long = 0L, title: String, amount: Double, type: TransactionType, category: CategoryEntity, walletId: Long, paymentMethod: PaymentMethod, frequency: RecurringFrequency, nextDueDateMillis: Long, notes: String, isActive: Boolean = true) {
        viewModelScope.launch {
            repository.upsertRecurring(RecurringTransactionEntity(existingId, title.trim(), amount, type, category.id, category.name, walletId, paymentMethod, frequency, nextDueDateMillis, notes.trim(), isActive, bookId = uiState.value.preferences.activeBookId))
            _events.tryEmit(if (existingId == 0L) "Recurring schedule created" else "Schedule updated")
        }
    }

    fun toggleRecurringActive(item: RecurringTransactionEntity) { viewModelScope.launch { repository.upsertRecurring(item.copy(isActive = !item.isActive)) } }
    fun executeRecurringNow(item: RecurringTransactionEntity) { viewModelScope.launch { repository.executeRecurringNow(item); _events.tryEmit("Posted ${item.title}") } }
    fun deleteRecurring(item: RecurringTransactionEntity) { viewModelScope.launch { repository.deleteRecurring(item); _events.tryEmit("Recurring schedule cancelled") } }

    // Preferences, Security & Widgets
    fun toggleHideBalance() { viewModelScope.launch { preferencesManager.setHideBalance(!uiState.value.preferences.hideBalance) } }
    fun setCurrency(currency: CurrencyOption) { viewModelScope.launch { preferencesManager.setCurrency(currency); _events.tryEmit("Currency set to ${currency.displayName}") } }
    fun setThemeMode(mode: ThemeMode) { viewModelScope.launch { preferencesManager.setThemeMode(mode) } }
    fun setAccentPalette(palette: AccentPalette) { viewModelScope.launch { preferencesManager.setAccentPalette(palette) } }
    fun setLanguage(language: AppLanguage) { viewModelScope.launch { preferencesManager.setLanguage(language); _events.tryEmit("Language saved: ${language.displayName}") } }
    fun setHideInAppSwitcher(enabled: Boolean) { viewModelScope.launch { preferencesManager.setHideInAppSwitcher(enabled) } }
    fun setBudgetAlertsEnabled(enabled: Boolean) { viewModelScope.launch { preferencesManager.setBudgetAlertsEnabled(enabled) } }
    fun setUnusualSpendingAlertsEnabled(enabled: Boolean) { viewModelScope.launch { preferencesManager.setUnusualSpendingAlertsEnabled(enabled) } }
    fun setRecurringRemindersEnabled(enabled: Boolean) { viewModelScope.launch { preferencesManager.setRecurringRemindersEnabled(enabled) } }
    fun setSubscriptionRemindersEnabled(enabled: Boolean) { viewModelScope.launch { preferencesManager.setSubscriptionRemindersEnabled(enabled) } }
    fun setEmiRemindersEnabled(enabled: Boolean) { viewModelScope.launch { preferencesManager.setEmiRemindersEnabled(enabled) } }
    fun setSavingsGoalRemindersEnabled(enabled: Boolean) { viewModelScope.launch { preferencesManager.setSavingsGoalRemindersEnabled(enabled) } }
    fun setDailySummaryEnabled(enabled: Boolean) { viewModelScope.launch { preferencesManager.setDailySummaryEnabled(enabled) } }
    fun saveDashboardWidgets(ordered: List<DashboardWidgetId>, visible: Set<DashboardWidgetId>) {
        viewModelScope.launch { preferencesManager.setDashboardWidgets(ordered, visible); _events.tryEmit("Dashboard layout updated") }
    }

    fun triggerLocalReminderScan(context: Context) {
        val state = uiState.value
        LocalReminderScheduler.schedulePeriodicChecks(context)
        LocalReminderScheduler.evaluateAndNotify(
            context = context, prefs = state.preferences, transactions = state.transactions,
            budgets = state.budgets, recurring = state.recurringTransactions,
            subscriptions = state.subscriptions, loans = state.loans.map { it.loan }, goals = state.savingsGoals
        )
    }

    fun setPin(pin: String) {
        viewModelScope.launch {
            val salt = SecurityHelper.generateSalt()
            preferencesManager.setPin(SecurityHelper.hashPin(pin, salt), salt)
            _isUnlocked.value = true
            _events.tryEmit("PIN lock enabled")
        }
    }

    fun removePin() { viewModelScope.launch { preferencesManager.clearPin(); _isUnlocked.value = true; _events.tryEmit("PIN lock removed") } }
    fun setBiometricEnabled(enabled: Boolean) { viewModelScope.launch { preferencesManager.setBiometricEnabled(enabled); _isUnlocked.value = true } }
    fun emitMessage(message: String) { _events.tryEmit(message) }

    fun verifyPinAndUnlock(pin: String): Boolean {
        val prefs = uiState.value.preferences
        val now = System.currentTimeMillis()
        if (prefs.pinLockoutUntilMillis > now) return false
        val ok = SecurityHelper.verifyPin(pin, prefs.pinHash, prefs.pinSalt)
        if (ok) {
            _isUnlocked.value = true
            if (prefs.failedPinAttempts > 0 || prefs.pinLockoutUntilMillis > 0L) viewModelScope.launch { preferencesManager.resetPinLockout() }
        } else {
            val next = prefs.failedPinAttempts + 1
            val lockUntil = if (next >= 5) now + (30_000L * (1L shl (next - 5).coerceAtMost(4))) else 0L
            viewModelScope.launch { preferencesManager.recordFailedPinAttempt(next, lockUntil) }
        }
        return ok
    }

    fun unlockViaBiometric() {
        _isUnlocked.value = true
        val prefs = uiState.value.preferences
        if (prefs.failedPinAttempts > 0 || prefs.pinLockoutUntilMillis > 0L) viewModelScope.launch { preferencesManager.resetPinLockout() }
    }

    fun lockAppIfEnabled() { if (uiState.value.preferences.isAppLockEnabled) _isUnlocked.value = false }

    fun enableDemoMode() {
        viewModelScope.launch {
            repository.loadDemoData()
            preferencesManager.setActiveBookId(1L)
            preferencesManager.setDemoModeActive(true)
            _events.tryEmit("Demo mode loaded with sample finances")
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            repository.clearAllAndResetDefaults()
            preferencesManager.setActiveBookId(1L)
            preferencesManager.setDemoModeActive(false)
            _events.tryEmit("All data cleared. Fresh wallets ready.")
        }
    }

    // Backups & Reports
    fun exportBackupToUri(context: Context, uri: Uri, passphrase: String? = null) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val rawJson = repository.exportBackupJson()
                    val content = if (!passphrase.isNullOrBlank()) BackupCrypto.encryptBackup(rawJson, passphrase).getOrThrow() else rawJson
                    ExportManager.writeTextToUri(context, uri, content).getOrThrow()
                }
            }
            _events.tryEmit(if (result.isSuccess) "Backup exported successfully" else "Backup failed: ${result.exceptionOrNull()?.message}")
        }
    }

    fun stageBackupRestoreFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val readResult = withContext(Dispatchers.IO) { ExportManager.readTextFromUri(context, uri) }
            if (readResult.isFailure) {
                _events.tryEmit("Could not read backup: ${readResult.exceptionOrNull()?.message}")
                return@launch
            }
            val raw = readResult.getOrThrow()
            if (BackupCrypto.isEncryptedEnvelope(raw)) {
                _pendingEncryptedRestore.value = raw
            } else {
                val validation = ExportManager.parseBackup(raw)
                if (validation.isFailure) _events.tryEmit("Invalid backup: ${validation.exceptionOrNull()?.message}")
                else _pendingRestoreJson.value = raw
            }
        }
    }

    fun decryptStagedBackup(passphrase: String) {
        val raw = _pendingEncryptedRestore.value ?: return
        val decrypted = BackupCrypto.decryptBackup(raw, passphrase)
        if (decrypted.isFailure) {
            _events.tryEmit(decrypted.exceptionOrNull()?.message ?: "Wrong passphrase")
            return
        }
        val json = decrypted.getOrThrow()
        val parsed = ExportManager.parseBackup(json)
        if (parsed.isFailure) {
            _events.tryEmit("Corrupted backup payload")
            return
        }
        _pendingEncryptedRestore.value = null
        _pendingRestoreJson.value = json
    }

    fun dismissEncryptedRestore() { _pendingEncryptedRestore.value = null }
    fun dismissPendingRestore() { _pendingRestoreJson.value = null }

    fun confirmRestoreBackup() {
        val json = _pendingRestoreJson.value ?: return
        viewModelScope.launch {
            _pendingRestoreJson.value = null
            val res = withContext(Dispatchers.IO) { repository.restoreFromBackupJson(json) }
            if (res.isSuccess) {
                preferencesManager.setActiveBookId(1L)
                preferencesManager.setDemoModeActive(false)
                _events.tryEmit("Restored ${res.getOrDefault(0)} transactions & all books")
            } else {
                _events.tryEmit("Restore failed: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun exportCsvToUri(context: Context, uri: Uri, preview: GeneratedReportPreview? = null) {
        viewModelScope.launch {
            val state = uiState.value
            val result = withContext(Dispatchers.IO) {
                val csv = if (preview != null) ReportManager.exportPreviewCsv(preview, state.wallets, state.preferences.currency)
                else ExportManager.generateCsvReport(state.analyticsReport.filteredTransactions.ifEmpty { state.transactions }, state.wallets, state.preferences.currency, "PennyTrack ${state.selectedReportPeriod.label} Report")
                ExportManager.writeTextToUri(context, uri, csv)
            }
            _events.tryEmit(if (result.isSuccess) "CSV report exported" else "CSV export failed: ${result.exceptionOrNull()?.message}")
        }
    }

    fun exportPdfToUri(context: Context, uri: Uri, preview: GeneratedReportPreview? = null) {
        viewModelScope.launch {
            val state = uiState.value
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        if (preview != null) ReportManager.exportPreviewPdf(stream, preview, state.wallets, state.preferences.currency)
                        else ExportManager.writePdfReport(stream, state.analyticsReport, state.wallets, state.preferences.currency)
                    } ?: throw IllegalStateException("Unable to open PDF output stream")
                }
            }
            _events.tryEmit(if (result.isSuccess) "PDF report exported" else "PDF export failed: ${result.exceptionOrNull()?.message}")
        }
    }

    private data class CoreData(val wallets: List<WalletEntity>, val categories: List<CategoryEntity>, val transactions: List<TransactionEntity>, val budgets: List<BudgetEntity>, val goals: List<SavingsGoalEntity>)
    private data class ExtraPartA(val recurring: List<RecurringTransactionEntity>, val subcategories: List<com.example.data.local.SubcategoryEntity>, val templates: List<com.example.data.local.TransactionTemplateEntity>, val splits: List<com.example.data.local.SplitExpenseEntity>, val participants: List<com.example.data.local.SplitParticipantEntity>)
    private data class ExtraPartB(val savingsChallenges: List<com.example.data.local.SavingsChallengeEntity>, val subscriptions: List<com.example.data.local.SubscriptionEntity>, val debts: List<com.example.data.local.DebtRecordEntity>, val debtPayments: List<com.example.data.local.DebtPaymentEntity>, val loans: List<com.example.data.local.LoanEmiEntity>)
    private data class ExtraPartC(val loanPayments: List<com.example.data.local.LoanPaymentEntity>, val spendingChallenges: List<com.example.data.local.SpendingChallengeEntity>, val netWorthItems: List<com.example.data.local.NetWorthItemEntity>, val netWorthSnapshots: List<com.example.data.local.NetWorthSnapshotEntity>, val books: List<com.example.data.local.FinancialBookEntity>)
    private data class ExtraData(val a: ExtraPartA, val b: ExtraPartB, val c: ExtraPartC)
    private data class MetaData(val preferences: UserPreferences, val selectedPeriod: ReportPeriod, val filterState: TransactionFilterState, val isSubmitting: Boolean)

    class Factory(private val repository: PennyTrackRepository, private val preferencesManager: PreferencesManager) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = PennyTrackViewModel(repository, preferencesManager) as T
    }
}
