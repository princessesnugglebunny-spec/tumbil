package com.tumbil.app.crash

import android.content.Context
import java.io.File
import kotlinx.datetime.Clock

/**
 * Keeps the last crash on disk so it can be shared.
 *
 * Local only: nothing is uploaded. The previous handler still runs, so the
 * system's normal crash behaviour is unchanged.
 */
class CrashLog(private val context: Context) {

    private val file: File get() = File(context.filesDir, "last-crash.txt")

    /** Installs the handler once for the process. */
    fun install() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                file.writeText(
                    buildString {
                        appendLine(Clock.System.now().toString())
                        appendLine("${thread.name}: ${error.javaClass.simpleName}: ${error.message}")
                        error.stackTrace.take(40).forEach { appendLine("  at $it") }
                    },
                )
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** Returns the last crash text, or null. */
    fun last(): String? = if (file.exists()) file.readText() else null

    /** Deletes the stored crash. */
    fun clear() {
        file.delete()
    }
}
