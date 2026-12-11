package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.data.model.TransactionType
import com.example.data.model.WalletType

@Database(
    entities = [
        WalletEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        SavingsGoalEntity::class,
        RecurringTransactionEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class PennyTrackDatabase : RoomDatabase() {
    abstract fun walletDao(): WalletDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun recurringTransactionDao(): RecurringTransactionDao

    companion object {
        @Volatile
        private var INSTANCE: PennyTrackDatabase? = null

        fun getInstance(context: Context): PennyTrackDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PennyTrackDatabase::class.java,
                    "pennytrack_local.db"
                ).build().also { INSTANCE = it }
            }
        }

        val defaultCategories: List<CategoryEntity> = listOf(
            CategoryEntity(id = 1, name = "Food", type = TransactionType.EXPENSE, iconKey = "food", colorHex = 0xFFFB923C),
            CategoryEntity(id = 2, name = "Shopping", type = TransactionType.EXPENSE, iconKey = "shopping", colorHex = 0xFFF472B6),
            CategoryEntity(id = 3, name = "Transport", type = TransactionType.EXPENSE, iconKey = "transport", colorHex = 0xFF38BDF8),
            CategoryEntity(id = 4, name = "Education", type = TransactionType.EXPENSE, iconKey = "education", colorHex = 0xFF818CF8),
            CategoryEntity(id = 5, name = "Entertainment", type = TransactionType.EXPENSE, iconKey = "entertainment", colorHex = 0xFFA78BFA),
            CategoryEntity(id = 6, name = "Health", type = TransactionType.EXPENSE, iconKey = "health", colorHex = 0xFFFB7185),
            CategoryEntity(id = 7, name = "Bills", type = TransactionType.EXPENSE, iconKey = "bills", colorHex = 0xFFFBBF24),
            CategoryEntity(id = 8, name = "Salary", type = TransactionType.INCOME, iconKey = "salary", colorHex = 0xFF10D9A0),
            CategoryEntity(id = 9, name = "Business", type = TransactionType.INCOME, iconKey = "business", colorHex = 0xFF22D3EE),
            CategoryEntity(id = 10, name = "Freelancing", type = TransactionType.INCOME, iconKey = "freelancing", colorHex = 0xFF2DD4BF),
            CategoryEntity(id = 11, name = "Other", type = TransactionType.EXPENSE, iconKey = "other", colorHex = 0xFF94A3B8)
        )

        val defaultWallets: List<WalletEntity> = listOf(
            WalletEntity(id = 1, name = "Bank Account", type = WalletType.BANK_ACCOUNT, balance = 0.0, colorHex = 0xFF22D3EE, iconKey = "bank", isDefault = true),
            WalletEntity(id = 2, name = "UPI", type = WalletType.UPI, balance = 0.0, colorHex = 0xFF10D9A0, iconKey = "upi", isDefault = false),
            WalletEntity(id = 3, name = "Cash Wallet", type = WalletType.CASH, balance = 0.0, colorHex = 0xFFFBBF24, iconKey = "cash", isDefault = false),
            WalletEntity(id = 4, name = "Digital Wallet", type = WalletType.DIGITAL_WALLET, balance = 0.0, colorHex = 0xFFA78BFA, iconKey = "digital", isDefault = false)
        )
    }
}
