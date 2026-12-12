package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.BudgetEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.DebtPaymentEntity
import com.example.data.local.DebtRecordEntity
import com.example.data.local.LoanEmiEntity
import com.example.data.local.NetWorthItemEntity
import com.example.data.local.NetWorthSnapshotEntity
import com.example.data.local.PennyTrackDatabase
import com.example.data.local.RecurringTransactionEntity
import com.example.data.local.SavingsChallengeEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.SpendingChallengeEntity
import com.example.data.local.SplitExpenseEntity
import com.example.data.local.SplitParticipantEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionTemplateEntity
import com.example.data.local.WalletEntity
import com.example.data.model.BillingCycle
import com.example.data.model.ChallengeDurationType
import com.example.data.model.DebtDirection
import com.example.data.model.NetWorthCategory
import com.example.data.model.PaymentMethod
import com.example.data.model.RecurringFrequency
import com.example.data.model.SpendingChallengeType
import com.example.data.model.SubscriptionStatus
import com.example.data.model.TransactionType
import com.example.data.model.WalletType
import com.example.domain.BudgetRolloverCalculator
import com.example.domain.CurrencyFormatter
import com.example.domain.ExportManager
import com.example.domain.ExportManager.toEntities
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class PennyTrackRepository(val database: PennyTrackDatabase) {

    private val bookDao = database.financialBookDao()
    private val walletDao = database.walletDao()
    private val categoryDao = database.categoryDao()
    private val transactionDao = database.transactionDao()
    private val budgetDao = database.budgetDao()
    private val goalDao = database.savingsGoalDao()
    private val recurringDao = database.recurringTransactionDao()

    val advanced: AdvancedFinanceRepository = AdvancedFinanceRepository(database)

    val wallets: Flow<List<WalletEntity>> = walletDao.observeAll()
    val categories: Flow<List<CategoryEntity>> = categoryDao.observeAll()
    val transactions: Flow<List<TransactionEntity>> = transactionDao.observeAll()
    val budgets: Flow<List<BudgetEntity>> = budgetDao.observeAll()
    val savingsGoals: Flow<List<SavingsGoalEntity>> = goalDao.observeAll()
    val recurringTransactions: Flow<List<RecurringTransactionEntity>> = recurringDao.observeAll()

    fun observeWallets(bookId: Long): Flow<List<WalletEntity>> = walletDao.observeByBook(bookId)
    fun observeCategories(bookId: Long): Flow<List<CategoryEntity>> = categoryDao.observeByBook(bookId)
    fun observeTransactions(bookId: Long): Flow<List<TransactionEntity>> = transactionDao.observeByBook(bookId)
    fun observeBudgets(bookId: Long): Flow<List<BudgetEntity>> = budgetDao.observeByBook(bookId)
    fun observeSavingsGoals(bookId: Long): Flow<List<SavingsGoalEntity>> = goalDao.observeByBook(bookId)
    fun observeRecurring(bookId: Long): Flow<List<RecurringTransactionEntity>> = recurringDao.observeByBook(bookId)

    fun observeWalletTransactions(walletId: Long): Flow<List<TransactionEntity>> =
        transactionDao.observeByWallet(walletId)

    suspend fun ensureSeeded() {
        database.withTransaction {
            if (bookDao.getAllOnce().isEmpty()) {
                bookDao.insert(PennyTrackDatabase.defaultBook)
            }
            if (categoryDao.getAllOnce().isEmpty()) {
                categoryDao.insertAll(PennyTrackDatabase.defaultCategories)
            }
            if (walletDao.getAllOnce().isEmpty()) {
                walletDao.insertAll(PennyTrackDatabase.defaultWallets)
            }
        }
    }

    private suspend fun applyWalletDelta(walletId: Long, delta: Double) {
        val wallet = walletDao.getById(walletId) ?: return
        val nextBalance = CurrencyFormatter.addAmounts(wallet.balance, delta)
        walletDao.setBalance(walletId, nextBalance)
    }

    suspend fun addTransaction(transaction: TransactionEntity): Long {
        val cleanAmount = CurrencyFormatter.roundAmount(transaction.amount)
        require(cleanAmount > 0.0) { "Transaction amount must be greater than zero" }
        return database.withTransaction {
            val bookWallets = walletDao.getByBookOnce(transaction.bookId).ifEmpty { walletDao.getAllOnce() }
            val resolvedWalletId = if (bookWallets.any { it.id == transaction.walletId }) {
                transaction.walletId
            } else {
                bookWallets.firstOrNull()?.id ?: transaction.walletId
            }
            val cleanTx = transaction.copy(amount = cleanAmount, walletId = resolvedWalletId)
            val id = transactionDao.insert(cleanTx)
            val delta = if (cleanTx.type == TransactionType.INCOME) cleanAmount else -cleanAmount
            applyWalletDelta(resolvedWalletId, delta)
            id
        }
    }

    suspend fun updateTransaction(updated: TransactionEntity) {
        val cleanAmount = CurrencyFormatter.roundAmount(updated.amount)
        require(cleanAmount > 0.0) { "Transaction amount must be greater than zero" }
        val cleanTx = updated.copy(amount = cleanAmount)
        database.withTransaction {
            val previous = transactionDao.getById(cleanTx.id)
            if (previous != null) {
                val revertDelta = if (previous.type == TransactionType.INCOME) -previous.amount else previous.amount
                applyWalletDelta(previous.walletId, revertDelta)
            }
            transactionDao.update(cleanTx)
            val applyDelta = if (cleanTx.type == TransactionType.INCOME) cleanAmount else -cleanAmount
            applyWalletDelta(cleanTx.walletId, applyDelta)
        }
    }

    suspend fun deleteTransaction(transaction: TransactionEntity) {
        database.withTransaction {
            val existing = transactionDao.getById(transaction.id) ?: return@withTransaction
            transactionDao.delete(existing)
            val revertDelta = if (existing.type == TransactionType.INCOME) -existing.amount else existing.amount
            applyWalletDelta(existing.walletId, revertDelta)
        }
    }

    suspend fun upsertWallet(wallet: WalletEntity): Long {
        val clean = wallet.copy(
            name = wallet.name.trim().ifBlank { "Wallet" },
            balance = CurrencyFormatter.roundAmount(wallet.balance)
        )
        return if (clean.id == 0L) walletDao.insert(clean) else {
            walletDao.update(clean)
            clean.id
        }
    }

    suspend fun deleteWallet(wallet: WalletEntity): Boolean {
        return database.withTransaction {
            val allInBook = walletDao.getByBookOnce(wallet.bookId)
            if (allInBook.size <= 1) return@withTransaction false
            val fallback = allInBook.firstOrNull { it.id != wallet.id && it.isDefault }
                ?: allInBook.first { it.id != wallet.id }
            transactionDao.reassignWallet(wallet.id, fallback.id)
            recurringDao.reassignWallet(wallet.id, fallback.id)
            walletDao.delete(wallet)
            true
        }
    }

    suspend fun upsertBudget(budget: BudgetEntity): Long {
        val month = budget.month.coerceIn(1, 12)
        val year = budget.year
        val carriedOver = if (budget.rolloverEnabled) {
            val (prevMonth, prevYear) = BudgetRolloverCalculator.previousMonthYear(month, year)
            val allBookBudgets = budgetDao.getByBookOnce(budget.bookId)
            val prevBudget = allBookBudgets.find {
                it.month == prevMonth && it.year == prevYear && it.categoryId == budget.categoryId
            }
            val bookTx = transactionDao.getByBookOnce(budget.bookId)
            BudgetRolloverCalculator.computeUnusedBalanceForPreviousMonth(prevBudget, bookTx)
        } else 0.0

        val clean = budget.copy(
            limitAmount = CurrencyFormatter.roundAmount(budget.limitAmount),
            month = month,
            alertThresholdPercent = budget.alertThresholdPercent.coerceIn(50, 100),
            carriedOverAmount = CurrencyFormatter.roundAmount(carriedOver)
        )
        return if (clean.id == 0L) budgetDao.insert(clean) else {
            budgetDao.update(clean)
            clean.id
        }
    }

    suspend fun deleteBudget(budget: BudgetEntity) = budgetDao.delete(budget)

    suspend fun getMonthSpent(categoryId: Long?, month: Int, year: Int, bookId: Long? = null): Double {
        val allTx = if (bookId != null) transactionDao.getByBookOnce(bookId) else transactionDao.getAllOnce()
        val matching = allTx.filter { tx ->
            if (tx.type != TransactionType.EXPENSE) return@filter false
            if (categoryId != null && tx.categoryId != categoryId) return@filter false
            val cal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
            (cal.get(Calendar.MONTH) + 1) == month && cal.get(Calendar.YEAR) == year
        }
        return CurrencyFormatter.sumAmounts(matching.map { it.amount })
    }

    suspend fun upsertSavingsGoal(goal: SavingsGoalEntity): Long {
        val target = CurrencyFormatter.roundAmount(goal.targetAmount)
        val current = CurrencyFormatter.roundAmount(goal.currentAmount)
        val clean = goal.copy(
            name = goal.name.trim().ifBlank { "Savings Goal" },
            targetAmount = target,
            currentAmount = current,
            isCompleted = current >= target && target > 0.0
        )
        return if (clean.id == 0L) goalDao.insert(clean) else {
            goalDao.update(clean)
            clean.id
        }
    }

    suspend fun contributeToGoal(goalId: Long, amount: Double, deductFromWalletId: Long? = null) {
        val cleanAmount = CurrencyFormatter.roundAmount(amount)
        if (cleanAmount <= 0.0) return
        database.withTransaction {
            val goal = goalDao.getById(goalId) ?: return@withTransaction
            val newAmount = CurrencyFormatter.addAmounts(goal.currentAmount, cleanAmount)
            val completed = newAmount >= goal.targetAmount
            goalDao.update(goal.copy(currentAmount = newAmount, isCompleted = completed))

            if (deductFromWalletId != null) {
                applyWalletDelta(deductFromWalletId, -cleanAmount)
                val otherCat = categoryDao.getByBookOnce(goal.bookId).find { it.name.equals("Other", true) }
                transactionDao.insert(
                    TransactionEntity(
                        amount = cleanAmount,
                        type = TransactionType.EXPENSE,
                        categoryId = otherCat?.id ?: 11L,
                        categoryName = otherCat?.name ?: "Other",
                        walletId = deductFromWalletId,
                        paymentMethod = PaymentMethod.BANK_TRANSFER,
                        description = "Saved for ${goal.name}",
                        notes = "Savings Goal contribution",
                        timestamp = System.currentTimeMillis(),
                        bookId = goal.bookId
                    )
                )
            }
        }
    }

    suspend fun deleteSavingsGoal(goal: SavingsGoalEntity) = goalDao.delete(goal)

    suspend fun upsertRecurring(item: RecurringTransactionEntity): Long {
        val clean = item.copy(
            title = item.title.trim().ifBlank { item.categoryName },
            amount = CurrencyFormatter.roundAmount(item.amount)
        )
        return if (clean.id == 0L) recurringDao.insert(clean) else {
            recurringDao.update(clean)
            clean.id
        }
    }

    suspend fun deleteRecurring(item: RecurringTransactionEntity) = recurringDao.delete(item)

    suspend fun executeRecurringNow(item: RecurringTransactionEntity, nowMillis: Long = System.currentTimeMillis()) {
        val cleanAmount = CurrencyFormatter.roundAmount(item.amount)
        database.withTransaction {
            val tx = TransactionEntity(
                amount = cleanAmount,
                type = item.type,
                categoryId = item.categoryId,
                categoryName = item.categoryName,
                walletId = item.walletId,
                paymentMethod = item.paymentMethod,
                description = item.title,
                notes = item.notes.ifBlank { "Recurring (${item.frequency.label})" },
                timestamp = nowMillis,
                recurringId = item.id,
                bookId = item.bookId
            )
            transactionDao.insert(tx)
            val delta = if (item.type == TransactionType.INCOME) cleanAmount else -cleanAmount
            applyWalletDelta(item.walletId, delta)

            var nextDue = computeNextDueDate(item.nextDueDateMillis, item.frequency)
            var guard = 0
            while (nextDue <= nowMillis && guard < 120) {
                nextDue = computeNextDueDate(nextDue, item.frequency)
                guard++
            }
            if (nextDue <= nowMillis) nextDue = computeNextDueDate(nowMillis, item.frequency)
            recurringDao.update(item.copy(nextDueDateMillis = nextDue, lastExecutedMillis = nowMillis))
        }
    }

    suspend fun processDueRecurring(nowMillis: Long = System.currentTimeMillis()): Int {
        val dueList = recurringDao.getDueRecurring(nowMillis)
        var processed = 0
        for (item in dueList) {
            val cleanAmount = CurrencyFormatter.roundAmount(item.amount)
            database.withTransaction {
                var currentDue = item.nextDueDateMillis
                var postedForThisItem = 0
                while (currentDue <= nowMillis && postedForThisItem < 12) {
                    transactionDao.insert(
                        TransactionEntity(
                            amount = cleanAmount,
                            type = item.type,
                            categoryId = item.categoryId,
                            categoryName = item.categoryName,
                            walletId = item.walletId,
                            paymentMethod = item.paymentMethod,
                            description = item.title,
                            notes = item.notes.ifBlank { "Recurring (${item.frequency.label})" },
                            timestamp = currentDue,
                            recurringId = item.id,
                            bookId = item.bookId
                        )
                    )
                    val delta = if (item.type == TransactionType.INCOME) cleanAmount else -cleanAmount
                    applyWalletDelta(item.walletId, delta)
                    currentDue = computeNextDueDate(currentDue, item.frequency)
                    postedForThisItem++
                    processed++
                }
                while (currentDue <= nowMillis) {
                    currentDue = computeNextDueDate(currentDue, item.frequency)
                }
                recurringDao.update(item.copy(nextDueDateMillis = currentDue, lastExecutedMillis = nowMillis))
            }
        }
        return processed
    }

    fun computeNextDueDate(fromMillis: Long, frequency: RecurringFrequency): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = fromMillis }
        when (frequency) {
            RecurringFrequency.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
            RecurringFrequency.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
            RecurringFrequency.MONTHLY -> cal.add(Calendar.MONTH, 1)
            RecurringFrequency.YEARLY -> cal.add(Calendar.YEAR, 1)
        }
        return cal.timeInMillis
    }

    suspend fun exportBackupJson(): String {
        return ExportManager.serializeBackup(
            wallets = walletDao.getAllOnce(),
            categories = categoryDao.getAllOnce(),
            transactions = transactionDao.getAllOnce(),
            budgets = budgetDao.getAllOnce(),
            goals = goalDao.getAllOnce(),
            recurring = recurringDao.getAllOnce(),
            books = bookDao.getAllOnce(),
            subcategories = database.subcategoryDao().getAllOnce(),
            templates = database.transactionTemplateDao().getAllOnce(),
            splitExpenses = database.splitExpenseDao().getAllExpensesOnce(),
            splitParticipants = database.splitExpenseDao().getAllParticipantsOnce(),
            savingsChallenges = database.savingsChallengeDao().getAllOnce(),
            subscriptions = database.subscriptionDao().getAllOnce(),
            debtRecords = database.debtDao().getAllDebtsOnce(),
            debtPayments = database.debtDao().getAllPaymentsOnce(),
            loanEmis = database.loanEmiDao().getAllLoansOnce(),
            loanPayments = database.loanEmiDao().getAllPaymentsOnce(),
            spendingChallenges = database.spendingChallengeDao().getAllOnce(),
            netWorthItems = database.netWorthDao().getAllItemsOnce(),
            netWorthSnapshots = database.netWorthDao().getAllSnapshotsOnce()
        )
    }

    suspend fun restoreFromBackupJson(json: String): Result<Int> {
        val parsed = ExportManager.parseBackup(json)
        if (parsed.isFailure) return Result.failure(parsed.exceptionOrNull()!!)
        val bundle = parsed.getOrThrow().toEntities()

        database.withTransaction {
            clearAllTablesInternal()
            bookDao.insertAll(bundle.books)
            categoryDao.insertAll(bundle.categories)
            walletDao.insertAll(bundle.wallets)
            if (bundle.subcategories.isNotEmpty()) database.subcategoryDao().insertAll(bundle.subcategories)
            if (bundle.transactions.isNotEmpty()) transactionDao.insertAll(bundle.transactions)
            if (bundle.templates.isNotEmpty()) database.transactionTemplateDao().insertAll(bundle.templates)
            if (bundle.budgets.isNotEmpty()) budgetDao.insertAll(bundle.budgets)
            if (bundle.goals.isNotEmpty()) goalDao.insertAll(bundle.goals)
            if (bundle.recurring.isNotEmpty()) recurringDao.insertAll(bundle.recurring)
            if (bundle.splitExpenses.isNotEmpty()) database.splitExpenseDao().insertExpenses(bundle.splitExpenses)
            if (bundle.splitParticipants.isNotEmpty()) database.splitExpenseDao().insertParticipants(bundle.splitParticipants)
            if (bundle.savingsChallenges.isNotEmpty()) database.savingsChallengeDao().insertAll(bundle.savingsChallenges)
            if (bundle.subscriptions.isNotEmpty()) database.subscriptionDao().insertAll(bundle.subscriptions)
            if (bundle.debtRecords.isNotEmpty()) database.debtDao().insertDebts(bundle.debtRecords)
            if (bundle.debtPayments.isNotEmpty()) database.debtDao().insertPayments(bundle.debtPayments)
            if (bundle.loanEmis.isNotEmpty()) database.loanEmiDao().insertLoans(bundle.loanEmis)
            if (bundle.loanPayments.isNotEmpty()) database.loanEmiDao().insertPayments(bundle.loanPayments)
            if (bundle.spendingChallenges.isNotEmpty()) database.spendingChallengeDao().insertAll(bundle.spendingChallenges)
            if (bundle.netWorthItems.isNotEmpty()) database.netWorthDao().insertItems(bundle.netWorthItems)
            if (bundle.netWorthSnapshots.isNotEmpty()) database.netWorthDao().insertSnapshots(bundle.netWorthSnapshots)
        }
        return Result.success(bundle.transactions.size)
    }

    private suspend fun clearAllTablesInternal() {
        database.splitExpenseDao().deleteAllParticipants()
        database.splitExpenseDao().deleteAllExpenses()
        database.debtDao().deleteAllPayments()
        database.debtDao().deleteAllDebts()
        database.loanEmiDao().deleteAllPayments()
        database.loanEmiDao().deleteAllLoans()
        database.savingsChallengeDao().deleteAll()
        database.spendingChallengeDao().deleteAll()
        database.subscriptionDao().deleteAll()
        database.netWorthDao().deleteAllItems()
        database.netWorthDao().deleteAllSnapshots()
        database.transactionTemplateDao().deleteAll()
        database.subcategoryDao().deleteAll()
        transactionDao.deleteAll()
        budgetDao.deleteAll()
        goalDao.deleteAll()
        recurringDao.deleteAll()
        walletDao.deleteAll()
        categoryDao.deleteAll()
        bookDao.deleteAll()
    }

    suspend fun clearAllAndResetDefaults() {
        database.withTransaction {
            clearAllTablesInternal()
            bookDao.insert(PennyTrackDatabase.defaultBook)
            categoryDao.insertAll(PennyTrackDatabase.defaultCategories)
            walletDao.insertAll(PennyTrackDatabase.defaultWallets)
        }
    }

    suspend fun loadDemoData(nowMillis: Long = System.currentTimeMillis()) {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val curMonth = cal.get(Calendar.MONTH) + 1
        val curYear = cal.get(Calendar.YEAR)
        fun daysAgo(days: Int): Long = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -days) }.timeInMillis
        fun daysAhead(days: Int): Long = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, days) }.timeInMillis

        val demoWallets = listOf(
            WalletEntity(id = 1, name = "HDFC Bank", type = WalletType.BANK_ACCOUNT, balance = 1_24_500.0, colorHex = 0xFF22D3EE, iconKey = "bank", isDefault = true, bookId = 1L),
            WalletEntity(id = 2, name = "UPI Lite", type = WalletType.UPI, balance = 8_420.0, colorHex = 0xFF10D9A0, iconKey = "upi", bookId = 1L),
            WalletEntity(id = 3, name = "Cash Wallet", type = WalletType.CASH, balance = 4_350.0, colorHex = 0xFFFBBF24, iconKey = "cash", bookId = 1L),
            WalletEntity(id = 4, name = "Paytm Wallet", type = WalletType.DIGITAL_WALLET, balance = 2_730.0, colorHex = 0xFFA78BFA, iconKey = "digital", bookId = 1L)
        )
        val demoTransactions = listOf(
            TransactionEntity(amount = 95_000.0, type = TransactionType.INCOME, categoryId = 8, categoryName = "Salary", walletId = 1, paymentMethod = PaymentMethod.BANK_TRANSFER, description = "Monthly Salary Credit", notes = "Tech Corp Payroll", timestamp = daysAgo(8), isFavorite = true, tagsCsv = "salary,payroll"),
            TransactionEntity(amount = 18_500.0, type = TransactionType.INCOME, categoryId = 10, categoryName = "Freelancing", walletId = 1, paymentMethod = PaymentMethod.UPI, description = "UI Design Sprint", notes = "Client milestone #2", timestamp = daysAgo(4), tagsCsv = "design"),
            TransactionEntity(amount = 18_000.0, type = TransactionType.EXPENSE, categoryId = 7, categoryName = "Bills", walletId = 1, paymentMethod = PaymentMethod.BANK_TRANSFER, description = "Apartment Rent", notes = "Monthly rent", timestamp = daysAgo(7), tagsCsv = "housing,fixed"),
            TransactionEntity(amount = 2_450.0, type = TransactionType.EXPENSE, categoryId = 7, categoryName = "Bills", walletId = 2, paymentMethod = PaymentMethod.UPI, description = "Electricity & Broadband", notes = "BESCOM + ACT Fibernet", timestamp = daysAgo(5)),
            TransactionEntity(amount = 1_680.0, type = TransactionType.EXPENSE, categoryId = 1, categoryName = "Food", walletId = 2, paymentMethod = PaymentMethod.UPI, description = "Blinkit Weekly Groceries", notes = "Vegetables, milk, fruits", timestamp = daysAgo(3), subcategoryName = "Groceries", isFavorite = true),
            TransactionEntity(amount = 840.0, type = TransactionType.EXPENSE, categoryId = 1, categoryName = "Food", walletId = 2, paymentMethod = PaymentMethod.UPI, description = "Swiggy Dinner Order", notes = "Paneer tikka & naan", timestamp = daysAgo(2), subcategoryName = "Dining"),
            TransactionEntity(amount = 4_299.0, type = TransactionType.EXPENSE, categoryId = 2, categoryName = "Shopping", walletId = 1, paymentMethod = PaymentMethod.DEBIT_CARD, description = "Amazon Headphones", notes = "Noise-cancelling earbuds", timestamp = daysAgo(2)),
            TransactionEntity(amount = 1_250.0, type = TransactionType.EXPENSE, categoryId = 3, categoryName = "Transport", walletId = 2, paymentMethod = PaymentMethod.UPI, description = "Petrol & Metro Card", notes = "Commute top-up", timestamp = daysAgo(1)),
            TransactionEntity(amount = 1_500.0, type = TransactionType.EXPENSE, categoryId = 6, categoryName = "Health", walletId = 4, paymentMethod = PaymentMethod.DIGITAL_WALLET, description = "Gym Membership", notes = "Monthly fitness renewal", timestamp = daysAgo(1)),
            TransactionEntity(amount = 650.0, type = TransactionType.EXPENSE, categoryId = 5, categoryName = "Entertainment", walletId = 3, paymentMethod = PaymentMethod.CASH, description = "IMAX Movie & Snacks", notes = "Weekend show", timestamp = daysAgo(0))
        )
        val demoBudgets = listOf(
            BudgetEntity(categoryId = null, categoryName = "Overall Monthly", limitAmount = 45_000.0, month = curMonth, year = curYear, alertThresholdPercent = 80, rolloverEnabled = true, carriedOverAmount = 2_500.0),
            BudgetEntity(categoryId = 1, categoryName = "Food", limitAmount = 6_000.0, month = curMonth, year = curYear, alertThresholdPercent = 80, rolloverEnabled = true, carriedOverAmount = 650.0),
            BudgetEntity(categoryId = 2, categoryName = "Shopping", limitAmount = 4_000.0, month = curMonth, year = curYear, alertThresholdPercent = 80),
            BudgetEntity(categoryId = 7, categoryName = "Bills", limitAmount = 22_000.0, month = curMonth, year = curYear, alertThresholdPercent = 85)
        )
        val demoGoals = listOf(
            SavingsGoalEntity(name = "Emergency Fund", targetAmount = 3_00_000.0, currentAmount = 1_85_000.0, targetDateMillis = daysAhead(180), iconKey = "shield", colorHex = 0xFF10D9A0),
            SavingsGoalEntity(name = "Leh-Ladakh Road Trip", targetAmount = 65_000.0, currentAmount = 42_000.0, targetDateMillis = daysAhead(90), iconKey = "flight", colorHex = 0xFF22D3EE)
        )
        val demoRecurring = listOf(
            RecurringTransactionEntity(title = "Apartment Rent", amount = 18_000.0, type = TransactionType.EXPENSE, categoryId = 7, categoryName = "Bills", walletId = 1, paymentMethod = PaymentMethod.BANK_TRANSFER, frequency = RecurringFrequency.MONTHLY, nextDueDateMillis = daysAhead(5), notes = "Due on 1st"),
            RecurringTransactionEntity(title = "Monthly Salary", amount = 95_000.0, type = TransactionType.INCOME, categoryId = 8, categoryName = "Salary", walletId = 1, paymentMethod = PaymentMethod.BANK_TRANSFER, frequency = RecurringFrequency.MONTHLY, nextDueDateMillis = daysAhead(22), notes = "Direct deposit")
        )
        val demoTemplates = listOf(
            TransactionTemplateEntity(bookId = 1L, title = "Morning Filter Coffee", amount = 80.0, type = TransactionType.EXPENSE, categoryId = 1, categoryName = "Food", walletId = 2, paymentMethod = PaymentMethod.UPI, tagsCsv = "coffee,daily", usageCount = 6),
            TransactionTemplateEntity(bookId = 1L, title = "Metro Commute Pass", amount = 250.0, type = TransactionType.EXPENSE, categoryId = 3, categoryName = "Transport", walletId = 2, paymentMethod = PaymentMethod.UPI, tagsCsv = "commute", usageCount = 4)
        )
        val demoSubs = listOf(
            SubscriptionEntity(bookId = 1L, name = "Spotify Duo", amount = 149.0, billingCycle = BillingCycle.MONTHLY, nextRenewalMillis = daysAhead(4), walletId = 2, paymentMethod = PaymentMethod.UPI, categoryName = "Entertainment"),
            SubscriptionEntity(bookId = 1L, name = "Cloud Storage", amount = 1_300.0, billingCycle = BillingCycle.YEARLY, nextRenewalMillis = daysAhead(42), walletId = 1, paymentMethod = PaymentMethod.DEBIT_CARD, categoryName = "Bills")
        )
        val demoLoans = listOf(
            LoanEmiEntity(bookId = 1L, name = "Car Loan", lenderName = "HDFC Bank", principalAmount = 4_50_000.0, annualInterestRate = 9.2, emiAmount = 14_350.0, totalInstallments = 36, remainingInstallments = 22, nextDueDateMillis = daysAhead(6), walletId = 1)
        )
        val demoDebts = listOf(
            DebtRecordEntity(bookId = 1L, personName = "Aarav", direction = DebtDirection.LENT, totalAmount = 5_000.0, remainingAmount = 3_000.0, dueDateMillis = daysAhead(10), notes = "Concert tickets")
        )
        val demoSavingsChallenges = listOf(
            SavingsChallengeEntity(bookId = 1L, title = "30-Day ₹500 Jar", durationType = ChallengeDurationType.THIRTY_DAYS, targetAmount = 15_000.0, stepAmount = 500.0, totalSteps = 30, completedSteps = 8, currentAmount = 4_000.0, startDateMillis = daysAgo(8), endDateMillis = daysAhead(22))
        )
        val demoSpendingChallenges = listOf(
            SpendingChallengeEntity(bookId = 1L, title = "10 No-Spend Days", type = SpendingChallengeType.NO_SPEND_DAYS, targetAmount = 0.0, targetDays = 10, startDateMillis = daysAgo(12), endDateMillis = daysAhead(18))
        )
        val demoNetWorth = listOf(
            NetWorthItemEntity(bookId = 1L, name = "Bank & Liquid Cash", category = NetWorthCategory.CASH, amount = 1_40_000.0),
            NetWorthItemEntity(bookId = 1L, name = "Index Mutual Funds", category = NetWorthCategory.INVESTMENTS, amount = 4_20_000.0),
            NetWorthItemEntity(bookId = 1L, name = "Car Loan Principal", category = NetWorthCategory.OUTSTANDING_EMI, amount = 2_75_000.0)
        )
        val demoSnapshots = listOf(
            NetWorthSnapshotEntity(bookId = 1L, month = if (curMonth == 1) 12 else curMonth - 1, year = if (curMonth == 1) curYear - 1 else curYear, totalAssets = 5_10_000.0, totalLiabilities = 2_89_000.0, netWorth = 2_21_000.0),
            NetWorthSnapshotEntity(bookId = 1L, month = curMonth, year = curYear, totalAssets = 5_60_000.0, totalLiabilities = 2_75_000.0, netWorth = 2_85_000.0)
        )
        val demoSplit = SplitExpenseEntity(id = 1L, bookId = 1L, title = "Weekend Goa Dinner", totalAmount = 3_600.0, paidBy = "You", categoryName = "Food", dateMillis = daysAgo(2), isEqualSplit = true)
        val demoSplitParts = listOf(
            SplitParticipantEntity(splitExpenseId = 1L, personName = "You", shareAmount = 1_200.0, sharePercent = 33.33, paidAmount = 1_200.0, isSettled = true),
            SplitParticipantEntity(splitExpenseId = 1L, personName = "Riya", shareAmount = 1_200.0, sharePercent = 33.33, paidAmount = 0.0, isSettled = false),
            SplitParticipantEntity(splitExpenseId = 1L, personName = "Kabir", shareAmount = 1_200.0, sharePercent = 33.34, paidAmount = 1_200.0, isSettled = true)
        )

        database.withTransaction {
            clearAllTablesInternal()
            bookDao.insert(PennyTrackDatabase.defaultBook)
            categoryDao.insertAll(PennyTrackDatabase.defaultCategories)
            walletDao.insertAll(demoWallets)
            transactionDao.insertAll(demoTransactions)
            budgetDao.insertAll(demoBudgets)
            goalDao.insertAll(demoGoals)
            recurringDao.insertAll(demoRecurring)
            database.transactionTemplateDao().insertAll(demoTemplates)
            database.subscriptionDao().insertAll(demoSubs)
            database.loanEmiDao().insertLoans(demoLoans)
            database.debtDao().insertDebts(demoDebts)
            database.savingsChallengeDao().insertAll(demoSavingsChallenges)
            database.spendingChallengeDao().insertAll(demoSpendingChallenges)
            database.netWorthDao().insertItems(demoNetWorth)
            database.netWorthDao().insertSnapshots(demoSnapshots)
            database.splitExpenseDao().insertExpenses(listOf(demoSplit))
            database.splitExpenseDao().insertParticipants(demoSplitParts)
            database.debtDao().insertPayments(listOf(DebtPaymentEntity(debtId = 1L, amount = 2_000.0, paidAtMillis = daysAgo(1), note = "Partial UPI return")))
        }
    }
}
