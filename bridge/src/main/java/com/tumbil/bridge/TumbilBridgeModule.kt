package com.tumbil.bridge

import android.app.Notification
import android.app.NotificationManager
import com.tumbil.core.bridge.BridgeHost
import com.tumbil.core.bridge.ChatMessageEvent
import com.tumbil.core.bridge.MarketplaceThreadRules
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam
import kotlinx.datetime.Clock

/**
 * Tumbil Bridge.
 *
 * Hooks the host's notification posting to collect Marketplace-looking buyer
 * messages in memory, and serves them to the Tumbil agent over loopback MCP.
 * It never sends anything and persists nothing.
 */
class TumbilBridgeModule : XposedModule() {

    @Volatile
    private var hostVersion: String = "unknown"

    @Volatile
    private var hooksInstalled = false

    /**
     * Starts serving as soon as the module is in the host's main process.
     *
     * `onPackageLoaded` is dispatched from a hook on `LoadedApk.createAppFactory`,
     * which NPatch's loader may install too late to see the host's own package.
     * `onModuleLoaded` always runs, so the bridge is up even then.
     */
    override fun onModuleLoaded(param: ModuleLoadedParam) {
        if (param.processName == ORCA) {
            McpService.start(BridgeHost.ORCA) { hostVersion }
        }
    }

    override fun onPackageLoaded(param: PackageLoadedParam) {
        serveHost(param.packageName)
    }

    override fun onPackageReady(param: PackageReadyParam) {
        serveHost(param.packageName)
    }

    /** Serves [packageName] if it is a host, and installs the hooks once. */
    private fun serveHost(packageName: String) {
        val host = when (packageName) {
            ORCA -> BridgeHost.ORCA
            KATANA -> BridgeHost.KATANA
            else -> return
        }
        // Serve first: a hook failure must not take the bridge down.
        McpService.start(host) { hostVersion }
        if (hooksInstalled) return
        hooksInstalled = true

        val notify = NotificationManager::class.java.getMethod(
            "notify",
            Int::class.javaPrimitiveType,
            Notification::class.java,
        )
        val notifyHook = runCatching {
            hook(notify).intercept { chain ->
                val notification = chain.args[1] as? Notification
                val title = notification?.extras
                    ?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                val text = notification?.extras
                    ?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
                val marketplace = MarketplaceThreadRules.isMarketplace(title, text)
                if (marketplace && title.isNotBlank()) {
                    NotificationBuffer.add(
                        ChatMessageEvent(
                            host = host,
                            threadId = threadId(title),
                            threadTitle = title,
                            sender = host.name.lowercase(),
                            body = text,
                            inbound = true,
                            marketplace = marketplace,
                            at = Clock.System.now(),
                        ),
                    )
                }
                chain.proceed()
            }
        }
        McpService.hooksInstalled = notifyHook.isSuccess
        notifyHook.onFailure {
            android.util.Log.w("TumbilBridge", "notification hook failed", it)
        }

        runCatching {
            val onCreate = android.app.Application::class.java.getMethod("onCreate")
            hook(onCreate).intercept { chain ->
                val app = chain.thisObject as? android.app.Application
                if (app != null) {
                    hostVersion = runCatching {
                        app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()
                    }.getOrDefault("unknown")
                }
                chain.proceed()
            }
        }.onFailure {
            android.util.Log.w("TumbilBridge", "version hook failed", it)
        }
    }

    /** Stable thread key from the title until real thread ids are hooked. */
    private fun threadId(title: String): String =
        title.trim().lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "unknown" }

    private companion object {
        const val ORCA = "com.facebook.orca"
        const val KATANA = "com.facebook.katana"
    }
}
