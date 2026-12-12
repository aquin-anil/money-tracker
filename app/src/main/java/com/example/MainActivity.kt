package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.SecurityHelper
import com.example.navigation.PennyTrackApp
import com.example.ui.theme.PennyTrackTheme
import com.example.ui.viewmodel.PennyTrackViewModel

class MainActivity : FragmentActivity() {

    private val viewModel: PennyTrackViewModel by viewModels {
        val app = application as PennyTrackApplication
        PennyTrackViewModel.Factory(app.repository, app.preferencesManager)
    }

    private var suppressNextStopLock: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(uiState.preferences.hideInAppSwitcher) {
                if (uiState.preferences.hideInAppSwitcher) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            LaunchedEffect(uiState.isLoading, uiState.isUnlocked) {
                if (!uiState.isLoading && uiState.isUnlocked) {
                    viewModel.triggerLocalReminderScan(this@MainActivity)
                }
            }

            PennyTrackTheme(
                themeMode = uiState.preferences.themeMode,
                accentPalette = uiState.preferences.accentPalette
            ) {
                PennyTrackApp(
                    viewModel = viewModel,
                    onSuppressNextAutoLock = { suppressNextStopLock = true },
                    onRequestBiometricUnlock = { allowDeviceCredentialFallback ->
                        SecurityHelper.showBiometricPrompt(
                            activity = this@MainActivity,
                            title = "Unlock PennyTrack",
                            subtitle = "Verify your identity to access your finances",
                            negativeButtonText = "Use PIN",
                            allowDeviceCredentialFallback = allowDeviceCredentialFallback,
                            onSuccess = { viewModel.unlockViaBiometric() },
                            onError = { err -> viewModel.emitMessage(err) }
                        )
                    },
                    onVerifyBiometricToggle = { enabling, onVerified ->
                        SecurityHelper.showBiometricPrompt(
                            activity = this@MainActivity,
                            title = if (enabling) "Enable Biometric Unlock" else "Disable Biometric Unlock",
                            subtitle = if (enabling) {
                                "Authenticate to require biometrics on app startup"
                            } else {
                                "Authenticate to turn off biometric startup lock"
                            },
                            negativeButtonText = "Cancel",
                            allowDeviceCredentialFallback = false,
                            onSuccess = onVerified,
                            onError = { err -> viewModel.emitMessage(err) }
                        )
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Clear any unconsumed suppression when returning to foreground
        suppressNextStopLock = false
    }

    override fun onStop() {
        super.onStop()
        if (suppressNextStopLock) {
            suppressNextStopLock = false
            return
        }
        if (!isChangingConfigurations) {
            viewModel.lockAppIfEnabled()
        }
    }
}
