package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DebtRecordEntity
import com.example.data.local.LoanEmiEntity
import com.example.data.local.PennyTrackDatabase
import com.example.data.local.SplitExpenseEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.BookType
import com.example.data.model.DebtDirection
import com.example.data.model.PaymentMethod
import com.example.data.model.TransactionType
import com.example.data.repository.PennyTrackRepository
import com.example.data.repository.SplitParticipantInput
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdvancedMigrationAndUiTest {

    @Test
    fun `room migration 1 to 2 preserves v1 records and links them to default personal book`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_v1_v2.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()
        dbFile.parentFile?.mkdirs()

        // Create authentic v1 SQLite database manually and seed rows
        val v1Helper = object : SQLiteOpenHelper(context, dbName, null, 1) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL("CREATE TABLE `wallets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, `balance` REAL NOT NULL, `colorHex` INTEGER NOT NULL, `iconKey` TEXT NOT NULL, `isDefault` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE `categories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `colorHex` INTEGER NOT NULL, `isDefault` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE `transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `amount` REAL NOT NULL, `type` TEXT NOT NULL, `categoryId` INTEGER NOT NULL, `categoryName` TEXT NOT NULL, `walletId` INTEGER NOT NULL, `paymentMethod` TEXT NOT NULL, `description` TEXT NOT NULL, `notes` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `recurringId` INTEGER, `createdAt` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX `index_transactions_timestamp` ON `transactions` (`timestamp`)")
                db.execSQL("CREATE INDEX `index_transactions_categoryId` ON `transactions` (`categoryId`)")
                db.execSQL("CREATE INDEX `index_transactions_walletId` ON `transactions` (`walletId`)")
                db.execSQL("CREATE INDEX `index_transactions_type` ON `transactions` (`type`)")
                db.execSQL("CREATE TABLE `budgets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `categoryId` INTEGER, `categoryName` TEXT NOT NULL, `limitAmount` REAL NOT NULL, `month` INTEGER NOT NULL, `year` INTEGER NOT NULL, `alertThresholdPercent` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX `index_budgets_month_year` ON `budgets` (`month`, `year`)")
                db.execSQL("CREATE TABLE `savings_goals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `targetAmount` REAL NOT NULL, `currentAmount` REAL NOT NULL, `targetDateMillis` INTEGER NOT NULL, `iconKey` TEXT NOT NULL, `colorHex` INTEGER NOT NULL, `isCompleted` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE `recurring_transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `amount` REAL NOT NULL, `type` TEXT NOT NULL, `categoryId` INTEGER NOT NULL, `categoryName` TEXT NOT NULL, `walletId` INTEGER NOT NULL, `paymentMethod` TEXT NOT NULL, `frequency` TEXT NOT NULL, `nextDueDateMillis` INTEGER NOT NULL, `notes` TEXT NOT NULL, `isActive` INTEGER NOT NULL, `lastExecutedMillis` INTEGER)")

                db.execSQL("INSERT INTO `wallets` VALUES (1, 'Bank Account', 'BANK_ACCOUNT', 25000.0, 1, 'bank', 1, 1000)")
                db.execSQL("INSERT INTO `categories` VALUES (1, 'Food', 'EXPENSE', 'food', 1, 1)")
                db.execSQL("INSERT INTO `transactions` VALUES (10, 450.0, 'EXPENSE', 1, 'Food', 1, 'UPI', 'Biryani', 'lunch', 2000, NULL, 2000)")
                db.execSQL("INSERT INTO `budgets` VALUES (1, NULL, 'Overall Monthly', 15000.0, 5, 2026, 80)")
            }
            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
        }
        v1Helper.writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, PennyTrackDatabase::class.java, dbName)
            .addMigrations(PennyTrackDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        try {
            val books = migratedDb.financialBookDao().getAllOnce()
            assertTrue(books.any { it.id == 1L && it.name == "Personal" })

            val migratedWallets = migratedDb.walletDao().getByBookOnce(1L)
            assertEquals(1, migratedWallets.size)
            assertEquals(25000.0, migratedWallets.first().balance, 0.01)

            val migratedTxs = migratedDb.transactionDao().getByBookOnce(1L)
            assertEquals(1, migratedTxs.size)
            assertEquals("Biryani", migratedTxs.first().description)
            assertEquals(1L, migratedTxs.first().bookId)

            val migratedBudgets = migratedDb.budgetDao().getByBookOnce(1L)
            assertEquals(1, migratedBudgets.size)
            assertEquals(15000.0, migratedBudgets.first().limitAmount, 0.01)
        } finally {
            migratedDb.close()
            File(dbFile.absolutePath).delete()
        }
    }

    @Test
    fun `multi-book isolation split settlement debts emis and net worth sync work end to end`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = PennyTrackDatabase.createInMemoryForTest(context)
        val repo = PennyTrackRepository(db)
        val adv = repo.advanced

        try {
            repo.ensureSeeded()
            val personalWallet = repo.observeWallets(1L).first().first()

            // Create Business book with isolated wallets & transactions
            val bizBookId = adv.createBook("Business Ledger", BookType.BUSINESS, 0xFF22D3EE, "business")
            val bizWallet = repo.observeWallets(bizBookId).first().first()

            repo.addTransaction(
                TransactionEntity(
                    amount = 80_000.0,
                    type = TransactionType.INCOME,
                    categoryId = repo.observeCategories(bizBookId).first().first { it.type == TransactionType.INCOME }.id,
                    categoryName = "Business",
                    walletId = bizWallet.id,
                    paymentMethod = PaymentMethod.BANK_TRANSFER,
                    description = "Client Retainer",
                    bookId = bizBookId
                )
            )
            assertEquals(0, repo.observeTransactions(1L).first().size)
            assertEquals(1, repo.observeTransactions(bizBookId).first().size)

            // Split bill settlement flow
            val splitId = adv.createSplitExpense(
                SplitExpenseEntity(bookId = 1L, title = "Dinner", totalAmount = 1200.0, paidBy = "You"),
                listOf(
                    SplitParticipantInput("You", 600.0, 50.0, isPayer = true),
                    SplitParticipantInput("Rohan", 600.0, 50.0, isPayer = false)
                )
            )
            val unpaidPart = adv.allSplitParticipants.first().first { it.splitExpenseId == splitId && !it.isSettled }
            adv.settleSplitParticipant(unpaidPart.id)
            assertTrue(adv.observeSplitExpenses(1L).first().first { it.id == splitId }.isSettled)

            // Debt repayment flow
            val debtId = adv.upsertDebt(
                DebtRecordEntity(bookId = 1L, personName = "Sam", direction = DebtDirection.BORROWED, totalAmount = 5000.0, remainingAmount = 5000.0)
            )
            adv.recordDebtRepayment(debtId, 2000.0, "Part 1")
            assertEquals(3000.0, adv.observeDebts(1L).first().first { it.id == debtId }.remainingAmount, 0.01)

            // Loan EMI flow
            val loanId = adv.upsertLoan(
                LoanEmiEntity(
                    bookId = 1L,
                    name = "Laptop EMI",
                    lenderName = "HDFC",
                    principalAmount = 60_000.0,
                    annualInterestRate = 12.0,
                    emiAmount = 5500.0,
                    totalInstallments = 12,
                    remainingInstallments = 12,
                    nextDueDateMillis = System.currentTimeMillis(),
                    walletId = personalWallet.id
                )
            )
            adv.payLoanInstallment(loanId, recordExpenseTx = true)
            assertEquals(11, adv.observeLoans(1L).first().first { it.id == loanId }.remainingInstallments)

            // Sync Net Worth for book 1
            adv.syncNetWorthFromAccounts(1L)
            val nwItems = adv.observeNetWorthItems(1L).first()
            assertTrue(nwItems.any { it.name.contains("Borrowed", true) && it.amount == 3000.0 })
            assertTrue(nwItems.any { it.name.contains("Outstanding Loan", true) && it.amount > 50_000.0 })
        } finally {
            db.close()
        }
    }
}
