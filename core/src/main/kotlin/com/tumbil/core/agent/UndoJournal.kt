package com.tumbil.core.agent

import com.tumbil.core.backup.BackupBundle

/**
 * A bounded stack of reversible workspace states.
 *
 * The app records the workspace before an agent action executes, so one tap
 * can put everything back. Kept in memory: it is a session safety net, not a
 * second history.
 */
class UndoJournal(private val limit: Int = DEFAULT_LIMIT) {

    /** One reversible action. */
    data class Entry(val label: String, val before: BackupBundle)

    private val entries = ArrayDeque<Entry>()

    init {
        require(limit > 0) { "Limit must be positive" }
    }

    /** Records the state before an action. */
    fun record(label: String, before: BackupBundle) {
        entries.addLast(Entry(label, before))
        while (entries.size > limit) entries.removeFirst()
    }

    /** True when something can be undone. */
    fun canUndo(): Boolean = entries.isNotEmpty()

    /** Returns and removes the newest entry. */
    fun undo(): Entry? = entries.removeLastOrNull()

    /** Labels, newest first. */
    fun labels(): List<String> = entries.reversed().map { it.label }

    /** Forgets everything. */
    fun clear() = entries.clear()

    companion object {
        /** Entries kept by default. */
        const val DEFAULT_LIMIT = 10
    }
}
