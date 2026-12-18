package com.tumbil.core.agent

/**
 * Remembers action types the operator allowed for this session.
 *
 * After an "always allow" choice, the same action type runs without asking
 * again until the process ends.
 */
class SessionTrust {

    private val trusted = linkedSetOf<String>()

    /** True when [type] still needs a confirmation. */
    fun needsConfirmation(type: String): Boolean = type !in trusted

    /** Allows [type] for the rest of the session. */
    fun trust(type: String) {
        trusted += type
    }

    /** Snapshot of the trusted types. */
    fun trustedTypes(): Set<String> = trusted.toSet()
}
