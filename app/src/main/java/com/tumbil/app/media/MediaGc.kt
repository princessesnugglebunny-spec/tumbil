package com.tumbil.app.media

import android.content.Context
import com.tumbil.core.backup.BackupBundle
import com.tumbil.core.rules.MediaGcRules
import java.io.File

/** Deletes stored photos and proofs the workspace no longer references. */
class MediaGc(private val context: Context) {

    /** Removes orphans and returns how many files were deleted. */
    fun clean(data: BackupBundle): Int {
        val directory = File(context.filesDir, "photos")
        val files = directory.listFiles()?.map { it.absolutePath }.orEmpty()
        val referenced = (
            data.photos.map { it.path } +
                data.deliveries.mapNotNull { it.proofPath }
            ).toSet()
        val orphans = MediaGcRules.orphans(files, referenced)
        orphans.forEach { File(it).delete() }
        return orphans.size
    }
}
