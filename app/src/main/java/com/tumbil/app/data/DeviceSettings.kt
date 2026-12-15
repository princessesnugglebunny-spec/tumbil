package com.tumbil.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Device-local preferences that are not part of the workspace or its backup. */
class DeviceSettings(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("tumbil_device", Context.MODE_PRIVATE)

    private val appLock = MutableStateFlow(prefs.getBoolean(KEY_APP_LOCK, false))

    /** Whether a biometric or device-credential lock is required at launch. */
    val appLockEnabled: StateFlow<Boolean> = appLock

    /** Enables or disables the lock. */
    fun saveAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_APP_LOCK, enabled).apply()
        appLock.value = enabled
    }

    private companion object {
        const val KEY_APP_LOCK = "app_lock"
    }
}
