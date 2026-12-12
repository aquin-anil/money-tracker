package com.example

import com.example.data.local.BudgetEntity
import com.example.data.local.LoanEmiEntity
import com.example.data.local.NetWorthItemEntity
import com.example.data.local.NetWorthSnapshotEntity
import com.example.data.local.PennyTrackDatabase
import com.example.data.local.RecurringTransactionEntity
import com.example.data.local.SpendingChallengeEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.WalletEntity
import com.example.data.model.BillingCycle
import com.example.data.model.NetWorthCategory
import com.example.data.model.PaymentMethod
import com.example.data.model.RecurringFrequency
import com.example.data.model.SpendingChallengeType
import com.example.data.model.SubscriptionStatus
import com.example.data.model.TransactionType
import com.example.data.model.WalletType
import com.example.domain.BackupCrypto
import com.example.domain.BudgetRolloverCalculator
import com.example.domain.DuplicateDetector
import com.example.domain.LoanAmortizationCalculator
import com.example.domain.NetWorthCalculator
import com.example.domain.ReceiptParser
import com.example.domain.SafeToSpendCalculator
import com.example.domain.SpendingChallengeEvaluator
import com.example.domain.VoiceTransactionParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AdvancedFeatureTests {

    @Test
    fun `safe to spend calculator subtracts planned bills and non-double-counted budget reserves`() {
        val now = Calendar.getInstance().apply { set(2026, Calendar.MAY, 10, 12, 0, 0) }.timeInMillis
        val dueSoon = Calendar.getInstance().apply { set(2026, Calendar.MAY, 20, 12, 0, 0) }.timeInMillis

        val wallets = listOf(WalletEntity(id = 1, name = "Bank", type = WalletType.BANK_ACCOUNT, balance = 50_000.0, colorHex = 1, iconKey = "bank"))
        val txs = listOf(
            TransactionEntity(id = 1, amount = 4_000.0, type = TransactionType.EXPENSE, categoryId = 1, categoryName = "Food", walletId = 1, paymentMethod = PaymentMethod.UPI, description = "Groceries", timestamp = now)
        )
        val budgets = listOf(
            BudgetEntity(id = 1, categoryId = null, categoryName = "Overall", limitAmount = 20_000.0, month = 5, year = 2026),
            BudgetEntity(id = 2, categoryId = 1, categoryName = "Food", limitAmount = 6_000.0, month = 5, year = 2026)
        )
        val recurring = listOf(
            RecurringTransactionEntity(id = 1, title = "Internet", amount = 1_000.0, type = TransactionType.EXPENSE, categoryId = 7, categoryName = "Bills", walletId = 1, paymentMethod = PaymentMethod.UPI, frequency = RecurringFrequency.MONTHLY, nextDueDateMillis = dueSoon)
        )
        val subs = listOf(
            SubscriptionEntity(id = 1, name = "Music", amount = 500.0, billingCycle = BillingCycle.MONTHLY, nextRenewalMillis = dueSoon, walletId = 1, status = SubscriptionStatus.ACTIVE)
        )
        val loans = listOf(
            LoanEmiEntity(id = 1, name = "Bike", lenderName = "Bank", principalAmount = 50_000.0, annualInterestRate = 10.0, emiAmount = 3_500.0, totalInstallments = 18, remainingInstallments = 10, nextDueDateMillis = dueSoon, walletId = 1)
        )

        val result = SafeToSpendCalculator.calculate(wallets, txs, budgets, recurring, subs, loans, now)
        // totalPlanned = 1000 + 500 + 3500 = 5000
        // remainingBudgetCommitments = max(20000 - 4000, 6000 - 4000) = 16000 (NOT double-counted as 18000!)
        // safeToSpend = 50000 - 5000 - 16000 = 29000
        assertEquals(5_000.0, result.totalPlannedExpenses, 0.01)
        assertEquals(16_000.0, result.remainingBudgetCommitments, 0.01)
        assertEquals(29_000.0, result.safeToSpend, 0.01)
    }

    @Test
    fun `budget rollover carries unused amount forward cleanly`() {
        val aprCal = Calendar.getInstance().apply { set(2026, Calendar.APRIL, 12, 10, 0, 0) }.timeInMillis
        val prevBudget = BudgetEntity(id = 1, categoryId = 1, categoryName = "Food", limitAmount = 5000.0, month = 4, year = 2026, rolloverEnabled = true)
        val txs = listOf(
            TransactionEntity(id = 1, amount = 3200.0, type = TransactionType.EXPENSE, categoryId = 1, categoryName = "Food", walletId = 1, paymentMethod = PaymentMethod.UPI, description = "Meals", timestamp = aprCal)
        )
        val unused = BudgetRolloverCalculator.computeUnusedBalanceForPreviousMonth(prevBudget, txs)
        assertEquals(1800.0, unused, 0.01)

        val mayBudget = BudgetEntity(id = 2, categoryId = 1, categoryName = "Food", limitAmount = 5000.0, month = 5, year = 2026, rolloverEnabled = true, carriedOverAmount = unused)
        assertEquals(6800.0, BudgetRolloverCalculator.effectiveLimit(mayBudget), 0.01)
    }

    @Test
    fun `voice parser extracts amount type category and clean description from natural speech`() {
        val cats = PennyTrackDatabase.defaultCategories
        val food = VoiceTransactionParser.parse("I spent 150 rupees on food", cats, emptyList())
        assertEquals(TransactionType.EXPENSE, food.type)
        assertEquals(150.0, food.amount!!, 0.01)
        assertEquals("Food", food.suggestedCategoryName)

        val salary = VoiceTransactionParser.parse("Received 45000 salary credit", cats, emptyList())
        assertEquals(TransactionType.INCOME, salary.type)
        assertEquals(45000.0, salary.amount!!, 0.01)
        assertEquals("Salary", salary.suggestedCategoryName)
    }

    @Test
    fun `receipt parser extracts merchant total and date from OCR text`() {
        val ocr = """
            TRADER JOE'S MARKET
            12/05/2026
            Apples 120.00
            Bread 65.50
            GRAND TOTAL: ₹185.50
            THANK YOU
        """.trimIndent()
        val parsed = ReceiptParser.parseOcrText(ocr)
        assertEquals("TRADER JOE'S MARKET", parsed.merchantName)
        assertEquals(185.50, parsed.amount!!, 0.01)
        assertNotNull(parsed.dateMillis)
    }

    @Test
    fun `loan amortization computes EMI and principal-interest split accurately`() {
        val emi = LoanAmortizationCalculator.calculateMonthlyEmi(100_000.0, 12.0, 12)
        assertEquals(8884.88, emi, 0.5)
        val split = LoanAmortizationCalculator.computeInstallmentSplit(100_000.0, 12.0, emi)
        assertEquals(1000.0, split.interestComponent, 0.01)
        assertEquals(7884.88, split.principalComponent, 0.5)
    }

    @Test
    fun `spending challenge evaluator counts no-spend days and net worth summarizes assets minus liabilities`() {
        val start = Calendar.getInstance().apply { set(2026, Calendar.MAY, 1, 8, 0, 0) }.timeInMillis
        val end = Calendar.getInstance().apply { set(2026, Calendar.MAY, 5, 20, 0, 0) }.timeInMillis
        val spendDay = Calendar.getInstance().apply { set(2026, Calendar.MAY, 2, 13, 0, 0) }.timeInMillis
        val ch = SpendingChallengeEntity(id = 1, title = "No Spend", type = SpendingChallengeType.NO_SPEND_DAYS, targetDays = 4, startDateMillis = start, endDateMillis = end)
        val txs = listOf(TransactionEntity(id = 1, amount = 99.0, type = TransactionType.EXPENSE, categoryId = 1, categoryName = "Food", walletId = 1, paymentMethod = PaymentMethod.CASH, description = "Snack", timestamp = spendDay))
        val prog = SpendingChallengeEvaluator.evaluate(ch, txs, end)
        assertEquals(4, prog.completedUnits)
        assertTrue(prog.isAchieved)

        val nw = NetWorthCalculator.summarize(
            items = listOf(
                NetWorthItemEntity(id = 1, name = "Cash", category = NetWorthCategory.CASH, amount = 120_000.0),
                NetWorthItemEntity(id = 2, name = "Car Loan", category = NetWorthCategory.LOANS, amount = 45_000.0)
            ),
            snapshots = listOf(
                NetWorthSnapshotEntity(id = 1, month = 4, year = 2026, totalAssets = 100_000.0, totalLiabilities = 50_000.0, netWorth = 50_000.0),
                NetWorthSnapshotEntity(id = 2, month = 5, year = 2026, totalAssets = 120_000.0, totalLiabilities = 45_000.0, netWorth = 75_000.0)
            )
        )
        assertEquals(75_000.0, nw.netWorth, 0.01)
        assertEquals(25_000.0, nw.monthlyChangeAmount!!, 0.01)
    }

    @Test
    fun `encrypted backup roundtrips with right passphrase and rejects wrong passphrase`() {
        val payload = "{\"schemaVersion\":2,\"ok\":true}"
        val enc = BackupCrypto.encryptBackup(payload, "SecretPass#2026")
        assertTrue(enc.isSuccess)
        val cipherText = enc.getOrThrow()
        assertTrue(BackupCrypto.isEncryptedEnvelope(cipherText))

        val decOk = BackupCrypto.decryptBackup(cipherText, "SecretPass#2026")
        assertTrue(decOk.isSuccess)
        assertEquals(payload, decOk.getOrThrow())

        val decBad = BackupCrypto.decryptBackup(cipherText, "WrongPass")
        assertFalse(decBad.isSuccess)
    }

    @Test
    fun `duplicate detector warns on matching amount type and close timestamp`() {
        val now = 1_700_000_000_000L
        val existing = listOf(
            TransactionEntity(id = 1, amount = 250.0, type = TransactionType.EXPENSE, categoryId = 1, categoryName = "Food", walletId = 1, paymentMethod = PaymentMethod.UPI, description = "Coffee", timestamp = now)
        )
        val dupes = DuplicateDetector.findPotentialDuplicates(250.0, TransactionType.EXPENSE, "coffee", now + 60_000L, existing)
        assertEquals(1, dupes.size)
        val nonDupe = DuplicateDetector.findPotentialDuplicates(250.0, TransactionType.EXPENSE, "coffee", now + 3 * 24 * 60 * 60 * 1000L, existing)
        assertTrue(nonDupe.isEmpty())
    }
}
