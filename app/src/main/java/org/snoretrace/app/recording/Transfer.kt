package org.snoretrace.app.recording

import android.util.JsonReader
import android.util.JsonToken
import org.json.JSONArray
import org.json.JSONObject
import org.snoretrace.app.domain.*
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.time.ZoneId
import java.util.UUID

enum class Document { CSV, JSON, Backup }
const val MAX_BACKUP = 8 * 1024 * 1024
private const val FORMAT = "SnoreTrace-backup-1"

private fun Night.metadata(backup: Boolean, shareFactors: Boolean): JSONObject {
    val s = session
    val obj = JSONObject().put("start", s.startEpochMs).put("last", s.lastEpochMs)
        .put("zone", s.zone).put("elapsedMs", s.elapsedMs).put("frames", s.frames)
        .put("state", s.state.name).put("reason", s.reason!!.name).put("limit", s.limitMinutes)
        .put("detector", detector).put("dropped", dropped).put("latency", latency)
        .put("coveredMs", s.coveredMs).put("gapMs", s.gapMs)
        .put("detectedFrames", detected).put("percent", percent)
        .put("episodeCount", included.size).put("longestFrames", longest)
    if (backup) obj.put("id", s.id).put("notes", notes)
    if (backup || shareFactors) obj.put("factors", encodeFactors(if (backup) factors else factors.filter { it.kind != Kind.Text }))
    val events = JSONArray()
    for (e in episodes) for (hit in e.hits) {
        events.put(JSONObject().put("start", hit.start).put("end", hit.end).put("episode", e.start)
            .put("intensity", hit.intensity.name).put("excluded", e.excluded).put("expired", e.expired))
    }
    return obj.put("events", events)
}

private fun Night.csv(shareFactors: Boolean): String = buildString {
    val base = listOf(session.startEpochMs, session.zone, session.elapsedMs, session.coveredMs, session.gapMs,
        session.reason?.name, detector, dropped, detected, percent, included.size, longest,
        if (shareFactors) encodeFactors(factors.filter { it.kind != Kind.Text }).toString() else null)
    if (episodes.isEmpty()) append(csvRow(base + List(5) { null }))
    for (e in episodes) for (hit in e.hits) {
        append(csvRow(base + listOf(hit.start, hit.end, hit.episodeStart, hit.intensity.name, e.excluded)))
    }
}

private const val CSV_HEADER = "startMs,zone,recordedMs,coveredMs,gapMs,reason,detector,droppedFrames,detectedFrames," +
    "percent,episodes,longestFrames,factors,startFrame,endFrame,episodeFrame,intensity,excluded\r\n"

private fun SessionDatabase.jsonHeader(backup: Boolean): String {
    val header = JSONObject().put("format", if (backup) FORMAT else "SnoreTrace-statistics-1")
    if (backup) {
        val p = checkNotNull(policy())
        header.put("theme", appearance().name)
            .put("audioDays", p.audio)
            .put("statsDays", p.stats)
            .put("defaults", encodeFactors(defaults()))
    }
    return header.toString().dropLast(1) + ",\"sessions\":["
}

fun SessionDatabase.writeDocument(output: OutputStream, type: Document, shareFactors: Boolean = false) {
    val backup = type == Document.Backup
    val buffer = if (backup) ByteArrayOutputStream() else null
    fun emit(text: String) {
        val bytes = text.toByteArray()
        if (buffer != null) require(buffer.size() + bytes.size <= MAX_BACKUP)
        (buffer ?: output).write(bytes)
    }
    val csv = type == Document.CSV
    emit(if (csv) CSV_HEADER else jsonHeader(backup))
    val ids = dao.orderedIds()
    ids.forEachIndexed { index, id ->
        val n = review(id)
        if (csv) emit(n.csv(shareFactors))
        else {
            if (index > 0) emit(",")
            emit(n.metadata(backup, shareFactors).toString())
        }
    }
    if (!csv) emit("]}")
    if (buffer != null) {
        // Don't offer a backup that exceeds the reader's structural limits.
        readBackup(buffer.toByteArray().inputStream())
        buffer.writeTo(output)
    }
}

data class Backup(val policy: RetentionPolicy, val defaults: List<Factor>, val nights: List<Night>, val theme: Appearance)

private fun InputStream.boundedText(): String {
    val out = ByteArrayOutputStream()
    val block = ByteArray(8192)
    while (true) {
        val n = read(block)
        if (n < 0) break
        require(out.size() + n <= MAX_BACKUP)
        out.write(block, 0, n)
    }
    return out.toByteArray().decodeToString(throwOnInvalidSequence = true)
}

// Reject duplicate fields, unexpected nesting, trailing content and coercion of strings to numbers.
private class StrictReader(private val reader: JsonReader) {
    private var remaining = 400000
    fun read(depth: Int = 0): Any {
        require(depth <= 8 && --remaining >= 0)
        return when (reader.peek()) {
            JsonToken.BEGIN_OBJECT -> JSONObject().apply {
                reader.beginObject()
                while (reader.hasNext()) {
                    val key = reader.nextName()
                    require(key.length <= 64 && !has(key))
                    put(key, read(depth + 1))
                }
                reader.endObject()
            }
            JsonToken.BEGIN_ARRAY -> JSONArray().apply {
                reader.beginArray()
                while (reader.hasNext()) put(read(depth + 1))
                reader.endArray()
            }
            JsonToken.STRING -> reader.nextString().also { require(it.length <= 4000) }
            JsonToken.BOOLEAN -> reader.nextBoolean()
            JsonToken.NUMBER -> reader.nextString().let { it.toLongOrNull() ?: it.toDouble().also { n -> require(n.isFinite()) } }
            else -> error("Invalid token")
        }
    }
}

private fun JSONObject.long(key: String) = get(key) as Long
private fun JSONObject.string(key: String) = get(key) as String
private fun JSONObject.optional(key: String) = if (has(key)) long(key) else null
private fun JSONObject.days(key: String) = Math.toIntExact(long(key))
private fun JSONObject.fields(vararg allowed: String) = require(keys().asSequence().all { it in allowed })

private fun JSONObject.factors(key: String): List<Factor> {
    val array = getJSONArray(key)
    val factors = decodeFactors(array)
    for ((i, f) in factors.withIndex()) {
        val row = array.getJSONObject(i)
        row.fields("id","label","type","options","value","archived")
        require(row.get("archived") is Boolean && listOf("id","label","type","value").all { row.get(it) is String })
        require(f.options.indices.all { row.getJSONArray("options").get(it) is String })
        val builtin = builtIns.find { it.id == f.id }
        if (builtin != null) require(f.copy(value = "") == builtin)
        else require(UUID.fromString(f.id).toString() == f.id)
    }
    return factors
}

private fun JSONObject.night(): Night {
    fields("id","start","last","zone","elapsedMs","frames","state","reason","limit","detector","dropped",
        "latency","coveredMs","gapMs","detectedFrames","percent","episodeCount","longestFrames","notes","events","factors")
    val id = string("id")
    require(UUID.fromString(id).toString() == id)
    val s = Session(days("limit"), id, long("start"), long("last"), ZoneId.of(string("zone")).id,
        long("elapsedMs"), long("frames"), SessionState.valueOf(string("state")), EndReason.valueOf(string("reason")))
    require(s.reason!!.outcome == s.state && s.startEpochMs in 0..253402300799999L && s.lastEpochMs in 0..253402300799999L)
    require(s.elapsedMs in 0..(2 * DAY_MS) && s.frames in 0..((s.elapsedMs + 60000) * 16))
    val detector = if (has("detector")) string("detector") else null
    val dropped = optional("dropped")
    val latency = optional("latency")
    require(detector == null || detector == DETECTOR_VERSION)
    require((dropped == null) == (latency == null) && (dropped ?: 0) in 0..s.frames && (latency ?: 0) >= 0)
    val events = getJSONArray("events")
    require(detector != null || (events.length() == 0 && dropped == null))
    val episodes = mutableListOf<Episode>()
    var end = 0L
    var i = 0
    while (i < events.length()) {
        val first = events.getJSONObject(i)
        val start = first.long("start")
        val hits = mutableListOf<Detection>()
        val excluded = first.get("excluded") as Boolean
        val expired = first.get("expired") as Boolean
        do {
            val e = events.getJSONObject(i++)
            e.fields("start","end","episode","intensity","excluded","expired")
            require(e.long("episode") == start && e.get("excluded") == excluded && e.get("expired") == expired)
            val hit = Detection(e.long("start"), e.long("end"), start, Intensity.valueOf(e.string("intensity")))
            require(hit.start >= end && hit.end > hit.start && hit.end <= (s.elapsedMs + 60000) * 16)
            end = hit.end
            hits.add(hit)
        } while (i < events.length() && events.getJSONObject(i).long("episode") == start)
        episodes.add(Episode(hits, excluded, expired))
    }
    val night = Night(s, detector, dropped, latency, episodes, string("notes"), factors("factors"))
    require(night.episodes.sumOf { e -> e.hits.sumOf { it.end - it.start } } <= s.frames)
    require(long("coveredMs") == s.coveredMs && long("gapMs") == s.gapMs && long("detectedFrames") == night.detected &&
        days("episodeCount") == night.included.size && optional("longestFrames") == night.longest)
    require((if (has("percent")) (get("percent") as Number).toDouble() else null) == night.percent)
    return night
}

fun readBackup(input: InputStream): Backup {
    val root = JsonReader(input.boundedText().reader()).use {
        val result = StrictReader(it).read() as JSONObject
        require(it.peek() == JsonToken.END_DOCUMENT)
        result
    }
    root.fields("theme","format","audioDays","statsDays","defaults","sessions")
    require(root.string("format") == FORMAT)
    val defaults = root.factors("defaults")
    require(defaults.take(4).map { it.id } == builtIns.map { it.id })
    val rows = root.getJSONArray("sessions")
    val nights = List(rows.length()) { rows.getJSONObject(it).night() }
    require(nights.distinctBy { it.session.id }.size == nights.size)
    return Backup(RetentionPolicy(root.days("audioDays"), root.days("statsDays")), defaults, nights,
        if (root.has("theme")) Appearance.valueOf(root.string("theme")) else Appearance.System)
}

fun SessionDatabase.replace(backup: Backup, now: Long) = room.runInTransaction {
    erase()
    setPolicy(backup.policy)
    setAppearance(backup.theme)
    setDefaults(backup.defaults)
    for (n in backup.nights) {
        val s = n.session
        if (backup.policy.expiry(s.startEpochMs, now) == Expiry.Session) continue
        dao.insertAttempt(Attempt(0, s.id, s.startEpochMs, s.lastEpochMs, s.zone, s.limitMinutes, s.elapsedMs,
            s.frames, s.state, s.reason, n.detector, n.dropped, n.latency, n.notes, encodeFactors(n.factors).toString()))
        for (e in n.episodes) for (h in e.hits) dao.insertHit(Hit(s.id, h.start, h.end, h.episodeStart,
            h.intensity, null, null, null, null, e.excluded, e.expired))
    }
}
