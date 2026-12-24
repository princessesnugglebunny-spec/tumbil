package com.tumbil.core.model

import kotlinx.serialization.Serializable

/** One line of the persistent Copilot conversation. */
@Serializable
data class CopilotLine(
    val text: String,
    val fromUser: Boolean,
)
