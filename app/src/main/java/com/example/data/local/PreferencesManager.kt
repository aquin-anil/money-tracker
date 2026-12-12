package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AccentPalette
import com.example.data.model.AppLanguage
import com.example.data.model.CurrencyOption
import com.example.data.model.DashboardWidgetId
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pennytrack_prefs")

data class UserPreferences(
    val currency: CurrencyOption = CurrencyOption.INR,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPalette: AccentPalette = AccentPalette.EMERALD,
    val language: AppLanguage = AppLanguage.EN,
    val activeBookId: Long = 1L,
    val hideBalance: Boolean = false,
    val hideInAppSwitcher: Boolean = true,
    val budgetAlertsEnabled: Boolean = true,
    val unusualSpendingAlertsEnabled: Boolean = true,
    val recurringRemindersEnabled: Boolean = true,
    val subscriptionRemindersEnabled: Boolean = true,
    val emiRemindersEnabled: Boolean = true,
    val savingsGoalRemindersEnabled: Boolean = true,
    val dailySummaryEnabled: Boolean = false,
    val visibleWidgetsCsv: String = DashboardWidgetId.defaultOrderCsv(),
    val widgetOrderCsv: String = DashboardWidgetId.defaultOrderCsv(),
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val biometricEnabled: Boolean = false,
    val demoModeActive: Boolean = false,
    val failedPinAttempts: Int = 0,
    val pinLockoutUntilMillis: Long = 0L
) {
    val isPinEnabled: Boolean get() = !pinHash.isNullOrBlank() && !pinSalt.isNullOrBlank()
    val isAppLockEnabled: Boolean get() = isPinEnabled || biometricEnabled
    val orderedWidgets: List<DashboardWidgetId> get() = DashboardWidgetId.parseOrderCsv(widgetOrderCsv)
    val visibleWidgets: Set<DashboardWidgetId> get() = DashboardWidgetId.parseVisibleCsv(visibleWidgetsCsv)
}

class PreferencesManager(private val context: Context) {

    private object Keys {
        val CURRENCY = stringPreferencesKey("currency_code")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val LANGUAGE = stringPreferencesKey("app_language")
        val ACTIVE_BOOK_ID = longPreferencesKey("active_book_id")
        val HIDE_BALANCE = booleanPreferencesKey("hide_balance")
        val HIDE_IN_SWITCHER = booleanPreferencesKey("hide_in_app_switcher")
        val BUDGET_ALERTS = booleanPreferencesKey("budget_alerts_enabled")
        val UNUSUAL_ALERTS = booleanPreferencesKey("unusual_spending_alerts_enabled")
        val RECURRING_REMINDERS = booleanPreferencesKey("recurring_reminders_enabled")
        val SUBSCRIPTION_REMINDERS = booleanPreferencesKey("subscription_reminders_enabled")
        val EMI_REMINDERS = booleanPreferencesKey("emi_reminders_enabled")
        val GOAL_REMINDERS = booleanPreferencesKey("savings_goal_reminders_enabled")
        val DAILY_SUMMARY = booleanPreferencesKey("daily_summary_enabled")
        val VISIBLE_WIDGETS = stringPreferencesKey("visible_widgets_csv")
        val WIDGET_ORDER = stringPreferencesKey("widget_order_csv")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val DEMO_MODE = booleanPreferencesKey("demo_mode_active")
        val FAILED_PIN_ATTEMPTS = intPreferencesKey("failed_pin_attempts")
        val PIN_LOCKOUT_UNTIL = longPreferencesKey("pin_lockout_until_millis")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            currency = CurrencyOption.fromCode(prefs[Keys.CURRENCY] ?: CurrencyOption.INR.code),
            themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name) }
                .getOrDefault(ThemeMode.DARK),
            accentPalette = runCatching { AccentPalette.valueOf(prefs[Keys.ACCENT_PALETTE] ?: AccentPalette.EMERALD.name) }
                .getOrDefault(AccentPalette.EMERALD),
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE] ?: AppLanguage.EN.code),
            activeBookId = prefs[Keys.ACTIVE_BOOK_ID] ?: 1L,
            hideBalance = prefs[Keys.HIDE_BALANCE] ?: false,
            hideInAppSwitcher = prefs[Keys.HIDE_IN_SWITCHER] ?: true,
            budgetAlertsEnabled = prefs[Keys.BUDGET_ALERTS] ?: true,
            unusualSpendingAlertsEnabled = prefs[Keys.UNUSUAL_ALERTS] ?: true,
            recurringRemindersEnabled = prefs[Keys.RECURRING_REMINDERS] ?: true,
            subscriptionRemindersEnabled = prefs[Keys.SUBSCRIPTION_REMINDERS] ?: true,
            emiRemindersEnabled = prefs[Keys.EMI_REMINDERS] ?: true,
            savingsGoalRemindersEnabled = prefs[Keys.GOAL_REMINDERS] ?: true,
            dailySummaryEnabled = prefs[Keys.DAILY_SUMMARY] ?: false,
            visibleWidgetsCsv = prefs[Keys.VISIBLE_WIDGETS] ?: DashboardWidgetId.defaultOrderCsv(),
            widgetOrderCsv = prefs[Keys.WIDGET_ORDER] ?: DashboardWidgetId.defaultOrderCsv(),
            pinHash = prefs[Keys.PIN_HASH],
            pinSalt = prefs[Keys.PIN_SALT],
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            demoModeActive = prefs[Keys.DEMO_MODE] ?: false,
            failedPinAttempts = prefs[Keys.FAILED_PIN_ATTEMPTS] ?: 0,
            pinLockoutUntilMillis = prefs[Keys.PIN_LOCKOUT_UNTIL] ?: 0L
        )
    }

    suspend fun setCurrency(currency: CurrencyOption) {
        context.dataStore.edit { it[Keys.CURRENCY] = currency.code }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.dataStore.edit { it[Keys.ACCENT_PALETTE] = palette.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setActiveBookId(bookId: Long) {
        context.dataStore.edit { it[Keys.ACTIVE_BOOK_ID] = bookId }
    }

    suspend fun setHideBalance(hidden: Boolean) {
        context.dataStore.edit { it[Keys.HIDE_BALANCE] = hidden }
    }

    suspend fun setHideInAppSwitcher(hidden: Boolean) {
        context.dataStore.edit { it[Keys.HIDE_IN_SWITCHER] = hidden }
    }

    suspend fun setBudgetAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BUDGET_ALERTS] = enabled }
    }

    suspend fun setUnusualSpendingAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.UNUSUAL_ALERTS] = enabled }
    }

    suspend fun setRecurringRemindersEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.RECURRING_REMINDERS] = enabled }
    }

    suspend fun setSubscriptionRemindersEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SUBSCRIPTION_REMINDERS] = enabled }
    }

    suspend fun setEmiRemindersEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.EMI_REMINDERS] = enabled }
    }

    suspend fun setSavingsGoalRemindersEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GOAL_REMINDERS] = enabled }
    }

    suspend fun setDailySummaryEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DAILY_SUMMARY] = enabled }
    }

    suspend fun setDashboardWidgets(ordered: List<DashboardWidgetId>, visible: Set<DashboardWidgetId>) {
        context.dataStore.edit {
            it[Keys.WIDGET_ORDER] = ordered.joinToString(",") { w -> w.name }
            it[Keys.VISIBLE_WIDGETS] = visible.joinToString(",") { w -> w.name }
        }
    }

    suspend fun setPin(hash: String, salt: String) {
        context.dataStore.edit {
            it[Keys.PIN_HASH] = hash
            it[Keys.PIN_SALT] = salt
            it[Keys.FAILED_PIN_ATTEMPTS] = 0
            it[Keys.PIN_LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun clearPin() {
        context.dataStore.edit {
            it.remove(Keys.PIN_HASH)
            it.remove(Keys.PIN_SALT)
            it[Keys.FAILED_PIN_ATTEMPTS] = 0
            it[Keys.PIN_LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun recordFailedPinAttempt(attempts: Int, lockoutUntilMillis: Long) {
        context.dataStore.edit {
            it[Keys.FAILED_PIN_ATTEMPTS] = attempts
            it[Keys.PIN_LOCKOUT_UNTIL] = lockoutUntilMillis
        }
    }

    suspend fun resetPinLockout() {
        context.dataStore.edit {
            it[Keys.FAILED_PIN_ATTEMPTS] = 0
            it[Keys.PIN_LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setDemoModeActive(active: Boolean) {
        context.dataStore.edit { it[Keys.DEMO_MODE] = active }
    }
}
