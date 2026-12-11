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
}
