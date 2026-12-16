package com.tumbil.core.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/** A reusable Copilot prompt. */
@Serializable
data class PromptSnippet(
    val id: String,
    val title: String,
    val body: String,
    val createdAt: Instant,
)
