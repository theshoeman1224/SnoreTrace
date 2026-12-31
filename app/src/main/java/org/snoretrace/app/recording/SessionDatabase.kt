package org.snoretrace.app.recording

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.database.sqlite.transaction
import org.snoretrace.app.domain.AnalysisResult
import org.snoretrace.app.domain.CONTEXT
import org.snoretrace.app.domain.DETECTOR_VERSION
import org.snoretrace.app.domain.Detection
import org.snoretrace.app.domain.EndReason
import org.snoretrace.app.domain.Session
import org.snoretrace.app.domain.SessionState
import org.snoretrace.app.domain.SessionStore
import java.io.File
import java.nio.file.Files

data class DetectionReport(
    val episodes: Int, val clips: Int, val bytes: Long, val droppedFrames: Long,
    val maxLatencyMs: Long, val incomplete: Boolean,
)

class SessionDatabase(
    context: Context, name: String = "capture.db",
    private val directory: File = File(context.noBackupFilesDir, "clips"),
) : SQLiteOpenHelper(context, name, null, 2), SessionStore {
    private val clips = Clips(directory)

    override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE sessions (
                sequence INTEGER PRIMARY KEY, id TEXT UNIQUE NOT NULL,
                start_epoch_ms INTEGER NOT NULL, last_epoch_ms INTEGER NOT NULL,
                zone TEXT NOT NULL, limit_minutes INTEGER NOT NULL,
                elapsed_ms INTEGER NOT NULL, frames INTEGER NOT NULL, state TEXT NOT NULL, reason TEXT
            )"""
        )
        addDetection(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        check(oldVersion == 1 && newVersion == 2)
        addDetection(db)
    }

    private fun addDetection(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE sessions ADD COLUMN detector TEXT")
        db.execSQL("ALTER TABLE sessions ADD COLUMN dropped_frames INTEGER")
        db.execSQL("ALTER TABLE sessions ADD COLUMN max_latency_ms INTEGER")
        db.execSQL("""CREATE TABLE detections (
            session_id TEXT NOT NULL REFERENCES sessions(id) ON DELETE CASCADE,
            start_frame INTEGER NOT NULL, end_frame INTEGER NOT NULL, episode_frame INTEGER NOT NULL,
            intensity TEXT NOT NULL, clip_name TEXT UNIQUE, clip_start INTEGER, clip_frames INTEGER,
            clip_bytes INTEGER, PRIMARY KEY(session_id, start_frame),
            CHECK (episode_frame <= start_frame AND start_frame < end_frame)
        )""")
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
            values.put("detector", DETECTOR_VERSION)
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

    fun saveDetection(progress: Session, event: Detection, samples: ShortArray?) {
        val file = samples?.let(clips::write)
        val values = ContentValues().apply {
            put("session_id", progress.id)
            put("start_frame", event.start)
            put("end_frame", event.end)
            put("episode_frame", event.episodeStart)
            put("intensity", event.intensity.name)
            if (file != null) {
                put("clip_name", file.name)
                put("clip_start", event.start - CONTEXT)
                put("clip_frames", samples.size)
                put("clip_bytes", file.length())
            }
        }
        try {
            writableDatabase.transaction {
                // An accepted event must survive process loss with its corresponding progress.
                // Never rewind a later checkpoint or modify the final outcome.
                execSQL("""UPDATE sessions SET elapsed_ms=?,frames=?,last_epoch_ms=?
                    WHERE id=? AND state='Recording' AND frames < ?""",
                    arrayOf(progress.elapsedMs, progress.frames, progress.lastEpochMs, progress.id, progress.frames))
                insertOrThrow("detections", null, values)
            }
        } catch (failure: Exception) {
            file?.delete()
            throw failure
        }
    }

    fun finishAnalysis(id: String, result: AnalysisResult) {
        if (result.failed) return
        val values = ContentValues().apply {
            put("dropped_frames", result.droppedFrames)
            put("max_latency_ms", result.maxLatencyMs)
        }
        check(writableDatabase.update("sessions", values, "id=?", arrayOf(id)) == 1)
    }

    fun report(id: String): DetectionReport? = readableDatabase.rawQuery(
        """SELECT count(DISTINCT episode_frame), count(clip_name), coalesce(sum(clip_bytes),0),
            dropped_frames, max_latency_ms FROM sessions LEFT JOIN detections ON session_id=id
            WHERE id=? AND detector IS NOT NULL GROUP BY id""", arrayOf(id)
    ).use {
        if (!it.moveToFirst()) null else DetectionReport(
            it.getInt(0), it.getInt(1), it.getLong(2), it.getLong(3), it.getLong(4), it.isNull(3)
        )
    }

    /** Only during recovery, before any producer can create a file. */
    fun reconcileClips() {
        val db = writableDatabase
        if (directory.isDirectory) {
            Files.newDirectoryStream(directory.toPath(), "*.m4a").use { files ->
                for (file in files) {
                    val known = db.rawQuery("SELECT 1 FROM detections WHERE clip_name=?",
                        arrayOf(file.fileName.toString())).use { it.moveToFirst() }
                    if (!known) Files.deleteIfExists(file)
                }
            }
        }
        // Keep the cursor's result set stable as missing references are cleared.
        db.rawQuery("SELECT clip_name,clip_bytes FROM detections ORDER BY rowid", null).use {
            while (it.moveToNext()) {
                if (it.isNull(0)) continue
                val name = it.getString(0)
                val file = File(directory, name)
                if (file.length() != it.getLong(1)) {
                    if (file.parentFile == directory && file.isFile) Files.delete(file.toPath())
                    db.execSQL("""UPDATE detections SET clip_name=NULL,clip_start=NULL,
                        clip_frames=NULL,clip_bytes=NULL WHERE clip_name=?""", arrayOf(name))
                }
            }
        }
    }
}
