package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.CategoryEntity
import com.example.data.local.DebtPaymentEntity
import com.example.data.local.DebtRecordEntity
import com.example.data.local.FinancialBookEntity
import com.example.data.local.LoanEmiEntity
import com.example.data.local.LoanPaymentEntity
import com.example.data.local.NetWorthItemEntity
import com.example.data.local.NetWorthSnapshotEntity
import com.example.data.local.PennyTrackDatabase
import com.example.data.local.SavingsChallengeEntity
import com.example.data.local.SpendingChallengeEntity
import com.example.data.local.SplitExpenseEntity
import com.example.data.local.SplitParticipantEntity
import com.example.data.local.SubcategoryEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionTemplateEntity
import com.example.data.model.BillingCycle
import com.example.data.model.BookType
import com.example.data.model.DebtDirection
import com.example.data.model.NetWorthCategory
import com.example.data.model.SubscriptionStatus
import com.example.data.model.TransactionType
import com.example.domain.CurrencyFormatter
import com.example.domain.LoanAmortizationCalculator
import com.example.domain.NetWorthCalculator
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

data class SplitPartInput(
    val categoryId: Long,
    val categoryName: String,
    val subcategoryName: String = "",
    val amount: Double,
    val description: String
)

data class SplitParticipantInput(
    val personName: String,
    val shareAmount: Double,
    val sharePercent: Double,
    val isPayer: Boolean = false
)

class AdvancedFinanceRepository(private val database: PennyTrackDatabase) {

    private val bookDao = database.financialBookDao()
    private val categoryDao = database.categoryDao()
    private val subcategoryDao = database.subcategoryDao()
    private val templateDao = database.transactionTemplateDao()
    private val walletDao = database.walletDao()
    private val txDao = database.transactionDao()
    private val budgetDao = database.budgetDao()
    private val goalDao = database.savingsGoalDao()
    private val recurringDao = database.recurringTransactionDao()
    private val splitDao = database.splitExpenseDao()
    private val savingsChallengeDao = database.savingsChallengeDao()
    private val subscriptionDao = database.subscriptionDao()
    private val debtDao = database.debtDao()
    private val loanDao = database.loanEmiDao()
    private val spendingChallengeDao = database.spendingChallengeDao()
    private val netWorthDao = database.netWorthDao()

    val books: Flow<List<FinancialBookEntity>> = bookDao.observeAll()
    val allSplitParticipants: Flow<List<SplitParticipantEntity>> = splitDao.observeAllParticipants()
    val allDebtPayments: Flow<List<DebtPaymentEntity>> = debtDao.observeAllPayments()
    val allLoanPayments: Flow<List<LoanPaymentEntity>> = loanDao.observeAllPayments()

    fun observeSubcategories(bookId: Long): Flow<List<SubcategoryEntity>> = subcategoryDao.observeByBook(bookId)
    fun observeTemplates(bookId: Long): Flow<List<TransactionTemplateEntity>> = templateDao.observeByBook(bookId)
    fun observeSplitExpenses(bookId: Long): Flow<List<SplitExpenseEntity>> = splitDao.observeByBook(bookId)
    fun observeSavingsChallenges(bookId: Long): Flow<List<SavingsChallengeEntity>> = savingsChallengeDao.observeByBook(bookId)
    fun observeSubscriptions(bookId: Long): Flow<List<SubscriptionEntity>> = subscriptionDao.observeByBook(bookId)
    fun observeDebts(bookId: Long): Flow<List<DebtRecordEntity>> = debtDao.observeByBook(bookId)
    fun observeLoans(bookId: Long): Flow<List<LoanEmiEntity>> = loanDao.observeByBook(bookId)
    fun observeSpendingChallenges(bookId: Long): Flow<List<SpendingChallengeEntity>> = spendingChallengeDao.observeByBook(bookId)
    fun observeNetWorthItems(bookId: Long): Flow<List<NetWorthItemEntity>> = netWorthDao.observeItemsByBook(bookId)
    fun observeNetWorthSnapshots(bookId: Long): Flow<List<NetWorthSnapshotEntity>> = netWorthDao.observeSnapshotsByBook(bookId)

    // ---- Financial Books ----

    suspend fun createBook(name: String, type: BookType, colorHex: Long, iconKey: String): Long {
        return database.withTransaction {
            val id = bookDao.insert(
                FinancialBookEntity(
                    name = name.trim().ifBlank { type.label },
                    type = type,
                    colorHex = colorHex,
                    iconKey = iconKey,
                    isDefault = false
                )
            )
            categoryDao.insertAll(PennyTrackDatabase.defaultCategoriesForBook(id))
            walletDao.insertAll(PennyTrackDatabase.defaultWalletsForBook(id))
            id
        }
    }

    suspend fun updateBook(book: FinancialBookEntity) {
        bookDao.update(book.copy(name = book.name.trim().ifBlank { book.type.label }))
    }

    suspend fun deleteBook(book: FinancialBookEntity): Boolean {
        return database.withTransaction {
            val all = bookDao.getAllOnce()
            if (all.size <= 1 || book.isDefault) return@withTransaction false
            val bid = book.id
            txDao.deleteByBook(bid)
            budgetDao.deleteByBook(bid)
            goalDao.deleteByBook(bid)
            recurringDao.deleteByBook(bid)
            subcategoryDao.deleteByBook(bid)
            templateDao.deleteByBook(bid)
            splitDao.deleteParticipantsByBook(bid)
            splitDao.deleteByBook(bid)
            savingsChallengeDao.deleteByBook(bid)
            subscriptionDao.deleteByBook(bid)
            debtDao.deletePaymentsByBook(bid)
            debtDao.deleteByBook(bid)
            loanDao.deletePaymentsByBook(bid)
            loanDao.deleteByBook(bid)
            spendingChallengeDao.deleteByBook(bid)
            netWorthDao.deleteItemsByBook(bid)
            netWorthDao.deleteSnapshotsByBook(bid)
            walletDao.deleteByBook(bid)
            categoryDao.deleteByBook(bid)
            bookDao.delete(book)
            true
        }
    }

    // ---- Custom Categories & Subcategories ----

    suspend fun upsertCategory(category: CategoryEntity): Long {
        val clean = category.copy(name = category.name.trim().ifBlank { "Custom Category" })
        return if (clean.id == 0L) categoryDao.insert(clean) else {
            categoryDao.update(clean)
            clean.id
        }
    }

    suspend fun deleteCategory(category: CategoryEntity): Boolean {
        if (category.isDefault) return false
        return database.withTransaction {
            val fallback = categoryDao.getByBookOnce(category.bookId)
                .firstOrNull { it.id != category.id && it.type == category.type }
                ?: categoryDao.getByBookOnce(category.bookId).firstOrNull { it.id != category.id }
            if (fallback != null) {
                txDao.reassignCategory(category.id, fallback.id, fallback.name)
            }
            categoryDao.delete(category)
            true
        }
    }

    suspend fun addSubcategory(bookId: Long, categoryId: Long, name: String): Long {
        return subcategoryDao.insert(
            SubcategoryEntity(bookId = bookId, categoryId = categoryId, name = name.trim().ifBlank { "General" })
        )
    }

    suspend fun deleteSubcategory(item: SubcategoryEntity) = subcategoryDao.delete(item)

    // ---- Templates & Split Category Transactions ----

    suspend fun upsertTemplate(template: TransactionTemplateEntity): Long {
        val clean = template.copy(
            title = template.title.trim().ifBlank { template.categoryName },
            amount = CurrencyFormatter.roundAmount(template.amount)
        )
        return if (clean.id == 0L) templateDao.insert(clean) else {
            templateDao.update(clean)
            clean.id
        }
    }

    suspend fun deleteTemplate(template: TransactionTemplateEntity) = templateDao.delete(template)

    suspend fun postFromTemplate(template: TransactionTemplateEntity): Long {
        return database.withTransaction {
            val cleanAmount = CurrencyFormatter.roundAmount(template.amount)
            val txId = txDao.insert(
                TransactionEntity(
                    amount = cleanAmount,
                    type = template.type,
                    categoryId = template.categoryId,
                    categoryName = template.categoryName,
                    walletId = template.walletId,
                    paymentMethod = template.paymentMethod,
                    description = template.title,
                    notes = template.notes,
                    timestamp = System.currentTimeMillis(),
                    bookId = template.bookId,
                    subcategoryName = template.subcategoryName,
                    tagsCsv = template.tagsCsv,
                    isFavorite = template.isFavorite
                )
            )
            val wallet = walletDao.getById(template.walletId)
            if (wallet != null) {
                val delta = if (template.type == TransactionType.INCOME) cleanAmount else -cleanAmount
                walletDao.setBalance(wallet.id, CurrencyFormatter.addAmounts(wallet.balance, delta))
            }
            templateDao.update(template.copy(usageCount = template.usageCount + 1))
            txId
        }
    }

    suspend fun toggleTransactionFavorite(tx: TransactionEntity) {
        txDao.update(tx.copy(isFavorite = !tx.isFavorite))
    }

    suspend fun addSplitCategoryTransaction(
        bookId: Long,
        type: TransactionType,
        walletId: Long,
        paymentMethod: com.example.data.model.PaymentMethod,
        baseDescription: String,
        notes: String,
        tagsCsv: String,
        timestamp: Long,
        attachmentPath: String?,
        parts: List<SplitPartInput>
    ): Long {
        require(parts.isNotEmpty()) { "At least one split category item is required" }
        val groupId = System.currentTimeMillis()
        return database.withTransaction {
            var totalSum = 0.0
            parts.forEachIndexed { idx, part ->
                val amt = CurrencyFormatter.roundAmount(part.amount)
                require(amt > 0.0) { "Split amount must be positive" }
                totalSum = CurrencyFormatter.addAmounts(totalSum, amt)
                txDao.insert(
                    TransactionEntity(
                        amount = amt,
                        type = type,
                        categoryId = part.categoryId,
                        categoryName = part.categoryName,
                        walletId = walletId,
                        paymentMethod = paymentMethod,
                        description = part.description.trim().ifBlank { baseDescription.ifBlank { part.categoryName } },
                        notes = notes.trim(),
                        timestamp = timestamp,
                        bookId = bookId,
                        subcategoryName = part.subcategoryName,
                        tagsCsv = tagsCsv,
                        attachmentPath = attachmentPath,
                        splitGroupId = groupId,
                        splitPartLabel = "Part ${idx + 1}/${parts.size}"
                    )
                )
            }
            val wallet = walletDao.getById(walletId)
            if (wallet != null) {
                val delta = if (type == TransactionType.INCOME) totalSum else -totalSum
                walletDao.setBalance(wallet.id, CurrencyFormatter.addAmounts(wallet.balance, delta))
            }
            groupId
        }
    }

    // ---- Split Expenses Between People ----

    suspend fun createSplitExpense(
        expense: SplitExpenseEntity,
        participants: List<SplitParticipantInput>
    ): Long {
        return database.withTransaction {
            val allSettled = participants.all { it.isPayer || it.shareAmount <= 0.0 }
            val expenseId = splitDao.insertExpense(
                expense.copy(
                    totalAmount = CurrencyFormatter.roundAmount(expense.totalAmount),
                    isSettled = allSettled
                )
            )
            val entities = participants.map { p ->
                val share = CurrencyFormatter.roundAmount(p.shareAmount)
                SplitParticipantEntity(
                    splitExpenseId = expenseId,
                    personName = p.personName.trim().ifBlank { "Friend" },
                    shareAmount = share,
                    sharePercent = CurrencyFormatter.roundAmount(p.sharePercent),
                    paidAmount = if (p.isPayer) share else 0.0,
                    isSettled = p.isPayer,
                    settledAtMillis = if (p.isPayer) System.currentTimeMillis() else null
                )
            }
            splitDao.insertParticipants(entities)
            expenseId
        }
    }

    suspend fun settleSplitParticipant(participantId: Long) {
        database.withTransaction {
            val p = splitDao.getParticipantById(participantId) ?: return@withTransaction
            splitDao.updateParticipant(
                p.copy(
                    paidAmount = p.shareAmount,
                    isSettled = true,
                    settledAtMillis = System.currentTimeMillis()
                )
            )
            val all = splitDao.getParticipantsForExpense(p.splitExpenseId)
            val allSettled = all.all { it.isSettled }
            val parent = splitDao.getExpenseById(p.splitExpenseId) ?: return@withTransaction
            splitDao.updateExpense(parent.copy(isSettled = allSettled))
        }
    }

    suspend fun deleteSplitExpense(expense: SplitExpenseEntity) {
        database.withTransaction {
            splitDao.deleteParticipantsForExpense(expense.id)
            splitDao.deleteExpense(expense)
        }
    }

    // ---- Savings Challenges ----

    suspend fun upsertSavingsChallenge(item: SavingsChallengeEntity): Long {
        val clean = item.copy(
            title = item.title.trim().ifBlank { "Savings Challenge" },
            targetAmount = CurrencyFormatter.roundAmount(item.targetAmount),
            stepAmount = CurrencyFormatter.roundAmount(item.stepAmount),
            currentAmount = CurrencyFormatter.roundAmount(item.currentAmount)
        )
        return if (clean.id == 0L) savingsChallengeDao.insert(clean) else {
            savingsChallengeDao.update(clean)
            clean.id
        }
    }

    suspend fun completeSavingsChallengeStep(challengeId: Long, customDeposit: Double? = null) {
        database.withTransaction {
            val item = savingsChallengeDao.getById(challengeId) ?: return@withTransaction
            val deposit = CurrencyFormatter.roundAmount(customDeposit ?: item.stepAmount)
            val nextAmount = CurrencyFormatter.addAmounts(item.currentAmount, deposit)
            val nextSteps = (item.completedSteps + 1).coerceAtMost(item.totalSteps.coerceAtLeast(1))
            val done = nextAmount >= item.targetAmount || nextSteps >= item.totalSteps
            savingsChallengeDao.update(
                item.copy(
                    completedSteps = nextSteps,
                    currentAmount = nextAmount,
                    isCompleted = done,
                    completedAtMillis = if (done) System.currentTimeMillis() else item.completedAtMillis
                )
            )
        }
    }

    suspend fun deleteSavingsChallenge(item: SavingsChallengeEntity) = savingsChallengeDao.delete(item)

    // ---- Subscriptions ----

    suspend fun upsertSubscription(item: SubscriptionEntity): Long {
        val clean = item.copy(
            name = item.name.trim().ifBlank { "Subscription" },
            amount = CurrencyFormatter.roundAmount(item.amount)
        )
        return if (clean.id == 0L) subscriptionDao.insert(clean) else {
            subscriptionDao.update(clean)
            clean.id
        }
    }

    suspend fun markSubscriptionRenewed(sub: SubscriptionEntity) {
        val cleanAmount = CurrencyFormatter.roundAmount(sub.amount)
        database.withTransaction {
            val cats = categoryDao.getByBookOnce(sub.bookId)
            val billsCat = cats.find { it.name.equals(sub.categoryName, true) }
                ?: cats.find { it.name.equals("Bills", true) }
                ?: cats.firstOrNull()
            txDao.insert(
                TransactionEntity(
                    amount = cleanAmount,
                    type = TransactionType.EXPENSE,
                    categoryId = billsCat?.id ?: 7L,
                    categoryName = billsCat?.name ?: sub.categoryName,
                    walletId = sub.walletId,
                    paymentMethod = sub.paymentMethod,
                    description = "${sub.name} (${sub.billingCycle.label})",
                    notes = "Subscription renewal",
                    timestamp = System.currentTimeMillis(),
                    bookId = sub.bookId
                )
            )
            val wallet = walletDao.getById(sub.walletId)
            if (wallet != null) {
                walletDao.setBalance(wallet.id, CurrencyFormatter.subtractAmounts(wallet.balance, cleanAmount))
            }
            val nextCal = Calendar.getInstance().apply {
                timeInMillis = sub.nextRenewalMillis
                if (sub.billingCycle == BillingCycle.YEARLY) add(Calendar.YEAR, 1) else add(Calendar.MONTH, 1)
            }
            subscriptionDao.update(sub.copy(nextRenewalMillis = nextCal.timeInMillis))
        }
    }

    suspend fun toggleSubscriptionStatus(sub: SubscriptionEntity) {
        val nextStatus = if (sub.status == SubscriptionStatus.ACTIVE) SubscriptionStatus.CANCELLED else SubscriptionStatus.ACTIVE
        subscriptionDao.update(
            sub.copy(
                status = nextStatus,
                cancelledAtMillis = if (nextStatus == SubscriptionStatus.CANCELLED) System.currentTimeMillis() else null
            )
        )
    }

    suspend fun deleteSubscription(sub: SubscriptionEntity) = subscriptionDao.delete(sub)

    // ---- Debts ----

    suspend fun upsertDebt(debt: DebtRecordEntity): Long {
        val total = CurrencyFormatter.roundAmount(debt.totalAmount)
        val remaining = CurrencyFormatter.roundAmount(debt.remainingAmount.coerceAtMost(total))
        val clean = debt.copy(
            personName = debt.personName.trim().ifBlank { "Contact" },
            totalAmount = total,
            remainingAmount = remaining,
            isSettled = remaining <= 0.0
        )
        return if (clean.id == 0L) debtDao.insertDebt(clean) else {
            debtDao.updateDebt(clean)
            clean.id
        }
    }

    suspend fun recordDebtRepayment(debtId: Long, amount: Double, note: String = "") {
        val cleanAmount = CurrencyFormatter.roundAmount(amount)
        if (cleanAmount <= 0.0) return
        database.withTransaction {
            val debt = debtDao.getById(debtId) ?: return@withTransaction
            val applied = cleanAmount.coerceAtMost(debt.remainingAmount)
            val nextRemaining = CurrencyFormatter.subtractAmounts(debt.remainingAmount, applied).coerceAtLeast(0.0)
            debtDao.insertPayment(
                DebtPaymentEntity(
                    debtId = debtId,
                    amount = applied,
                    paidAtMillis = System.currentTimeMillis(),
                    note = note.trim().ifBlank { if (debt.direction == DebtDirection.LENT) "Repayment received" else "Repayment paid" }
                )
            )
            debtDao.updateDebt(debt.copy(remainingAmount = nextRemaining, isSettled = nextRemaining <= 0.0))
        }
    }

    suspend fun deleteDebt(debt: DebtRecordEntity) {
        database.withTransaction {
            debtDao.deletePaymentsForDebt(debt.id)
            debtDao.deleteDebt(debt)
        }
    }

    // ---- Loans & EMIs ----

    suspend fun upsertLoan(loan: LoanEmiEntity): Long {
        val clean = loan.copy(
            name = loan.name.trim().ifBlank { "Loan EMI" },
            lenderName = loan.lenderName.trim().ifBlank { "Lender" },
            principalAmount = CurrencyFormatter.roundAmount(loan.principalAmount),
            emiAmount = CurrencyFormatter.roundAmount(loan.emiAmount)
        )
        return if (clean.id == 0L) loanDao.insertLoan(clean) else {
            loanDao.updateLoan(clean)
            clean.id
        }
    }

    suspend fun payLoanInstallment(loanId: Long, recordExpenseTx: Boolean = true) {
        database.withTransaction {
            val loan = loanDao.getById(loanId) ?: return@withTransaction
            if (loan.isCompleted || loan.remainingInstallments <= 0) return@withTransaction

            val outstanding = LoanAmortizationCalculator.estimateOutstandingPrincipal(loan)
            val split = LoanAmortizationCalculator.computeInstallmentSplit(
                outstandingPrincipal = outstanding,
                annualInterestRatePercent = loan.annualInterestRate,
                paymentAmount = loan.emiAmount
            )
            loanDao.insertPayment(
                LoanPaymentEntity(
                    loanId = loan.id,
                    amountPaid = split.monthlyEmi,
                    principalComponent = split.principalComponent,
                    interestComponent = split.interestComponent,
                    paidAtMillis = System.currentTimeMillis(),
                    note = "EMI #${loan.totalInstallments - loan.remainingInstallments + 1}"
                )
            )
            val nextRemaining = (loan.remainingInstallments - 1).coerceAtLeast(0)
            val nextDueCal = Calendar.getInstance().apply {
                timeInMillis = loan.nextDueDateMillis
                add(Calendar.MONTH, 1)
            }
            loanDao.updateLoan(
                loan.copy(
                    remainingInstallments = nextRemaining,
                    nextDueDateMillis = nextDueCal.timeInMillis,
                    isCompleted = nextRemaining <= 0
                )
            )

            if (recordExpenseTx) {
                val cats = categoryDao.getByBookOnce(loan.bookId)
                val billsCat = cats.find { it.name.equals("Bills", true) } ?: cats.firstOrNull()
                txDao.insert(
                    TransactionEntity(
                        amount = split.monthlyEmi,
                        type = TransactionType.EXPENSE,
                        categoryId = billsCat?.id ?: 7L,
                        categoryName = billsCat?.name ?: "Bills",
                        walletId = loan.walletId,
                        paymentMethod = com.example.data.model.PaymentMethod.BANK_TRANSFER,
                        description = "${loan.name} EMI",
                        notes = "Principal ${split.principalComponent}, Interest ${split.interestComponent}",
                        timestamp = System.currentTimeMillis(),
                        bookId = loan.bookId
                    )
                )
                val wallet = walletDao.getById(loan.walletId)
                if (wallet != null) {
                    walletDao.setBalance(wallet.id, CurrencyFormatter.subtractAmounts(wallet.balance, split.monthlyEmi))
                }
            }
        }
    }

    suspend fun deleteLoan(loan: LoanEmiEntity) {
        database.withTransaction {
            loanDao.deletePaymentsForLoan(loan.id)
            loanDao.deleteLoan(loan)
        }
    }

    // ---- Spending Challenges ----

    suspend fun upsertSpendingChallenge(item: SpendingChallengeEntity): Long {
        val clean = item.copy(
            title = item.title.trim().ifBlank { item.type.label },
            targetAmount = CurrencyFormatter.roundAmount(item.targetAmount)
        )
        return if (clean.id == 0L) spendingChallengeDao.insert(clean) else {
            spendingChallengeDao.update(clean)
            clean.id
        }
    }

    suspend fun markSpendingChallengeCompleted(item: SpendingChallengeEntity) {
        spendingChallengeDao.update(
            item.copy(isCompleted = true, isActive = false, achievedAtMillis = System.currentTimeMillis())
        )
    }

    suspend fun deleteSpendingChallenge(item: SpendingChallengeEntity) = spendingChallengeDao.delete(item)

    // ---- Net Worth ----

    suspend fun upsertNetWorthItem(item: NetWorthItemEntity): Long {
        val clean = item.copy(
            name = item.name.trim().ifBlank { item.category.label },
            amount = CurrencyFormatter.roundAmount(item.amount),
            updatedAtMillis = System.currentTimeMillis()
        )
        return if (clean.id == 0L) netWorthDao.insertItem(clean) else {
            netWorthDao.updateItem(clean)
            clean.id
        }
    }

    suspend fun deleteNetWorthItem(item: NetWorthItemEntity) = netWorthDao.deleteItem(item)

    suspend fun syncNetWorthFromAccounts(bookId: Long) {
        database.withTransaction {
            val wallets = walletDao.getByBookOnce(bookId)
            val walletTotal = CurrencyFormatter.sumAmounts(wallets.map { it.balance }).coerceAtLeast(0.0)
            val existing = netWorthDao.getAllItemsOnce().filter { it.bookId == bookId }

            suspend fun upsertAutoItem(name: String, category: NetWorthCategory, amount: Double) {
                val match = existing.find { it.name == name && it.category == category }
                if (match != null) {
                    netWorthDao.updateItem(match.copy(amount = amount, updatedAtMillis = System.currentTimeMillis()))
                } else if (amount > 0.0) {
                    netWorthDao.insertItem(
                        NetWorthItemEntity(bookId = bookId, name = name, category = category, amount = amount, notes = "Synced from book")
                    )
                }
            }

            upsertAutoItem("Liquid Wallet Balances", NetWorthCategory.CASH, walletTotal)

            val borrowed = CurrencyFormatter.sumAmounts(
                debtDao.getAllDebtsOnce().filter { it.bookId == bookId && !it.isSettled && it.direction == DebtDirection.BORROWED }
                    .map { it.remainingAmount }
            )
            upsertAutoItem("Personal Borrowed Debts", NetWorthCategory.BORROWED_MONEY, borrowed)

            val emiBalance = CurrencyFormatter.sumAmounts(
                loanDao.getAllLoansOnce().filter { it.bookId == bookId && !it.isCompleted }
                    .map { LoanAmortizationCalculator.estimateOutstandingPrincipal(it) }
            )
            upsertAutoItem("Outstanding Loan Principal", NetWorthCategory.OUTSTANDING_EMI, emiBalance)
        }
    }

    suspend fun recordMonthlyNetWorthSnapshot(bookId: Long, nowMillis: Long = System.currentTimeMillis()) {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val month = cal.get(Calendar.MONTH) + 1
        val year = cal.get(Calendar.YEAR)
        database.withTransaction {
            val items = netWorthDao.getAllItemsOnce().filter { it.bookId == bookId }
            val summary = NetWorthCalculator.summarize(items, emptyList())
            val existing = netWorthDao.getSnapshotForMonth(bookId, month, year)
            val snapshot = NetWorthSnapshotEntity(
                id = existing?.id ?: 0L,
                bookId = bookId,
                month = month,
                year = year,
                totalAssets = summary.totalAssets,
                totalLiabilities = summary.totalLiabilities,
                netWorth = summary.netWorth,
                recordedAtMillis = nowMillis
            )
            netWorthDao.insertSnapshot(snapshot)
        }
    }
}
