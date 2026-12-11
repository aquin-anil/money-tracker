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
    SYSTEM("System Default")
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
