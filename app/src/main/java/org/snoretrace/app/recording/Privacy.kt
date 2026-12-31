package org.snoretrace.app.recording

import org.snoretrace.app.domain.*
import java.nio.file.Files

data class Privacy(val policy: RetentionPolicy?, val storage: Storage, val pendingDeletion: Boolean, val appearance: Appearance)
data class Preview(val sessions: Int, val clips: Int)

fun SessionDatabase.policy() = dao.preference("retention")?.split(",")?.let {
    RetentionPolicy(it[0].toInt(), it[1].toInt())
}

fun SessionDatabase.setPolicy(p: RetentionPolicy) = dao.put(Preference("retention", "${p.audio},${p.stats}"))

fun SessionDatabase.preview(p: RetentionPolicy, now: Long): Preview {
    var sessions = 0
    var clips = 0
    for (id in dao.ids()) {
        val action = p.expiry(dao.attempt(id)!!.start_epoch_ms, now)
        if (action == Expiry.Session) sessions++
        if (action != Expiry.Keep) clips += dao.hits(id).count { it.clip_name != null }
    }
    return Preview(sessions, clips)
}

fun SessionDatabase.erase() = room.runInTransaction {
    dao.deleteSessions()
    dao.resetPreferences()
}

fun SessionDatabase.rememberStorage(storage: Storage) =
    dao.put(Preference("storage", "${storage.bytes},${storage.warn}"))

// Only run while the recorder is idle. Commit metadata first so an interrupted unlink is retryable.
fun SessionDatabase.maintain(now: Long = System.currentTimeMillis()): Privacy {
    val p = policy()
    if (p != null) room.runInTransaction {
        for (id in dao.ids()) {
            when (p.expiry(dao.attempt(id)!!.start_epoch_ms, now)) {
                Expiry.Audio -> dao.expire(id)
                Expiry.Session -> dao.delete(id)
                Expiry.Keep -> Unit
            }
        }
    }
    val pending = try {
        reconcileClips()
        false
    } catch (_: java.io.IOException) {
        true
    }
    val bytes = if (!directory.isDirectory) 0L else Files.newDirectoryStream(directory.toPath(), "*.m4a")
        .use { paths -> paths.sumOf { it.toFile().length() } }
    val previous = dao.preference("storage")?.split(",")?.let { Storage(it[0].toLong(), it[1].toBoolean()) }
        ?: Storage()
    val storage = previous.measured(bytes)
    if (storage != previous) rememberStorage(storage)
    return Privacy(p, storage, pending, appearance())
}

fun SessionDatabase.appearance() = dao.preference("theme")?.let(Appearance::valueOf) ?: Appearance.System
fun SessionDatabase.setAppearance(theme: Appearance) = dao.put(Preference("theme", theme.name))
