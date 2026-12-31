package org.snoretrace.app.recording

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import org.snoretrace.app.domain.*

@Entity(tableName = "sessions", indices = [Index("id", unique = true)])
data class Attempt(
    @PrimaryKey(autoGenerate = true) val sequence: Long,
    val id: String, val start_epoch_ms: Long, val last_epoch_ms: Long, val zone: String,
    val limit_minutes: Int, val elapsed_ms: Long, val frames: Long, val state: SessionState,
    val reason: EndReason?, val detector: String?, val dropped_frames: Long?, val max_latency_ms: Long?,
    val notes: String,
    @ColumnInfo(defaultValue = "'[]'") val factors: String,
) {
    fun session() = Session(limit_minutes, id, start_epoch_ms, last_epoch_ms, zone, elapsed_ms, frames, state, reason)
}

@Entity(tableName = "detections", primaryKeys = ["session_id", "start_frame"],
    indices = [Index("clip_name", unique = true)],
    foreignKeys = [ForeignKey(Attempt::class, ["id"], ["session_id"], onDelete = ForeignKey.CASCADE)])
data class Hit(
    val session_id: String, val start_frame: Long, val end_frame: Long, val episode_frame: Long,
    val intensity: Intensity, val clip_name: String?, val clip_start: Long?, val clip_frames: Long?,
    val clip_bytes: Long?, val excluded: Boolean, val expired: Boolean,
)

@Entity(tableName = "preferences")
data class Preference(@PrimaryKey val key: String, val value: String)

val lifestyleMigration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE sessions ADD COLUMN factors TEXT NOT NULL DEFAULT '[]'")
        db.execSQL("CREATE TABLE preferences (`key` TEXT NOT NULL PRIMARY KEY, value TEXT NOT NULL)")
    }
}

@Dao
interface JournalDao {
    @Insert fun insertAttempt(row: Attempt)
    @Insert fun insertHit(row: Hit)

    @Query("DELETE FROM sessions WHERE id=:id")
    fun delete(id: String)

    @Query("DELETE FROM sessions")
    fun deleteSessions()

    @Query("DELETE FROM preferences")
    fun resetPreferences()

    @Query("""UPDATE detections SET expired=1,clip_name=NULL,clip_frames=NULL,clip_start=NULL,clip_bytes=NULL
        WHERE session_id=:id AND clip_name IS NOT NULL""")
    fun expire(id: String)

    @Query("SELECT id FROM sessions WHERE state NOT IN ('Starting','Recording') ORDER BY start_epoch_ms DESC, sequence DESC")
    fun ids(): List<String>
    @Query("SELECT id FROM sessions WHERE state NOT IN ('Starting','Recording') ORDER BY sequence")
    fun orderedIds(): List<String>

    @Query("SELECT value FROM preferences WHERE `key`=:key")
    fun preference(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun put(preference: Preference)

    @Query("UPDATE sessions SET factors=:factors,notes=:notes WHERE id=:id")
    fun edit(id: String, factors: String, notes: String): Int

    @Query("SELECT * FROM sessions WHERE id=:id")
    fun attempt(id: String): Attempt?

    @Query("SELECT * FROM detections WHERE session_id=:id ORDER BY start_frame")
    fun hits(id: String): List<Hit>

    @Query("UPDATE detections SET excluded=:exclude WHERE session_id=:id AND episode_frame=:start")
    fun correct(id: String, start: Long, exclude: Boolean): Int

    @Query("UPDATE sessions SET notes=:notes WHERE id=:id")
    fun annotate(id: String, notes: String): Int
}

@Database(entities = [Attempt::class, Hit::class, Preference::class], version = 4)
abstract class JournalDb : RoomDatabase() {
    abstract fun journal(): JournalDao
}

// Rebuild both tables to give Room explicit indices and a non-null generated sequence key.
fun legacyMigration(from: Int) = object : Migration(from, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE sessions RENAME TO old_sessions")
        db.execSQL("""CREATE TABLE sessions (
            sequence INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, id TEXT NOT NULL,
            start_epoch_ms INTEGER NOT NULL, last_epoch_ms INTEGER NOT NULL, zone TEXT NOT NULL,
            limit_minutes INTEGER NOT NULL, elapsed_ms INTEGER NOT NULL, frames INTEGER NOT NULL,
            state TEXT NOT NULL, reason TEXT, detector TEXT, dropped_frames INTEGER,
            max_latency_ms INTEGER, notes TEXT NOT NULL)""")
        db.execSQL("CREATE UNIQUE INDEX index_sessions_id ON sessions(id)")
        val metadata = if (from == 1) "NULL,NULL,NULL" else "detector,dropped_frames,max_latency_ms"
        db.execSQL("""INSERT INTO sessions SELECT sequence,id,start_epoch_ms,last_epoch_ms,zone,
            limit_minutes,elapsed_ms,frames,state,reason,$metadata,'' FROM old_sessions""")
        db.execSQL("""CREATE TABLE new_hits (
            session_id TEXT NOT NULL REFERENCES sessions(id) ON DELETE CASCADE,
            start_frame INTEGER NOT NULL, end_frame INTEGER NOT NULL, episode_frame INTEGER NOT NULL,
            intensity TEXT NOT NULL, clip_name TEXT, clip_start INTEGER, clip_frames INTEGER,
            clip_bytes INTEGER, excluded INTEGER NOT NULL, expired INTEGER NOT NULL,
            PRIMARY KEY(session_id,start_frame))""")
        if (from == 2) {
            db.execSQL("INSERT INTO new_hits SELECT *,0,0 FROM detections")
            db.execSQL("DROP TABLE detections")
        }
        db.execSQL("ALTER TABLE new_hits RENAME TO detections")
        db.execSQL("CREATE UNIQUE INDEX index_detections_clip_name ON detections(clip_name)")
        db.execSQL("DROP TABLE old_sessions")
    }
}
