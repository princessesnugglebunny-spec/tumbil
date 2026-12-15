package com.tumbil.app.agent.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import com.tumbil.app.agent.AgentAction

/**
 * Executes one agent action through the accessibility service.
 *
 * This class never decides *what* to do; the plan comes from the agent and the
 * user confirms anything that changes data.
 */
class ActionExecutor(
    private val service: TumbilAccessibilityService,
    private val context: Context,
) {

    /** Outcome of one action. */
    data class Result(val ok: Boolean, val message: String)

    private val reader = ScreenReader(service)

    /** Runs [action] and reports what happened. */
    fun execute(action: AgentAction): Result = when (action.action) {
        "open_app" -> openApp(action.packageName)
        "tap" -> tapText(action.text.orEmpty())
        "long_press" -> longPress(action.text.orEmpty())
        "tap_coords" -> tapCoords(action.x ?: 0, action.y ?: 0)
        "type" -> typeText(action.value.orEmpty())
        "clear_type" -> typeText(action.value.orEmpty())
        "swipe" -> swipe(action.direction ?: "up")
        "scroll" -> scroll(action.direction ?: "down")
        "press_back" -> global(AccessibilityService.GLOBAL_ACTION_BACK, "Back")
        "press_home" -> global(AccessibilityService.GLOBAL_ACTION_HOME, "Home")
        "press_recents" -> global(AccessibilityService.GLOBAL_ACTION_RECENTS, "Recents")
        "wait_for" -> waitFor(action.text.orEmpty(), action.timeoutMs)
        "read_screen", "extract_text" -> Result(true, reader.screenText())
        else -> Result(false, "Unsupported action ${action.action}")
    }

    /** Launches an installed app by package. */
    private fun openApp(packageName: String?): Result {
        if (packageName.isNullOrBlank()) return Result(false, "No app package given")
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return Result(false, "App $packageName is not installed")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return Result(true, "Opened $packageName")
    }

    /** Clicks the node matching some text. */
    private fun tapText(text: String): Result {
        val node = reader.findNode(text) ?: return Result(false, "Could not find \"$text\" on screen")
        return if (node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            Result(true, "Tapped \"$text\"")
        } else {
            Result(false, "Could not tap \"$text\"")
        }
    }

    /** Long-presses the node matching some text. */
    private fun longPress(text: String): Result {
        val node = reader.findNode(text) ?: return Result(false, "Could not find \"$text\" on screen")
        return if (node.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)) {
            Result(true, "Long-pressed \"$text\"")
        } else {
            Result(false, "Could not long-press \"$text\"")
        }
    }

    /** Taps absolute screen coordinates. */
    private fun tapCoords(x: Int, y: Int): Result {
        val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 120))
            .build()
        return if (service.dispatchGesture(gesture, null, null)) {
            Result(true, "Tapped ($x, $y)")
        } else {
            Result(false, "Gesture was rejected")
        }
    }

    /** Types into the focused or first editable field. */
    private fun typeText(text: String): Result {
        val node = reader.focusedInput() ?: reader.findEditable()
            ?: return Result(false, "No text field on screen")
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return if (node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
            Result(true, "Typed into the field")
        } else {
            Result(false, "Could not type")
        }
    }

    /** Swipes across the screen in [direction]. */
    private fun swipe(direction: String): Result {
        val metrics = context.resources.displayMetrics
        val w = metrics.widthPixels.toFloat()
        val h = metrics.heightPixels.toFloat()
        val points = when (direction.lowercase()) {
            "down" -> listOf(w / 2, h * 0.3f, w / 2, h * 0.7f)
            "up" -> listOf(w / 2, h * 0.7f, w / 2, h * 0.3f)
            "left" -> listOf(w * 0.8f, h / 2, w * 0.2f, h / 2)
            else -> listOf(w * 0.2f, h / 2, w * 0.8f, h / 2)
        }
        val path = Path().apply {
            moveTo(points[0], points[1])
            lineTo(points[2], points[3])
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 300))
            .build()
        return if (service.dispatchGesture(gesture, null, null)) {
            Result(true, "Swiped $direction")
        } else {
            Result(false, "Gesture was rejected")
        }
    }

    /** Scrolls the first scrollable container. */
    private fun scroll(direction: String): Result {
        val node = reader.scrollable() ?: return Result(false, "Nothing to scroll")
        val action = if (direction.lowercase() == "up") {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        }
        return if (node.performAction(action)) {
            Result(true, "Scrolled $direction")
        } else {
            Result(false, "Scroll failed")
        }
    }

    /** Performs a global navigation action. */
    private fun global(action: Int, label: String): Result =
        if (service.performGlobalAction(action)) Result(true, label) else Result(false, "$label failed")

    /** Waits until [text] appears on screen or [timeoutMs] elapses. */
    private fun waitFor(text: String, timeoutMs: Int): Result {
        val deadline = System.currentTimeMillis() + timeoutMs.coerceIn(200, 30_000)
        while (System.currentTimeMillis() < deadline) {
            if (reader.screenText().contains(text, ignoreCase = true)) return Result(true, "Saw \"$text\"")
            Thread.sleep(250)
        }
        return Result(false, "Timed out waiting for \"$text\"")
    }
}
