package com.tumbil.core.model

import kotlinx.serialization.Serializable

/** Kinds of transcript rows shown in Copilot. */
object CopilotLineKind {
    const val TEXT = "text"
    const val TOOL = "tool"
    const val STATUS = "status"
}

/** One line of the persistent Copilot conversation. */
@Serializable
data class CopilotLine(
    val text: String,
    val fromUser: Boolean,
    val kind: String = CopilotLineKind.TEXT,
    val detail: String = "",
)
