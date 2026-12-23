package com.tumbil.core.rules

/** Kinds of record a deep link can open. */
enum class DeepLinkKind {
    DEAL,
    JOB,
    STOCK,
    INVOICE,

    /** A screen rather than a record, e.g. `tumbil://route/sniper`. */
    ROUTE;

    companion object {
        /** Case-insensitive kind lookup. */
        fun from(value: String): DeepLinkKind? = entries.firstOrNull { it.name.equals(value, true) }
    }
}

/** A parsed deep link. */
data class DeepLink(val kind: DeepLinkKind, val id: String)

/** Parses `tumbil://` links so notifications and shares can open a record. */
object DeepLinkRules {

    /** App scheme. */
    const val SCHEME: String = "tumbil"

    /**
     * Parses `tumbil://deal/<id>` (a trailing slash or query is allowed).
     *
     * Returns null for another scheme, an unknown kind or a missing id.
     */
    fun parse(uri: String): DeepLink? {
        val trimmed = uri.trim()
        val prefix = "$SCHEME://"
        if (!trimmed.startsWith(prefix, ignoreCase = true)) return null
        val rest = trimmed.substring(prefix.length)
        val path = rest.substringBefore('?').substringBefore('#').trim('/')
        val parts = path.split('/').filter { it.isNotEmpty() }
        if (parts.size < 2) return null
        val kind = DeepLinkKind.from(parts[0]) ?: return null
        return DeepLink(kind, parts[1])
    }

    /** Builds the link for a record. */
    fun link(kind: DeepLinkKind, id: String): String = "$SCHEME://${kind.name.lowercase()}/$id"
}
