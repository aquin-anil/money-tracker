package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.BillingCycle
import com.example.data.model.BookType
import com.example.data.model.ChallengeDurationType
import com.example.data.model.DebtDirection
import com.example.data.model.NetWorthCategory
import com.example.data.model.PaymentMethod
import com.example.data.model.SpendingChallengeType
import com.example.data.model.SubscriptionStatus
import com.example.data.model.TransactionType

@Entity(tableName = "financial_books")
data class FinancialBookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: BookType = BookType.PERSONAL,
    val colorHex: Long = 0xFF10D9A0,
    val iconKey: String = "person",
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "subcategories",
    indices = [Index(value = ["bookId"]), Index(value = ["categoryId"])]
)
data class SubcategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long = 1L,
    val categoryId: Long,
    val name: String
)

@Entity(
    tableName = "transaction_templates",
    indices = [Index(value = ["bookId"])]
)
data class TransactionTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long = 1L,
    val title: String,
    val amount: Double,
    val type: TransactionType,
    val categoryId: Long,
    val categoryName: String,
    val subcategoryName: String = "",
    val walletId: Long,
    val paymentMethod: PaymentMethod,
    val notes: String = "",
    val tagsCsv: String = "",
    val isFavorite: Boolean = true,
    val usageCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "split_expenses",
    indices = [Index(value = ["bookId"])]
)
data class SplitExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long = 1L,
    val title: String,
    val totalAmount: Double,
    val paidBy: String = "You",
    val categoryName: String = "Other",
    val dateMillis: Long = System.currentTimeMillis(),
    val isEqualSplit: Boolean = true,
    val notes: String = "",
    val isSettled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "split_participants",
    indices = [Index(value = ["splitExpenseId"])]
)
data class SplitParticipantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val splitExpenseId: Long,
    val personName: String,
    val shareAmount: Double,
    val sharePercent: Double,
    val paidAmount: Double = 0.0,
    val isSettled: Boolean = false,
    val settledAtMillis: Long? = null
)

@Entity(
    tableName = "savings_challenges",
    indices = [Index(value = ["bookId"])]
)
data class SavingsChallengeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long = 1L,
    val title: String,
    val durationType: ChallengeDurationType,
    val targetAmount: Double,
    val stepAmount: Double,
    val totalSteps: Int,
    val completedSteps: Int = 0,
    val currentAmount: Double = 0.0,
    val startDateMillis: Long = System.currentTimeMillis(),
    val endDateMillis: Long,
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null
)

@Entity(
    tableName = "subscriptions",
    indices = [Index(value = ["bookId"]), Index(value = ["nextRenewalMillis"])]
)
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long = 1L,
    val name: String,
    val amount: Double,
    val billingCycle: BillingCycle = BillingCycle.MONTHLY,
    val nextRenewalMillis: Long,
    val walletId: Long,
    val paymentMethod: PaymentMethod = PaymentMethod.UPI,
    val categoryName: String = "Bills",
    val reminderDaysBefore: Int = 3,
    val status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
    val notes: String = "",
    val cancelledAtMillis: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "debt_records",
    indices = [Index(value = ["bookId"])]
)
data class DebtRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long = 1L,
    val personName: String,
    val direction: DebtDirection,
    val totalAmount: Double,
    val remainingAmount: Double,
    val dueDateMillis: Long? = null,
    val notes: String = "",
    val isSettled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "debt_payments",
    indices = [Index(value = ["debtId"])]
)
data class DebtPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val debtId: Long,
    val amount: Double,
    val paidAtMillis: Long = System.currentTimeMillis(),
    val note: String = ""
)

@Entity(
    tableName = "loan_emis",
    indices = [Index(value = ["bookId"]), Index(value = ["nextDueDateMillis"])]
)
data class LoanEmiEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long = 1L,
    val name: String,
    val lenderName: String,
    val principalAmount: Double,
    val annualInterestRate: Double,
    val emiAmount: Double,
    val totalInstallments: Int,
    val remainingInstallments: Int,
    val nextDueDateMillis: Long,
    val walletId: Long,
    val notes: String = "",
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "loan_payments",
    indices = [Index(value = ["loanId"])]
)
data class LoanPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val loanId: Long,
    val amountPaid: Double,
    val principalComponent: Double,
    val interestComponent: Double,
    val paidAtMillis: Long = System.currentTimeMillis(),
    val note: String = ""
)

@Entity(
    tableName = "spending_challenges",
    indices = [Index(value = ["bookId"])]
)
data class SpendingChallengeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long = 1L,
    val title: String,
    val type: SpendingChallengeType,
    val targetAmount: Double = 0.0,
    val targetDays: Int = 7,
    val startDateMillis: Long = System.currentTimeMillis(),
    val endDateMillis: Long,
    val isActive: Boolean = true,
    val isCompleted: Boolean = false,
    val bestStreakDays: Int = 0,
    val achievedAtMillis: Long? = null
)

@Entity(
    tableName = "net_worth_items",
    indices = [Index(value = ["bookId"])]
)
data class NetWorthItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long = 1L,
    val name: String,
    val category: NetWorthCategory,
    val amount: Double,
    val notes: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "net_worth_snapshots",
    indices = [Index(value = ["bookId"]), Index(value = ["year", "month"])]
)
data class NetWorthSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long = 1L,
    val month: Int,
    val year: Int,
    val totalAssets: Double,
    val totalLiabilities: Double,
    val netWorth: Double,
    val recordedAtMillis: Long = System.currentTimeMillis()
)
