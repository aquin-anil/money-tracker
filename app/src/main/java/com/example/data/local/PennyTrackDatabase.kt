package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.BookType
import com.example.data.model.TransactionType
import com.example.data.model.WalletType
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [
        WalletEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        SavingsGoalEntity::class,
        RecurringTransactionEntity::class,
        FinancialBookEntity::class,
        SubcategoryEntity::class,
        TransactionTemplateEntity::class,
        SplitExpenseEntity::class,
        SplitParticipantEntity::class,
        SavingsChallengeEntity::class,
        SubscriptionEntity::class,
        DebtRecordEntity::class,
        DebtPaymentEntity::class,
        LoanEmiEntity::class,
        LoanPaymentEntity::class,
        SpendingChallengeEntity::class,
        NetWorthItemEntity::class,
        NetWorthSnapshotEntity::class
    ],
    version = 2,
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

    abstract fun financialBookDao(): FinancialBookDao
    abstract fun subcategoryDao(): SubcategoryDao
    abstract fun transactionTemplateDao(): TransactionTemplateDao
    abstract fun splitExpenseDao(): SplitExpenseDao
    abstract fun savingsChallengeDao(): SavingsChallengeDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun debtDao(): DebtDao
    abstract fun loanEmiDao(): LoanEmiDao
    abstract fun spendingChallengeDao(): SpendingChallengeDao
    abstract fun netWorthDao(): NetWorthDao

    companion object {
        const val DATABASE_NAME = "pennytrack_local.db"

        @Volatile
        private var INSTANCE: PennyTrackDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Ensure default book exists for all migrated records
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `financial_books` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `colorHex` INTEGER NOT NULL,
                        `iconKey` TEXT NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `financial_books` (`id`, `name`, `type`, `colorHex`, `iconKey`, `isDefault`, `createdAt`)
                    VALUES (1, 'Personal', 'PERSONAL', 4279294368, 'person', 1, ${System.currentTimeMillis()})
                    """.trimIndent()
                )

                // Core table upgrades
                db.execSQL("ALTER TABLE `wallets` ADD COLUMN `bookId` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_wallets_bookId` ON `wallets` (`bookId`)")

                db.execSQL("ALTER TABLE `categories` ADD COLUMN `bookId` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_bookId` ON `categories` (`bookId`)")

                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `bookId` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `subcategoryName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `tagsCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `attachmentPath` TEXT")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `isFavorite` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `splitGroupId` INTEGER")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `splitPartLabel` TEXT")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_timestamp` ON `transactions` (`timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_walletId` ON `transactions` (`walletId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_type` ON `transactions` (`type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_bookId` ON `transactions` (`bookId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_splitGroupId` ON `transactions` (`splitGroupId`)")

                db.execSQL("ALTER TABLE `budgets` ADD COLUMN `bookId` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `budgets` ADD COLUMN `rolloverEnabled` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `budgets` ADD COLUMN `carriedOverAmount` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_budgets_month_year` ON `budgets` (`month`, `year`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_budgets_bookId` ON `budgets` (`bookId`)")

                db.execSQL("ALTER TABLE `savings_goals` ADD COLUMN `bookId` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_goals_bookId` ON `savings_goals` (`bookId`)")

                db.execSQL("ALTER TABLE `recurring_transactions` ADD COLUMN `bookId` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_transactions_bookId` ON `recurring_transactions` (`bookId`)")

                // New advanced tables
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `subcategories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `bookId` INTEGER NOT NULL,
                        `categoryId` INTEGER NOT NULL,
                        `name` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_subcategories_bookId` ON `subcategories` (`bookId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_subcategories_categoryId` ON `subcategories` (`categoryId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `transaction_templates` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `bookId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `type` TEXT NOT NULL,
                        `categoryId` INTEGER NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `subcategoryName` TEXT NOT NULL,
                        `walletId` INTEGER NOT NULL,
                        `paymentMethod` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `tagsCsv` TEXT NOT NULL,
                        `isFavorite` INTEGER NOT NULL,
                        `usageCount` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transaction_templates_bookId` ON `transaction_templates` (`bookId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `split_expenses` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `bookId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `totalAmount` REAL NOT NULL,
                        `paidBy` TEXT NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `dateMillis` INTEGER NOT NULL,
                        `isEqualSplit` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `isSettled` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_split_expenses_bookId` ON `split_expenses` (`bookId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `split_participants` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `splitExpenseId` INTEGER NOT NULL,
                        `personName` TEXT NOT NULL,
                        `shareAmount` REAL NOT NULL,
                        `sharePercent` REAL NOT NULL,
                        `paidAmount` REAL NOT NULL,
                        `isSettled` INTEGER NOT NULL,
                        `settledAtMillis` INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_split_participants_splitExpenseId` ON `split_participants` (`splitExpenseId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `savings_challenges` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `bookId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `durationType` TEXT NOT NULL,
                        `targetAmount` REAL NOT NULL,
                        `stepAmount` REAL NOT NULL,
                        `totalSteps` INTEGER NOT NULL,
                        `completedSteps` INTEGER NOT NULL,
                        `currentAmount` REAL NOT NULL,
                        `startDateMillis` INTEGER NOT NULL,
                        `endDateMillis` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `completedAtMillis` INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_challenges_bookId` ON `savings_challenges` (`bookId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `subscriptions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `bookId` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `billingCycle` TEXT NOT NULL,
                        `nextRenewalMillis` INTEGER NOT NULL,
                        `walletId` INTEGER NOT NULL,
                        `paymentMethod` TEXT NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `reminderDaysBefore` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `cancelledAtMillis` INTEGER,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscriptions_bookId` ON `subscriptions` (`bookId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscriptions_nextRenewalMillis` ON `subscriptions` (`nextRenewalMillis`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `debt_records` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `bookId` INTEGER NOT NULL,
                        `personName` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `totalAmount` REAL NOT NULL,
                        `remainingAmount` REAL NOT NULL,
                        `dueDateMillis` INTEGER,
                        `notes` TEXT NOT NULL,
                        `isSettled` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_debt_records_bookId` ON `debt_records` (`bookId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `debt_payments` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `debtId` INTEGER NOT NULL,
                        `amount` REAL NOT NULL,
                        `paidAtMillis` INTEGER NOT NULL,
                        `note` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_debt_payments_debtId` ON `debt_payments` (`debtId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `loan_emis` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `bookId` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `lenderName` TEXT NOT NULL,
                        `principalAmount` REAL NOT NULL,
                        `annualInterestRate` REAL NOT NULL,
                        `emiAmount` REAL NOT NULL,
                        `totalInstallments` INTEGER NOT NULL,
                        `remainingInstallments` INTEGER NOT NULL,
                        `nextDueDateMillis` INTEGER NOT NULL,
                        `walletId` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_emis_bookId` ON `loan_emis` (`bookId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_emis_nextDueDateMillis` ON `loan_emis` (`nextDueDateMillis`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `loan_payments` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `loanId` INTEGER NOT NULL,
                        `amountPaid` REAL NOT NULL,
                        `principalComponent` REAL NOT NULL,
                        `interestComponent` REAL NOT NULL,
                        `paidAtMillis` INTEGER NOT NULL,
                        `note` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_payments_loanId` ON `loan_payments` (`loanId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `spending_challenges` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `bookId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `targetAmount` REAL NOT NULL,
                        `targetDays` INTEGER NOT NULL,
                        `startDateMillis` INTEGER NOT NULL,
                        `endDateMillis` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `bestStreakDays` INTEGER NOT NULL,
                        `achievedAtMillis` INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_spending_challenges_bookId` ON `spending_challenges` (`bookId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `net_worth_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `bookId` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `notes` TEXT NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_net_worth_items_bookId` ON `net_worth_items` (`bookId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `net_worth_snapshots` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `bookId` INTEGER NOT NULL,
                        `month` INTEGER NOT NULL,
                        `year` INTEGER NOT NULL,
                        `totalAssets` REAL NOT NULL,
                        `totalLiabilities` REAL NOT NULL,
                        `netWorth` REAL NOT NULL,
                        `recordedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_net_worth_snapshots_bookId` ON `net_worth_snapshots` (`bookId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_net_worth_snapshots_year_month` ON `net_worth_snapshots` (`year`, `month`)")
            }
        }

        fun getInstance(context: Context): PennyTrackDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildEncryptedDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildEncryptedDatabase(context: Context): PennyTrackDatabase {
            val loadedCipher = runCatching {
                System.loadLibrary("sqlcipher")
                true
            }.getOrDefault(false)

            val builder = Room.databaseBuilder(
                context,
                PennyTrackDatabase::class.java,
                DATABASE_NAME
            ).addMigrations(MIGRATION_1_2)

            if (loadedCipher) {
                val passphrase = DatabaseKeyManager.getOrCreateDatabasePassphrase(context)
                runCatching {
                    DatabaseKeyManager.ensureDatabaseEncryptedIfNeeded(context, DATABASE_NAME, passphrase)
                }
                builder.openHelperFactory(SupportOpenHelperFactory(passphrase))
            }
            return builder.build()
        }

        fun createInMemoryForTest(context: Context): PennyTrackDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                PennyTrackDatabase::class.java
            )
                .allowMainThreadQueries()
                .build()
        }

        val defaultBook = FinancialBookEntity(
            id = 1L,
            name = "Personal",
            type = BookType.PERSONAL,
            colorHex = 0xFF10D9A0,
            iconKey = "person",
            isDefault = true
        )

        fun defaultCategoriesForBook(bookId: Long): List<CategoryEntity> = listOf(
            CategoryEntity(name = "Food", type = TransactionType.EXPENSE, iconKey = "food", colorHex = 0xFFFB923C, isDefault = true, bookId = bookId),
            CategoryEntity(name = "Shopping", type = TransactionType.EXPENSE, iconKey = "shopping", colorHex = 0xFFF472B6, isDefault = true, bookId = bookId),
            CategoryEntity(name = "Transport", type = TransactionType.EXPENSE, iconKey = "transport", colorHex = 0xFF38BDF8, isDefault = true, bookId = bookId),
            CategoryEntity(name = "Education", type = TransactionType.EXPENSE, iconKey = "education", colorHex = 0xFF818CF8, isDefault = true, bookId = bookId),
            CategoryEntity(name = "Entertainment", type = TransactionType.EXPENSE, iconKey = "entertainment", colorHex = 0xFFA78BFA, isDefault = true, bookId = bookId),
            CategoryEntity(name = "Health", type = TransactionType.EXPENSE, iconKey = "health", colorHex = 0xFFFB7185, isDefault = true, bookId = bookId),
            CategoryEntity(name = "Bills", type = TransactionType.EXPENSE, iconKey = "bills", colorHex = 0xFFFBBF24, isDefault = true, bookId = bookId),
            CategoryEntity(name = "Salary", type = TransactionType.INCOME, iconKey = "salary", colorHex = 0xFF10D9A0, isDefault = true, bookId = bookId),
            CategoryEntity(name = "Business", type = TransactionType.INCOME, iconKey = "business", colorHex = 0xFF22D3EE, isDefault = true, bookId = bookId),
            CategoryEntity(name = "Freelancing", type = TransactionType.INCOME, iconKey = "freelancing", colorHex = 0xFF2DD4BF, isDefault = true, bookId = bookId),
            CategoryEntity(name = "Other", type = TransactionType.EXPENSE, iconKey = "other", colorHex = 0xFF94A3B8, isDefault = true, bookId = bookId)
        )

        fun defaultWalletsForBook(bookId: Long): List<WalletEntity> = listOf(
            WalletEntity(name = "Bank Account", type = WalletType.BANK_ACCOUNT, balance = 0.0, colorHex = 0xFF22D3EE, iconKey = "bank", isDefault = true, bookId = bookId),
            WalletEntity(name = "UPI", type = WalletType.UPI, balance = 0.0, colorHex = 0xFF10D9A0, iconKey = "upi", isDefault = false, bookId = bookId),
            WalletEntity(name = "Cash Wallet", type = WalletType.CASH, balance = 0.0, colorHex = 0xFFFBBF24, iconKey = "cash", isDefault = false, bookId = bookId),
            WalletEntity(name = "Digital Wallet", type = WalletType.DIGITAL_WALLET, balance = 0.0, colorHex = 0xFFA78BFA, iconKey = "digital", isDefault = false, bookId = bookId)
        )

        val defaultCategories: List<CategoryEntity> = listOf(
            CategoryEntity(id = 1, name = "Food", type = TransactionType.EXPENSE, iconKey = "food", colorHex = 0xFFFB923C, bookId = 1L),
            CategoryEntity(id = 2, name = "Shopping", type = TransactionType.EXPENSE, iconKey = "shopping", colorHex = 0xFFF472B6, bookId = 1L),
            CategoryEntity(id = 3, name = "Transport", type = TransactionType.EXPENSE, iconKey = "transport", colorHex = 0xFF38BDF8, bookId = 1L),
            CategoryEntity(id = 4, name = "Education", type = TransactionType.EXPENSE, iconKey = "education", colorHex = 0xFF818CF8, bookId = 1L),
            CategoryEntity(id = 5, name = "Entertainment", type = TransactionType.EXPENSE, iconKey = "entertainment", colorHex = 0xFFA78BFA, bookId = 1L),
            CategoryEntity(id = 6, name = "Health", type = TransactionType.EXPENSE, iconKey = "health", colorHex = 0xFFFB7185, bookId = 1L),
            CategoryEntity(id = 7, name = "Bills", type = TransactionType.EXPENSE, iconKey = "bills", colorHex = 0xFFFBBF24, bookId = 1L),
            CategoryEntity(id = 8, name = "Salary", type = TransactionType.INCOME, iconKey = "salary", colorHex = 0xFF10D9A0, bookId = 1L),
            CategoryEntity(id = 9, name = "Business", type = TransactionType.INCOME, iconKey = "business", colorHex = 0xFF22D3EE, bookId = 1L),
            CategoryEntity(id = 10, name = "Freelancing", type = TransactionType.INCOME, iconKey = "freelancing", colorHex = 0xFF2DD4BF, bookId = 1L),
            CategoryEntity(id = 11, name = "Other", type = TransactionType.EXPENSE, iconKey = "other", colorHex = 0xFF94A3B8, bookId = 1L)
        )

        val defaultWallets: List<WalletEntity> = listOf(
            WalletEntity(id = 1, name = "Bank Account", type = WalletType.BANK_ACCOUNT, balance = 0.0, colorHex = 0xFF22D3EE, iconKey = "bank", isDefault = true, bookId = 1L),
            WalletEntity(id = 2, name = "UPI", type = WalletType.UPI, balance = 0.0, colorHex = 0xFF10D9A0, iconKey = "upi", isDefault = false, bookId = 1L),
            WalletEntity(id = 3, name = "Cash Wallet", type = WalletType.CASH, balance = 0.0, colorHex = 0xFFFBBF24, iconKey = "cash", isDefault = false, bookId = 1L),
            WalletEntity(id = 4, name = "Digital Wallet", type = WalletType.DIGITAL_WALLET, balance = 0.0, colorHex = 0xFFA78BFA, iconKey = "digital", isDefault = false, bookId = 1L)
        )
    }
}
