package com.example

import com.example.data.local.CategoryEntity
import com.example.data.local.PennyTrackDatabase
import com.example.data.local.TransactionEntity
import com.example.data.model.CurrencyOption
import com.example.data.model.PaymentMethod
import com.example.data.model.ReportPeriod
import com.example.data.model.TransactionType
import com.example.domain.AnalyticsCalculator
import com.example.domain.CurrencyFormatter
import com.example.domain.ExportManager
import com.example.domain.SmartInsightsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class PennyTrackCoreTest {

    @Test
    fun `indian currency formatting supports lakhs and crores accurately`() {
        assertEquals("₹1,00,000", CurrencyFormatter.format(100000.0, CurrencyOption.INR))
        assertEquals("₹12,34,567.50", CurrencyFormatter.format(1234567.5, CurrencyOption.INR))
        assertEquals("₹1,00,00,000", CurrencyFormatter.format(10_000_000.0, CurrencyOption.INR))
        assertEquals("-₹50,000", CurrencyFormatter.format(-50000.0, CurrencyOption.INR))
        assertEquals("₹••••••", CurrencyFormatter.format(100000.0, CurrencyOption.INR, hideValue = true))
        assertEquals("$1,234,567.89", CurrencyFormatter.format(1234567.89, CurrencyOption.USD))
    }

    @Test
    fun `monetary input validation rejects invalid numbers and accepts clean decimals`() {
        assertTrue(CurrencyFormatter.validateMonetaryInput("").isFailure)
        assertTrue(CurrencyFormatter.validateMonetaryInput("-50").isFailure)
        assertTrue(CurrencyFormatter.validateMonetaryInput("0").isFailure)
        assertTrue(CurrencyFormatter.validateMonetaryInput("12.345").isFailure)
        assertTrue(CurrencyFormatter.validateMonetaryInput("abc").isFailure)

        val valid = CurrencyFormatter.validateMonetaryInput("1,00,000.50")
        assertTrue(valid.isSuccess)
        assertEquals(100000.50, valid.getOrThrow(), 0.001)
    }

    @Test
    fun `smart category suggestion matches merchant keywords and history`() {
        val cats: List<CategoryEntity> = PennyTrackDatabase.defaultCategories
        val food = SmartInsightsEngine.suggestCategory("Swiggy dinner order", TransactionType.EXPENSE, cats, emptyList())
        assertEquals("Food", food?.name)

        val transport = SmartInsightsEngine.suggestCategory("Uber cab to airport", TransactionType.EXPENSE, cats, emptyList())
        assertEquals("Transport", transport?.name)

        val freelance = SmartInsightsEngine.suggestCategory("Upwork client invoice", TransactionType.INCOME, cats, emptyList())
        assertEquals("Freelancing", freelance?.name)
    }

    @Test
    fun `analytics calculator computes accurate savings rate and category slices`() {
        val now = Calendar.getInstance().timeInMillis
        val txs = listOf(
            TransactionEntity(id = 1, amount = 100000.0, type = TransactionType.INCOME, categoryId = 8, categoryName = "Salary", walletId = 1, paymentMethod = PaymentMethod.BANK_TRANSFER, description = "Salary", timestamp = now),
            TransactionEntity(id = 2, amount = 20000.0, type = TransactionType.EXPENSE, categoryId = 7, categoryName = "Bills", walletId = 1, paymentMethod = PaymentMethod.UPI, description = "Rent", timestamp = now),
            TransactionEntity(id = 3, amount = 5000.0, type = TransactionType.EXPENSE, categoryId = 1, categoryName = "Food", walletId = 2, paymentMethod = PaymentMethod.UPI, description = "Groceries", timestamp = now)
        )
        val report = AnalyticsCalculator.calculateReport(txs, PennyTrackDatabase.defaultCategories, ReportPeriod.MONTHLY, now)
        assertEquals(100000.0, report.totalIncome, 0.01)
        assertEquals(25000.0, report.totalExpense, 0.01)
        assertEquals(75000.0, report.netSavings, 0.01)
        assertEquals(75.0, report.savingsPercentage, 0.01)
        assertEquals("Bills", report.categoryBreakdown.first().categoryName)
        assertEquals(80f, report.categoryBreakdown.first().percentage, 0.1f)
    }

    @Test
    fun `json backup serialization and parsing roundtrips cleanly`() {
        val json = ExportManager.serializeBackup(
            wallets = PennyTrackDatabase.defaultWallets,
            categories = PennyTrackDatabase.defaultCategories,
            transactions = listOf(
                TransactionEntity(id = 1, amount = 450.0, type = TransactionType.EXPENSE, categoryId = 1, categoryName = "Food", walletId = 2, paymentMethod = PaymentMethod.UPI, description = "Chai & Snacks")
            ),
            budgets = emptyList(),
            goals = emptyList(),
            recurring = emptyList()
        )
        val parsed = ExportManager.parseBackup(json)
        assertTrue(parsed.isSuccess)
        val payload = parsed.getOrThrow()
        assertNotNull(payload)
        assertEquals(4, payload.wallets.size)
        assertEquals(11, payload.categories.size)
        assertEquals(1, payload.transactions.size)
        assertEquals(450.0, payload.transactions.first().amount, 0.01)
    }

    @Test
    fun `standalone biometric preference enables app lock without requiring PIN`() {
        val biometricOnly = com.example.data.local.UserPreferences(biometricEnabled = true)
        assertTrue(biometricOnly.isAppLockEnabled)
        assertTrue(!biometricOnly.isPinEnabled)

        val unlocked = com.example.data.local.UserPreferences(biometricEnabled = false)
        assertTrue(!unlocked.isAppLockEnabled)
    }
}
