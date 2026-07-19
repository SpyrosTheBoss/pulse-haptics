package com.pulse.haptics

import android.Manifest
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.pulse.haptics.ui.PulseNavHost
import com.pulse.haptics.ui.onboarding.OnboardingScreen
import com.pulse.haptics.ui.theme.PulseTheme

private const val ONBOARDING_PREFS_NAME = "pulse_onboarding"
private const val ONBOARDING_COMPLETED_KEY = "completed"

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { /* Library screen surfaces an empty state and a folder picker either way. */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestRuntimePermissionsIfNeeded()

        val onboardingPrefs = getSharedPreferences(ONBOARDING_PREFS_NAME, Context.MODE_PRIVATE)
        val onboardingAlreadyCompleted = onboardingPrefs.getBoolean(ONBOARDING_COMPLETED_KEY, false)

        setContent {
            var showOnboarding by remember { mutableStateOf(!onboardingAlreadyCompleted) }

            PulseTheme {
                if (showOnboarding) {
                    OnboardingScreen(
                        onGetStarted = {
                            onboardingPrefs.edit().putBoolean(ONBOARDING_COMPLETED_KEY, true).apply()
                            showOnboarding = false
                        },
                    )
                } else {
                    PulseNavHost()
                }
            }
        }
    }

    private fun requestRuntimePermissionsIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return

        val needed = listOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
            .filter { ContextCompat.checkSelfPermission(this, it) != android.content.pm.PackageManager.PERMISSION_GRANTED }

        if (needed.isNotEmpty()) permissionLauncher.launch(needed.toTypedArray())
    }
}
