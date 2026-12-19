package com.tumbil.core.rules

/** Decides which automatic backups to keep. */
object BackupRetentionRules {

    /** Default number of backups kept. */
    const val KEEP: Int = 7

    /**
     * Returns the file names to delete, keeping the [keep] newest.
     *
     * Names must sort oldest-first (a timestamp in the name).
     */
    fun toDelete(names: List<String>, keep: Int = KEEP): List<String> {
        require(keep >= 1) { "Keep at least one backup" }
        if (names.size <= keep) return emptyList()
        return names.sorted().dropLast(keep)
    }
}
