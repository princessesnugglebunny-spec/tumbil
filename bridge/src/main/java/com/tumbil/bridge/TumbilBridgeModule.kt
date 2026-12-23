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
import kotlinx.datetime.Instant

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

    @Volatile
    private var processName: String = ""

    /**
     * Starts serving as soon as the module is in the host's main process.
     *
     * `onPackageLoaded` is dispatched from a hook on `LoadedApk.createAppFactory`,
     * which NPatch's loader may install too late to see the host's own package.
     * `onModuleLoaded` always runs, so the bridge is up even then.
     */
    override fun onModuleLoaded(param: ModuleLoadedParam) {
        processName = param.processName
        val host = when (param.processName) {
            ORCA -> BridgeHost.ORCA
            KATANA -> BridgeHost.KATANA
            else -> return
        }
        McpService.start(host) { hostVersion }
    }

    override fun onPackageLoaded(param: PackageLoadedParam) {
        serveHost(param.packageName, param.defaultClassLoader)
    }

    override fun onPackageReady(param: PackageReadyParam) {
        serveHost(param.packageName, param.classLoader)
    }

    /** Serves [packageName] if it is a host, and installs the hooks once. */
    private fun serveHost(packageName: String, classLoader: ClassLoader) {
        val host = when (packageName) {
            ORCA -> BridgeHost.ORCA
            KATANA -> BridgeHost.KATANA
            else -> return
        }
        // One process owns the port: the host's main process.
        if (processName.isNotEmpty() && processName != packageName) return
        // Serve first: a hook failure must not take the bridge down.
        McpService.start(host) { hostVersion }
        if (hooksInstalled) return
        hooksInstalled = true

        // Messenger posts through the tagged overloads, not just notify(id, n).
        val manager = NotificationManager::class.java
        val notifyTargets = listOf(
            manager.getMethod("notify", Int::class.javaPrimitiveType, Notification::class.java),
            manager.getMethod(
                "notify",
                String::class.java,
                Int::class.javaPrimitiveType,
                Notification::class.java,
            ),
            manager.getMethod(
                "notifyAsPackage",
                String::class.java,
                String::class.java,
                Int::class.javaPrimitiveType,
                Notification::class.java,
            ),
        )
        val notifyHook = runCatching {
            notifyTargets.forEach { method ->
                val tagIndex = when (method.parameterCount) {
                    3 -> 0 // notify(tag, id, notification)
                    4 -> 1 // notifyAsPackage(packageName, tag, id, notification)
                    else -> -1 // notify(id, notification)
                }
                hook(method).intercept { chain ->
                    val args = chain.args
                    val notification = args.lastOrNull() as? Notification
                    val tag = (args.getOrNull(tagIndex) as? String)?.takeIf { it.isNotBlank() }
                    if (notification != null) {
                        record(host, tag, notification)
                    }
                    chain.proceed()
                }
            }
        }
        McpService.hooksInstalled = notifyHook.isSuccess
        notifyHook.onFailure {
            android.util.Log.w("TumbilBridge", "notification hook failed", it)
        }

        installThreadHook(classLoader)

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

    /**
     * Keeps Marketplace-looking notifications, tagged by their thread key.
     *
     * The notification extras carry every shown message (sender, text, time),
     * so message-level events need no Messenger internals.
     */
    private fun record(host: BridgeHost, tag: String?, notification: Notification) {
        NotificationBuffer.noteSeen()
        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val threadTitle = extras?.getCharSequence(CONVERSATION_TITLE)?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: title.takeIf { it.isNotBlank() }
            ?: return
        val threadKey = tag
            ?: notification.shortcutId?.takeIf { it.isNotBlank() }
            ?: threadId(threadTitle)
        val messages = shownMessages(notification)
            .ifEmpty { listOf(Triple(host.name.lowercase(), text, System.currentTimeMillis())) }
        val haystack = (listOf(threadTitle) + messages.map { it.second }).joinToString(" ")
        if (!MarketplaceThreadRules.isMarketplace(threadTitle, haystack)) return
        messages.forEach { (sender, body, at) ->
            NotificationBuffer.add(
                ChatMessageEvent(
                    host = host,
                    threadId = threadKey,
                    threadTitle = threadTitle,
                    sender = sender.ifBlank { host.name.lowercase() },
                    body = body,
                    inbound = true,
                    marketplace = true,
                    at = Instant.fromEpochMilliseconds(at),
                ),
            )
        }
    }

    /** The messages a notification shows, from the standard extras bundles. */
    private fun shownMessages(notification: Notification): List<Triple<String, String, Long>> {
        val raw = notification.extras?.getParcelableArray(Notification.EXTRA_MESSAGES)
            ?: return emptyList()
        return raw.mapNotNull { it as? android.os.Bundle }.mapNotNull { bundle ->
            val body = bundle.getCharSequence("text")?.toString()?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val sender = (bundle.getParcelable("sender_person") as? android.app.Person)
                ?.name?.toString()
                ?: bundle.getCharSequence("sender")?.toString().orEmpty()
            Triple(sender, body, bundle.getLong("time"))
        }
    }

    /**
     * Records the thread key of every opened conversation.
     *
     * MsysThreadViewActivity is a stable entry point and its intent carries
     * the ThreadKey, which names the thread for URLs and message hooks.
     */
    private fun installThreadHook(classLoader: ClassLoader) {
        // The activities inherit onCreate, so hook the framework method once
        // and keep only the Messenger thread activities.
        val targets = listOf(THREAD_ACTIVITY, ORCA_THREAD_ACTIVITY)
            .mapNotNull { name -> runCatching { Class.forName(name, false, classLoader) }.getOrNull() }
        if (targets.isEmpty()) {
            McpService.threadHook = "failed"
            return
        }
        runCatching {
            val onCreate = android.app.Activity::class.java
                .getDeclaredMethod("onCreate", android.os.Bundle::class.java)
            hook(onCreate).intercept { chain ->
                chain.proceed()
                val activity = chain.thisObject as? android.app.Activity
                if (activity != null && targets.any { it.isInstance(activity) }) {
                    recordThread(activity.intent)
                }
            }
            val onNewIntent = android.app.Activity::class.java
                .getDeclaredMethod("onNewIntent", android.content.Intent::class.java)
            hook(onNewIntent).intercept { chain ->
                chain.proceed()
                val activity = chain.thisObject as? android.app.Activity
                if (activity != null && targets.any { it.isInstance(activity) }) {
                    recordThread(chain.args.getOrNull(0) as? android.content.Intent)
                }
            }
            // Modern Messenger is one activity with fragments, so the thread
            // key is captured where it is created: its constructor.
            val threadKey = Class.forName(THREAD_KEY, false, classLoader)
            val constructor = threadKey.declaredConstructors.firstOrNull { it.parameterCount == 7 }
                ?: error("ThreadKey constructor not found")
            hook(constructor).intercept { chain ->
                chain.proceed()
                val key = chain.thisObject
                if (key != null) {
                    val text = key.toString()
                    if (text.isNotBlank()) McpService.lastThread = text
                }
            }
            // Probe the legacy message model by field type and length only.
            val messageClass = Class.forName(MESSAGE_MODEL, false, classLoader)
            messageClass.declaredConstructors.forEach { constructor ->
                runCatching {
                    hook(constructor).intercept { chain ->
                        chain.proceed()
                        probeMessage(chain.thisObject)
                    }
                }
            }
            McpService.threadHook = "ok"
        }.onFailure {
            McpService.threadHook = "failed"
            android.util.Log.w("TumbilBridge", "thread hook failed", it)
        }
    }

    /**
     * Records field names with value lengths from a Message.
     *
     * Lengths only: enough to map obfuscated fields against a message on
     * screen without copying anyone's text off the device.
     */
    private fun probeMessage(message: Any?) {
        if (message == null) return
        val parts = mutableListOf<String>()
        message.javaClass.fields.forEach { field ->
            runCatching {
                val value = field.get(message) ?: return@runCatching
                when {
                    field.type.name.endsWith("ThreadKey") ->
                        parts += "${field.name}=$value"
                    field.type.name.endsWith("SecretString") -> {
                        val text = field.type.getField("A00").get(value) as? String
                        parts += "${field.name}:${text?.length ?: -1}"
                    }
                    field.type.name.endsWith("ParticipantInfo") ->
                        parts += "${field.name}:${value.toString().length}"
                }
            }
        }
        if (parts.isNotEmpty()) McpService.lastMessage = parts.joinToString(" ")
    }

    /** Records the ThreadKey of an activity intent, if it carries one. */
    private fun recordThread(intent: android.content.Intent?) {
        if (intent == null) return
        @Suppress("DEPRECATION")
        val key = intent.getParcelableExtra<android.os.Parcelable>("thread_key")
            ?: intent.getStringExtra("thread_key_string")
        if (key != null) McpService.lastThread = key.toString()
    }

    /** Stable thread key from the title when the host posts no tag. */
    private fun threadId(title: String): String =
        title.trim().lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "unknown" }

    private companion object {
        const val CONVERSATION_TITLE = "android.conversationTitle"
        const val ORCA = "com.facebook.orca"
        const val THREAD_ACTIVITY = "com.facebook.messaging.msys.thread.fragment.MsysThreadViewActivity"
        const val THREAD_KEY = "com.facebook.messaging.model.threadkey.ThreadKey"
        const val MESSAGE_MODEL = "com.facebook.messaging.model.messages.Message"
        const val ORCA_THREAD_ACTIVITY = "com.facebook.orca.threadview.ThreadViewActivity"
        const val KATANA = "com.facebook.katana"
    }
}
