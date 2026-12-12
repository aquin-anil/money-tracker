package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PennyTrackDatabase
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.TransactionType
import com.example.data.repository.PennyTrackRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var database: PennyTrackDatabase
    private lateinit var repository: PennyTrackRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PennyTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PennyTrackRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `app name matches PennyTrack`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("PennyTrack", context.getString(R.string.app_name))
    }

    @Test
    fun `adding updating and deleting transactions updates wallet balance atomically`() = runTest {
        repository.ensureSeeded()
        val initialWallets = repository.wallets.first()
        assertEquals(4, initialWallets.size)
        val bankId = initialWallets.first().id

        val incomeId = repository.addTransaction(
            TransactionEntity(
                amount = 100000.0,
                type = TransactionType.INCOME,
                categoryId = 8,
                categoryName = "Salary",
                walletId = bankId,
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                description = "Salary"
            )
        )
        assertEquals(100000.0, database.walletDao().getById(bankId)!!.balance, 0.01)

        val expId = repository.addTransaction(
            TransactionEntity(
                amount = 15000.0,
                type = TransactionType.EXPENSE,
                categoryId = 7,
                categoryName = "Bills",
                walletId = bankId,
                paymentMethod = PaymentMethod.UPI,
                description = "Rent"
            )
        )
        assertEquals(85000.0, database.walletDao().getById(bankId)!!.balance, 0.01)

        val insertedExp = database.transactionDao().getById(expId)!!
        repository.updateTransaction(insertedExp.copy(amount = 20000.0))
        assertEquals(80000.0, database.walletDao().getById(bankId)!!.balance, 0.01)

        repository.deleteTransaction(database.transactionDao().getById(expId)!!)
        assertEquals(100000.0, database.walletDao().getById(bankId)!!.balance, 0.01)

        assertTrue(incomeId > 0L)
    }

    @Test
    fun `savings goal contribution updates progress and backup restore roundtrips`() = runTest {
        repository.ensureSeeded()
        val goalId = repository.upsertSavingsGoal(
            SavingsGoalEntity(
                name = "Emergency Fund",
                targetAmount = 50000.0,
                currentAmount = 20000.0,
                targetDateMillis = System.currentTimeMillis() + 86400000L
            )
        )
        repository.contributeToGoal(goalId, 30000.0, deductFromWalletId = null)
        val updatedGoal = database.savingsGoalDao().getById(goalId)!!
        assertEquals(50000.0, updatedGoal.currentAmount, 0.01)
        assertTrue(updatedGoal.isCompleted)

        val backupJson = repository.exportBackupJson()
        repository.clearAllAndResetDefaults()
        assertEquals(0, repository.savingsGoals.first().size)

        val restoreResult = repository.restoreFromBackupJson(backupJson)
        assertTrue(restoreResult.isSuccess)
        assertEquals(1, repository.savingsGoals.first().size)
        assertEquals("Emergency Fund", repository.savingsGoals.first().first().name)
    }

    @Test
    fun `security helper hashes PIN with PBKDF2 and verifies both PBKDF2 and legacy SHA-256 hashes`() {
        val salt = com.example.domain.SecurityHelper.generateSalt()
        val pbkdf2Hash = com.example.domain.SecurityHelper.hashPin("2580", salt)
        assertTrue(pbkdf2Hash.startsWith("pbkdf2:"))
        assertTrue(com.example.domain.SecurityHelper.verifyPin("2580", pbkdf2Hash, salt))
        assertTrue(!com.example.domain.SecurityHelper.verifyPin("1234", pbkdf2Hash, salt))

        val legacyHash = com.example.domain.SecurityHelper.legacySha256HashPin("9012", salt)
        assertTrue(com.example.domain.SecurityHelper.verifyPin("9012", legacyHash, salt))
        assertTrue(!com.example.domain.SecurityHelper.verifyPin("0000", legacyHash, salt))
    }

    @Test
    fun `deleting a wallet reassigns linked transactions and recurring schedules instead of orphaning them`() = runTest {
        repository.ensureSeeded()
        val wallets = repository.wallets.first()
        val bank = wallets.first { it.isDefault }
        val custom = wallets.first { !it.isDefault }

        val txId = repository.addTransaction(
            TransactionEntity(
                amount = 500.0,
                type = TransactionType.EXPENSE,
                categoryId = 1,
                categoryName = "Food",
                walletId = custom.id,
                paymentMethod = PaymentMethod.UPI,
                description = "Coffee"
            )
        )
        val recId = repository.upsertRecurring(
            com.example.data.local.RecurringTransactionEntity(
                title = "Streaming",
                amount = 199.0,
                type = TransactionType.EXPENSE,
                categoryId = 5,
                categoryName = "Entertainment",
                walletId = custom.id,
                paymentMethod = PaymentMethod.UPI,
                frequency = com.example.data.model.RecurringFrequency.MONTHLY,
                nextDueDateMillis = System.currentTimeMillis() + 86_400_000L
            )
        )

        assertTrue(repository.deleteWallet(custom))
        assertEquals(bank.id, database.transactionDao().getById(txId)!!.walletId)
        assertEquals(bank.id, database.recurringTransactionDao().getAllOnce().first { it.id == recId }.walletId)
    }

    @Test
    fun `processDueRecurring catches up overdue cycles while preserving anchor day`() = runTest {
        repository.ensureSeeded()
        val walletId = repository.wallets.first().first().id
        val startCal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.JANUARY, 10, 9, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val nowCal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.MARCH, 20, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }

        val recId = repository.upsertRecurring(
            com.example.data.local.RecurringTransactionEntity(
                title = "SIP",
                amount = 1000.0,
                type = TransactionType.EXPENSE,
                categoryId = 7,
                categoryName = "Bills",
                walletId = walletId,
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                frequency = com.example.data.model.RecurringFrequency.MONTHLY,
                nextDueDateMillis = startCal.timeInMillis
            )
        )

        val posted = repository.processDueRecurring(nowCal.timeInMillis)
        assertEquals(3, posted) // Jan 10, Feb 10, Mar 10

        val updated = database.recurringTransactionDao().getAllOnce().first { it.id == recId }
        val nextCal = java.util.Calendar.getInstance().apply { timeInMillis = updated.nextDueDateMillis }
        assertEquals(java.util.Calendar.APRIL, nextCal.get(java.util.Calendar.MONTH))
        assertEquals(10, nextCal.get(java.util.Calendar.DAY_OF_MONTH))
        assertEquals(-3000.0, database.walletDao().getById(walletId)!!.balance, 0.01)
    }

    @Test
    fun `csv export escapes commas quotes and newlines cleanly`() {
        val txs = listOf(
            TransactionEntity(
                id = 1,
                amount = 1234.5,
                type = TransactionType.EXPENSE,
                categoryId = 1,
                categoryName = "Food",
                walletId = 1,
                paymentMethod = PaymentMethod.UPI,
                description = "Dinner, \"Special\"",
                notes = "Line1\nLine2"
            )
        )
        val csv = com.example.domain.ExportManager.generateCsvReport(
            transactions = txs,
            wallets = PennyTrackDatabase.defaultWallets,
            currency = com.example.data.model.CurrencyOption.INR
        )
        assertTrue(csv.contains("\"Dinner, \"\"Special\"\"\""))
        assertTrue(csv.contains("\"Line1\nLine2\""))
        assertTrue(csv.contains("1234.50"))
    }

    @Test
    @Config(sdk = [36], shadows = [TestShadowPdfDocument::class])
    fun `writePdfReport paginates cleanly beyond 120 transactions without crashing`() {
        TestShadowPdfDocument.reset()
        val wallets = PennyTrackDatabase.defaultWallets
        val categories = PennyTrackDatabase.defaultCategories
        val now = System.currentTimeMillis()
        val txs = (1..150).map { i ->
            TransactionEntity(
                id = i.toLong(),
                amount = 125.50,
                type = TransactionType.EXPENSE,
                categoryId = 1,
                categoryName = "Food",
                walletId = 1,
                paymentMethod = PaymentMethod.UPI,
                description = "Merchant Expense Entry #$i with long name",
                timestamp = now - i * 3_600_000L
            )
        }
        val report = com.example.domain.AnalyticsCalculator.calculateReport(
            transactions = txs,
            categories = categories,
            period = com.example.data.model.ReportPeriod.YEARLY,
            nowMillis = now
        )
        val out = java.io.ByteArrayOutputStream()
        com.example.domain.ExportManager.writePdfReport(out, report, wallets, com.example.data.model.CurrencyOption.INR)
        assertTrue(TestShadowPdfDocument.startedPages > 3)
        assertEquals(TestShadowPdfDocument.startedPages, TestShadowPdfDocument.finishedPages)
        assertTrue(TestShadowPdfDocument.closed)
        assertEquals("%PDF-", String(out.toByteArray().copyOfRange(0, 5), Charsets.US_ASCII))
    }
}

@org.robolectric.annotation.Implements(android.graphics.pdf.PdfDocument::class)
class TestShadowPdfDocument {
    @org.robolectric.annotation.Implementation
    fun __constructor__() {
        // Skip nativeCreateDocument() in host JVM Robolectric
    }

    @org.robolectric.annotation.Implementation
    fun startPage(pageInfo: android.graphics.pdf.PdfDocument.PageInfo): android.graphics.pdf.PdfDocument.Page {
        startedPages++
        val bitmap = android.graphics.Bitmap.createBitmap(
            pageInfo.pageWidth,
            pageInfo.pageHeight,
            android.graphics.Bitmap.Config.ARGB_8888
        )
        val canvas = android.graphics.Canvas(bitmap)
        val ctor = android.graphics.pdf.PdfDocument.Page::class.java.getDeclaredConstructor(
            android.graphics.Canvas::class.java,
            android.graphics.pdf.PdfDocument.PageInfo::class.java
        )
        ctor.isAccessible = true
        return ctor.newInstance(canvas, pageInfo)
    }

    @org.robolectric.annotation.Implementation
    fun finishPage(page: android.graphics.pdf.PdfDocument.Page) {
        finishedPages++
    }

    @org.robolectric.annotation.Implementation
    fun writeTo(out: java.io.OutputStream) {
        out.write("%PDF-1.4\n%%EOF\n".toByteArray(Charsets.US_ASCII))
    }

    @org.robolectric.annotation.Implementation
    fun close() {
        closed = true
    }

    companion object {
        var startedPages = 0
        var finishedPages = 0
        var closed = false

        fun reset() {
            startedPages = 0
            finishedPages = 0
            closed = false
        }
    }
}
