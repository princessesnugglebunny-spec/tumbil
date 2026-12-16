package com.tumbil.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import com.tumbil.app.ui.AppLockGate
import com.tumbil.app.ui.onboarding.OnboardingScreen
import com.tumbil.app.ui.TumbilApp
import com.tumbil.app.ui.theme.TumbilTheme

/** The single activity hosting the Compose application. */
class MainActivity : FragmentActivity() {

    private val container: AppContainer
        get() = (application as TumbilApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        container.deviceSettings.refresh()
        setContent {
            val lockEnabled by container.deviceSettings.appLockEnabled.collectAsState()
            val relockKey by container.deviceSettings.relockKey.collectAsState()
            val onboardingSeen by container.deviceSettings.onboardingSeen.collectAsState()
            TumbilTheme {
                AppLockGate(
                    activity = this@MainActivity,
                    enabled = lockEnabled,
                    relockKey = relockKey,
                ) {
                    if (onboardingSeen) {
                        TumbilApp(container)
                    } else {
                        OnboardingScreen(container)
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        container.deviceSettings.maybeRelock(container.clock.now())
    }

    override fun onStop() {
        container.deviceSettings.recordBackground(container.clock.now())
        container.flush()
        super.onStop()
    }
}
