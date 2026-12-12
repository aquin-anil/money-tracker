package com.example.domain

import com.example.data.local.BudgetEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.DebtPaymentEntity
import com.example.data.local.DebtRecordEntity
import com.example.data.local.FinancialBookEntity
import com.example.data.local.LoanEmiEntity
import com.example.data.local.LoanPaymentEntity
import com.example.data.local.NetWorthItemEntity
import com.example.data.local.NetWorthSnapshotEntity
import com.example.data.local.PennyTrackDatabase
import com.example.data.local.RecurringTransactionEntity
import com.example.data.local.SavingsChallengeEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.SpendingChallengeEntity
import com.example.data.local.SplitExpenseEntity
import com.example.data.local.SplitParticipantEntity
import com.example.data.local.SubcategoryEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionTemplateEntity
import com.example.data.local.WalletEntity
import com.example.data.model.BillingCycle
import com.example.data.model.BookType
import com.example.data.model.ChallengeDurationType
import com.example.data.model.DebtDirection
import com.example.data.model.NetWorthCategory
import com.example.data.model.PaymentMethod
import com.example.data.model.RecurringFrequency
import com.example.data.model.SpendingChallengeType
import com.example.data.model.SubscriptionStatus
import com.example.data.model.TransactionType
import com.example.data.model.WalletType
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class PennyTrackBackupPayload(
    val schemaVersion: Int = 2,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val appName: String = "PennyTrack",
    val books: List<FinancialBookBackupDto> = emptyList(),
    val wallets: List<WalletBackupDto>,
    val categories: List<CategoryBackupDto>,
    val subcategories: List<SubcategoryBackupDto> = emptyList(),
    val transactions: List<TransactionBackupDto>,
    val templates: List<TemplateBackupDto> = emptyList(),
    val budgets: List<BudgetBackupDto>,
    val savingsGoals: List<SavingsGoalBackupDto> = emptyList(),
    val recurringTransactions: List<RecurringBackupDto> = emptyList(),
    val splitExpenses: List<SplitExpenseBackupDto> = emptyList(),
    val splitParticipants: List<SplitParticipantBackupDto> = emptyList(),
    val savingsChallenges: List<SavingsChallengeBackupDto> = emptyList(),
    val subscriptions: List<SubscriptionBackupDto> = emptyList(),
    val debtRecords: List<DebtRecordBackupDto> = emptyList(),
    val debtPayments: List<DebtPaymentBackupDto> = emptyList(),
    val loanEmis: List<LoanEmiBackupDto> = emptyList(),
    val loanPayments: List<LoanPaymentBackupDto> = emptyList(),
    val spendingChallenges: List<SpendingChallengeBackupDto> = emptyList(),
    val netWorthItems: List<NetWorthItemBackupDto> = emptyList(),
    val netWorthSnapshots: List<NetWorthSnapshotBackupDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class FinancialBookBackupDto(
    val id: Long, val name: String, val type: String, val colorHex: Long, val iconKey: String, val isDefault: Boolean, val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class WalletBackupDto(
    val id: Long, val name: String, val type: String, val balance: Double, val colorHex: Long, val iconKey: String, val isDefault: Boolean, val createdAt: Long, val bookId: Long = 1L
)

@JsonClass(generateAdapter = true)
data class CategoryBackupDto(
    val id: Long, val name: String, val type: String, val iconKey: String, val colorHex: Long, val isDefault: Boolean, val bookId: Long = 1L
)

@JsonClass(generateAdapter = true)
data class SubcategoryBackupDto(val id: Long, val bookId: Long, val categoryId: Long, val name: String)

@JsonClass(generateAdapter = true)
data class TransactionBackupDto(
    val id: Long, val amount: Double, val type: String, val categoryId: Long, val categoryName: String,
    val walletId: Long, val paymentMethod: String, val description: String, val notes: String,
    val timestamp: Long, val recurringId: Long?, val createdAt: Long, val bookId: Long = 1L,
    val subcategoryName: String = "", val tagsCsv: String = "", val isFavorite: Boolean = false,
    val splitGroupId: Long? = null, val splitPartLabel: String? = null
)

@JsonClass(generateAdapter = true)
data class TemplateBackupDto(
    val id: Long, val bookId: Long, val title: String, val amount: Double, val type: String,
    val categoryId: Long, val categoryName: String, val subcategoryName: String, val walletId: Long,
    val paymentMethod: String, val notes: String, val tagsCsv: String, val isFavorite: Boolean, val usageCount: Int, val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class BudgetBackupDto(
    val id: Long, val categoryId: Long?, val categoryName: String, val limitAmount: Double,
    val month: Int, val year: Int, val alertThresholdPercent: Int,
    val bookId: Long = 1L, val rolloverEnabled: Boolean = false, val carriedOverAmount: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class SavingsGoalBackupDto(
    val id: Long, val name: String, val targetAmount: Double, val currentAmount: Double,
    val targetDateMillis: Long, val iconKey: String, val colorHex: Long, val isCompleted: Boolean, val createdAt: Long, val bookId: Long = 1L
)

@JsonClass(generateAdapter = true)
data class RecurringBackupDto(
    val id: Long, val title: String, val amount: Double, val type: String, val categoryId: Long, val categoryName: String,
    val walletId: Long, val paymentMethod: String, val frequency: String, val nextDueDateMillis: Long,
    val notes: String, val isActive: Boolean, val lastExecutedMillis: Long?, val bookId: Long = 1L
)

@JsonClass(generateAdapter = true)
data class SplitExpenseBackupDto(
    val id: Long, val bookId: Long, val title: String, val totalAmount: Double, val paidBy: String,
    val categoryName: String, val dateMillis: Long, val isEqualSplit: Boolean, val notes: String, val isSettled: Boolean, val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class SplitParticipantBackupDto(
    val id: Long, val splitExpenseId: Long, val personName: String, val shareAmount: Double,
    val sharePercent: Double, val paidAmount: Double, val isSettled: Boolean, val settledAtMillis: Long?
)

@JsonClass(generateAdapter = true)
data class SavingsChallengeBackupDto(
    val id: Long, val bookId: Long, val title: String, val durationType: String, val targetAmount: Double,
    val stepAmount: Double, val totalSteps: Int, val completedSteps: Int, val currentAmount: Double,
    val startDateMillis: Long, val endDateMillis: Long, val isCompleted: Boolean, val completedAtMillis: Long?
)

@JsonClass(generateAdapter = true)
data class SubscriptionBackupDto(
    val id: Long, val bookId: Long, val name: String, val amount: Double, val billingCycle: String,
    val nextRenewalMillis: Long, val walletId: Long, val paymentMethod: String, val categoryName: String,
    val reminderDaysBefore: Int, val status: String, val notes: String, val cancelledAtMillis: Long?, val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class DebtRecordBackupDto(
    val id: Long, val bookId: Long, val personName: String, val direction: String, val totalAmount: Double,
    val remainingAmount: Double, val dueDateMillis: Long?, val notes: String, val isSettled: Boolean, val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class DebtPaymentBackupDto(val id: Long, val debtId: Long, val amount: Double, val paidAtMillis: Long, val note: String)

@JsonClass(generateAdapter = true)
data class LoanEmiBackupDto(
    val id: Long, val bookId: Long, val name: String, val lenderName: String, val principalAmount: Double,
    val annualInterestRate: Double, val emiAmount: Double, val totalInstallments: Int, val remainingInstallments: Int,
    val nextDueDateMillis: Long, val walletId: Long, val notes: String, val isCompleted: Boolean, val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class LoanPaymentBackupDto(
    val id: Long, val loanId: Long, val amountPaid: Double, val principalComponent: Double,
    val interestComponent: Double, val paidAtMillis: Long, val note: String
)

@JsonClass(generateAdapter = true)
data class SpendingChallengeBackupDto(
    val id: Long, val bookId: Long, val title: String, val type: String, val targetAmount: Double,
    val targetDays: Int, val startDateMillis: Long, val endDateMillis: Long, val isActive: Boolean,
    val isCompleted: Boolean, val bestStreakDays: Int, val achievedAtMillis: Long?
)

@JsonClass(generateAdapter = true)
data class NetWorthItemBackupDto(
    val id: Long, val bookId: Long, val name: String, val category: String, val amount: Double, val notes: String, val updatedAtMillis: Long
)

@JsonClass(generateAdapter = true)
data class NetWorthSnapshotBackupDto(
    val id: Long, val bookId: Long, val month: Int, val year: Int, val totalAssets: Double,
    val totalLiabilities: Double, val netWorth: Double, val recordedAtMillis: Long
)

data class RestoredBundle(
    val books: List<FinancialBookEntity>,
    val wallets: List<WalletEntity>,
    val categories: List<CategoryEntity>,
    val subcategories: List<SubcategoryEntity>,
    val transactions: List<TransactionEntity>,
    val templates: List<TransactionTemplateEntity>,
    val budgets: List<BudgetEntity>,
    val goals: List<SavingsGoalEntity>,
    val recurring: List<RecurringTransactionEntity>,
    val splitExpenses: List<SplitExpenseEntity>,
    val splitParticipants: List<SplitParticipantEntity>,
    val savingsChallenges: List<SavingsChallengeEntity>,
    val subscriptions: List<SubscriptionEntity>,
    val debtRecords: List<DebtRecordEntity>,
    val debtPayments: List<DebtPaymentEntity>,
    val loanEmis: List<LoanEmiEntity>,
    val loanPayments: List<LoanPaymentEntity>,
    val spendingChallenges: List<SpendingChallengeEntity>,
    val netWorthItems: List<NetWorthItemEntity>,
    val netWorthSnapshots: List<NetWorthSnapshotEntity>
)

internal fun PennyTrackBackupPayload.mapToRestoredBundle(): RestoredBundle {
    val safeBooks = books.map {
        FinancialBookEntity(
            id = it.id, name = it.name.trim().ifBlank { "Personal" },
            type = runCatching { BookType.valueOf(it.type) }.getOrDefault(BookType.PERSONAL),
            colorHex = it.colorHex, iconKey = it.iconKey.ifBlank { "person" }, isDefault = it.isDefault, createdAt = it.createdAt
        )
    }.ifEmpty { listOf(PennyTrackDatabase.defaultBook) }
    val validBookIds = safeBooks.map { it.id }.toSet()
    val fallbackBookId = safeBooks.firstOrNull { it.isDefault }?.id ?: safeBooks.first().id

    val safeCategories = categories.map {
        CategoryEntity(
            id = it.id, name = it.name.trim().ifBlank { "Category" },
            type = runCatching { TransactionType.valueOf(it.type) }.getOrDefault(TransactionType.EXPENSE),
            iconKey = it.iconKey.ifBlank { "other" }, colorHex = it.colorHex, isDefault = it.isDefault,
            bookId = if (it.bookId in validBookIds) it.bookId else fallbackBookId
        )
    }.ifEmpty { PennyTrackDatabase.defaultCategories }

    val safeWallets = wallets.map {
        WalletEntity(
            id = it.id, name = it.name.trim().ifBlank { "Wallet" },
            type = runCatching { WalletType.valueOf(it.type) }.getOrDefault(WalletType.CUSTOM),
            balance = CurrencyFormatter.roundAmount(it.balance), colorHex = it.colorHex,
            iconKey = it.iconKey.ifBlank { "wallet" }, isDefault = it.isDefault, createdAt = it.createdAt,
            bookId = if (it.bookId in validBookIds) it.bookId else fallbackBookId
        )
    }.ifEmpty { PennyTrackDatabase.defaultWallets }

    val validWalletIds = safeWallets.map { it.id }.toSet()
    val fallbackWalletId = safeWallets.firstOrNull { it.isDefault }?.id ?: safeWallets.first().id
    val categoryMap = safeCategories.associateBy { it.id }
    val fallbackExpenseCat = safeCategories.firstOrNull { it.name.equals("Other", true) } ?: safeCategories.first()
    val fallbackIncomeCat = safeCategories.firstOrNull { it.type == TransactionType.INCOME } ?: fallbackExpenseCat

    val safeTransactions = transactions.map {
        val type = runCatching { TransactionType.valueOf(it.type) }.getOrDefault(TransactionType.EXPENSE)
        val resolvedCat = categoryMap[it.categoryId] ?: if (type == TransactionType.INCOME) fallbackIncomeCat else fallbackExpenseCat
        TransactionEntity(
            id = it.id, amount = CurrencyFormatter.roundAmount(it.amount), type = type,
            categoryId = resolvedCat.id, categoryName = resolvedCat.name,
            walletId = if (it.walletId in validWalletIds) it.walletId else fallbackWalletId,
            paymentMethod = runCatching { PaymentMethod.valueOf(it.paymentMethod) }.getOrDefault(PaymentMethod.UPI),
            description = it.description.trim().ifBlank { resolvedCat.name }, notes = it.notes.trim(),
            timestamp = it.timestamp, recurringId = it.recurringId, createdAt = it.createdAt,
            bookId = if (it.bookId in validBookIds) it.bookId else fallbackBookId,
            subcategoryName = it.subcategoryName, tagsCsv = it.tagsCsv, isFavorite = it.isFavorite,
            splitGroupId = it.splitGroupId, splitPartLabel = it.splitPartLabel
        )
    }

    val safeBudgets = budgets.map {
        val resolvedCat = it.categoryId?.let { cid -> categoryMap[cid] }
        BudgetEntity(
            id = it.id, categoryId = resolvedCat?.id,
            categoryName = resolvedCat?.name ?: if (it.categoryId == null) "Overall Monthly" else it.categoryName.trim().ifBlank { "Budget" },
            limitAmount = CurrencyFormatter.roundAmount(it.limitAmount), month = it.month.coerceIn(1, 12),
            year = it.year.coerceIn(2000, 2100), alertThresholdPercent = it.alertThresholdPercent.coerceIn(50, 100),
            bookId = if (it.bookId in validBookIds) it.bookId else fallbackBookId,
            rolloverEnabled = it.rolloverEnabled, carriedOverAmount = CurrencyFormatter.roundAmount(it.carriedOverAmount)
        )
    }

    val safeGoals = savingsGoals.map {
        val target = CurrencyFormatter.roundAmount(it.targetAmount)
        val current = CurrencyFormatter.roundAmount(it.currentAmount)
        SavingsGoalEntity(
            id = it.id, name = it.name.trim().ifBlank { "Savings Goal" }, targetAmount = target,
            currentAmount = current, targetDateMillis = it.targetDateMillis, iconKey = it.iconKey.ifBlank { "savings" },
            colorHex = it.colorHex, isCompleted = current >= target, createdAt = it.createdAt,
            bookId = if (it.bookId in validBookIds) it.bookId else fallbackBookId
        )
    }

    val safeRecurring = recurringTransactions.map {
        val type = runCatching { TransactionType.valueOf(it.type) }.getOrDefault(TransactionType.EXPENSE)
        val resolvedCat = categoryMap[it.categoryId] ?: if (type == TransactionType.INCOME) fallbackIncomeCat else fallbackExpenseCat
        RecurringTransactionEntity(
            id = it.id, title = it.title.trim().ifBlank { resolvedCat.name }, amount = CurrencyFormatter.roundAmount(it.amount),
            type = type, categoryId = resolvedCat.id, categoryName = resolvedCat.name,
            walletId = if (it.walletId in validWalletIds) it.walletId else fallbackWalletId,
            paymentMethod = runCatching { PaymentMethod.valueOf(it.paymentMethod) }.getOrDefault(PaymentMethod.UPI),
            frequency = runCatching { RecurringFrequency.valueOf(it.frequency) }.getOrDefault(RecurringFrequency.MONTHLY),
            nextDueDateMillis = it.nextDueDateMillis, notes = it.notes.trim(), isActive = it.isActive,
            lastExecutedMillis = it.lastExecutedMillis,
            bookId = if (it.bookId in validBookIds) it.bookId else fallbackBookId
        )
    }

    return RestoredBundle(
        books = safeBooks,
        wallets = safeWallets,
        categories = safeCategories,
        subcategories = subcategories.map { SubcategoryEntity(it.id, if (it.bookId in validBookIds) it.bookId else fallbackBookId, it.categoryId, it.name) },
        transactions = safeTransactions,
        templates = templates.map {
            val type = runCatching { TransactionType.valueOf(it.type) }.getOrDefault(TransactionType.EXPENSE)
            TransactionTemplateEntity(
                it.id, if (it.bookId in validBookIds) it.bookId else fallbackBookId, it.title, CurrencyFormatter.roundAmount(it.amount),
                type, it.categoryId, it.categoryName, it.subcategoryName,
                if (it.walletId in validWalletIds) it.walletId else fallbackWalletId,
                runCatching { PaymentMethod.valueOf(it.paymentMethod) }.getOrDefault(PaymentMethod.UPI),
                it.notes, it.tagsCsv, it.isFavorite, it.usageCount, it.createdAt
            )
        },
        budgets = safeBudgets,
        goals = safeGoals,
        recurring = safeRecurring,
        splitExpenses = splitExpenses.map {
            SplitExpenseEntity(it.id, if (it.bookId in validBookIds) it.bookId else fallbackBookId, it.title, it.totalAmount, it.paidBy, it.categoryName, it.dateMillis, it.isEqualSplit, it.notes, it.isSettled, it.createdAt)
        },
        splitParticipants = splitParticipants.map {
            SplitParticipantEntity(it.id, it.splitExpenseId, it.personName, it.shareAmount, it.sharePercent, it.paidAmount, it.isSettled, it.settledAtMillis)
        },
        savingsChallenges = savingsChallenges.map {
            SavingsChallengeEntity(
                it.id, if (it.bookId in validBookIds) it.bookId else fallbackBookId, it.title,
                runCatching { ChallengeDurationType.valueOf(it.durationType) }.getOrDefault(ChallengeDurationType.THIRTY_DAYS),
                it.targetAmount, it.stepAmount, it.totalSteps, it.completedSteps, it.currentAmount, it.startDateMillis, it.endDateMillis, it.isCompleted, it.completedAtMillis
            )
        },
        subscriptions = subscriptions.map {
            SubscriptionEntity(
                it.id, if (it.bookId in validBookIds) it.bookId else fallbackBookId, it.name, it.amount,
                runCatching { BillingCycle.valueOf(it.billingCycle) }.getOrDefault(BillingCycle.MONTHLY),
                it.nextRenewalMillis, if (it.walletId in validWalletIds) it.walletId else fallbackWalletId,
                runCatching { PaymentMethod.valueOf(it.paymentMethod) }.getOrDefault(PaymentMethod.UPI),
                it.categoryName, it.reminderDaysBefore,
                runCatching { SubscriptionStatus.valueOf(it.status) }.getOrDefault(SubscriptionStatus.ACTIVE),
                it.notes, it.cancelledAtMillis, it.createdAt
            )
        },
        debtRecords = debtRecords.map {
            DebtRecordEntity(
                it.id, if (it.bookId in validBookIds) it.bookId else fallbackBookId, it.personName,
                runCatching { DebtDirection.valueOf(it.direction) }.getOrDefault(DebtDirection.LENT),
                it.totalAmount, it.remainingAmount, it.dueDateMillis, it.notes, it.isSettled, it.createdAt
            )
        },
        debtPayments = debtPayments.map { DebtPaymentEntity(it.id, it.debtId, it.amount, it.paidAtMillis, it.note) },
        loanEmis = loanEmis.map {
            LoanEmiEntity(
                it.id, if (it.bookId in validBookIds) it.bookId else fallbackBookId, it.name, it.lenderName,
                it.principalAmount, it.annualInterestRate, it.emiAmount, it.totalInstallments, it.remainingInstallments,
                it.nextDueDateMillis, if (it.walletId in validWalletIds) it.walletId else fallbackWalletId, it.notes, it.isCompleted, it.createdAt
            )
        },
        loanPayments = loanPayments.map { LoanPaymentEntity(it.id, it.loanId, it.amountPaid, it.principalComponent, it.interestComponent, it.paidAtMillis, it.note) },
        spendingChallenges = spendingChallenges.map {
            SpendingChallengeEntity(
                it.id, if (it.bookId in validBookIds) it.bookId else fallbackBookId, it.title,
                runCatching { SpendingChallengeType.valueOf(it.type) }.getOrDefault(SpendingChallengeType.NO_SPEND_DAYS),
                it.targetAmount, it.targetDays, it.startDateMillis, it.endDateMillis, it.isActive, it.isCompleted, it.bestStreakDays, it.achievedAtMillis
            )
        },
        netWorthItems = netWorthItems.map {
            NetWorthItemEntity(
                it.id, if (it.bookId in validBookIds) it.bookId else fallbackBookId, it.name,
                runCatching { NetWorthCategory.valueOf(it.category) }.getOrDefault(NetWorthCategory.CASH),
                it.amount, it.notes, it.updatedAtMillis
            )
        },
        netWorthSnapshots = netWorthSnapshots.map {
            NetWorthSnapshotEntity(it.id, if (it.bookId in validBookIds) it.bookId else fallbackBookId, it.month, it.year, it.totalAssets, it.totalLiabilities, it.netWorth, it.recordedAtMillis)
        }
    )
}
