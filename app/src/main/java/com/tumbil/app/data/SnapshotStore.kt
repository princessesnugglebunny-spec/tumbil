package com.tumbil.app.data

import android.content.Context
import android.util.Log
import com.tumbil.core.backup.BackupBundle
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import kotlinx.serialization.SerializationException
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
    private val writeLock = Any()
    private var lastWritten: String? = null

    /** Milliseconds the last real write took. */
    @Volatile
    var lastWriteMillis: Long = 0L
        private set

    /** Characters of the last written snapshot. */
    @Volatile
    var lastSizeChars: Int = 0
        private set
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
        lastWritten = text
        lastSizeChars = text.length
        return try {
            json.decodeFromString(BackupBundle.serializer(), text)
        } catch (error: SerializationException) {
            Log.e("Tumbil", "Unreadable workspace snapshot", error)
            File(filesDir, "corrupt-snapshot-${System.currentTimeMillis()}.json")
                .writeText(text)
            null
        }
    }

    /** Queues [bundle] for writing; older queued states are superseded. */
    fun persist(bundle: BackupBundle) {
        pending.set(bundle)
        executor.execute {
            synchronized(writeLock) {
                val latest = pending.getAndSet(null) ?: return@synchronized
                writeLocked(latest)
            }
        }
    }

    /**
     * Writes [bundle] synchronously, e.g. when the app goes to the background.
     *
     * Takes the same lock as queued writes, so a pending write can never land
     * after this one.
     */
    fun flush(bundle: BackupBundle) {
        pending.set(null)
        synchronized(writeLock) { writeLocked(bundle) }
    }

    /** Serialises and stores one bundle; callers hold [writeLock]. */
    private fun writeLocked(bundle: BackupBundle) {
        val text = json.encodeToString(BackupBundle.serializer(), bundle)
        if (text == lastWritten) return
        val started = android.os.SystemClock.elapsedRealtime()
        database.writeSnapshot(text, Clock.System.now().toString())
        lastWriteMillis = android.os.SystemClock.elapsedRealtime() - started
        lastSizeChars = text.length
        lastWritten = text
    }
}
