package com.tumbil.core.rules

/** Chooses stored media that nothing references any more. */
object MediaGcRules {

    /**
     * Returns the files to delete: entries in [files] that no [referenced]
     * path points at.
     *
     * Both lists hold absolute paths.
     */
    fun orphans(files: List<String>, referenced: Set<String>): List<String> =
        files.filterNot { it in referenced }
}
