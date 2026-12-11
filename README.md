# PennyTrack — Personal Money Manager (Android)

**PennyTrack** is a native, offline-first personal finance Android application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room Database**, **DataStore**, **Jetpack Navigation Compose**, and **Vico Charts**.

## Download APK from GitHub
- **Direct Download**: Download [`releases/PennyTrack-debug.apk`](./releases/PennyTrack-debug.apk) directly from this repository (click the file in GitHub and select **Download raw file**).
- **Automated Releases & Builds**: Pushing to `main` or tagging a release (e.g., `v1.0.0`) automatically builds a fresh `PennyTrack-debug.apk` via GitHub Actions (`.github/workflows/build-apk.yml`) and attaches it under **Actions → Artifacts** and **Releases**.
- **Install on Android**: Open the downloaded `.apk` file on your Android device and allow installation from your browser or file manager if prompted.

## Key Features
- **Main Dashboard**: Total available balance with one-tap privacy masking, monthly income/expense/remaining budget tiles, expense breakdown donut chart, monthly spending Vico trend chart, quick Add Expense / Add Income actions, and recent transaction history.
- **Transaction Management**: Full CRUD for income & expenses with strict monetary validation, duplicate submission protection, 11 pre-seeded categories, wallet & payment method tracking (UPI, Cash, Bank Transfer, Cards, Digital Wallet), date picker, notes, live search, and multi-criteria filters.
- **Budget Management**: Overall monthly and category-specific budgets, animated progress bars, approaching-limit warnings, overspending alerts, and planned-vs-actual comparisons.
- **Analytics & Reports**: Daily, Weekly, Monthly, and Yearly reports with Vico income-vs-expense and spending trend charts, category-wise breakdowns, savings percentage, average daily spend, period comparisons, and native **CSV** & **PDF** report export via Android Storage Access Framework (SAF).
- **Savings Goals**: Create active goals with target amounts and target dates, contribute money (optionally deducting from a wallet), and celebrate completed goals.
- **Multiple Wallets**: Track Cash Wallet, Bank Account, UPI, Digital Wallet, and Custom Wallets with individual balances and per-wallet transaction histories.
- **Recurring Transactions**: Daily, weekly, monthly, and yearly recurring income & expenses with upcoming payment reminders, automatic due execution, pause/resume, and manual posting.
- **Smart Insights (100% Real Stored Data)**: Historical anomaly detection, month-end spending projections, smart category suggestions as you type, and data-backed financial tips.
- **Security, Privacy & Backup**: Optional salted SHA-256 PIN lock, Android BiometricPrompt unlock, `FLAG_SECURE` app-switcher privacy protection, zero unnecessary permissions, and full JSON Backup & Restore with overwrite confirmation.
- **Indian Rupee First**: Default `₹` INR formatting with proper Indian numbering (`₹1,00,000`), UPI support, and optional global currencies (`USD`, `EUR`, `GBP`, `AED`, `SGD`, `JPY`).
- **Optional Demo Mode**: Start with clean, empty real ledgers or toggle optional Demo Mode in Settings to explore sample data.

## Architecture
- **MVVM + Repository Pattern** (`PennyTrackViewModel` → `PennyTrackRepository` → Room DAOs & DataStore)
- **Local Persistence**: Room SQLite database (`PennyTrackDatabase`) with atomic `withTransaction` wallet-balance updates
- **Domain Engines**: `CurrencyFormatter`, `AnalyticsCalculator`, `SmartInsightsEngine`, `ExportManager`, `SecurityHelper`

## Opening & Building in Android Studio
1. Open the project root directory in **Android Studio** (Ladybug / Meerkat or newer with JDK 17+).
2. Let Gradle sync resolve dependencies automatically from `google()` and `mavenCentral()`.
3. Run the **Debug APK** on a device or emulator:
   ```bash
   ./gradlew :app:assembleDebug
   ```
   Output APK: `app/build/outputs/apk/debug/app-debug.apk`
4. Run unit & Robolectric tests:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
5. Build a **Release APK / AAB** (provide `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` environment variables for release signing):
   ```bash
   ./gradlew :app:assembleRelease
   ./gradlew :app:bundleRelease
   ```
