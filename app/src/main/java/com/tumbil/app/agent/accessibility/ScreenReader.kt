package com.tumbil.app.agent.accessibility

import android.view.accessibility.AccessibilityNodeInfo

/** Reads the visible screen through the accessibility tree. */
class ScreenReader(private val service: TumbilAccessibilityService) {

    /** Returns the visible text of the active window, one line per node. */
    fun screenText(): String {
        val out = StringBuilder()
        walk(service.rootInActiveWindow, out, 0)
        return out.toString()
    }

    /** Returns the visible text of [packageName]'s window, if it is exposed. */
    fun screenText(packageName: String): String {
        val root = service.windowFor(packageName) ?: return ""
        val out = StringBuilder()
        walk(root, out, 0)
        return out.toString()
    }

    /** Finds the first node whose text or description contains [match], preferring clickable ancestors. */
    fun findNode(match: String): AccessibilityNodeInfo? {
        if (match.isBlank()) return null
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        service.rootInActiveWindow?.let(queue::add)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val text = node.text?.toString().orEmpty()
            val description = node.contentDescription?.toString().orEmpty()
            if (text.contains(match, ignoreCase = true) || description.contains(match, ignoreCase = true)) {
                var candidate: AccessibilityNodeInfo? = node
                while (candidate != null && !candidate.isClickable) {
                    candidate = candidate.parent
                }
                return candidate ?: node
            }
            for (index in 0 until node.childCount) {
                node.getChild(index)?.let(queue::add)
            }
        }
        return null
    }

    /** Returns the node with input focus, or null. */
    fun focusedInput(): AccessibilityNodeInfo? =
        service.rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)

    /** Returns the first scrollable node, or null. */
    fun scrollable(): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        service.rootInActiveWindow?.let(queue::add)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isScrollable) return node
            for (index in 0 until node.childCount) {
                node.getChild(index)?.let(queue::add)
            }
        }
        return null
    }

    /** Returns the first editable node, or null. */
    fun findEditable(): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        service.rootInActiveWindow?.let(queue::add)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isEditable) return node
            for (index in 0 until node.childCount) {
                node.getChild(index)?.let(queue::add)
            }
        }
        return null
    }

    /** Depth-first text collection. */
    private fun walk(node: AccessibilityNodeInfo?, out: StringBuilder, depth: Int) {
        node ?: return
        if (depth > 30) return
        val line = listOfNotNull(
            node.text?.toString()?.takeIf { it.isNotBlank() },
            node.contentDescription?.toString()?.takeIf { it.isNotBlank() },
        ).distinct().joinToString(" ")
        if (line.isNotEmpty()) out.append(line).append('\n')
        for (index in 0 until node.childCount) {
            walk(node.getChild(index), out, depth + 1)
        }
    }
}
