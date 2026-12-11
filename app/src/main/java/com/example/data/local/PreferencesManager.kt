package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.CurrencyOption
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pennytrack_prefs")

data class UserPreferences(
    val currency: CurrencyOption = CurrencyOption.INR,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.EN,
    val hideBalance: Boolean = false,
    val hideInAppSwitcher: Boolean = true,
    val budgetAlertsEnabled: Boolean = true,
    val unusualSpendingAlertsEnabled: Boolean = true,
    val recurringRemindersEnabled: Boolean = true,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val biometricEnabled: Boolean = false,
    val demoModeActive: Boolean = false
) {
    val isPinEnabled: Boolean get() = !pinHash.isNullOrBlank() && !pinSalt.isNullOrBlank()
    val isAppLockEnabled: Boolean get() = isPinEnabled || biometricEnabled
}

class PreferencesManager(private val context: Context) {

    private object Keys {
        val CURRENCY = stringPreferencesKey("currency_code")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("app_language")
        val HIDE_BALANCE = booleanPreferencesKey("hide_balance")
        val HIDE_IN_SWITCHER = booleanPreferencesKey("hide_in_app_switcher")
        val BUDGET_ALERTS = booleanPreferencesKey("budget_alerts_enabled")
        val UNUSUAL_ALERTS = booleanPreferencesKey("unusual_spending_alerts_enabled")
        val RECURRING_REMINDERS = booleanPreferencesKey("recurring_reminders_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val DEMO_MODE = booleanPreferencesKey("demo_mode_active")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            currency = CurrencyOption.fromCode(prefs[Keys.CURRENCY] ?: CurrencyOption.INR.code),
            themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name) }
                .getOrDefault(ThemeMode.DARK),
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE] ?: AppLanguage.EN.code),
            hideBalance = prefs[Keys.HIDE_BALANCE] ?: false,
            hideInAppSwitcher = prefs[Keys.HIDE_IN_SWITCHER] ?: true,
            budgetAlertsEnabled = prefs[Keys.BUDGET_ALERTS] ?: true,
            unusualSpendingAlertsEnabled = prefs[Keys.UNUSUAL_ALERTS] ?: true,
            recurringRemindersEnabled = prefs[Keys.RECURRING_REMINDERS] ?: true,
            pinHash = prefs[Keys.PIN_HASH],
            pinSalt = prefs[Keys.PIN_SALT],
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            demoModeActive = prefs[Keys.DEMO_MODE] ?: false
        )
    }

    suspend fun setCurrency(currency: CurrencyOption) {
        context.dataStore.edit { it[Keys.CURRENCY] = currency.code }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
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

    suspend fun setPin(hash: String, salt: String) {
        context.dataStore.edit {
            it[Keys.PIN_HASH] = hash
            it[Keys.PIN_SALT] = salt
        }
    }

    suspend fun clearPin() {
        context.dataStore.edit {
            it.remove(Keys.PIN_HASH)
            it.remove(Keys.PIN_SALT)
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setDemoModeActive(active: Boolean) {
        context.dataStore.edit { it[Keys.DEMO_MODE] = active }
    }
}
