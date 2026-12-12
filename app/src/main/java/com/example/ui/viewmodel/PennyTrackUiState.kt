package com.example.ui.viewmodel

import com.example.data.local.BudgetEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.DebtPaymentEntity
import com.example.data.local.DebtRecordEntity
import com.example.data.local.FinancialBookEntity
import com.example.data.local.LoanEmiEntity
import com.example.data.local.LoanPaymentEntity
import com.example.data.local.NetWorthItemEntity
import com.example.data.local.NetWorthSnapshotEntity
import com.example.data.local.RecurringTransactionEntity
import com.example.data.local.SavingsChallengeEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.SpendingChallengeEntity
import com.example.data.local.SplitExpenseEntity
import com.example.data.local.SplitParticipantEntity
import com.example.data.local.SubcategoryEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionTemplateEntity
import com.example.data.local.UserPreferences
import com.example.data.local.WalletEntity
import com.example.data.model.ReportPeriod
import com.example.data.model.TransactionType
import com.example.domain.AnalyticsCalculator
import com.example.domain.AnalyticsReport
import com.example.domain.ChartPeriodPoint
import com.example.domain.NetWorthSummary
import com.example.domain.SafeToSpendBreakdown
import com.example.domain.SmartInsight
import com.example.domain.SpendingChallengeProgress
import com.example.domain.SpendingPrediction

data class BudgetStatusUi(
    val budget: BudgetEntity,
    val spent: Double,
    val effectiveLimit: Double = budget.limitAmount,
    val remaining: Double,
    val progress: Float,
    val isApproaching: Boolean,
    val isOverspent: Boolean
)

data class TransactionFilterState(
    val query: String = "",
    val type: TransactionType? = null,
    val categoryId: Long? = null,
    val walletId: Long? = null,
    val startDateMillis: Long? = null,
    val endDateMillis: Long? = null,
    val tagQuery: String = "",
    val favoritesOnly: Boolean = false
) {
    val hasActiveFilters: Boolean
        get() = query.isNotBlank() || type != null || categoryId != null || walletId != null ||
            startDateMillis != null || endDateMillis != null || tagQuery.isNotBlank() || favoritesOnly
}

data class SplitExpenseWithParticipants(
    val expense: SplitExpenseEntity,
    val participants: List<SplitParticipantEntity>
)

data class DebtWithPayments(
    val debt: DebtRecordEntity,
    val payments: List<DebtPaymentEntity>
)

data class LoanWithPayments(
    val loan: LoanEmiEntity,
    val payments: List<LoanPaymentEntity>
)

data class SpendingChallengeWithProgress(
    val challenge: SpendingChallengeEntity,
    val progress: SpendingChallengeProgress
)

data class PennyTrackUiState(
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val preferences: UserPreferences = UserPreferences(),
    val books: List<FinancialBookEntity> = emptyList(),
    val activeBook: FinancialBookEntity? = null,
    val wallets: List<WalletEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val subcategories: List<SubcategoryEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val templates: List<TransactionTemplateEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val savingsGoals: List<SavingsGoalEntity> = emptyList(),
    val recurringTransactions: List<RecurringTransactionEntity> = emptyList(),
    val splitExpenses: List<SplitExpenseWithParticipants> = emptyList(),
    val savingsChallenges: List<SavingsChallengeEntity> = emptyList(),
    val subscriptions: List<SubscriptionEntity> = emptyList(),
    val debts: List<DebtWithPayments> = emptyList(),
    val loans: List<LoanWithPayments> = emptyList(),
    val spendingChallenges: List<SpendingChallengeWithProgress> = emptyList(),
    val netWorthItems: List<NetWorthItemEntity> = emptyList(),
    val netWorthSnapshots: List<NetWorthSnapshotEntity> = emptyList(),
    val netWorthSummary: NetWorthSummary = NetWorthSummary(0.0, 0.0, 0.0, null, null),
    val totalAvailableBalance: Double = 0.0,
    val currentMonthIncome: Double = 0.0,
    val currentMonthExpense: Double = 0.0,
    val safeToSpend: SafeToSpendBreakdown = SafeToSpendBreakdown(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
    val cashFlowSummary: AnalyticsCalculator.CashFlowSummary = AnalyticsCalculator.CashFlowSummary(0.0, 0.0, 0.0, 0.0, null),
    val overallMonthlyBudget: BudgetStatusUi? = null,
    val categoryBudgetStatuses: List<BudgetStatusUi> = emptyList(),
    val remainingMonthlyBudget: Double? = null,
    val last6MonthsSeries: List<ChartPeriodPoint> = emptyList(),
    val selectedReportPeriod: ReportPeriod = ReportPeriod.MONTHLY,
    val analyticsReport: AnalyticsReport = AnalyticsReport(
        period = ReportPeriod.MONTHLY,
        totalIncome = 0.0,
        totalExpense = 0.0,
        netSavings = 0.0,
        savingsPercentage = 0.0,
        averageDailyExpense = 0.0,
        previousPeriodExpense = 0.0,
        periodChangePercent = null,
        categoryBreakdown = emptyList(),
        trendSeries = emptyList(),
        filteredTransactions = emptyList()
    ),
    val smartInsights: List<SmartInsight> = emptyList(),
    val spendingPrediction: SpendingPrediction = SpendingPrediction(0.0, 0.0, 0.0, 1, 30, false),
    val filterState: TransactionFilterState = TransactionFilterState(),
    val filteredTransactions: List<TransactionEntity> = emptyList(),
    val isUnlocked: Boolean = true
)
