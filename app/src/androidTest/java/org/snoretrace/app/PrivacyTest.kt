package org.snoretrace.app

import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.snoretrace.app.domain.*
import org.snoretrace.app.recording.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.util.UUID

class PrivacyTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = UUID.randomUUID().toString()
    private val directory = File(context.noBackupFilesDir, name)
    private val db = SessionDatabase(context, name, directory)
    private val s = Session(1, startEpochMs = DAY_MS)

    @After fun finish() {
        db.close()
        context.deleteDatabase(name)
        directory.deleteRecursively()
    }

    private fun seed() {
        db.setPolicy(RetentionPolicy())
        db.setAppearance(Appearance.Dark)
        db.save(s)
        val done = s.recording().copy(frames = 80000, elapsedMs = 5000).end(EndReason.Manual)
        db.save(done)
        db.saveDetection(done, Detection(3960, 11640, 3960, Intensity.Light), ShortArray(WINDOW))
        db.finishAnalysis(s.id, AnalysisResult(0, 4, false))
        db.annotate(s.id, "synthetic note")
    }

    @Test fun expiredAudioRetainsMetricsUntilStatisticsExpire() {
        seed()
        val original = db.review(s.id)
        assertTrue(db.maintain(7 * DAY_MS).storage.bytes > 0)
        assertEquals(Preview(0, 1), db.preview(RetentionPolicy(), 8 * DAY_MS))
        repeat(2) { assertEquals(0L, db.maintain(8 * DAY_MS).storage.bytes) }
        db.correct(s.id, 3960, true)
        db.correct(s.id, 3960, false)
        val after = db.review(s.id)
        assertEquals(original.percent, after.percent)
        assertTrue(after.included.single().expired)
        assertNull(after.included.single().clip)
        db.maintain(366 * DAY_MS)
        assertTrue(db.history().isEmpty())
    }

    @Test fun measuredWarningDeletionAndFailedUnlinkRetry() {
        seed()
        val file = directory.listFiles()!!.single()
        RandomAccessFile(file, "rw").use { it.setLength(BAND_BYTES) }
        db.readableDatabase.execSQL("UPDATE detections SET clip_bytes=$BAND_BYTES")
        val storage = db.maintain(DAY_MS).storage
        assertTrue(storage.warn)
        db.rememberStorage(storage.copy(warn = false))
        assertFalse(db.maintain(DAY_MS).storage.warn)
        db.dao.delete(s.id)
        assertEquals(0L, db.maintain(DAY_MS).storage.band)
        assertFalse(file.exists())
    }

    @Test fun uncommittedClipCleanupToleratesAbsentFilesAndRetriesFailedDeletes() {
        val orphan = File(directory, "orphan.m4a")
        discardUncommittedClip(orphan)
        assertTrue(directory.mkdirs())
        orphan.writeBytes(byteArrayOf(1))
        discardUncommittedClip(orphan)
        assertFalse(orphan.exists())
        // A nonempty directory simulates an unlink failure even on a privileged emulator.
        orphan.mkdir()
        val child = File(orphan,"child")
        child.createNewFile()
        discardUncommittedClip(orphan)
        assertTrue(child.exists())
        assertTrue(db.maintain(DAY_MS).pendingDeletion)
        child.delete()
        assertFalse(db.maintain(DAY_MS).pendingDeletion)
        assertFalse(orphan.exists())
    }

    @Test fun emptyAndMultipleSessionDocumentsKeepHeadersOrderAndTextPrivacy() {
        fun write(type: Document) = ByteArrayOutputStream().also {
            db.writeDocument(it, type, shareFactors = true)
        }.toString("UTF-8")

        db.setPolicy(RetentionPolicy())
        val header = write(Document.CSV)
        assertEquals(18, header.trimEnd().split(',').size)
        assertTrue(header.endsWith("excluded\r\n"))
        val empty = JSONObject(write(Document.JSON))
        assertEquals("SnoreTrace-statistics-1", empty.getString("format"))
        assertEquals(0, empty.getJSONArray("sessions").length())
        assertTrue(readBackup(write(Document.Backup).byteInputStream()).nights.isEmpty())

        val text = Factor(UUID.randomUUID().toString(), "Private", Kind.Text, value = "test-only text")
        val entry = Entry(builtIns + text, "test-only note")
        val sessions = listOf(s, Session(1, startEpochMs = 100))
        for (session in sessions) {
            db.save(session, entry)
            db.save(session.end(EndReason.Manual))
        }
        val csv = write(Document.CSV)
        assertTrue(csv.startsWith(header))
        assertEquals(3, csv.trimEnd().lines().size)
        val json = write(Document.JSON)
        for (export in listOf(csv, json)) {
            assertTrue(export.contains("Exercise"))
            assertFalse(export.contains(text.value) || export.contains(entry.notes))
        }
        val rows = JSONObject(json).getJSONArray("sessions")
        assertEquals(2, rows.length())
        val restored = readBackup(write(Document.Backup).byteInputStream()).nights
        assertEquals(sessions.map { it.id }, restored.map { it.session.id })
        sessions.forEachIndexed { index, session ->
            assertEquals(session.startEpochMs, rows.getJSONObject(index).getLong("start"))
            assertEquals(entry.notes, restored[index].notes)
            assertEquals(text, restored[index].factors.last())
        }
    }

    @Test fun compactLabelsLeaveStoredAndExportedPrecisionIntact() {
        db.save(s)
        val done = s.recording().copy(elapsedMs = 60_123, frames = 959_999).end(EndReason.Manual)
        db.save(done)
        db.saveDetection(done, Detection(0, 15361, 0, Intensity.Light), null)
        db.finishAnalysis(s.id, AnalysisResult(0, 1, false))
        val night = db.review(s.id)
        assertEquals("1 min", elapsedLabel(night.session.elapsedMs))
        assertEquals("<1 sec", audioLabel(night.detected))
        assertEquals(60_123L, night.session.elapsedMs)
        assertEquals(15361L, night.detected)
        val expected = 100.0 * 15361 / 959999
        fun export(type: Document) = ByteArrayOutputStream().also {
            db.writeDocument(it, type)
        }.toString("UTF-8")
        val row = JSONObject(export(Document.JSON)).getJSONArray("sessions").getJSONObject(0)
        assertEquals(60_123L, row.getLong("elapsedMs"))
        assertEquals(15361L, row.getLong("detectedFrames"))
        assertEquals(expected, row.getDouble("percent"), 1e-12)
        val columns = export(Document.CSV).lines()[1].split(',')
        assertEquals("\"60123\"", columns[2])
        assertEquals("\"15361\"", columns[8])
        assertEquals("\"$expected\"", columns[9])
    }

    @Test fun documentsNeverIncludeClipsAndRestoreRollsBack() {
        seed()
        val file = directory.listFiles()!!.single()
        val output = Document.entries.associateWith { type ->
            ByteArrayOutputStream().also { db.writeDocument(it, type) }.toString("UTF-8")
        }
        output.forEach { (type, text) ->
            assertFalse(text.contains(file.name) || text.contains(directory.path) || text.contains("clip", true))
            assertEquals(type == Document.Backup, text.contains("synthetic note"))
            assertEquals(type == Document.Backup, text.contains("Exercise"))
        }
        val csv = ByteArrayOutputStream().also { db.writeDocument(it, Document.CSV, true) }
        assertTrue(csv.toString().contains("Exercise"))
        val json = output.getValue(Document.Backup)
        val backup = readBackup(json.byteInputStream())
        assertEquals("synthetic note", backup.nights.single().notes)
        val duplicate = JSONObject(json).apply { getJSONArray("sessions").apply { put(get(0)) } }
        for (bad in listOf("{}", "[]", json + "x", duplicate.toString(), json.replace("Manual", "LimitX"),
            json.replace("80000", "-1"), json.replace("backup-1", "backup-9"), output.getValue(Document.JSON))) {
            assertTrue(runCatching { readBackup(bad.byteInputStream()) }.isFailure)
        }
        assertTrue(runCatching { readBackup(ByteArray(MAX_BACKUP + 1).inputStream()) }.isFailure)
        assertTrue(runCatching { db.replace(backup.copy(nights = backup.nights + backup.nights), DAY_MS) }.isFailure)
        assertEquals(file.name, db.review(s.id).included.single().clip)
        db.replace(backup, DAY_MS)
        db.maintain(DAY_MS)
        assertFalse(file.exists())
        assertEquals(backup.nights.single(), db.review(s.id))
        assertEquals(Appearance.Dark, db.appearance())
        db.replace(backup, DAY_MS * 366)
        assertTrue(db.history().isEmpty())
    }
}
