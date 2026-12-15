package com.tumbil.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Local SQLite database.
 *
 * Tumbil stores one durable JSON snapshot of the whole workspace instead of a
 * table per aggregate: the dataset is phone-sized, every read is served from
 * memory, and backup/restore is the same payload. Schema:
 * `snapshot(id=1, json, saved_at)`.
 */
class TumbilDatabase(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE snapshot (
                id INTEGER PRIMARY KEY CHECK (id = 1),
                json TEXT NOT NULL,
                saved_at TEXT NOT NULL
            )
            """.trimIndent(),
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // The snapshot table schema is stable; payload changes are handled by
        // BackupBundle's version field and lenient JSON decoding.
    }

    /** Reads the stored snapshot JSON, or null when none exists. */
    fun readSnapshot(): String? {
        readableDatabase.query(
            "snapshot",
            arrayOf("json"),
            "id = 1",
            null,
            null,
            null,
            null,
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            return cursor.getString(0)
        }
    }

    /** Replaces the stored snapshot JSON. */
    fun writeSnapshot(json: String, savedAt: String) {
        val values = ContentValues().apply {
            put("id", 1)
            put("json", json)
            put("saved_at", savedAt)
        }
        writableDatabase.insertWithOnConflict(
            "snapshot",
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    companion object {
        private const val DATABASE_NAME = "tumbil.db"
        private const val VERSION = 1
    }
}
