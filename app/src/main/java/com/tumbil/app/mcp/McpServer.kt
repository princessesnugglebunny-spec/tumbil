package com.tumbil.app.mcp

import kotlinx.serialization.Serializable

/** One configured MCP server. */
@Serializable
data class McpServer(
    val id: String,
    val name: String,
    val url: String,
    val token: String = "",
    val enabled: Boolean = true,
)
