package org.snoretrace.app.recording

import android.content.ContentValues
import android.content.Context
import org.json.JSONArray
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import org.snoretrace.app.domain.Episode
import org.snoretrace.app.domain.builtIns
import org.snoretrace.app.domain.sample
import org.snoretrace.app.domain.Entry
import org.snoretrace.app.domain.Factor
import org.snoretrace.app.domain.Night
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
    internal val directory: File = File(context.noBackupFilesDir, "clips"),
) : AutoCloseable, SessionStore {
    private val clips = Clips(directory)
    internal val room = Room.databaseBuilder(context, JournalDb::class.java, name)
        .addMigrations(legacyMigration(1), legacyMigration(2), lifestyleMigration).build()
    internal val dao get() = room.journal()
    val readableDatabase get() = room.openHelper.writableDatabase
    private val writableDatabase get() = readableDatabase
    override fun close() = room.close()

    fun review(id: String): Night = room.runInTransaction<Night> {
        val row = checkNotNull(dao.attempt(id))
        val episodes = dao.hits(id).groupBy { it.episode_frame }.values.map { hits ->
            val first = hits.first()
            Episode(hits.map { Detection(it.start_frame, it.end_frame, it.episode_frame, it.intensity) },
                first.excluded, first.expired, first.clip_name)
        }
        Night(row.session(), row.detector, row.dropped_frames, row.max_latency_ms, episodes, row.notes,
            decodeFactors(JSONArray(row.factors)))
    }

    fun history() = dao.ids().map { review(it).sample() }

    fun defaults() = dao.preference("defaults")?.let { decodeFactors(JSONArray(it)) } ?: builtIns

    fun setDefaults(factors: List<Factor>) {
        require(Entry(factors).valid())
        dao.put(Preference("defaults", encodeFactors(factors).toString()))
    }

    fun edit(id: String, entry: Entry) {
        require(entry.valid())
        check(dao.edit(id, encodeFactors(entry.factors).toString(), entry.notes) == 1)
    }

    fun correct(id: String, start: Long, exclude: Boolean) {
        check(dao.correct(id, start, exclude) > 0)
    }

    fun annotate(id: String, notes: String) {
        require(notes.length <= 4000)
        check(dao.annotate(id, notes) == 1)
    }

    fun clip(name: String): File = File(directory, name).also {
        require(it.parentFile == directory && it.isFile)
    }

    override fun latest(): Session? = readableDatabase.query(
        """SELECT id, start_epoch_ms, zone, limit_minutes, elapsed_ms, frames, state, reason, last_epoch_ms
           FROM sessions ORDER BY sequence DESC LIMIT 1"""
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

    override fun save(session: Session) = save(session, null)

    fun save(session: Session, draft: Entry?) {
        val values = ContentValues().apply {
            put("last_epoch_ms", session.lastEpochMs)
            put("elapsed_ms", session.elapsedMs)
            put("frames", session.frames)
            put("state", session.state.name)
            put("reason", session.reason?.name)
        }
        if (session.state == SessionState.Starting) {
            val entry = (draft ?: Entry(defaults())).snapshot()
            require(entry.valid())
            values.put("notes", entry.notes)
            values.put("factors", encodeFactors(entry.factors).toString())
            values.put("detector", DETECTOR_VERSION)
            values.put("id", session.id)
            values.put("start_epoch_ms", session.startEpochMs)
            values.put("zone", session.zone)
            values.put("limit_minutes", session.limitMinutes)
            writableDatabase.insert("sessions", SQLiteDatabase.CONFLICT_ABORT, values)
        } else {
            val changed = writableDatabase.update(
                "sessions", SQLiteDatabase.CONFLICT_ABORT, values, "id = ? AND state IN ('Starting', 'Recording')", arrayOf(session.id)
            )
            check(changed == 1)
        }
    }

    fun saveDetection(progress: Session, event: Detection, samples: ShortArray?) {
        val file = samples?.let(clips::write)
        val values = ContentValues().apply {
            put("excluded", false)
            put("expired", false)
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
            room.runInTransaction {
                val db = writableDatabase
                // An accepted event must survive process loss with its corresponding progress.
                // Never rewind a later checkpoint or modify the final outcome.
                db.execSQL("""UPDATE sessions SET elapsed_ms=?,frames=?,last_epoch_ms=?
                    WHERE id=? AND state='Recording' AND frames < ?""",
                    arrayOf<Any>(progress.elapsedMs, progress.frames, progress.lastEpochMs, progress.id, progress.frames))
                db.insert("detections", SQLiteDatabase.CONFLICT_ABORT, values)
            }
        } catch (failure: Exception) {
            file?.let(::discardUncommittedClip)
            throw failure
        }
    }

    fun finishAnalysis(id: String, result: AnalysisResult) {
        if (result.failed) return
        val values = ContentValues().apply {
            put("dropped_frames", result.droppedFrames)
            put("max_latency_ms", result.maxLatencyMs)
        }
        check(writableDatabase.update("sessions", SQLiteDatabase.CONFLICT_ABORT, values, "id=?", arrayOf(id)) == 1)
    }

    fun report(id: String): DetectionReport? = readableDatabase.query(
        """SELECT count(DISTINCT episode_frame), count(clip_name), coalesce(sum(clip_bytes),0),
            dropped_frames, max_latency_ms FROM sessions LEFT JOIN detections ON session_id=id AND excluded=0
            WHERE id=? AND detector IS NOT NULL GROUP BY id""", arrayOf(id)
    ).use {
        if (!it.moveToFirst()) null else DetectionReport(
            it.getInt(0), it.getInt(1), it.getLong(2), it.getLong(3), it.getLong(4), it.isNull(3)
        )
    }

    /** Only while idle, when no producer can create an uncommitted file. */
    fun reconcileClips() {
        val db = writableDatabase
        removeOrphans(db)
        clearBrokenClipLinks(db)
    }

    private fun removeOrphans(db: SupportSQLiteDatabase) {
        if (!directory.isDirectory) return
        Files.newDirectoryStream(directory.toPath(), "*.m4a").use { files ->
            for (file in files) {
                val known = db.query("SELECT 1 FROM detections WHERE clip_name=?",
                    arrayOf(file.fileName.toString())).use { it.moveToFirst() }
                if (!known) Files.deleteIfExists(file)
            }
        }
    }

    private fun clearBrokenClipLinks(db: SupportSQLiteDatabase) {
        // Keep the cursor's result set stable as missing references are cleared.
        db.query("SELECT clip_name,clip_bytes FROM detections ORDER BY rowid").use {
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
