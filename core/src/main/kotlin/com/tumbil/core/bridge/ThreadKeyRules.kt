package com.tumbil.core.bridge

/**
 * Turns a Messenger ThreadKey string into linkable thread details.
 *
 * The bridge reports `ThreadKey.toString()`, which is `<TYPE>:<numeric id>`
 * (for example `ONE_TO_ONE:12345678`); the numeric id is what the Messenger
 * web thread URL needs.
 */
object ThreadKeyRules {

    /** The numeric thread id in [key], or null when there is none.
     *
     * Two-part keys are `<TYPE>:<id>`; three-part keys seen on Messenger are
     * `<TYPE>:<user id>:<thread id>`, where the last numeric segment is the
     * thread id the web URL needs.
     */
    fun threadId(key: String): String? =
        key.split(':')
            .map { it.trim() }
            .lastOrNull { it.isNotEmpty() && it.all { character -> character.isDigit() } }

    /** The Messenger thread URL for [key], or null when it carries no id. */
    fun threadUrl(key: String): String? = threadId(key)?.let { "https://www.messenger.com/t/$it" }
}
