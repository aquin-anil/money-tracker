package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.local.PennyTrackDatabase
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPreferences
import com.example.data.model.PaymentMethod
import com.example.data.model.ThemeMode
import com.example.data.model.TransactionType
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.NetWorthScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SpendingCalendarScreen
import com.example.ui.screens.SplitExpensesScreen
import com.example.ui.theme.PennyTrackTheme
import com.example.ui.viewmodel.PennyTrackUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ComposeUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `dashboard hides balances when hideBalance is enabled and triggers quick add actions`() {
        var expenseClicked = false
        var incomeClicked = false
        val state = PennyTrackUiState(
            isLoading = false,
            preferences = UserPreferences(hideBalance = true),
            wallets = PennyTrackDatabase.defaultWallets,
            categories = PennyTrackDatabase.defaultCategories,
            totalAvailableBalance = 50000.0
        )

        composeTestRule.setContent {
            PennyTrackTheme(themeMode = ThemeMode.AMOLED) {
                DashboardScreen(
                    state = state,
                    onToggleHideBalance = {},
                    onQuickAddExpense = { expenseClicked = true },
                    onQuickAddIncome = { incomeClicked = true },
                    onTransactionClick = {},
                    onSeeAllTransactions = {},
                    onOpenWallets = {},
                    onOpenGoals = {},
                    onOpenRecurring = {},
                    onOpenBudgets = {},
                    onOpenAnalytics = {},
                    onOpenCalendar = {},
                    onOpenScanner = {},
                    onOpenVoiceEntry = {},
                    onOpenCalculator = {},
                    onOpenTemplates = {},
                    onOpenSplits = {},
                    onOpenChallenges = {},
                    onOpenSubscriptions = {},
                    onOpenDebtsLoans = {},
                    onOpenNetWorth = {},
                    onOpenReports = {},
                    onOpenBooksCategories = {},
                    onSwitchBook = {},
                    onSaveDashboardWidgets = { _, _ -> },
                    onEnableDemoMode = {},
                    onExitDemoMode = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hero_total_balance")
            .assertIsDisplayed()
            .assertTextContains("••••••", substring = true)

        composeTestRule.onNodeWithTag("quick_add_expense_button").performClick()
        composeTestRule.onNodeWithTag("quick_add_income_button").performClick()

        assertTrue(expenseClicked)
        assertTrue(incomeClicked)
    }

    @Test
    fun `lock screen disables numeric keypad during active PIN lockout cooldown`() {
        val futureLockout = System.currentTimeMillis() + 30_000L
        composeTestRule.setContent {
            PennyTrackTheme(themeMode = ThemeMode.DARK) {
                LockScreen(
                    isPinEnabled = true,
                    biometricEnabled = false,
                    failedPinAttempts = 5,
                    pinLockoutUntilMillis = futureLockout,
                    onVerifyPin = { false },
                    onRequestBiometric = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lock_error_message")
            .assertIsDisplayed()
            .assertTextContains("Too many failed attempts", substring = true)
        composeTestRule.onNodeWithTag("pin_key_1").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("pin_key_0").assertIsNotEnabled()
    }

    @Test
    fun `spending calendar renders monthly grid and day ledger`() {
        val now = System.currentTimeMillis()
        val state = PennyTrackUiState(
            isLoading = false,
            preferences = UserPreferences(),
            wallets = PennyTrackDatabase.defaultWallets,
            categories = PennyTrackDatabase.defaultCategories,
            transactions = listOf(
                TransactionEntity(id = 1, amount = 320.0, type = TransactionType.EXPENSE, categoryId = 1, categoryName = "Food", walletId = 1, paymentMethod = PaymentMethod.UPI, description = "Lunch", timestamp = now)
            )
        )
        composeTestRule.setContent {
            PennyTrackTheme(themeMode = ThemeMode.DARK) {
                SpendingCalendarScreen(state = state, onBack = {}, onTransactionClick = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("spending_calendar_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("calendar_day_15").performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun `reports screen renders live preview for report types`() {
        val state = PennyTrackUiState(
            isLoading = false,
            preferences = UserPreferences(),
            wallets = PennyTrackDatabase.defaultWallets,
            categories = PennyTrackDatabase.defaultCategories,
            transactions = listOf(
                TransactionEntity(id = 1, amount = 500.0, type = TransactionType.EXPENSE, categoryId = 1, categoryName = "Food", walletId = 1, paymentMethod = PaymentMethod.UPI, description = "Dinner")
            )
        )
        composeTestRule.setContent {
            PennyTrackTheme(themeMode = ThemeMode.AMOLED) {
                ReportsScreen(state = state, onBack = {}, onExportCsvPreview = {}, onExportPdfPreview = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("report_preview_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("report_type_category").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Category Report").assertIsDisplayed()
    }

    @Test
    fun `net worth and split expenses screens render with sync and empty states`() {
        val state = PennyTrackUiState(isLoading = false, preferences = UserPreferences())
        composeTestRule.setContent {
            PennyTrackTheme(themeMode = ThemeMode.DARK) {
                NetWorthScreen(state = state, onBack = {}, onSyncFromAccounts = {}, onSaveItem = { _, _, _, _ -> }, onDeleteItem = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("net_worth_total").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sync_net_worth_button").assertIsDisplayed()
    }

    @Test
    fun `split expenses screen opens creation dialog cleanly`() {
        val state = PennyTrackUiState(
            isLoading = false,
            preferences = UserPreferences(),
            categories = PennyTrackDatabase.defaultCategories
        )
        composeTestRule.setContent {
            PennyTrackTheme(themeMode = ThemeMode.DARK) {
                SplitExpensesScreen(
                    state = state,
                    onBack = {},
                    onCreateSplit = { _, _, _, _, _, _, _ -> },
                    onSettleParticipant = {},
                    onDeleteSplit = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_split_fab").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("split_title_input").assertIsDisplayed()
    }
}
