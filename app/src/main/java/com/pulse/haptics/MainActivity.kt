package com.pulse.haptics

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulse.haptics.data.prefs.ThemeMode
import com.pulse.haptics.ui.PulseNavHost
import com.pulse.haptics.ui.onboarding.OnboardingScreen
import com.pulse.haptics.ui.theme.PulseTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { /* Library screen surfaces an empty state and a folder picker either way. */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val locator = (application as PulseApplication).locator
        val preferences = locator.preferences

        setContent {
            // null while the very first DataStore read is in flight -- briefly show an
            // empty themed surface rather than guessing and risking an onboarding flash
            // on repeat launches.
            var onboardingCompleted by remember { mutableStateOf<Boolean?>(null) }

            LaunchedEffect(Unit) {
                val alreadyCompleted = preferences.onboardingCompleted.first()
                onboardingCompleted = alreadyCompleted
                // Repeat launch: onboarding's permission explanation isn't in the way this
                // time, so ask immediately like before.
                if (alreadyCompleted) {
                    requestRuntimePermissionsIfNeeded()
                }
            }

            val themeMode by preferences.themeMode.collectAsStateWithLifecycle(ThemeMode.SYSTEM)

            PulseTheme(themeMode = themeMode) {
                when (onboardingCompleted) {
                    null -> Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {}

                    false -> OnboardingScreen(
                        onGetStarted = {
                            lifecycleScope.launch { preferences.setOnboardingCompleted(true) }
                            // First run: onboarding's final page explains why Pulse wants
                            // these permissions, so only now -- as the user hands off -- do
                            // we actually trigger the system dialog.
                            requestRuntimePermissionsIfNeeded()
                            onboardingCompleted = true
                        },
                        onPulse = {
                            // Same tick the player uses, not a decorative timer: a real
                            // vibration on the same beat the orb visually pulses on.
                            val profile = locator.deviceHapticProfile
                            if (profile.hasVibrator) {
                                val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
                                } else {
                                    VibrationEffect.createOneShot(20L, VibrationEffect.DEFAULT_AMPLITUDE)
                                }
                                profile.vibrator.vibrate(effect)
                            }
                        },
                    )

                    true -> PulseNavHost()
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
