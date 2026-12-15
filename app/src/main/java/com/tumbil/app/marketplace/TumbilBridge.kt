package com.tumbil.app.marketplace

import android.webkit.JavascriptInterface

/**
 * The tiny bridge the injected page panel can call.
 *
 * It only forwards action names. The app decides what to run and confirms
 * anything that changes data before it runs, so page JavaScript cannot trigger
 * a write on its own.
 */
class TumbilBridge(private val onAction: (String) -> Unit) {

    /** Called from the page as `TumbilBridge.action("import")`. */
    @JavascriptInterface
    fun action(name: String) {
        onAction(name)
    }
}
