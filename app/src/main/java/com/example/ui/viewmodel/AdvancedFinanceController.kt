package com.example.ui.viewmodel

import com.example.data.local.CategoryEntity
import com.example.data.local.DebtRecordEntity
import com.example.data.local.FinancialBookEntity
import com.example.data.local.LoanEmiEntity
import com.example.data.local.NetWorthItemEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.SavingsChallengeEntity
import com.example.data.local.SpendingChallengeEntity
import com.example.data.local.SplitExpenseEntity
import com.example.data.local.SubcategoryEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionTemplateEntity
import com.example.data.model.BillingCycle
import com.example.data.model.BookType
import com.example.data.model.ChallengeDurationType
import com.example.data.model.DebtDirection
import com.example.data.model.NetWorthCategory
import com.example.data.model.PaymentMethod
import com.example.data.model.SpendingChallengeType
import com.example.data.model.TransactionType
import com.example.data.repository.AdvancedFinanceRepository
import com.example.data.repository.SplitPartInput
import com.example.data.repository.SplitParticipantInput
import com.example.domain.LoanAmortizationCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class AdvancedFinanceController(
    private val scope: CoroutineScope,
    private val repo: AdvancedFinanceRepository,
    private val prefsManager: PreferencesManager,
    private val emitEvent: (String) -> Unit,
    private val activeBookIdProvider: () -> Long
) {
    // ---- Books ----

    fun switchBook(bookId: Long) {
        scope.launch {
            prefsManager.setActiveBookId(bookId)
            emitEvent("Switched active financial book")
        }
    }

    fun createBook(name: String, type: BookType, colorHex: Long) {
        scope.launch {
            val icon = when (type) {
                BookType.PERSONAL -> "person"
                BookType.FAMILY -> "family"
                BookType.EDUCATION -> "education"
                BookType.BUSINESS -> "business"
                BookType.TRAVEL -> "travel"
                BookType.CUSTOM -> "book"
            }
            val id = repo.createBook(name, type, colorHex, icon)
            prefsManager.setActiveBookId(id)
            emitEvent("Book \"$name\" created")
        }
    }

    fun deleteBook(book: FinancialBookEntity) {
        scope.launch {
            val ok = repo.deleteBook(book)
            if (ok) {
                prefsManager.setActiveBookId(1L)
                emitEvent("Deleted book ${book.name}")
            } else {
                emitEvent("Default Personal book cannot be deleted")
            }
        }
    }

    // ---- Custom Categories & Subcategories ----

    fun saveCategory(existingId: Long = 0L, name: String, type: TransactionType, iconKey: String, colorHex: Long) {
        scope.launch {
            repo.upsertCategory(
                CategoryEntity(
                    id = existingId,
                    name = name,
                    type = type,
                    iconKey = iconKey,
                    colorHex = colorHex,
                    isDefault = false,
                    bookId = activeBookIdProvider()
                )
            )
            emitEvent(if (existingId == 0L) "Category created" else "Category updated")
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        scope.launch {
            if (repo.deleteCategory(category)) emitEvent("Category deleted")
            else emitEvent("Default categories cannot be deleted")
        }
    }

    fun addSubcategory(categoryId: Long, name: String) {
        scope.launch {
            repo.addSubcategory(activeBookIdProvider(), categoryId, name)
            emitEvent("Subcategory added")
        }
    }

    fun deleteSubcategory(item: SubcategoryEntity) {
        scope.launch {
            repo.deleteSubcategory(item)
            emitEvent("Subcategory removed")
        }
    }

    // ---- Templates & Split Category Transactions ----

    fun saveTemplate(
        title: String,
        amount: Double,
        type: TransactionType,
        category: CategoryEntity,
        subcategoryName: String,
        walletId: Long,
        paymentMethod: PaymentMethod,
        notes: String,
        tagsCsv: String
    ) {
        scope.launch {
            repo.upsertTemplate(
                TransactionTemplateEntity(
                    bookId = activeBookIdProvider(),
                    title = title,
                    amount = amount,
                    type = type,
                    categoryId = category.id,
                    categoryName = category.name,
                    subcategoryName = subcategoryName,
                    walletId = walletId,
                    paymentMethod = paymentMethod,
                    notes = notes,
                    tagsCsv = tagsCsv
                )
            )
            emitEvent("Saved quick template")
        }
    }

    fun postFromTemplate(template: TransactionTemplateEntity) {
        scope.launch {
            repo.postFromTemplate(template)
            emitEvent("Added from template: ${template.title}")
        }
    }

    fun deleteTemplate(template: TransactionTemplateEntity) {
        scope.launch {
            repo.deleteTemplate(template)
            emitEvent("Template deleted")
        }
    }

    fun toggleTransactionFavorite(tx: TransactionEntity) {
        scope.launch {
            repo.toggleTransactionFavorite(tx)
        }
    }

    fun saveSplitCategoryTransaction(
        type: TransactionType,
        walletId: Long,
        paymentMethod: PaymentMethod,
        baseDescription: String,
        notes: String,
        tagsCsv: String,
        timestamp: Long,
        attachmentPath: String?,
        parts: List<SplitPartInput>,
        onComplete: () -> Unit = {}
    ) {
        scope.launch {
            runCatching {
                repo.addSplitCategoryTransaction(
                    bookId = activeBookIdProvider(),
                    type = type,
                    walletId = walletId,
                    paymentMethod = paymentMethod,
                    baseDescription = baseDescription,
                    notes = notes,
                    tagsCsv = tagsCsv,
                    timestamp = timestamp,
                    attachmentPath = attachmentPath,
                    parts = parts
                )
            }.onSuccess {
                emitEvent("Split transaction saved (${parts.size} categories)")
                onComplete()
            }.onFailure {
                emitEvent("Could not save split transaction: ${it.message}")
            }
        }
    }

    // ---- Split Expenses Between People ----

    fun createSplitExpense(
        title: String,
        totalAmount: Double,
        paidBy: String,
        categoryName: String,
        isEqualSplit: Boolean,
        notes: String,
        participants: List<SplitParticipantInput>
    ) {
        scope.launch {
            repo.createSplitExpense(
                SplitExpenseEntity(
                    bookId = activeBookIdProvider(),
                    title = title.trim().ifBlank { "Shared Expense" },
                    totalAmount = totalAmount,
                    paidBy = paidBy.trim().ifBlank { "You" },
                    categoryName = categoryName,
                    dateMillis = System.currentTimeMillis(),
                    isEqualSplit = isEqualSplit,
                    notes = notes.trim()
                ),
                participants
            )
            emitEvent("Split expense recorded")
        }
    }

    fun settleParticipant(participantId: Long) {
        scope.launch {
            repo.settleSplitParticipant(participantId)
            emitEvent("Marked share as settled")
        }
    }

    fun deleteSplitExpense(expense: SplitExpenseEntity) {
        scope.launch {
            repo.deleteSplitExpense(expense)
            emitEvent("Split expense deleted")
        }
    }

    // ---- Savings Challenges ----

    fun createSavingsChallenge(
        title: String,
        durationType: ChallengeDurationType,
        targetAmount: Double,
        totalSteps: Int,
        durationDays: Int
    ) {
        scope.launch {
            val steps = totalSteps.coerceAtLeast(1)
            val stepAmt = targetAmount / steps.toDouble()
            val now = System.currentTimeMillis()
            val end = now + durationDays.coerceAtLeast(1).toLong() * 24L * 60L * 60L * 1000L
            repo.upsertSavingsChallenge(
                SavingsChallengeEntity(
                    bookId = activeBookIdProvider(),
                    title = title,
                    durationType = durationType,
                    targetAmount = targetAmount,
                    stepAmount = stepAmt,
                    totalSteps = steps,
                    startDateMillis = now,
                    endDateMillis = end
                )
            )
            emitEvent("Savings challenge started")
        }
    }

    fun depositSavingsChallengeStep(challengeId: Long, customAmount: Double? = null) {
        scope.launch {
            repo.completeSavingsChallengeStep(challengeId, customAmount)
            emitEvent("Challenge progress updated")
        }
    }

    fun deleteSavingsChallenge(item: SavingsChallengeEntity) {
        scope.launch {
            repo.deleteSavingsChallenge(item)
            emitEvent("Savings challenge removed")
        }
    }

    // ---- Subscriptions ----

    fun saveSubscription(
        existingId: Long = 0L,
        name: String,
        amount: Double,
        billingCycle: BillingCycle,
        nextRenewalMillis: Long,
        walletId: Long,
        paymentMethod: PaymentMethod,
        categoryName: String,
        reminderDaysBefore: Int,
        notes: String
    ) {
        scope.launch {
            repo.upsertSubscription(
                SubscriptionEntity(
                    id = existingId,
                    bookId = activeBookIdProvider(),
                    name = name,
                    amount = amount,
                    billingCycle = billingCycle,
                    nextRenewalMillis = nextRenewalMillis,
                    walletId = walletId,
                    paymentMethod = paymentMethod,
                    categoryName = categoryName,
                    reminderDaysBefore = reminderDaysBefore.coerceIn(1, 30),
                    notes = notes.trim()
                )
            )
            emitEvent(if (existingId == 0L) "Subscription added" else "Subscription updated")
        }
    }

    fun renewSubscriptionNow(sub: SubscriptionEntity) {
        scope.launch {
            repo.markSubscriptionRenewed(sub)
            emitEvent("Posted renewal for ${sub.name}")
        }
    }

    fun toggleSubscriptionStatus(sub: SubscriptionEntity) {
        scope.launch {
            repo.toggleSubscriptionStatus(sub)
            emitEvent("Updated ${sub.name} status")
        }
    }

    fun deleteSubscription(sub: SubscriptionEntity) {
        scope.launch {
            repo.deleteSubscription(sub)
            emitEvent("Subscription deleted")
        }
    }

    // ---- Debts ----

    fun saveDebt(
        personName: String,
        direction: DebtDirection,
        totalAmount: Double,
        dueDateMillis: Long?,
        notes: String
    ) {
        scope.launch {
            repo.upsertDebt(
                DebtRecordEntity(
                    bookId = activeBookIdProvider(),
                    personName = personName,
                    direction = direction,
                    totalAmount = totalAmount,
                    remainingAmount = totalAmount,
                    dueDateMillis = dueDateMillis,
                    notes = notes.trim()
                )
            )
            emitEvent("Debt record saved")
        }
    }

    fun recordDebtPayment(debtId: Long, amount: Double, note: String = "") {
        scope.launch {
            repo.recordDebtRepayment(debtId, amount, note)
            emitEvent("Repayment recorded")
        }
    }

    fun deleteDebt(debt: DebtRecordEntity) {
        scope.launch {
            repo.deleteDebt(debt)
            emitEvent("Debt record removed")
        }
    }

    // ---- Loans & EMIs ----

    fun saveLoan(
        name: String,
        lenderName: String,
        principalAmount: Double,
        annualInterestRate: Double,
        totalInstallments: Int,
        customEmi: Double?,
        nextDueDateMillis: Long,
        walletId: Long,
        notes: String
    ) {
        scope.launch {
            val emi = customEmi ?: LoanAmortizationCalculator.calculateMonthlyEmi(
                principal = principalAmount,
                annualInterestRatePercent = annualInterestRate,
                totalMonths = totalInstallments
            )
            repo.upsertLoan(
                LoanEmiEntity(
                    bookId = activeBookIdProvider(),
                    name = name,
                    lenderName = lenderName,
                    principalAmount = principalAmount,
                    annualInterestRate = annualInterestRate,
                    emiAmount = emi,
                    totalInstallments = totalInstallments.coerceAtLeast(1),
                    remainingInstallments = totalInstallments.coerceAtLeast(1),
                    nextDueDateMillis = nextDueDateMillis,
                    walletId = walletId,
                    notes = notes.trim()
                )
            )
            emitEvent("Loan & EMI tracker saved")
        }
    }

    fun payLoanInstallment(loanId: Long, recordAsExpense: Boolean = true) {
        scope.launch {
            repo.payLoanInstallment(loanId, recordAsExpense)
            emitEvent("EMI installment recorded")
        }
    }

    fun deleteLoan(loan: LoanEmiEntity) {
        scope.launch {
            repo.deleteLoan(loan)
            emitEvent("Loan removed")
        }
    }

    // ---- Spending Challenges ----

    fun createSpendingChallenge(
        title: String,
        type: SpendingChallengeType,
        targetAmount: Double,
        targetDays: Int
    ) {
        scope.launch {
            val now = System.currentTimeMillis()
            val days = targetDays.coerceAtLeast(1)
            val end = now + days.toLong() * 24L * 60L * 60L * 1000L
            repo.upsertSpendingChallenge(
                SpendingChallengeEntity(
                    bookId = activeBookIdProvider(),
                    title = title,
                    type = type,
                    targetAmount = targetAmount,
                    targetDays = days,
                    startDateMillis = now,
                    endDateMillis = end
                )
            )
            emitEvent("Spending challenge started")
        }
    }

    fun completeSpendingChallenge(item: SpendingChallengeEntity) {
        scope.launch {
            repo.markSpendingChallengeCompleted(item)
            emitEvent("Challenge marked achieved!")
        }
    }

    fun deleteSpendingChallenge(item: SpendingChallengeEntity) {
        scope.launch {
            repo.deleteSpendingChallenge(item)
            emitEvent("Challenge deleted")
        }
    }

    // ---- Net Worth ----

    fun saveNetWorthItem(existingId: Long = 0L, name: String, category: NetWorthCategory, amount: Double, notes: String) {
        scope.launch {
            repo.upsertNetWorthItem(
                NetWorthItemEntity(
                    id = existingId,
                    bookId = activeBookIdProvider(),
                    name = name,
                    category = category,
                    amount = amount,
                    notes = notes.trim()
                )
            )
            repo.recordMonthlyNetWorthSnapshot(activeBookIdProvider())
            emitEvent(if (existingId == 0L) "Net worth item added" else "Net worth item updated")
        }
    }

    fun deleteNetWorthItem(item: NetWorthItemEntity) {
        scope.launch {
            repo.deleteNetWorthItem(item)
            repo.recordMonthlyNetWorthSnapshot(activeBookIdProvider())
            emitEvent("Net worth item removed")
        }
    }

    fun syncNetWorthFromAccounts() {
        scope.launch {
            val bookId = activeBookIdProvider()
            repo.syncNetWorthFromAccounts(bookId)
            repo.recordMonthlyNetWorthSnapshot(bookId)
            emitEvent("Synced wallets, debts & EMIs into Net Worth")
        }
    }
}
