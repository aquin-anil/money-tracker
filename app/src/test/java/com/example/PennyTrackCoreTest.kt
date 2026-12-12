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

    @Test
    fun `bigdecimal monetary helpers prevent float drift, negative zero, and scientific notation`() {
        assertEquals(0.30, CurrencyFormatter.addAmounts(0.1, 0.2), 0.0)
        assertEquals(0.30, CurrencyFormatter.sumAmounts(listOf(0.1, 0.2)), 0.0)
        assertEquals(0.0, CurrencyFormatter.subtractAmounts(100.0, 100.0), 0.0)
        assertEquals("₹0", CurrencyFormatter.format(-0.001, CurrencyOption.INR))
        assertEquals("10000000", CurrencyFormatter.formatEditableAmount(10_000_000.0))
        assertEquals("0", CurrencyFormatter.formatEditableAmount(-0.0))
        assertEquals("1234.5", CurrencyFormatter.formatEditableAmount(1234.50))
    }

    @Test
    fun `date picker utc conversion preserves calendar day across western and eastern timezones`() {
        val originalTz = java.util.TimeZone.getDefault()
        try {
            listOf("America/Los_Angeles", "Asia/Kolkata", "UTC").forEach { tzId ->
                java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(tzId))
                val localCal = Calendar.getInstance().apply {
                    set(2026, Calendar.MARCH, 15, 22, 45, 30)
                    set(Calendar.MILLISECOND, 0)
                }
                val utcPickerMillis = CurrencyFormatter.localMillisToUtcPickerDate(localCal.timeInMillis)
                val restoredStart = CurrencyFormatter.utcPickerDateToLocalDayStart(utcPickerMillis)
                val restoredEnd = CurrencyFormatter.utcPickerDateToLocalDayEnd(utcPickerMillis)
                val restoredTime = CurrencyFormatter.utcPickerDateToLocalPreservingTime(utcPickerMillis, localCal.timeInMillis)

                val checkStart = Calendar.getInstance().apply { timeInMillis = restoredStart }
                val checkEnd = Calendar.getInstance().apply { timeInMillis = restoredEnd }
                val checkTime = Calendar.getInstance().apply { timeInMillis = restoredTime }

                assertEquals(2026, checkStart.get(Calendar.YEAR))
                assertEquals(Calendar.MARCH, checkStart.get(Calendar.MONTH))
                assertEquals(15, checkStart.get(Calendar.DAY_OF_MONTH))
                assertEquals(0, checkStart.get(Calendar.HOUR_OF_DAY))

                assertEquals(15, checkEnd.get(Calendar.DAY_OF_MONTH))
                assertEquals(23, checkEnd.get(Calendar.HOUR_OF_DAY))
                assertEquals(59, checkEnd.get(Calendar.MINUTE))

                assertEquals(15, checkTime.get(Calendar.DAY_OF_MONTH))
                assertEquals(22, checkTime.get(Calendar.HOUR_OF_DAY))
                assertEquals(45, checkTime.get(Calendar.MINUTE))
            }
        } finally {
            java.util.TimeZone.setDefault(originalTz)
        }
    }

    @Test
    fun `backup parser rejects non-finite or negative amounts and sanitizes orphan references`() {
        val badJson = """
            {
              "schemaVersion": 1,
              "wallets": [{"id":1,"name":"Cash","type":"CASH","balance":100.0,"colorHex":1,"iconKey":"cash","isDefault":true,"createdAt":1}],
              "categories": [],
              "transactions": [{"id":1,"amount":-50.0,"type":"EXPENSE","categoryId":1,"categoryName":"Food","walletId":1,"paymentMethod":"CASH","description":"Bad","notes":"","timestamp":1,"recurringId":null,"createdAt":1}],
              "budgets": []
            }
        """.trimIndent()
        assertTrue(ExportManager.parseBackup(badJson).isFailure)

        val orphanJson = """
            {
              "schemaVersion": 1,
              "wallets": [{"id":10,"name":"  ","type":"CASH","balance":500.0,"colorHex":1,"iconKey":"","isDefault":true,"createdAt":1}],
              "categories": [{"id":1,"name":"Food","type":"EXPENSE","iconKey":"food","colorHex":1,"isDefault":true}],
              "transactions": [{"id":5,"amount":250.0,"type":"EXPENSE","categoryId":999,"categoryName":"Missing","walletId":888,"paymentMethod":"CASH","description":"   ","notes":"ok","timestamp":1,"recurringId":null,"createdAt":1}],
              "budgets": [{"id":2,"categoryId":null,"categoryName":"Overall","limitAmount":1000.0,"month":15,"year":2026,"alertThresholdPercent":10}]
            }
        """.trimIndent()
        val parsed = ExportManager.parseBackup(orphanJson)
        assertTrue(parsed.isSuccess)
        val entities = with(ExportManager) { parsed.getOrThrow().toEntities() }
        assertEquals("Wallet", entities.wallets.first().name)
        assertEquals(10L, entities.transactions.first().walletId)
        assertEquals(1L, entities.transactions.first().categoryId)
        assertEquals("Food", entities.transactions.first().description)
        assertEquals(12, entities.budgets.first().month)
        assertEquals(50, entities.budgets.first().alertThresholdPercent)
    }

    @Test
    fun `smart insights engine honors budget, unusual spending, and recurring reminder toggles`() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 15, 12, 0, 0)
        }.timeInMillis
        val prevMonth = Calendar.getInstance().apply {
            set(2026, Calendar.APRIL, 10, 12, 0, 0)
        }.timeInMillis
        val txs = listOf(
            TransactionEntity(id = 1, amount = 100.0, type = TransactionType.EXPENSE, categoryId = 1, categoryName = "Food", walletId = 1, paymentMethod = PaymentMethod.UPI, description = "Apr Food", timestamp = prevMonth),
            TransactionEntity(id = 2, amount = 500.0, type = TransactionType.EXPENSE, categoryId = 1, categoryName = "Food", walletId = 1, paymentMethod = PaymentMethod.UPI, description = "May Food", timestamp = now)
        )
        val budgets = listOf(
            com.example.data.local.BudgetEntity(id = 1, categoryId = null, categoryName = "Overall Monthly", limitAmount = 400.0, month = 5, year = 2026, alertThresholdPercent = 80)
        )
        val recurring = listOf(
            com.example.data.local.RecurringTransactionEntity(id = 1, title = "Internet", amount = 999.0, type = TransactionType.EXPENSE, categoryId = 7, categoryName = "Bills", walletId = 1, paymentMethod = PaymentMethod.UPI, frequency = com.example.data.model.RecurringFrequency.MONTHLY, nextDueDateMillis = now + 86_400_000L)
        )

        val allOn = SmartInsightsEngine.generateInsights(txs, budgets, recurring, CurrencyOption.INR, now, true, true, true)
        assertTrue(allOn.any { it.id.startsWith("unusual_") })
        assertTrue(allOn.any { it.id.startsWith("budget_over_") })
        assertTrue(allOn.any { it.id == "upcoming_bills" })

        val allOff = SmartInsightsEngine.generateInsights(txs, budgets, recurring, CurrencyOption.INR, now, false, false, false)
        assertTrue(allOff.none { it.id.startsWith("unusual_") })
        assertTrue(allOff.none { it.id.startsWith("budget_") })
        assertTrue(allOff.none { it.id == "upcoming_bills" })
    }
}
