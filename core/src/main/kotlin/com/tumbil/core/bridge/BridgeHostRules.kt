package com.tumbil.core.bridge

/** Resolves bridge host and MCP tool names from a bridge URL. */
object BridgeHostRules {

    /** Host inferred from the configured bridge URL. */
    fun hostForUrl(url: String): BridgeHost =
        if (url.contains(":38572")) BridgeHost.KATANA else BridgeHost.ORCA

    /** Tool prefix for [host]. */
    fun prefix(host: BridgeHost): String = when (host) {
        BridgeHost.KATANA -> "katana"
        BridgeHost.ORCA -> "orca"
    }

    /** Thread-list tool name for [host]. */
    fun threadsTool(host: BridgeHost): String = "${prefix(host)}.threads"

    /** Diagnostics tool name for [host]. */
    fun diagnosticsTool(host: BridgeHost): String = "${prefix(host)}.diagnostics"

    /** Ack tool name for [host], or null when the host has no ack tool. */
    fun ackTool(host: BridgeHost): String? = when (host) {
        BridgeHost.ORCA -> "orca.ack"
        BridgeHost.KATANA -> null
    }
}
