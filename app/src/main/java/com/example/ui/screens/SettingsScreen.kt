package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.LockReset
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.data.model.AccentPalette
import com.example.data.model.AppLanguage
import com.example.data.model.CurrencyOption
import com.example.data.model.ThemeMode
import com.example.domain.BiometricAvailability
import com.example.domain.SecurityHelper
import com.example.ui.components.FintechCard
import com.example.ui.viewmodel.PennyTrackUiState

@Composable
fun SettingsScreen(
    state: PennyTrackUiState,
    onSuppressNextAutoLock: () -> Unit = {},
    onSelectCurrency: (CurrencyOption) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectAccentPalette: (AccentPalette) -> Unit = {},
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleHideBalance: () -> Unit,
    onToggleHideInSwitcher: (Boolean) -> Unit,
    onToggleBudgetAlerts: (Boolean) -> Unit,
    onToggleUnusualAlerts: (Boolean) -> Unit,
    onToggleRecurringReminders: (Boolean) -> Unit,
    onToggleSubscriptionReminders: (Boolean) -> Unit = {},
    onToggleEmiReminders: (Boolean) -> Unit = {},
    onToggleGoalReminders: (Boolean) -> Unit = {},
    onToggleDailySummary: (Boolean) -> Unit = {},
    onSetPin: (String) -> Unit,
    onRemovePin: () -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onLockAppNow: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onExportEncryptedBackup: (String) -> Unit = {},
    onImportJsonBackup: () -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    onEnableDemoMode: () -> Unit,
    onResetAllData: () -> Unit,
    onOpenWallets: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenBooksCategories: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = state.preferences
    var biometricAvailability by remember(context) {
        mutableStateOf(SecurityHelper.getBiometricAvailability(context))
    }

    LifecycleResumeEffect(context) {
        biometricAvailability = SecurityHelper.getBiometricAvailability(context)
        onPauseOrDispose { }
    }

    var showCurrencyDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showAccentDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var showEncryptedExportDialog by remember { mutableStateOf(false) }
    var showDemoConfirm by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> /* Permission result handled gracefully; alerts post only when granted */ }

    fun requestNotifPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            onSuppressNextAutoLock()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Currency Picker Dialog
    if (showCurrencyDialog) {
        AlertDialog(
            onDismissRequest = { showCurrencyDialog = false },
            title = { Text("Select Currency") },
            text = {
                Column {
                    CurrencyOption.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectCurrency(option)
                                    showCurrencyDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = prefs.currency == option,
                                onClick = {
                                    onSelectCurrency(option)
                                    showCurrencyDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(option.displayName)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCurrencyDialog = false }) { Text("Close") } }
        )
    }

    // Theme Picker Dialog
    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Appearance Theme") },
            text = {
                Column {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectTheme(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = prefs.themeMode == mode,
                                onClick = {
                                    onSelectTheme(mode)
                                    showThemeDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(mode.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showThemeDialog = false }) { Text("Close") } }
        )
    }

    // Accent Palette Picker Dialog
    if (showAccentDialog) {
        AlertDialog(
            onDismissRequest = { showAccentDialog = false },
            title = { Text("Accent Palette") },
            text = {
                Column {
                    AccentPalette.entries.forEach { pal ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectAccentPalette(pal)
                                    showAccentDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = prefs.accentPalette == pal,
                                onClick = {
                                    onSelectAccentPalette(pal)
                                    showAccentDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(pal.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAccentDialog = false }) { Text("Close") } }
        )
    }

    // Encrypted Backup Passphrase Dialog
    if (showEncryptedExportDialog) {
        var passphrase by remember { mutableStateOf("") }
        var confirmPass by remember { mutableStateOf("") }
        var passError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showEncryptedExportDialog = false },
            title = { Text("Export Encrypted Backup (.ptbak)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Protect your full multi-book backup with AES-256-GCM encryption.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it; passError = null },
                        label = { Text("Passphrase (min 6 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("encrypted_export_passphrase")
                    )
                    OutlinedTextField(
                        value = confirmPass,
                        onValueChange = { confirmPass = it; passError = null },
                        label = { Text("Confirm Passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    passError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (passphrase.length < 6) {
                        passError = "Passphrase must be at least 6 characters"
                    } else if (passphrase != confirmPass) {
                        passError = "Passphrases do not match"
                    } else {
                        showEncryptedExportDialog = false
                        onExportEncryptedBackup(passphrase)
                    }
                }) { Text("Create .ptbak") }
            },
            dismissButton = { TextButton(onClick = { showEncryptedExportDialog = false }) { Text("Cancel") } }
        )
    }

    // Language Picker Dialog
    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text("Select Language") },
            text = {
                Column {
                    AppLanguage.entries.forEach { lang ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectLanguage(lang)
                                    showLanguageDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = prefs.language == lang,
                                onClick = {
                                    onSelectLanguage(lang)
                                    showLanguageDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("${lang.displayName} (${lang.nativeName})")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLanguageDialog = false }) { Text("Close") } }
        )
    }

    // PIN Setup Dialog
    if (showPinSetupDialog) {
        PinSetupDialog(
            isCurrentlyEnabled = prefs.isPinEnabled,
            onDismiss = { showPinSetupDialog = false },
            onSavePin = { pin ->
                onSetPin(pin)
                showPinSetupDialog = false
            },
            onRemovePin = {
                onRemovePin()
                showPinSetupDialog = false
            }
        )
    }

    // Demo Mode Confirm Dialog
    if (showDemoConfirm) {
        AlertDialog(
            onDismissRequest = { showDemoConfirm = false },
            title = { Text("Load Demo Mode?") },
            text = {
                Text("This replaces current local records with sample Indian Rupee wallets, transactions, budgets, savings goals, and recurring schedules so you can explore every feature.")
            },
            confirmButton = {
                Button(onClick = {
                    showDemoConfirm = false
                    onEnableDemoMode()
                }) { Text("Load Sample Data") }
            },
            dismissButton = { TextButton(onClick = { showDemoConfirm = false }) { Text("Cancel") } }
        )
    }

    // Reset Data Confirm Dialog
    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset All Local Data?") },
            text = {
                Text("This permanently clears all transactions, budgets, savings goals, and recurring schedules from your device and resets default wallets. Export a JSON backup first if you want to keep your records.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Clear All Data") }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") } }
        )
    }

    // About Dialog
    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("About PennyTrack") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("PennyTrack v1.0.0", fontWeight = FontWeight.Bold)
                    Text(
                        "A private, offline-first personal money manager built with Kotlin, Jetpack Compose, Material 3, Room Database, and Vico Charts."
                    )
                    Text(
                        "Privacy Promise: Your financial data stays 100% on your device. No bank login required, no cloud tracking, and no unnecessary permissions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text("Done") } }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Preferences, security, backup & privacy controls",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Money Management Shortcuts
        item {
            SettingsGroupCard(title = "Money Management") {
                SettingsRow(
                    icon = Icons.Default.AccountBalanceWallet,
                    title = "Wallets & Accounts",
                    subtitle = "${state.wallets.size} wallets configured",
                    onClick = onOpenWallets
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsRow(
                    icon = Icons.Default.Savings,
                    title = "Savings Goals",
                    subtitle = "${state.savingsGoals.size} goals tracked",
                    onClick = onOpenGoals
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsRow(
                    icon = Icons.Default.EventRepeat,
                    title = "Recurring Schedules",
                    subtitle = "${state.recurringTransactions.count { it.isActive }} active schedules",
                    onClick = onOpenRecurring
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsRow(
                    icon = Icons.AutoMirrored.Filled.LibraryBooks,
                    title = "Financial Books & Categories",
                    subtitle = "${state.books.size} books • ${state.categories.size} categories",
                    onClick = onOpenBooksCategories
                )
            }
        }

        // General Preferences
        item {
            SettingsGroupCard(title = "Preferences") {
                SettingsRow(
                    icon = Icons.Default.CurrencyRupee,
                    title = "Currency",
                    subtitle = prefs.currency.displayName,
                    onClick = { showCurrencyDialog = true },
                    modifier = Modifier.testTag("settings_currency_row")
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsRow(
                    icon = Icons.Default.DarkMode,
                    title = "Theme",
                    subtitle = prefs.themeMode.label,
                    onClick = { showThemeDialog = true },
                    modifier = Modifier.testTag("settings_theme_row")
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsRow(
                    icon = Icons.Default.Palette,
                    title = "Accent Palette",
                    subtitle = prefs.accentPalette.label,
                    onClick = { showAccentDialog = true },
                    modifier = Modifier.testTag("settings_accent_row")
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsRow(
                    icon = Icons.Default.Language,
                    title = "Language",
                    subtitle = "${prefs.language.displayName} (${prefs.language.nativeName})",
                    onClick = { showLanguageDialog = true }
                )
            }
        }

        // Security & Privacy
        item {
            SettingsGroupCard(title = "Security & Privacy") {
                SettingsRow(
                    icon = Icons.Default.Lock,
                    title = "PIN Lock",
                    subtitle = if (prefs.isPinEnabled) "Enabled (4-digit PBKDF2-protected)" else "Off — tap to set PIN",
                    onClick = { showPinSetupDialog = true },
                    modifier = Modifier.testTag("settings_pin_row")
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                val bioSubtitle = when (biometricAvailability) {
                    BiometricAvailability.AVAILABLE -> if (prefs.biometricEnabled) {
                        "Active — requires fingerprint or face on app startup"
                    } else {
                        "Require fingerprint or face unlock on app startup"
                    }
                    BiometricAvailability.NONE_ENROLLED -> "No biometrics enrolled — tap to set up in Android Settings"
                    BiometricAvailability.UNAVAILABLE -> "Biometric hardware unavailable on this device"
                }
                SettingsSwitchRow(
                    icon = Icons.Default.Fingerprint,
                    title = "Biometric Unlock on Startup",
                    subtitle = bioSubtitle,
                    checked = prefs.biometricEnabled,
                    enabled = biometricAvailability == BiometricAvailability.AVAILABLE,
                    onCheckedChange = onToggleBiometric,
                    onRowClick = if (biometricAvailability == BiometricAvailability.NONE_ENROLLED) {
                        {
                            onSuppressNextAutoLock()
                            SecurityHelper.openBiometricEnrollSettings(context)
                        }
                    } else null,
                    modifier = Modifier.testTag("settings_biometric_row")
                )
                if (prefs.isAppLockEnabled) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = Icons.Default.LockReset,
                        title = "Lock PennyTrack Now",
                        subtitle = "Immediately lock the app and test startup authentication",
                        onClick = onLockAppNow,
                        modifier = Modifier.testTag("settings_lock_now_row")
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsSwitchRow(
                    icon = Icons.Default.VisibilityOff,
                    title = "Hide Balances by Default",
                    subtitle = "Mask monetary amounts across dashboard & lists",
                    checked = prefs.hideBalance,
                    onCheckedChange = { onToggleHideBalance() }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsSwitchRow(
                    icon = Icons.Default.Shield,
                    title = "Hide in App Switcher",
                    subtitle = "Apply Android FLAG_SECURE to prevent previews & screenshots",
                    checked = prefs.hideInAppSwitcher,
                    onCheckedChange = onToggleHideInSwitcher
                )
            }
        }

        // Notifications
        item {
            SettingsGroupCard(title = "Notifications & Alerts") {
                SettingsSwitchRow(
                    icon = Icons.Default.Notifications,
                    title = "Budget Limit Alerts",
                    subtitle = "Notify when approaching or exceeding monthly budgets",
                    checked = prefs.budgetAlertsEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) requestNotifPermissionIfNeeded()
                        onToggleBudgetAlerts(enabled)
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsSwitchRow(
                    icon = Icons.Default.Notifications,
                    title = "Unusual Spending Alerts",
                    subtitle = "Flag category spikes above historical averages",
                    checked = prefs.unusualSpendingAlertsEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) requestNotifPermissionIfNeeded()
                        onToggleUnusualAlerts(enabled)
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsSwitchRow(
                    icon = Icons.Default.EventRepeat,
                    title = "Recurring Payment Reminders",
                    subtitle = "Highlight upcoming bills due within 7 days",
                    checked = prefs.recurringRemindersEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) requestNotifPermissionIfNeeded()
                        onToggleRecurringReminders(enabled)
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsSwitchRow(
                    icon = Icons.Default.Notifications,
                    title = "Subscription Renewal Alerts",
                    subtitle = "Remind before upcoming streaming & service renewals",
                    checked = prefs.subscriptionRemindersEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) requestNotifPermissionIfNeeded()
                        onToggleSubscriptionReminders(enabled)
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsSwitchRow(
                    icon = Icons.Default.Notifications,
                    title = "EMI Due Date Alerts",
                    subtitle = "Notify 3 days before scheduled loan EMI installments",
                    checked = prefs.emiRemindersEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) requestNotifPermissionIfNeeded()
                        onToggleEmiReminders(enabled)
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsSwitchRow(
                    icon = Icons.Default.Savings,
                    title = "Savings Goal Milestones",
                    subtitle = "Celebrate 50%+ savings goal milestones offline",
                    checked = prefs.savingsGoalRemindersEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) requestNotifPermissionIfNeeded()
                        onToggleGoalReminders(enabled)
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsSwitchRow(
                    icon = Icons.Default.Notifications,
                    title = "Daily Expense Summary",
                    subtitle = "Show daily local summary of logged income & spend",
                    checked = prefs.dailySummaryEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) requestNotifPermissionIfNeeded()
                        onToggleDailySummary(enabled)
                    }
                )
            }
        }

        // Backup, Restore & Data Export
        item {
            SettingsGroupCard(title = "Backup, Restore & Export") {
                SettingsRow(
                    icon = Icons.Default.EnhancedEncryption,
                    title = "Export Encrypted Backup (.ptbak)",
                    subtitle = "AES-256-GCM passphrase-protected archive of all books",
                    onClick = { showEncryptedExportDialog = true },
                    modifier = Modifier.testTag("export_encrypted_backup_row")
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsRow(
                    icon = Icons.Default.Backup,
                    title = "Export JSON Backup",
                    subtitle = "Save unencrypted JSON snapshot of all books & records",
                    onClick = onExportJsonBackup,
                    modifier = Modifier.testTag("export_json_backup_row")
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsRow(
                    icon = Icons.Default.Restore,
                    title = "Restore Backup (.ptbak or .json)",
                    subtitle = "Import an encrypted or JSON PennyTrack backup",
                    onClick = onImportJsonBackup,
                    modifier = Modifier.testTag("import_json_backup_row")
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsRow(
                    icon = Icons.Default.TableChart,
                    title = "Export Report as CSV",
                    subtitle = "Spreadsheet-ready transaction history",
                    onClick = onExportCsv
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsRow(
                    icon = Icons.Default.PictureAsPdf,
                    title = "Export Report as PDF",
                    subtitle = "Formatted financial summary & ledger",
                    onClick = onExportPdf
                )
            }
        }

        // Demo Mode & Danger Zone
        item {
            SettingsGroupCard(title = "Demo Mode & Data Management") {
                SettingsRow(
                    icon = Icons.Default.Science,
                    title = "Load Optional Demo Mode",
                    subtitle = "Populate sample ₹ INR transactions, budgets, and goals",
                    onClick = { showDemoConfirm = true },
                    modifier = Modifier.testTag("settings_demo_mode_row")
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsRow(
                    icon = Icons.Default.DeleteForever,
                    title = "Reset All Data",
                    subtitle = "Clear local Room database and start fresh",
                    onClick = { showResetConfirm = true }
                )
            }
        }

        // About
        item {
            SettingsGroupCard(title = "About") {
                SettingsRow(
                    icon = Icons.Default.Info,
                    title = "About PennyTrack",
                    subtitle = "Version 1.0.0 • 100% Offline & Local Room Storage",
                    onClick = { showAboutDialog = true }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp)
        )
        FintechCard {
            content()
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    onRowClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val rowModifier = if (onRowClick != null) {
        modifier
            .fillMaxWidth()
            .clickable(onClick = onRowClick)
            .padding(vertical = 8.dp)
    } else {
        modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    }
    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = if (enabled || onRowClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun PinSetupDialog(
    isCurrentlyEnabled: Boolean,
    onDismiss: () -> Unit,
    onSavePin: (String) -> Unit,
    onRemovePin: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isCurrentlyEnabled) "Manage PIN Lock" else "Set 4-Digit PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) { pin = it; error = null } },
                    label = { Text("New 4-Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) { confirmPin = it; error = null } },
                    label = { Text("Confirm PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                if (isCurrentlyEnabled) {
                    TextButton(
                        onClick = onRemovePin,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Remove Existing PIN Lock")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (pin.length != 4) {
                        error = "PIN must be exactly 4 digits"
                    } else if (pin != confirmPin) {
                        error = "PINs do not match"
                    } else {
                        onSavePin(pin)
                    }
                }
            ) { Text("Save PIN") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
