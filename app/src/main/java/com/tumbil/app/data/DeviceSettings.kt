package com.tumbil.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Device-local preferences that are not part of the workspace or its backup. */
class DeviceSettings(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("tumbil_device", Context.MODE_PRIVATE)

    private val appLock = MutableStateFlow(prefs.getBoolean(KEY_APP_LOCK, false))
    private val onboarding = MutableStateFlow(prefs.getBoolean(KEY_ONBOARDING_SEEN, false))

    /** Whether a biometric or device-credential lock is required at launch. */
    val appLockEnabled: StateFlow<Boolean> = appLock

    /** Whether the first-run guided tour has been completed or skipped. */
    val onboardingSeen: StateFlow<Boolean> = onboarding

    /** Enables or disables the lock. */
    fun saveAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_APP_LOCK, enabled).apply()
        appLock.value = enabled
    }

    /** Re-reads the stored values, e.g. after the activity is recreated. */
    fun refresh() {
        appLock.value = prefs.getBoolean(KEY_APP_LOCK, false)
        onboarding.value = prefs.getBoolean(KEY_ONBOARDING_SEEN, false)
    }

    /** Records that the guided tour is done. */
    fun saveOnboardingSeen(seen: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_SEEN, seen).apply()
        onboarding.value = seen
    }

    private companion object {
        const val KEY_APP_LOCK = "app_lock"
        const val KEY_ONBOARDING_SEEN = "onboarding_seen"
    }
}
