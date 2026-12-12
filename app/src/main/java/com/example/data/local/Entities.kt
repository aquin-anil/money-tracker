package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.PaymentMethod
import com.example.data.model.RecurringFrequency
import com.example.data.model.TransactionType
import com.example.data.model.WalletType

@Entity(
    tableName = "wallets",
    indices = [Index(value = ["bookId"])]
)
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: WalletType,
    val balance: Double = 0.0,
    val colorHex: Long = 0xFF10D9A0,
    val iconKey: String = "wallet",
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val bookId: Long = 1L
)

@Entity(
    tableName = "categories",
    indices = [Index(value = ["bookId"])]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: TransactionType,
    val iconKey: String,
    val colorHex: Long,
    val isDefault: Boolean = true,
    val bookId: Long = 1L
)

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["categoryId"]),
        Index(value = ["walletId"]),
        Index(value = ["type"]),
        Index(value = ["bookId"]),
        Index(value = ["splitGroupId"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val type: TransactionType,
    val categoryId: Long,
    val categoryName: String,
    val walletId: Long,
    val paymentMethod: PaymentMethod,
    val description: String,
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val recurringId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val bookId: Long = 1L,
    val subcategoryName: String = "",
    val tagsCsv: String = "",
    val attachmentPath: String? = null,
    val isFavorite: Boolean = false,
    val splitGroupId: Long? = null,
    val splitPartLabel: String? = null
)

@Entity(
    tableName = "budgets",
    indices = [Index(value = ["month", "year"]), Index(value = ["bookId"])]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long? = null, // null represents overall monthly budget
    val categoryName: String = "Overall Monthly",
    val limitAmount: Double,
    val month: Int, // 1..12
    val year: Int,
    val alertThresholdPercent: Int = 80,
    val bookId: Long = 1L,
    val rolloverEnabled: Boolean = false,
    val carriedOverAmount: Double = 0.0
)

@Entity(
    tableName = "savings_goals",
    indices = [Index(value = ["bookId"])]
)
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetAmount: Double,
    val currentAmount: Double = 0.0,
    val targetDateMillis: Long,
    val iconKey: String = "savings",
    val colorHex: Long = 0xFF22D3EE,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val bookId: Long = 1L
)

@Entity(
    tableName = "recurring_transactions",
    indices = [Index(value = ["bookId"])]
)
data class RecurringTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amount: Double,
    val type: TransactionType,
    val categoryId: Long,
    val categoryName: String,
    val walletId: Long,
    val paymentMethod: PaymentMethod,
    val frequency: RecurringFrequency,
    val nextDueDateMillis: Long,
    val notes: String = "",
    val isActive: Boolean = true,
    val lastExecutedMillis: Long? = null,
    val bookId: Long = 1L
)
