package com.example.data.model

enum class TransactionType(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income")
}

enum class PaymentMethod(val label: String) {
    UPI("UPI"),
    CASH("Cash"),
    BANK_TRANSFER("Bank Transfer"),
    DEBIT_CARD("Debit Card"),
    CREDIT_CARD("Credit Card"),
    DIGITAL_WALLET("Digital Wallet"),
    OTHER("Other")
}

enum class WalletType(val label: String) {
    CASH("Cash Wallet"),
    BANK_ACCOUNT("Bank Account"),
    UPI("UPI"),
    DIGITAL_WALLET("Digital Wallet"),
    CUSTOM("Custom Wallet")
}

enum class RecurringFrequency(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    YEARLY("Yearly")
}

enum class ThemeMode(val label: String) {
    DARK("Dark Navy"),
    LIGHT("Light Porcelain"),
    AMOLED("AMOLED Pure Black"),
    SYSTEM("System Default")
}

enum class AccentPalette(val label: String) {
    EMERALD("Emerald Mint"),
    CYAN("Electric Cyan")
}

enum class BookType(val label: String) {
    PERSONAL("Personal"),
    FAMILY("Family"),
    EDUCATION("Education"),
    BUSINESS("Business"),
    TRAVEL("Travel"),
    CUSTOM("Custom")
}

enum class ChallengeDurationType(val label: String) {
    SEVEN_DAYS("7-Day"),
    THIRTY_DAYS("30-Day"),
    FIFTY_TWO_WEEKS("52-Week"),
    CUSTOM("Custom")
}

enum class BillingCycle(val label: String, val monthsEquivalent: Int) {
    MONTHLY("Monthly", 1),
    YEARLY("Yearly", 12)
}

enum class SubscriptionStatus(val label: String) {
    ACTIVE("Active"),
    CANCELLED("Cancelled")
}

enum class DebtDirection(val label: String) {
    LENT("Money Lent"),
    BORROWED("Money Borrowed")
}

enum class SpendingChallengeType(val label: String) {
    NO_SPEND_DAYS("No-Spend Days"),
    DAILY_LIMIT("Daily Spending Goal"),
    WEEKLY_LIMIT("Weekly Spending Limit"),
    MONTHLY_LIMIT("Monthly Spending Target")
}

enum class NetWorthCategory(val label: String, val isAsset: Boolean) {
    CASH("Cash", true),
    SAVINGS("Savings", true),
    INVESTMENTS("Investments", true),
    PROPERTY("Property", true),
    OTHER_ASSET("Other Asset", true),
    LOANS("Loans", false),
    BORROWED_MONEY("Borrowed Money", false),
    OUTSTANDING_EMI("Outstanding EMI", false),
    OTHER_LIABILITY("Other Liability", false)
}

enum class ReportType(val label: String) {
    MONTHLY("Monthly"),
    ANNUAL("Annual"),
    CATEGORY("Category"),
    TRANSACTION("Transactions"),
    BUDGET("Budgets"),
    SAVINGS("Savings"),
    CUSTOM_RANGE("Custom Range")
}

enum class DashboardWidgetId(val title: String) {
    SAFE_TO_SPEND("Safe-to-Spend Calculator"),
    QUICK_ACTIONS("Quick Actions"),
    CALENDAR_PREVIEW("Spending Calendar Preview"),
    UPCOMING_BILLS("Upcoming Bills & Renewals"),
    BUDGET_PROGRESS("Budget Progress"),
    SAVINGS_GOALS("Savings Goals"),
    SPENDING_GRAPH("Monthly Spending Graph"),
    EXPENSE_BREAKDOWN("Expense Breakdown"),
    RECENT_TRANSACTIONS("Recent Transactions");

    companion object {
        val defaultOrder: List<DashboardWidgetId> = entries.toList()
        fun defaultOrderCsv(): String = defaultOrder.joinToString(",") { it.name }
        fun parseOrderCsv(csv: String?): List<DashboardWidgetId> {
            val parsed = csv.orEmpty()
                .split(",")
                .mapNotNull { token -> entries.find { it.name == token.trim() } }
                .distinct()
            val missing = entries.filterNot { it in parsed }
            return parsed + missing
        }

        fun parseVisibleCsv(csv: String?): Set<DashboardWidgetId> {
            if (csv.isNullOrBlank()) return entries.toSet()
            return csv.split(",")
                .mapNotNull { token -> entries.find { it.name == token.trim() } }
                .toSet()
                .ifEmpty { setOf(SAFE_TO_SPEND, RECENT_TRANSACTIONS) }
        }
    }
}

enum class ReportPeriod(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    YEARLY("Yearly")
}

enum class CurrencyOption(
    val code: String,
    val symbol: String,
    val displayName: String,
    val useIndianGrouping: Boolean
) {
    INR("INR", "₹", "Indian Rupee (₹)", true),
    USD("USD", "$", "US Dollar ($)", false),
    EUR("EUR", "€", "Euro (€)", false),
    GBP("GBP", "£", "British Pound (£)", false),
    AED("AED", "د.إ", "UAE Dirham (د.إ)", false),
    SGD("SGD", "S$", "Singapore Dollar (S$)", false),
    JPY("JPY", "¥", "Japanese Yen (¥)", false);

    companion object {
        fun fromCode(code: String): CurrencyOption =
            entries.find { it.code.equals(code, ignoreCase = true) } ?: INR
    }
}

enum class AppLanguage(val code: String, val displayName: String, val nativeName: String) {
    EN("en", "English", "English"),
    HI("hi", "Hindi", "हिन्दी"),
    TA("ta", "Tamil", "தமிழ்"),
    MR("mr", "Marathi", "मराठी");

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.find { it.code.equals(code, ignoreCase = true) } ?: EN
    }
}
