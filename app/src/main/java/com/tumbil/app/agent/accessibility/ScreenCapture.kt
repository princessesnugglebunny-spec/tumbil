package com.tumbil.app.agent.accessibility

import com.tumbil.app.AppContainer
import com.tumbil.core.bridge.BridgeHost
import com.tumbil.core.bridge.ScreenMessageRules
import kotlinx.datetime.Instant

/**
 * Foreground capture of a Meta conversation through accessibility.
 *
 * Xposed covers background notifications and thread identity; this reads the
 * visible messages when the operator has a conversation open, and feeds them
 * through the same BridgeSyncService (Marketplace rules, dedupe, inbox).
 */
object ScreenCapture {

    /** True when Tumbil's accessibility service is enabled. */
    fun available(): Boolean = TumbilAccessibilityService.isRunning()

    /**
     * Captures the visible screen into the inbox for [threadTitle].
     *
     * Returns the sync summary, or null when accessibility is off.
     */
    fun capture(
        container: AppContainer,
        threadTitle: String,
        host: BridgeHost = BridgeHost.ORCA,
    ): String? {
        val service = TumbilAccessibilityService.current() ?: return null
        val hostPackage = when (host) {
            BridgeHost.ORCA -> "com.facebook.orca"
            BridgeHost.KATANA -> "com.facebook.katana"
        }
        val screen = ScreenReader(service).screenText(hostPackage)
        if (screen.isBlank()) return "Open the $hostPackage conversation first, then read the screen."
        val lines = ScreenMessageRules.capture(
            screenText = screen,
            threadTitle = threadTitle,
            host = host,
            now = Instant.fromEpochMilliseconds(System.currentTimeMillis()),
        )
        val report = container.bridgeSync.sync(
            lines,
            container.repositories.data.value.stock.map { it.name },
        )
        return report.summary()
    }
}
