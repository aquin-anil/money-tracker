package com.example.domain

import com.example.data.local.BudgetEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.RecurringTransactionEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.CurrencyOption
import com.example.data.model.TransactionType
import java.util.Calendar
import kotlin.math.roundToInt

enum class InsightSeverity { INFO, POSITIVE, WARNING, ALERT }

data class SmartInsight(
    val id: String,
    val title: String,
    val message: String,
    val severity: InsightSeverity,
    val metricBadge: String? = null
)

data class SpendingPrediction(
    val projectedMonthExpense: Double,
    val spentSoFar: Double,
    val dailyAverageThisMonth: Double,
    val daysElapsed: Int,
    val daysInMonth: Int,
    val hasEnoughData: Boolean
)

object SmartInsightsEngine {

    private val keywordCategoryMap: Map<String, List<String>> = mapOf(
        "Food" to listOf(
            "swiggy", "zomato", "food", "dinner", "lunch", "breakfast", "coffee", "chai", "tea",
            "cafe", "restaurant", "pizza", "burger", "biryani", "grocery", "groceries", "blinkit",
            "zepto", "bigbasket", "milk", "bakery", "snacks", "dominos", "starbucks", "canteen"
        ),
        "Shopping" to listOf(
            "amazon", "flipkart", "myntra", "ajio", "nykaa", "mall", "clothes", "shoes", "shirt",
            "electronics", "gadget", "watch", "bag", "shopping", "store", "market", "ikea", "croma"
        ),
        "Transport" to listOf(
            "uber", "ola", "rapido", "metro", "bus", "train", "irctc", "flight", "indigo", "petrol",
            "diesel", "fuel", "cab", "auto", "rickshaw", "parking", "toll", "fastag", "ticket"
        ),
        "Education" to listOf(
            "course", "udemy", "coursera", "book", "books", "tuition", "college", "school", "fee",
            "exam", "certification", "workshop", "library", "stationery", "notebook"
        ),
        "Entertainment" to listOf(
            "netflix", "spotify", "prime", "hotstar", "movie", "cinema", "pvr", "inox", "bookmyshow",
            "game", "steam", "concert", "outing", "bowling", "club", "youtube", "disney"
        ),
        "Health" to listOf(
            "hospital", "doctor", "pharmacy", "medicine", "medplus", "apollo", "1mg", "pharmeasy",
            "clinic", "dental", "gym", "fitness", "yoga", "lab", "test", "health", "medical"
        ),
        "Bills" to listOf(
            "rent", "electricity", "water", "gas", "wifi", "broadband", "jio", "airtel", "vi",
            "recharge", "bill", "emi", "insurance", "maintenance", "dth", "cylinder", "postpaid"
        ),
        "Salary" to listOf(
            "salary", "payroll", "stipend", "bonus", "appraisal", "paycheck", "wages", "ctc"
        ),
        "Business" to listOf(
            "sales", "revenue", "business", "shop", "profit", "retainer", "vendor", "dividend", "store"
        ),
        "Freelancing" to listOf(
            "freelance", "upwork", "fiverr", "client", "invoice", "consulting", "gig", "project", "contract"
        )
    )

    fun suggestCategory(
        description: String,
        type: TransactionType,
        categories: List<CategoryEntity>,
        pastTransactions: List<TransactionEntity>
    ): CategoryEntity? {
        val query = description.trim().lowercase()
        if (query.length < 2) return null

        val matchingTypeCategories = categories.filter { it.type == type || it.name.equals("Other", true) }

        val historicalMatch = pastTransactions
            .filter { it.type == type && it.description.lowercase().contains(query) }
            .groupingBy { it.categoryId }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key

        if (historicalMatch != null) {
            categories.find { it.id == historicalMatch && (it.type == type || it.name.equals("Other", true)) }
                ?.let { return it }
        }

        for ((catName, keywords) in keywordCategoryMap) {
            if (keywords.any { keyword -> query.contains(keyword) }) {
                matchingTypeCategories.find { it.name.equals(catName, ignoreCase = true) }?.let { return it }
            }
        }
        return null
    }

    fun calculatePrediction(
        transactions: List<TransactionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): SpendingPrediction {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentMonth = cal.get(Calendar.MONTH)
        val currentYear = cal.get(Calendar.YEAR)
        val daysElapsed = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

        val currentMonthExpenses = transactions.filter { tx ->
            if (tx.type != TransactionType.EXPENSE) return@filter false
            val txCal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
            txCal.get(Calendar.MONTH) == currentMonth && txCal.get(Calendar.YEAR) == currentYear
        }

        val spentSoFar = CurrencyFormatter.sumAmounts(currentMonthExpenses.map { it.amount })
        if (currentMonthExpenses.isEmpty()) {
            return SpendingPrediction(
                projectedMonthExpense = 0.0,
                spentSoFar = 0.0,
                dailyAverageThisMonth = 0.0,
                daysElapsed = daysElapsed,
                daysInMonth = daysInMonth,
                hasEnoughData = false
            )
        }

        val dailyAverage = spentSoFar / daysElapsed.toDouble()
        val projected = CurrencyFormatter.roundAmount(dailyAverage * daysInMonth)

        return SpendingPrediction(
            projectedMonthExpense = projected,
            spentSoFar = spentSoFar,
            dailyAverageThisMonth = CurrencyFormatter.roundAmount(dailyAverage),
            daysElapsed = daysElapsed,
            daysInMonth = daysInMonth,
            hasEnoughData = true
        )
    }

    fun generateInsights(
        transactions: List<TransactionEntity>,
        budgets: List<BudgetEntity>,
        recurring: List<RecurringTransactionEntity>,
        currency: CurrencyOption,
        nowMillis: Long = System.currentTimeMillis(),
        budgetAlertsEnabled: Boolean = true,
        unusualSpendingAlertsEnabled: Boolean = true,
        recurringRemindersEnabled: Boolean = true
    ): List<SmartInsight> {
        if (transactions.isEmpty() && (!recurringRemindersEnabled || recurring.isEmpty())) return emptyList()

        val insights = mutableListOf<SmartInsight>()
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentMonth = cal.get(Calendar.MONTH) + 1
        val currentYear = cal.get(Calendar.YEAR)

        val thisMonthTx = transactions.filter { tx ->
            val c = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
            (c.get(Calendar.MONTH) + 1) == currentMonth && c.get(Calendar.YEAR) == currentYear
        }
        val prevMonthsTx = transactions.filter { tx ->
            val c = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
            !((c.get(Calendar.MONTH) + 1) == currentMonth && c.get(Calendar.YEAR) == currentYear)
        }

        val monthIncome = CurrencyFormatter.sumAmounts(
            thisMonthTx.filter { it.type == TransactionType.INCOME }.map { it.amount }
        )
        val monthExpense = CurrencyFormatter.sumAmounts(
            thisMonthTx.filter { it.type == TransactionType.EXPENSE }.map { it.amount }
        )

        // 1. Unusual spending detection (respects user toggle)
        if (unusualSpendingAlertsEnabled && prevMonthsTx.isNotEmpty()) {
            val pastMonthCount = prevMonthsTx.map { tx ->
                val c = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
                "${c.get(Calendar.YEAR)}-${c.get(Calendar.MONTH)}"
            }.distinct().size.coerceAtLeast(1)

            val pastCategoryAvg = prevMonthsTx
                .filter { it.type == TransactionType.EXPENSE }
                .groupBy { it.categoryName }
                .mapValues { (_, list) -> CurrencyFormatter.sumAmounts(list.map { it.amount }) / pastMonthCount.toDouble() }

            val currentCategorySpend = thisMonthTx
                .filter { it.type == TransactionType.EXPENSE }
                .groupBy { it.categoryName }
                .mapValues { (_, list) -> CurrencyFormatter.sumAmounts(list.map { it.amount }) }

            currentCategorySpend.forEach { (category, spent) ->
                val avg = pastCategoryAvg[category] ?: 0.0
                if (avg > 0.0 && spent > avg * 1.4) {
                    val pctIncrease = (((spent - avg) / avg) * 100.0).roundToInt()
                    insights.add(
                        SmartInsight(
                            id = "unusual_$category",
                            title = "Unusual $category Spending",
                            message = "You've spent ${CurrencyFormatter.format(spent, currency)} on $category this month — $pctIncrease% above your historical monthly average of ${CurrencyFormatter.format(avg, currency)}.",
                            severity = InsightSeverity.ALERT,
                            metricBadge = "+$pctIncrease%"
                        )
                    )
                }
            }
        }

        // 2. Budget alerts (respects user toggle)
        val currentMonthBudgets = budgets.filter { it.month == currentMonth && it.year == currentYear }
        if (budgetAlertsEnabled) {
            for (budget in currentMonthBudgets) {
                val spent = if (budget.categoryId == null) {
                    monthExpense
                } else {
                    CurrencyFormatter.sumAmounts(
                        thisMonthTx.filter { it.type == TransactionType.EXPENSE && it.categoryId == budget.categoryId }
                            .map { it.amount }
                    )
                }
                if (budget.limitAmount > 0.0) {
                    val pct = ((spent / budget.limitAmount) * 100.0).roundToInt()
                    if (spent > budget.limitAmount) {
                        val over = CurrencyFormatter.subtractAmounts(spent, budget.limitAmount)
                        insights.add(
                            SmartInsight(
                                id = "budget_over_${budget.id}",
                                title = "${budget.categoryName} Over Budget",
                                message = "Exceeded by ${CurrencyFormatter.format(over, currency)} ($pct% of ${CurrencyFormatter.format(budget.limitAmount, currency)} limit).",
                                severity = InsightSeverity.ALERT,
                                metricBadge = "$pct%"
                            )
                        )
                    } else if (pct >= budget.alertThresholdPercent) {
                        val rem = CurrencyFormatter.subtractAmounts(budget.limitAmount, spent)
                        insights.add(
                            SmartInsight(
                                id = "budget_warn_${budget.id}",
                                title = "Approaching ${budget.categoryName} Limit",
                                message = "You've used $pct% of your budget. ${CurrencyFormatter.format(rem, currency)} remains.",
                                severity = InsightSeverity.WARNING,
                                metricBadge = "$pct%"
                            )
                        )
                    }
                }
            }
        }

        // 3. Spending prediction
        val prediction = calculatePrediction(transactions, nowMillis)
        if (prediction.hasEnoughData && prediction.daysElapsed >= 2) {
            val overallBudget = currentMonthBudgets.find { it.categoryId == null }
            val extraNote = if (overallBudget != null && prediction.projectedMonthExpense > overallBudget.limitAmount) {
                " This may exceed your monthly budget of ${CurrencyFormatter.format(overallBudget.limitAmount, currency)}."
            } else {
                " Average daily spend is ${CurrencyFormatter.format(prediction.dailyAverageThisMonth, currency)}."
            }
            insights.add(
                SmartInsight(
                    id = "spending_prediction",
                    title = "Month-End Spending Forecast",
                    message = "At your current pace, total expenses this month are projected at ${CurrencyFormatter.format(prediction.projectedMonthExpense, currency)}.$extraNote",
                    severity = if (overallBudget != null && prediction.projectedMonthExpense > overallBudget.limitAmount) {
                        InsightSeverity.WARNING
                    } else {
                        InsightSeverity.INFO
                    },
                    metricBadge = CurrencyFormatter.formatCompact(prediction.projectedMonthExpense, currency)
                )
            )
        }

        // 4. Savings rate & Monthly summary tip
        if (monthIncome > 0.0) {
            val netSavings = CurrencyFormatter.subtractAmounts(monthIncome, monthExpense)
            val savingsPct = ((netSavings / monthIncome) * 100.0).roundToInt()
            if (savingsPct >= 20) {
                insights.add(
                    SmartInsight(
                        id = "savings_healthy",
                        title = "Strong Savings Discipline",
                        message = "You've saved $savingsPct% (${CurrencyFormatter.format(netSavings, currency)}) of your income this month. Consider allocating a portion to your savings goals.",
                        severity = InsightSeverity.POSITIVE,
                        metricBadge = "$savingsPct%"
                    )
                )
            } else if (netSavings >= 0.0) {
                insights.add(
                    SmartInsight(
                        id = "savings_tip",
                        title = "Boost Your Savings Rate",
                        message = "Your current savings rate is $savingsPct%. Trimming non-essential spending slightly could help you reach the 20% savings benchmark.",
                        severity = InsightSeverity.INFO,
                        metricBadge = "$savingsPct%"
                    )
                )
            } else {
                insights.add(
                    SmartInsight(
                        id = "savings_deficit",
                        title = "Expenses Exceed Income",
                        message = "This month's expenses exceed recorded income by ${CurrencyFormatter.format(-netSavings, currency)}. Review your top categories to rebalance.",
                        severity = InsightSeverity.ALERT,
                        metricBadge = "Deficit"
                    )
                )
            }
        }

        // 5. Top category concentration tip
        val topCategory = thisMonthTx
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.categoryName }
            .mapValues { (_, list) -> CurrencyFormatter.sumAmounts(list.map { it.amount }) }
            .maxByOrNull { it.value }

        if (topCategory != null && monthExpense > 0.0) {
            val share = ((topCategory.value / monthExpense) * 100.0).roundToInt()
            if (share >= 35) {
                insights.add(
                    SmartInsight(
                        id = "top_cat_share",
                        title = "${topCategory.key} Leads Your Spending",
                        message = "${topCategory.key} accounts for $share% (${CurrencyFormatter.format(topCategory.value, currency)}) of your monthly expenses. Setting a category budget can keep it in check.",
                        severity = InsightSeverity.INFO,
                        metricBadge = "$share%"
                    )
                )
            }
        }

        // 6. Upcoming recurring commitments in next 7 days (respects user toggle)
        if (recurringRemindersEnabled) {
            val sevenDaysLater = nowMillis + 7L * 24L * 60L * 60L * 1000L
            val upcomingBills = recurring.filter {
                it.isActive && it.type == TransactionType.EXPENSE && it.nextDueDateMillis <= sevenDaysLater
            }
            if (upcomingBills.isNotEmpty()) {
                val totalUpcoming = CurrencyFormatter.sumAmounts(upcomingBills.map { it.amount })
                insights.add(
                    SmartInsight(
                        id = "upcoming_bills",
                        title = "${upcomingBills.size} Upcoming Bill${if (upcomingBills.size > 1) "s" else ""}",
                        message = "Scheduled recurring expenses totaling ${CurrencyFormatter.format(totalUpcoming, currency)} are due within 7 days.",
                        severity = InsightSeverity.WARNING,
                        metricBadge = CurrencyFormatter.formatCompact(totalUpcoming, currency)
                    )
                )
            }
        }

        return insights
    }
}
