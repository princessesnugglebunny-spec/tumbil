package com.tumbil.app.data

import android.content.Context
import com.tumbil.core.backup.BackupBundle
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import kotlinx.datetime.Clock
import kotlinx.serialization.json.Json

/**
 * Loads and persists the workspace snapshot.
 *
 * Writes are coalesced on a single background thread: a burst of mutations
 * leaves at most one pending bundle, so only the latest state is written.
 */
class SnapshotStore(context: Context) {

    private val database = TumbilDatabase(context.applicationContext)
    private val filesDir = context.applicationContext.filesDir
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "tumbil-snapshot")
    }
    private val pending = AtomicReference<BackupBundle?>(null)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    /**
     * Reads the stored workspace.
     *
     * Returns null when nothing was saved yet. A corrupt payload is copied to
     * `corrupt-snapshot-<millis>.json` before returning null so nothing is lost.
     */
    fun load(): BackupBundle? {
        val text = database.readSnapshot() ?: return null
        return try {
            json.decodeFromString(BackupBundle.serializer(), text)
        } catch (error: Exception) {
            File(filesDir, "corrupt-snapshot-${System.currentTimeMillis()}.json")
                .writeText(text)
            null
        }
    }

    /** Queues [bundle] for writing; older queued states are superseded. */
    fun persist(bundle: BackupBundle) {
        pending.set(bundle)
        executor.execute {
            val latest = pending.getAndSet(null) ?: return@execute
            write(latest)
        }
    }

    /** Writes [bundle] synchronously, e.g. when the app goes to the background. */
    fun flush(bundle: BackupBundle) {
        pending.set(null)
        write(bundle)
    }

    /** Serialises and stores one bundle. */
    private fun write(bundle: BackupBundle) {
        val text = json.encodeToString(BackupBundle.serializer(), bundle)
        database.writeSnapshot(text, Clock.System.now().toString())
    }
}
