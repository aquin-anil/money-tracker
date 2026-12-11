package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.BudgetEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.PennyTrackDatabase
import com.example.data.local.RecurringTransactionEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.WalletEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.RecurringFrequency
import com.example.data.model.TransactionType
import com.example.data.model.WalletType
import com.example.domain.CurrencyFormatter
import com.example.domain.ExportManager
import com.example.domain.ExportManager.toEntities
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class PennyTrackRepository(private val database: PennyTrackDatabase) {

    private val walletDao = database.walletDao()
    private val categoryDao = database.categoryDao()
    private val transactionDao = database.transactionDao()
    private val budgetDao = database.budgetDao()
    private val goalDao = database.savingsGoalDao()
    private val recurringDao = database.recurringTransactionDao()

    val wallets: Flow<List<WalletEntity>> = walletDao.observeAll()
    val categories: Flow<List<CategoryEntity>> = categoryDao.observeAll()
    val transactions: Flow<List<TransactionEntity>> = transactionDao.observeAll()
    val budgets: Flow<List<BudgetEntity>> = budgetDao.observeAll()
    val savingsGoals: Flow<List<SavingsGoalEntity>> = goalDao.observeAll()
    val recurringTransactions: Flow<List<RecurringTransactionEntity>> = recurringDao.observeAll()

    fun observeWalletTransactions(walletId: Long): Flow<List<TransactionEntity>> =
        transactionDao.observeByWallet(walletId)

    suspend fun ensureSeeded() {
        database.withTransaction {
            if (categoryDao.getAllOnce().isEmpty()) {
                categoryDao.insertAll(PennyTrackDatabase.defaultCategories)
            }
            if (walletDao.getAllOnce().isEmpty()) {
                walletDao.insertAll(PennyTrackDatabase.defaultWallets)
            }
        }
    }

    suspend fun addTransaction(transaction: TransactionEntity): Long {
        val cleanAmount = CurrencyFormatter.roundAmount(transaction.amount)
        val cleanTx = transaction.copy(amount = cleanAmount)
        return database.withTransaction {
            val id = transactionDao.insert(cleanTx)
            val delta = if (cleanTx.type == TransactionType.INCOME) cleanAmount else -cleanAmount
            walletDao.adjustBalance(cleanTx.walletId, delta)
            id
        }
    }

    suspend fun updateTransaction(updated: TransactionEntity) {
        val cleanAmount = CurrencyFormatter.roundAmount(updated.amount)
        val cleanTx = updated.copy(amount = cleanAmount)
        database.withTransaction {
            val previous = transactionDao.getById(cleanTx.id)
            if (previous != null) {
                val revertDelta = if (previous.type == TransactionType.INCOME) -previous.amount else previous.amount
                walletDao.adjustBalance(previous.walletId, revertDelta)
            }
            transactionDao.update(cleanTx)
            val applyDelta = if (cleanTx.type == TransactionType.INCOME) cleanAmount else -cleanAmount
            walletDao.adjustBalance(cleanTx.walletId, applyDelta)
        }
    }

    suspend fun deleteTransaction(transaction: TransactionEntity) {
        database.withTransaction {
            transactionDao.delete(transaction)
            val revertDelta = if (transaction.type == TransactionType.INCOME) -transaction.amount else transaction.amount
            walletDao.adjustBalance(transaction.walletId, revertDelta)
        }
    }

    suspend fun upsertWallet(wallet: WalletEntity): Long {
        val clean = wallet.copy(balance = CurrencyFormatter.roundAmount(wallet.balance))
        return if (clean.id == 0L) walletDao.insert(clean) else {
            walletDao.update(clean)
            clean.id
        }
    }

    suspend fun deleteWallet(wallet: WalletEntity) {
        walletDao.delete(wallet)
    }

    suspend fun upsertBudget(budget: BudgetEntity): Long {
        val clean = budget.copy(limitAmount = CurrencyFormatter.roundAmount(budget.limitAmount))
        return if (clean.id == 0L) budgetDao.insert(clean) else {
            budgetDao.update(clean)
            clean.id
        }
    }

    suspend fun deleteBudget(budget: BudgetEntity) {
        budgetDao.delete(budget)
    }

    suspend fun upsertSavingsGoal(goal: SavingsGoalEntity): Long {
        val target = CurrencyFormatter.roundAmount(goal.targetAmount)
        val current = CurrencyFormatter.roundAmount(goal.currentAmount)
        val clean = goal.copy(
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
        database.withTransaction {
            val goal = goalDao.getById(goalId) ?: return@withTransaction
            val newAmount = CurrencyFormatter.roundAmount(goal.currentAmount + cleanAmount)
            val completed = newAmount >= goal.targetAmount
            goalDao.update(goal.copy(currentAmount = newAmount, isCompleted = completed))

            if (deductFromWalletId != null) {
                walletDao.adjustBalance(deductFromWalletId, -cleanAmount)
                val otherCat = categoryDao.getAllOnce().find { it.name.equals("Other", true) }
                transactionDao.insert(
                    TransactionEntity(
                        amount = cleanAmount,
                        type = TransactionType.EXPENSE,
                        categoryId = otherCat?.id ?: 11L,
                        categoryName = "Savings Goal",
                        walletId = deductFromWalletId,
                        paymentMethod = PaymentMethod.BANK_TRANSFER,
                        description = "Saved for ${goal.name}",
                        notes = "Goal contribution",
                        timestamp = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    suspend fun deleteSavingsGoal(goal: SavingsGoalEntity) {
        goalDao.delete(goal)
    }

    suspend fun upsertRecurring(item: RecurringTransactionEntity): Long {
        val clean = item.copy(amount = CurrencyFormatter.roundAmount(item.amount))
        return if (clean.id == 0L) recurringDao.insert(clean) else {
            recurringDao.update(clean)
            clean.id
        }
    }

    suspend fun deleteRecurring(item: RecurringTransactionEntity) {
        recurringDao.delete(item)
    }

    suspend fun executeRecurringNow(item: RecurringTransactionEntity) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val tx = TransactionEntity(
                amount = item.amount,
                type = item.type,
                categoryId = item.categoryId,
                categoryName = item.categoryName,
                walletId = item.walletId,
                paymentMethod = item.paymentMethod,
                description = item.title,
                notes = item.notes.ifBlank { "Recurring (${item.frequency.label})" },
                timestamp = now,
                recurringId = item.id
            )
            transactionDao.insert(tx)
            val delta = if (item.type == TransactionType.INCOME) item.amount else -item.amount
            walletDao.adjustBalance(item.walletId, delta)
            recurringDao.update(
                item.copy(
                    nextDueDateMillis = computeNextDueDate(item.nextDueDateMillis.coerceAtLeast(now), item.frequency),
                    lastExecutedMillis = now
                )
            )
        }
    }

    suspend fun processDueRecurring(nowMillis: Long = System.currentTimeMillis()): Int {
        val dueList = recurringDao.getDueRecurring(nowMillis)
        var processed = 0
        for (item in dueList) {
            executeRecurringNow(item)
            processed++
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
            recurring = recurringDao.getAllOnce()
        )
    }

    suspend fun restoreFromBackupJson(json: String): Result<Int> {
        val parsed = ExportManager.parseBackup(json)
        if (parsed.isFailure) return Result.failure(parsed.exceptionOrNull()!!)
        val bundle = parsed.getOrThrow().toEntities()

        database.withTransaction {
            transactionDao.deleteAll()
            budgetDao.deleteAll()
            goalDao.deleteAll()
            recurringDao.deleteAll()
            walletDao.deleteAll()
            categoryDao.deleteAll()

            categoryDao.insertAll(bundle.categories.ifEmpty { PennyTrackDatabase.defaultCategories })
            walletDao.insertAll(bundle.wallets.ifEmpty { PennyTrackDatabase.defaultWallets })
            if (bundle.transactions.isNotEmpty()) transactionDao.insertAll(bundle.transactions)
            if (bundle.budgets.isNotEmpty()) budgetDao.insertAll(bundle.budgets)
            if (bundle.goals.isNotEmpty()) goalDao.insertAll(bundle.goals)
            if (bundle.recurring.isNotEmpty()) recurringDao.insertAll(bundle.recurring)
        }
        return Result.success(bundle.transactions.size)
    }

    suspend fun clearAllAndResetDefaults() {
        database.withTransaction {
            transactionDao.deleteAll()
            budgetDao.deleteAll()
            goalDao.deleteAll()
            recurringDao.deleteAll()
            walletDao.deleteAll()
            categoryDao.deleteAll()
            categoryDao.insertAll(PennyTrackDatabase.defaultCategories)
            walletDao.insertAll(PennyTrackDatabase.defaultWallets)
        }
    }

    suspend fun loadDemoData(nowMillis: Long = System.currentTimeMillis()) {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val curMonth = cal.get(Calendar.MONTH) + 1
        val curYear = cal.get(Calendar.YEAR)

        fun daysAgo(days: Int): Long = (cal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -days)
        }.timeInMillis

        fun daysAhead(days: Int): Long = (cal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, days)
        }.timeInMillis

        val demoWallets = listOf(
            WalletEntity(id = 1, name = "HDFC Bank", type = WalletType.BANK_ACCOUNT, balance = 1_24_500.0, colorHex = 0xFF22D3EE, iconKey = "bank", isDefault = true),
            WalletEntity(id = 2, name = "UPI Lite", type = WalletType.UPI, balance = 8_420.0, colorHex = 0xFF10D9A0, iconKey = "upi"),
            WalletEntity(id = 3, name = "Cash Wallet", type = WalletType.CASH, balance = 4_350.0, colorHex = 0xFFFBBF24, iconKey = "cash"),
            WalletEntity(id = 4, name = "Paytm Wallet", type = WalletType.DIGITAL_WALLET, balance = 2_730.0, colorHex = 0xFFA78BFA, iconKey = "digital")
        )

        val demoTransactions = listOf(
            // Current month income
            TransactionEntity(amount = 95_000.0, type = TransactionType.INCOME, categoryId = 8, categoryName = "Salary", walletId = 1, paymentMethod = PaymentMethod.BANK_TRANSFER, description = "Monthly Salary Credit", notes = "Tech Corp Payroll", timestamp = daysAgo(8)),
            TransactionEntity(amount = 18_500.0, type = TransactionType.INCOME, categoryId = 10, categoryName = "Freelancing", walletId = 1, paymentMethod = PaymentMethod.UPI, description = "UI Design Sprint", notes = "Client milestone #2", timestamp = daysAgo(4)),
            // Current month expenses
            TransactionEntity(amount = 18_000.0, type = TransactionType.EXPENSE, categoryId = 7, categoryName = "Bills", walletId = 1, paymentMethod = PaymentMethod.BANK_TRANSFER, description = "Apartment Rent", notes = "Monthly rent", timestamp = daysAgo(7)),
            TransactionEntity(amount = 2_450.0, type = TransactionType.EXPENSE, categoryId = 7, categoryName = "Bills", walletId = 2, paymentMethod = PaymentMethod.UPI, description = "Electricity & Broadband", notes = "BESCOM + ACT Fibernet", timestamp = daysAgo(5)),
            TransactionEntity(amount = 1_680.0, type = TransactionType.EXPENSE, categoryId = 1, categoryName = "Food", walletId = 2, paymentMethod = PaymentMethod.UPI, description = "Blinkit Weekly Groceries", notes = "Vegetables, milk, fruits", timestamp = daysAgo(3)),
            TransactionEntity(amount = 840.0, type = TransactionType.EXPENSE, categoryId = 1, categoryName = "Food", walletId = 2, paymentMethod = PaymentMethod.UPI, description = "Swiggy Dinner Order", notes = "Paneer tikka & naan", timestamp = daysAgo(2)),
            TransactionEntity(amount = 4_299.0, type = TransactionType.EXPENSE, categoryId = 2, categoryName = "Shopping", walletId = 1, paymentMethod = PaymentMethod.DEBIT_CARD, description = "Amazon Headphones", notes = "Noise-cancelling earbuds", timestamp = daysAgo(2)),
            TransactionEntity(amount = 1_250.0, type = TransactionType.EXPENSE, categoryId = 3, categoryName = "Transport", walletId = 2, paymentMethod = PaymentMethod.UPI, description = "Petrol & Metro Card", notes = "Commute top-up", timestamp = daysAgo(1)),
            TransactionEntity(amount = 1_500.0, type = TransactionType.EXPENSE, categoryId = 6, categoryName = "Health", walletId = 4, paymentMethod = PaymentMethod.DIGITAL_WALLET, description = "Gym Membership", notes = "Monthly fitness renewal", timestamp = daysAgo(1)),
            TransactionEntity(amount = 650.0, type = TransactionType.EXPENSE, categoryId = 5, categoryName = "Entertainment", walletId = 3, paymentMethod = PaymentMethod.CASH, description = "IMAX Movie & Snacks", notes = "Weekend show", timestamp = daysAgo(0)),
            // Previous month for trend & anomaly comparisons
            TransactionEntity(amount = 95_000.0, type = TransactionType.INCOME, categoryId = 8, categoryName = "Salary", walletId = 1, paymentMethod = PaymentMethod.BANK_TRANSFER, description = "Previous Month Salary", notes = "Payroll", timestamp = daysAgo(38)),
            TransactionEntity(amount = 18_000.0, type = TransactionType.EXPENSE, categoryId = 7, categoryName = "Bills", walletId = 1, paymentMethod = PaymentMethod.BANK_TRANSFER, description = "Apartment Rent", notes = "Previous month", timestamp = daysAgo(36)),
            TransactionEntity(amount = 5_200.0, type = TransactionType.EXPENSE, categoryId = 1, categoryName = "Food", walletId = 2, paymentMethod = PaymentMethod.UPI, description = "Monthly Groceries & Dining", notes = "Consolidated", timestamp = daysAgo(34)),
            TransactionEntity(amount = 2_100.0, type = TransactionType.EXPENSE, categoryId = 2, categoryName = "Shopping", walletId = 1, paymentMethod = PaymentMethod.UPI, description = "Myntra Apparel", notes = "Office wear", timestamp = daysAgo(32)),
            TransactionEntity(amount = 2_400.0, type = TransactionType.EXPENSE, categoryId = 4, categoryName = "Education", walletId = 1, paymentMethod = PaymentMethod.DEBIT_CARD, description = "Kotlin Architecture Book", notes = "Upskilling", timestamp = daysAgo(31)),
            TransactionEntity(amount = 92_000.0, type = TransactionType.INCOME, categoryId = 8, categoryName = "Salary", walletId = 1, paymentMethod = PaymentMethod.BANK_TRANSFER, description = "Salary Credit", notes = "Payroll", timestamp = daysAgo(68)),
            TransactionEntity(amount = 26_500.0, type = TransactionType.EXPENSE, categoryId = 7, categoryName = "Bills", walletId = 1, paymentMethod = PaymentMethod.BANK_TRANSFER, description = "Rent & Utilities", notes = "Monthly bills", timestamp = daysAgo(65))
        )

        val demoBudgets = listOf(
            BudgetEntity(categoryId = null, categoryName = "Overall Monthly", limitAmount = 45_000.0, month = curMonth, year = curYear, alertThresholdPercent = 80),
            BudgetEntity(categoryId = 1, categoryName = "Food", limitAmount = 6_000.0, month = curMonth, year = curYear, alertThresholdPercent = 80),
            BudgetEntity(categoryId = 2, categoryName = "Shopping", limitAmount = 4_000.0, month = curMonth, year = curYear, alertThresholdPercent = 80),
            BudgetEntity(categoryId = 7, categoryName = "Bills", limitAmount = 22_000.0, month = curMonth, year = curYear, alertThresholdPercent = 85)
        )

        val demoGoals = listOf(
            SavingsGoalEntity(name = "Emergency Fund", targetAmount = 3_00_000.0, currentAmount = 1_85_000.0, targetDateMillis = daysAhead(180), iconKey = "shield", colorHex = 0xFF10D9A0),
            SavingsGoalEntity(name = "Leh-Ladakh Road Trip", targetAmount = 65_000.0, currentAmount = 42_000.0, targetDateMillis = daysAhead(90), iconKey = "flight", colorHex = 0xFF22D3EE),
            SavingsGoalEntity(name = "New Laptop Fund", targetAmount = 1_20_000.0, currentAmount = 1_20_000.0, targetDateMillis = daysAgo(5), iconKey = "laptop", colorHex = 0xFFA78BFA, isCompleted = true)
        )

        val demoRecurring = listOf(
            RecurringTransactionEntity(title = "Apartment Rent", amount = 18_000.0, type = TransactionType.EXPENSE, categoryId = 7, categoryName = "Bills", walletId = 1, paymentMethod = PaymentMethod.BANK_TRANSFER, frequency = RecurringFrequency.MONTHLY, nextDueDateMillis = daysAhead(5), notes = "Due on 1st"),
            RecurringTransactionEntity(title = "Broadband & Mobile", amount = 1_299.0, type = TransactionType.EXPENSE, categoryId = 7, categoryName = "Bills", walletId = 2, paymentMethod = PaymentMethod.UPI, frequency = RecurringFrequency.MONTHLY, nextDueDateMillis = daysAhead(3), notes = "Auto-reminder"),
            RecurringTransactionEntity(title = "Monthly Salary", amount = 95_000.0, type = TransactionType.INCOME, categoryId = 8, categoryName = "Salary", walletId = 1, paymentMethod = PaymentMethod.BANK_TRANSFER, frequency = RecurringFrequency.MONTHLY, nextDueDateMillis = daysAhead(22), notes = "Direct deposit")
        )

        database.withTransaction {
            transactionDao.deleteAll()
            budgetDao.deleteAll()
            goalDao.deleteAll()
            recurringDao.deleteAll()
            walletDao.deleteAll()
            categoryDao.deleteAll()

            categoryDao.insertAll(PennyTrackDatabase.defaultCategories)
            walletDao.insertAll(demoWallets)
            transactionDao.insertAll(demoTransactions)
            budgetDao.insertAll(demoBudgets)
            goalDao.insertAll(demoGoals)
            recurringDao.insertAll(demoRecurring)
        }
    }
}
