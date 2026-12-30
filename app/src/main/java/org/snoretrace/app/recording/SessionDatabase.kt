package org.snoretrace.app.recording

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.snoretrace.app.domain.EndReason
import org.snoretrace.app.domain.Session
import org.snoretrace.app.domain.SessionState
import org.snoretrace.app.domain.SessionStore

/** Only the recovery or capture worker may write. One atomic statement per checkpoint. */
class SessionDatabase(context: Context, name: String = "capture.db") :
    SQLiteOpenHelper(context, name, null, 1), SessionStore {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE sessions (
                sequence INTEGER PRIMARY KEY, id TEXT UNIQUE NOT NULL,
                start_epoch_ms INTEGER NOT NULL, last_epoch_ms INTEGER NOT NULL,
                zone TEXT NOT NULL, limit_minutes INTEGER NOT NULL,
                elapsed_ms INTEGER NOT NULL, frames INTEGER NOT NULL, state TEXT NOT NULL, reason TEXT
            )"""
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("Missing session migration")
    }

    override fun latest(): Session? = readableDatabase.rawQuery(
        """SELECT id, start_epoch_ms, zone, limit_minutes, elapsed_ms, frames, state, reason, last_epoch_ms
           FROM sessions ORDER BY sequence DESC LIMIT 1""", null
    ).use { row ->
        if (!row.moveToFirst()) return null
        Session(
            id = row.getString(0),
            startEpochMs = row.getLong(1),
            zone = row.getString(2),
            limitMinutes = row.getInt(3),
            elapsedMs = row.getLong(4),
            frames = row.getLong(5),
            state = SessionState.valueOf(row.getString(6)),
            reason = row.getString(7)?.let(EndReason::valueOf),
            lastEpochMs = row.getLong(8),
        )
    }

    override fun save(session: Session) {
        val values = ContentValues().apply {
            put("last_epoch_ms", session.lastEpochMs)
            put("elapsed_ms", session.elapsedMs)
            put("frames", session.frames)
            put("state", session.state.name)
            put("reason", session.reason?.name)
        }
        if (session.state == SessionState.Starting) {
            values.put("id", session.id)
            values.put("start_epoch_ms", session.startEpochMs)
            values.put("zone", session.zone)
            values.put("limit_minutes", session.limitMinutes)
            writableDatabase.insertOrThrow("sessions", null, values)
        } else {
            val changed = writableDatabase.update(
                "sessions", values, "id = ? AND state IN ('Starting', 'Recording')", arrayOf(session.id)
            )
            check(changed == 1)
        }
    }
}
