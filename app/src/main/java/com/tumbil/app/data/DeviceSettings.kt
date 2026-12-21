package com.tumbil.app.data

import android.content.Context
import com.tumbil.core.rules.AppLockRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.Instant

/** Device-local preferences that are not part of the workspace or its backup. */
class DeviceSettings(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("tumbil_device", Context.MODE_PRIVATE)

    private val appLock = MutableStateFlow(prefs.getBoolean(KEY_APP_LOCK, false))
    private val onboarding = MutableStateFlow(prefs.getBoolean(KEY_ONBOARDING_SEEN, false))
    private val relock = MutableStateFlow(0)
    private val seeded = MutableStateFlow(prefs.getBoolean(KEY_SEEDED, false))
    private val liveBackground = MutableStateFlow(prefs.getBoolean(KEY_LIVE_BACKGROUND, false))
    private var lastBackgroundAt: Instant? = null

    /** Whether a biometric or device-credential lock is required at launch. */
    val appLockEnabled: StateFlow<Boolean> = appLock

    /** Whether the first-run guided tour has been completed or skipped. */
    val onboardingSeen: StateFlow<Boolean> = onboarding

    /** Increments whenever the lock must re-engage. */
    val relockKey: StateFlow<Int> = relock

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

    private val dismissedSkills = MutableStateFlow(
        prefs.getStringSet(KEY_DISMISSED_SKILLS, emptySet()) ?: emptySet(),
    )

    /** Skill proposals the operator discarded. */
    val dismissedSkillNames: StateFlow<Set<String>> = dismissedSkills

    /** Stops showing a skill proposal. */
    fun dismissSkill(name: String) {
        val next = dismissedSkills.value + name
        prefs.edit().putStringSet(KEY_DISMISSED_SKILLS, next).apply()
        dismissedSkills.value = next
    }

    private val autoBackup = MutableStateFlow(prefs.getBoolean(KEY_AUTO_BACKUP, false))

    /** When the local Pro entitlement ends, or null. */
    fun proUntil(): Instant? = prefs.getString(KEY_PRO_UNTIL, null)?.let {
        runCatching { Instant.parse(it) }.getOrNull()
    }

    /** Stores the local Pro entitlement. */
    fun saveProUntil(at: Instant?) {
        prefs.edit().apply {
            if (at == null) remove(KEY_PRO_UNTIL) else putString(KEY_PRO_UNTIL, at.toString())
        }.apply()
    }

    private val aiConsent = MutableStateFlow(prefs.getBoolean(KEY_AI_CONSENT, false))

    /** Whether the operator agreed to send prompts to their AI provider. */
    val aiConsentGiven: StateFlow<Boolean> = aiConsent

    /** Records the AI consent answer. */
    fun saveAiConsent(given: Boolean) {
        prefs.edit().putBoolean(KEY_AI_CONSENT, given).apply()
        aiConsent.value = given
    }

    private val blockShots = MutableStateFlow(prefs.getBoolean(KEY_BLOCK_SHOTS, false))

    /** Whether screenshots and the recents thumbnail are blocked. */
    val blockScreenshots: StateFlow<Boolean> = blockShots

    /** Enables or disables screenshot blocking. */
    fun saveBlockScreenshots(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_SHOTS, enabled).apply()
        blockShots.value = enabled
    }

    /** Whether a daily automatic backup is on. */
    val autoBackupEnabled: StateFlow<Boolean> = autoBackup

    /** Enables or disables the daily backup. */
    fun saveAutoBackupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_BACKUP, enabled).apply()
        autoBackup.value = enabled
    }

    /** When the last automatic backup ran, or null. */
    fun lastBackupAt(): Instant? = prefs.getString(KEY_LAST_BACKUP, null)?.let {
        runCatching { Instant.parse(it) }.getOrNull()
    }

    /** Records an automatic backup. */
    fun saveLastBackup(at: Instant) {
        prefs.edit().putString(KEY_LAST_BACKUP, at.toString()).apply()
    }

    /** Whether the animated weather background is on. */
    val liveBackgroundEnabled: StateFlow<Boolean> = liveBackground

    /** Enables or disables the animated background. */
    fun saveLiveBackground(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LIVE_BACKGROUND, enabled).apply()
        liveBackground.value = enabled
    }

    /** Returns the cached weather payload, or null. */
    fun cachedWeather(): String? = prefs.getString(KEY_WEATHER, null)

    /** Returns when the weather was last fetched, or null. */
    fun weatherFetchedAt(): Instant? = prefs.getString(KEY_WEATHER_AT, null)?.let {
        runCatching { Instant.parse(it) }.getOrNull()
    }

    /** Stores the latest weather payload and its time. */
    fun saveWeather(raw: String, at: Instant) {
        prefs.edit().putString(KEY_WEATHER, raw).putString(KEY_WEATHER_AT, at.toString()).apply()
    }

    /** Whether the starter templates were installed. */
    fun isSeeded(): Boolean = seeded.value

    /** Marks the starter data as installed. */
    fun markSeeded() {
        prefs.edit().putBoolean(KEY_SEEDED, true).apply()
        seeded.value = true
    }

    /** Remembers when the app went to the background. */
    fun recordBackground(at: Instant) {
        lastBackgroundAt = at
    }

    /** Re-locks after a long enough absence and returns true when it did. */
    fun maybeRelock(now: Instant): Boolean {
        val last = lastBackgroundAt ?: return false
        lastBackgroundAt = null
        if (!appLock.value || !AppLockRules.shouldLock(last, now)) return false
        relock.value += 1
        return true
    }

    /** Records that the guided tour is done. */
    fun saveOnboardingSeen(seen: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_SEEN, seen).apply()
        onboarding.value = seen
    }

    private companion object {
        const val KEY_APP_LOCK = "app_lock"
        const val KEY_ONBOARDING_SEEN = "onboarding_seen"
        const val KEY_SEEDED = "seeded"
        const val KEY_LIVE_BACKGROUND = "live_background"
        const val KEY_AUTO_BACKUP = "auto_backup"
        const val KEY_PRO_UNTIL = "pro_until"
        const val KEY_BLOCK_SHOTS = "block_screenshots"
        const val KEY_AI_CONSENT = "ai_consent"
        const val KEY_DISMISSED_SKILLS = "dismissed_skills"
        const val KEY_LAST_BACKUP = "last_backup"
        const val KEY_WEATHER = "weather"
        const val KEY_WEATHER_AT = "weather_at"
    }
}
