package com.tumbil.app.ui

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.fragment.app.FragmentActivity
import com.tumbil.app.ui.theme.Space
import java.util.concurrent.Executor

/** Authenticators for the app lock: biometrics or the device PIN. */
val APP_LOCK_AUTHENTICATORS: Int =
    BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL

/** True when this device can satisfy the app lock. */
fun canUseAppLock(context: Context): Boolean =
    BiometricManager.from(context).canAuthenticate(APP_LOCK_AUTHENTICATORS) ==
        BiometricManager.BIOMETRIC_SUCCESS

/**
 * Holds the app behind a biometric/PIN prompt when [enabled].
 *
 * Off by default, so first run and the smoke tests go straight in.
 */
@Composable
fun AppLockGate(
    activity: FragmentActivity,
    enabled: Boolean,
    relockKey: Int = 0,
    content: @Composable () -> Unit,
) {
    var unlocked by rememberSaveable(enabled, relockKey) { mutableStateOf(!enabled) }
    var error by remember { mutableStateOf<String?>(null) }

    fun prompt() {
        val executor = Executor { runnable -> activity.runOnUiThread(runnable) }
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    unlocked = true
                    error = null
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    error = errString.toString()
                }

                override fun onAuthenticationFailed() {
                    error = "Not recognised \u2014 try again."
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Tumbil")
            .setSubtitle("Your workspace stays on this phone")
            .setAllowedAuthenticators(APP_LOCK_AUTHENTICATORS)
            .build()
        prompt.authenticate(info)
    }

    LaunchedEffect(enabled, relockKey) {
        if (enabled && !unlocked) prompt()
    }

    if (unlocked || !enabled) {
        content()
    } else {
        Column(
            modifier = Modifier.fillMaxSize().padding(Space.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("Tumbil", style = MaterialTheme.typography.displaySmall)
            Text(
                "Locked",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Space.xl))
            Button(onClick = { prompt() }) { Text("Unlock") }
            error?.let {
                Spacer(Modifier.height(Space.md))
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
