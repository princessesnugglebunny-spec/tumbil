package com.tumbil.app

import android.app.Application
import com.tumbil.app.crash.CrashLog
import com.tumbil.app.notify.AutoBackupScheduler
import com.tumbil.app.notify.AutomationScheduler
import com.tumbil.app.notify.ReminderScheduler
import com.tumbil.app.notify.WeeklyDigestScheduler

/** Owns the single [AppContainer] for the process and schedules daily reminders. */
class TumbilApplication : Application() {

    /** Lazily built dependency container. */
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        CrashLog(this).install()
        ReminderScheduler.schedule(this)
        AutomationScheduler.schedule(this)
        WeeklyDigestScheduler.schedule(this)
        if (container.deviceSettings.autoBackupEnabled.value) {
            AutoBackupScheduler.schedule(this)
        }
    }
}
