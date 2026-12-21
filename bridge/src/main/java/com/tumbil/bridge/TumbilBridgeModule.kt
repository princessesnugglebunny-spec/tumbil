package com.tumbil.bridge

import android.app.Notification
import android.app.NotificationManager
import com.tumbil.core.bridge.BridgeHost
import com.tumbil.core.rules.ThreadPreview
import com.tumbil.core.rules.ChatFilterRules
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/**
 * Tumbil Bridge.
 *
 * Hooks the host's notification posting to collect Marketplace-looking buyer
 * messages in memory, and serves them to the Tumbil agent over loopback MCP.
 * It never sends anything and persists nothing.
 */
class TumbilBridgeModule : XposedModule() {

    override fun onPackageLoaded(param: PackageLoadedParam) {
        val host = when (param.packageName) {
            ORCA -> BridgeHost.ORCA
            KATANA -> BridgeHost.KATANA
            else -> return
        }
        val notify = NotificationManager::class.java.getMethod(
            "notify",
            Int::class.javaPrimitiveType,
            Notification::class.java,
        )
        hook(notify).intercept { chain ->
            val notification = chain.args[1] as? Notification
            val title = notification?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val text = notification?.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            if (ChatFilterRules.isMarketplaceThread(ThreadPreview(title, text))) {
                NotificationBuffer.add("$title: $text")
            }
            chain.proceed()
        }
        McpService.start(host)
    }

    private companion object {
        const val ORCA = "com.facebook.orca"
        const val KATANA = "com.facebook.katana"
    }
}
