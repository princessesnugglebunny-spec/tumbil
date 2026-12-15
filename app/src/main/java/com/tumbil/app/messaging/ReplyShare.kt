package com.tumbil.app.messaging

import android.content.Context
import android.content.Intent

/** Hands a composed reply to a real messaging app; Tumbil never sends it itself. */
object ReplyShare {

    /** Where a reply can be handed off. */
    enum class Target(val label: String, val packageName: String?) {
        MESSENGER("Messenger", "com.facebook.orca"),
        WHATSAPP("WhatsApp", "com.whatsapp"),
        ANY("Another app", null),
    }

    /**
     * Opens the share flow for [text].
     *
     * Tries the target app directly and falls back to the system chooser when
     * it is not installed.
     */
    fun send(context: Context, text: String, target: Target = Target.ANY) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        if (target.packageName != null) {
            val direct = Intent(intent).setPackage(target.packageName)
            if (runCatching { context.startActivity(direct) }.isSuccess) return
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Send reply with")) }
    }
}
