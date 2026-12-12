package com.example.domain

import com.example.data.local.BudgetEntity
import com.example.data.local.LoanEmiEntity
import com.example.data.local.NetWorthItemEntity
import com.example.data.local.NetWorthSnapshotEntity
import com.example.data.local.RecurringTransactionEntity
import com.example.data.local.SpendingChallengeEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.WalletEntity
import com.example.data.model.BillingCycle
import com.example.data.model.SpendingChallengeType
import com.example.data.model.SubscriptionStatus
import com.example.data.model.TransactionType
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar
import kotlin.math.pow

data class SafeToSpendBreakdown(
    val currentBalance: Double,
    val plannedRecurring: Double,
    val plannedSubscriptions: Double,
    val plannedEmis: Double,
    val totalPlannedExpenses: Double,
    val remainingBudgetCommitments: Double,
    val safeToSpend: Double
)

object SafeToSpendCalculator {
    fun calculate(
        wallets: List<WalletEntity>,
        transactions: List<TransactionEntity>,
        budgets: List<BudgetEntity>,
        recurring: List<RecurringTransactionEntity>,
        subscriptions: List<SubscriptionEntity>,
        loans: List<LoanEmiEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): SafeToSpendBreakdown {
        val currentBalance = CurrencyFormatter.sumAmounts(wallets.map { it.balance })

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val curMonth = cal.get(Calendar.MONTH) + 1
        val curYear = cal.get(Calendar.YEAR)
        val endOfMonthCal = (cal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        val endOfMonthMillis = endOfMonthCal.timeInMillis

        val plannedRecurring = CurrencyFormatter.sumAmounts(
            recurring.filter {
                it.isActive &&
                    it.type == TransactionType.EXPENSE &&
                    it.nextDueDateMillis in nowMillis..endOfMonthMillis
            }.map { it.amount }
        )

        val plannedSubscriptions = CurrencyFormatter.sumAmounts(
            subscriptions.filter {
                it.status == SubscriptionStatus.ACTIVE &&
                    it.nextRenewalMillis in nowMillis..endOfMonthMillis
            }.map { it.amount }
        )

        val plannedEmis = CurrencyFormatter.sumAmounts(
            loans.filter {
                !it.isCompleted &&
                    it.remainingInstallments > 0 &&
                    it.nextDueDateMillis in nowMillis..endOfMonthMillis
            }.map { it.emiAmount }
        )

        val totalPlanned = CurrencyFormatter.sumAmounts(
            listOf(plannedRecurring, plannedSubscriptions, plannedEmis)
        )

        // Compute remaining unspent budget commitments cleanly without double-counting overall vs category budgets
        val monthExpenses = transactions.filter { tx ->
            if (tx.type != TransactionType.EXPENSE) return@filter false
            val c = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
            (c.get(Calendar.MONTH) + 1) == curMonth && c.get(Calendar.YEAR) == curYear
        }
        val totalMonthSpend = CurrencyFormatter.sumAmounts(monthExpenses.map { it.amount })
        val monthBudgets = budgets.filter { it.month == curMonth && it.year == curYear }
        val overallBudget = monthBudgets.find { it.categoryId == null }
        val categoryBudgets = monthBudgets.filter { it.categoryId != null }

        val categoryRemainingSum = CurrencyFormatter.sumAmounts(
            categoryBudgets.map { b ->
                val catSpent = CurrencyFormatter.sumAmounts(
                    monthExpenses.filter { it.categoryId == b.categoryId }.map { it.amount }
                )
                val effectiveLimit = BudgetRolloverCalculator.effectiveLimit(b)
                CurrencyFormatter.subtractAmounts(effectiveLimit, catSpent).coerceAtLeast(0.0)
            }
        )
        val overallRemaining = if (overallBudget != null) {
            val effectiveOverall = BudgetRolloverCalculator.effectiveLimit(overallBudget)
            CurrencyFormatter.subtractAmounts(effectiveOverall, totalMonthSpend).coerceAtLeast(0.0)
        } else 0.0

        val remainingBudgetCommitments = maxOf(overallRemaining, categoryRemainingSum)

        val rawSafe = CurrencyFormatter.subtractAmounts(
            CurrencyFormatter.subtractAmounts(currentBalance, totalPlanned),
            remainingBudgetCommitments
        )

        return SafeToSpendBreakdown(
            currentBalance = currentBalance,
            plannedRecurring = plannedRecurring,
            plannedSubscriptions = plannedSubscriptions,
            plannedEmis = plannedEmis,
            totalPlannedExpenses = totalPlanned,
            remainingBudgetCommitments = remainingBudgetCommitments,
            safeToSpend = rawSafe
        )
    }
}

object BudgetRolloverCalculator {
    fun effectiveLimit(budget: BudgetEntity): Double {
        return if (budget.rolloverEnabled) {
            CurrencyFormatter.addAmounts(budget.limitAmount, budget.carriedOverAmount.coerceAtLeast(0.0))
        } else {
            budget.limitAmount
        }
    }

    fun computeUnusedBalanceForPreviousMonth(
        previousMonthBudget: BudgetEntity?,
        previousMonthTransactions: List<TransactionEntity>
    ): Double {
        if (previousMonthBudget == null) return 0.0
        val spent = previousMonthTransactions
            .filter { tx ->
                if (tx.type != TransactionType.EXPENSE) return@filter false
                val c = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
                val m = c.get(Calendar.MONTH) + 1
                val y = c.get(Calendar.YEAR)
                m == previousMonthBudget.month &&
                    y == previousMonthBudget.year &&
                    (previousMonthBudget.categoryId == null || tx.categoryId == previousMonthBudget.categoryId)
            }
            .map { it.amount }
            .let { CurrencyFormatter.sumAmounts(it) }

        val prevLimit = previousMonthBudget.limitAmount
        return CurrencyFormatter.subtractAmounts(prevLimit, spent).coerceAtLeast(0.0)
    }

    fun previousMonthYear(month: Int, year: Int): Pair<Int, Int> =
        if (month <= 1) 12 to (year - 1) else (month - 1) to year
}

data class LoanAmortizationBreakdown(
    val monthlyEmi: Double,
    val principalComponent: Double,
    val interestComponent: Double,
    val remainingPrincipalAfterPayment: Double
)

object LoanAmortizationCalculator {
    fun calculateMonthlyEmi(
        principal: Double,
        annualInterestRatePercent: Double,
        totalMonths: Int
    ): Double {
        if (principal <= 0.0 || totalMonths <= 0) return 0.0
        if (annualInterestRatePercent <= 0.0) {
            return CurrencyFormatter.roundAmount(principal / totalMonths.toDouble())
        }
        val monthlyRate = annualInterestRatePercent / 12.0 / 100.0
        val factor = (1.0 + monthlyRate).pow(totalMonths.toDouble())
        val emi = principal * monthlyRate * factor / (factor - 1.0)
        return CurrencyFormatter.roundAmount(emi)
    }

    fun computeInstallmentSplit(
        outstandingPrincipal: Double,
        annualInterestRatePercent: Double,
        paymentAmount: Double
    ): LoanAmortizationBreakdown {
        val cleanPrincipal = outstandingPrincipal.coerceAtLeast(0.0)
        val cleanPayment = paymentAmount.coerceAtLeast(0.0)
        val monthlyRate = (annualInterestRatePercent.coerceAtLeast(0.0)) / 12.0 / 100.0
        val interest = CurrencyFormatter.roundAmount(cleanPrincipal * monthlyRate)
        val principalPaid = CurrencyFormatter.subtractAmounts(cleanPayment, interest)
            .coerceIn(0.0, cleanPrincipal)
        val nextRemaining = CurrencyFormatter.subtractAmounts(cleanPrincipal, principalPaid).coerceAtLeast(0.0)
        return LoanAmortizationBreakdown(
            monthlyEmi = cleanPayment,
            principalComponent = principalPaid,
            interestComponent = interest,
            remainingPrincipalAfterPayment = nextRemaining
        )
    }

    fun estimateOutstandingPrincipal(loan: LoanEmiEntity): Double {
        if (loan.isCompleted || loan.remainingInstallments <= 0) return 0.0
        if (loan.totalInstallments <= 0) return loan.principalAmount
        val ratio = loan.remainingInstallments.toDouble() / loan.totalInstallments.toDouble()
        return CurrencyFormatter.roundAmount(loan.principalAmount * ratio)
    }
}

data class SpendingChallengeProgress(
    val completedUnits: Int,
    val targetUnits: Int,
    val progressFraction: Float,
    val currentSpendInWindow: Double,
    val isAchieved: Boolean,
    val statusText: String
)

object SpendingChallengeEvaluator {
    fun evaluate(
        challenge: SpendingChallengeEntity,
        transactions: List<TransactionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): SpendingChallengeProgress {
        val windowEnd = minOf(nowMillis, challenge.endDateMillis)
        val expenses = transactions.filter {
            it.type == TransactionType.EXPENSE && it.timestamp in challenge.startDateMillis..windowEnd
        }

        return when (challenge.type) {
            SpendingChallengeType.NO_SPEND_DAYS -> {
                val startCal = Calendar.getInstance().apply {
                    timeInMillis = challenge.startDateMillis
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                val endCal = Calendar.getInstance().apply {
                    timeInMillis = windowEnd
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                val spentDayKeys = expenses.map { tx ->
                    val c = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
                    "${c.get(Calendar.YEAR)}-${c.get(Calendar.DAY_OF_YEAR)}"
                }.toSet()

                var noSpendDays = 0
                val iter = startCal.clone() as Calendar
                var guard = 0
                while (!iter.after(endCal) && guard < 366) {
                    val key = "${iter.get(Calendar.YEAR)}-${iter.get(Calendar.DAY_OF_YEAR)}"
                    if (key !in spentDayKeys) noSpendDays++
                    iter.add(Calendar.DAY_OF_YEAR, 1)
                    guard++
                }
                val target = challenge.targetDays.coerceAtLeast(1)
                val achieved = noSpendDays >= target
                SpendingChallengeProgress(
                    completedUnits = noSpendDays,
                    targetUnits = target,
                    progressFraction = (noSpendDays.toFloat() / target.toFloat()).coerceIn(0f, 1f),
                    currentSpendInWindow = CurrencyFormatter.sumAmounts(expenses.map { it.amount }),
                    isAchieved = achieved,
                    statusText = "$noSpendDays / $target no-spend days"
                )
            }
            SpendingChallengeType.DAILY_LIMIT -> {
                val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
                val dayStart = (cal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val todaySpend = CurrencyFormatter.sumAmounts(
                    transactions.filter { it.type == TransactionType.EXPENSE && it.timestamp >= dayStart }.map { it.amount }
                )
                val target = challenge.targetAmount.coerceAtLeast(1.0)
                val underLimit = todaySpend <= target
                SpendingChallengeProgress(
                    completedUnits = if (underLimit) 1 else 0,
                    targetUnits = 1,
                    progressFraction = (todaySpend / target).toFloat().coerceIn(0f, 1f),
                    currentSpendInWindow = todaySpend,
                    isAchieved = challenge.isCompleted || (nowMillis >= challenge.endDateMillis && underLimit),
                    statusText = if (underLimit) "Within daily goal" else "Daily limit exceeded"
                )
            }
            SpendingChallengeType.WEEKLY_LIMIT, SpendingChallengeType.MONTHLY_LIMIT -> {
                val totalSpend = CurrencyFormatter.sumAmounts(expenses.map { it.amount })
                val target = challenge.targetAmount.coerceAtLeast(1.0)
                val underLimit = totalSpend <= target
                SpendingChallengeProgress(
                    completedUnits = if (underLimit) 1 else 0,
                    targetUnits = 1,
                    progressFraction = (totalSpend / target).toFloat().coerceIn(0f, 1f),
                    currentSpendInWindow = totalSpend,
                    isAchieved = challenge.isCompleted || (nowMillis >= challenge.endDateMillis && underLimit),
                    statusText = if (underLimit) "On track" else "Target exceeded"
                )
            }
        }
    }
}

data class NetWorthSummary(
    val totalAssets: Double,
    val totalLiabilities: Double,
    val netWorth: Double,
    val previousMonthNetWorth: Double?,
    val monthlyChangeAmount: Double?
)

object NetWorthCalculator {
    fun summarize(
        items: List<NetWorthItemEntity>,
        snapshots: List<NetWorthSnapshotEntity>
    ): NetWorthSummary {
        val totalAssets = CurrencyFormatter.sumAmounts(
            items.filter { it.category.isAsset }.map { it.amount }
        )
        val totalLiabilities = CurrencyFormatter.sumAmounts(
            items.filter { !it.category.isAsset }.map { it.amount }
        )
        val netWorth = CurrencyFormatter.subtractAmounts(totalAssets, totalLiabilities)
        val sorted = snapshots.sortedWith(compareByDescending<NetWorthSnapshotEntity> { it.year }.thenByDescending { it.month })
        val prev = sorted.getOrNull(1) ?: sorted.firstOrNull()
        val change = prev?.let { CurrencyFormatter.subtractAmounts(netWorth, it.netWorth) }
        return NetWorthSummary(
            totalAssets = totalAssets,
            totalLiabilities = totalLiabilities,
            netWorth = netWorth,
            previousMonthNetWorth = prev?.netWorth,
            monthlyChangeAmount = change
        )
    }

    fun monthlySubscriptionCost(subs: List<SubscriptionEntity>): Double {
        val active = subs.filter { it.status == SubscriptionStatus.ACTIVE }
        var total = BigDecimal.ZERO
        for (sub in active) {
            val bd = CurrencyFormatter.toBigDecimal(sub.amount)
            val monthly = if (sub.billingCycle == BillingCycle.YEARLY) {
                bd.divide(BigDecimal(12), 2, RoundingMode.HALF_UP)
            } else bd
            total = total.add(monthly)
        }
        return total.setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun annualSubscriptionCost(subs: List<SubscriptionEntity>): Double {
        val active = subs.filter { it.status == SubscriptionStatus.ACTIVE }
        var total = BigDecimal.ZERO
        for (sub in active) {
            val bd = CurrencyFormatter.toBigDecimal(sub.amount)
            val yearly = if (sub.billingCycle == BillingCycle.MONTHLY) {
                bd.multiply(BigDecimal(12))
            } else bd
            total = total.add(yearly)
        }
        return total.setScale(2, RoundingMode.HALF_UP).toDouble()
    }
}
