package com.example.domain

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.example.PennyTrackApplication
import com.example.data.local.BudgetEntity
import com.example.data.local.LoanEmiEntity
import com.example.data.local.RecurringTransactionEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPreferences
import com.example.data.model.CurrencyOption
import com.example.data.model.SubscriptionStatus
import com.example.data.model.TransactionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

object LocalReminderScheduler {

    private const val DAILY_JOB_ID = 7001

    fun schedulePeriodicChecks(context: Context) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        if (scheduler.getPendingJob(DAILY_JOB_ID) != null) return
        val component = ComponentName(context, DailyReminderJobService::class.java)
        val jobInfo = JobInfo.Builder(DAILY_JOB_ID, component)
            .setPeriodic(24L * 60L * 60L * 1000L)
            .setPersisted(false)
            .build()
        runCatching { scheduler.schedule(jobInfo) }
    }

    fun evaluateAndNotify(
        context: Context,
        prefs: UserPreferences,
        transactions: List<TransactionEntity>,
        budgets: List<BudgetEntity>,
        recurring: List<RecurringTransactionEntity>,
        subscriptions: List<SubscriptionEntity>,
        loans: List<LoanEmiEntity>,
        goals: List<SavingsGoalEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val currency = prefs.currency
        val threeDaysAhead = nowMillis + 3L * 24L * 60L * 60L * 1000L

        // 1. Recurring bills due within 3 days
        if (prefs.recurringRemindersEnabled) {
            val dueBills = recurring.filter {
                it.isActive && it.type == TransactionType.EXPENSE && it.nextDueDateMillis <= threeDaysAhead
            }
            if (dueBills.isNotEmpty()) {
                val sum = CurrencyFormatter.sumAmounts(dueBills.map { it.amount })
                SecurityHelper.postAlertNotification(
                    context = context,
                    notificationId = 2001,
                    title = "Upcoming Recurring Bills (${dueBills.size})",
                    message = "Total ${CurrencyFormatter.format(sum, currency)} due within 3 days."
                )
            }
        }

        // 2. Subscription renewals
        if (prefs.subscriptionRemindersEnabled) {
            val dueSubs = subscriptions.filter { sub ->
                if (sub.status != SubscriptionStatus.ACTIVE) return@filter false
                val thresholdMs = sub.reminderDaysBefore.coerceIn(1, 30) * 24L * 60L * 60L * 1000L
                sub.nextRenewalMillis <= nowMillis + thresholdMs
            }
            if (dueSubs.isNotEmpty()) {
                val first = dueSubs.first()
                SecurityHelper.postAlertNotification(
                    context = context,
                    notificationId = 2002,
                    title = "Subscription Renewal Reminder",
                    message = "${first.name} (${CurrencyFormatter.format(first.amount, currency)}) renews on ${CurrencyFormatter.formatDate(first.nextRenewalMillis)}."
                )
            }
        }

        // 3. EMI reminders
        if (prefs.emiRemindersEnabled) {
            val dueLoans = loans.filter {
                !it.isCompleted && it.remainingInstallments > 0 && it.nextDueDateMillis <= threeDaysAhead
            }
            if (dueLoans.isNotEmpty()) {
                val first = dueLoans.first()
                SecurityHelper.postAlertNotification(
                    context = context,
                    notificationId = 2003,
                    title = "Loan EMI Due Soon",
                    message = "${first.name} EMI of ${CurrencyFormatter.format(first.emiAmount, currency)} is due on ${CurrencyFormatter.formatDate(first.nextDueDateMillis)}."
                )
            }
        }

        // 4. Budget warning / overspending
        if (prefs.budgetAlertsEnabled) {
            val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val m = cal.get(Calendar.MONTH) + 1
            val y = cal.get(Calendar.YEAR)
            val monthExpenses = transactions.filter { tx ->
                if (tx.type != TransactionType.EXPENSE) return@filter false
                val c = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
                (c.get(Calendar.MONTH) + 1) == m && c.get(Calendar.YEAR) == y
            }
            budgets.filter { it.month == m && it.year == y }.forEach { budget ->
                val spent = CurrencyFormatter.sumAmounts(
                    monthExpenses.filter { budget.categoryId == null || it.categoryId == budget.categoryId }.map { it.amount }
                )
                val limit = BudgetRolloverCalculator.effectiveLimit(budget)
                if (limit > 0.0) {
                    val pct = ((spent / limit) * 100.0).toInt()
                    if (pct >= budget.alertThresholdPercent) {
                        SecurityHelper.postAlertNotification(
                            context = context,
                            notificationId = 2100 + (budget.id.toInt() % 50),
                            title = if (spent > limit) "${budget.categoryName} Over Budget" else "${budget.categoryName} Budget Alert",
                            message = "Spent ${CurrencyFormatter.format(spent, currency)} of ${CurrencyFormatter.format(limit, currency)} ($pct%)."
                        )
                    }
                }
            }
        }

        // 5. Savings goal deadline approaching
        if (prefs.savingsGoalRemindersEnabled) {
            val approachingGoals = goals.filter { !it.isCompleted && it.targetDateMillis in nowMillis..threeDaysAhead }
            if (approachingGoals.isNotEmpty()) {
                val g = approachingGoals.first()
                val rem = CurrencyFormatter.subtractAmounts(g.targetAmount, g.currentAmount).coerceAtLeast(0.0)
                SecurityHelper.postAlertNotification(
                    context = context,
                    notificationId = 2004,
                    title = "Savings Goal Deadline Near",
                    message = "${g.name} has ${CurrencyFormatter.format(rem, currency)} remaining before ${CurrencyFormatter.formatDate(g.targetDateMillis)}."
                )
            }
        }

        // 6. Daily spending summary
        if (prefs.dailySummaryEnabled) {
            val startCal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            val todaySpend = CurrencyFormatter.sumAmounts(
                transactions.filter { it.type == TransactionType.EXPENSE && it.timestamp >= startCal.timeInMillis }.map { it.amount }
            )
            SecurityHelper.postAlertNotification(
                context = context,
                notificationId = 2005,
                title = "PennyTrack Daily Summary",
                message = "Today's total spend: ${CurrencyFormatter.format(todaySpend, currency)}."
            )
        }
    }
}

class DailyReminderJobService : JobService() {
    private var scope: CoroutineScope? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = jobScope
        jobScope.launch {
            runCatching {
                val app = application as PennyTrackApplication
                val prefs = app.preferencesManager.preferencesFlow.first()
                val db = app.database
                val bookId = prefs.activeBookId
                LocalReminderScheduler.evaluateAndNotify(
                    context = applicationContext,
                    prefs = prefs,
                    transactions = db.transactionDao().getByBookOnce(bookId),
                    budgets = db.budgetDao().getByBookOnce(bookId),
                    recurring = db.recurringTransactionDao().getByBookOnce(bookId),
                    subscriptions = db.subscriptionDao().observeByBook(bookId).first(),
                    loans = db.loanEmiDao().observeByBook(bookId).first(),
                    goals = db.savingsGoalDao().getByBookOnce(bookId)
                )
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        scope?.cancel()
        scope = null
        return false
    }
}
