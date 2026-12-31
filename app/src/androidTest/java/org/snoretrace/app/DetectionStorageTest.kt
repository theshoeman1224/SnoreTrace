package org.snoretrace.app

import android.media.MediaPlayer
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.snoretrace.app.domain.*
import org.snoretrace.app.recording.SessionDatabase
import org.snoretrace.app.recording.YamNet
import java.io.File
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class DetectionStorageTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "test-${UUID.randomUUID()}.db"
    private val directory = File(context.noBackupFilesDir, name)
    private fun database() = SessionDatabase(context, name, directory)
    private val session = Session(15)
    private val progress = session.recording().copy(elapsedMs = 5000, frames = 80_000)
    private val event = Detection(3960, 11_640, 3960, Intensity.Light)

    @After fun cleanup() {
        context.deleteDatabase(name)
        directory.deleteRecursively()
    }

    @Test fun upgradeKeepsOldSessionAndDoesNotInventAnalysis() {
        context.openOrCreateDatabase(name, 0, null).use { db ->
            db.execSQL("""CREATE TABLE sessions (
                sequence INTEGER PRIMARY KEY, id TEXT UNIQUE NOT NULL,
                start_epoch_ms INTEGER NOT NULL, last_epoch_ms INTEGER NOT NULL,
                zone TEXT NOT NULL, limit_minutes INTEGER NOT NULL,
                elapsed_ms INTEGER NOT NULL, frames INTEGER NOT NULL, state TEXT NOT NULL, reason TEXT
            )""")
            db.execSQL("""INSERT INTO sessions VALUES(1,'legacy',1,2,'UTC',15,1000,16000,'Recording',NULL)""")
            db.version = 1
        }
        database().use { db ->
            assertEquals(4, db.readableDatabase.version)
            val recovered = db.recover()!!
            assertEquals(EndReason.ProcessLost, recovered.reason)
            assertEquals(16_000L, recovered.frames)
            assertNull(db.report(recovered.id))
            db.save(session)
            assertTrue(db.report(session.id)!!.incomplete)
        }
    }

    @Test fun upgradeV2PersistsNotesFlagsAndMissingAudio() {
        context.openOrCreateDatabase(name, 0, null).use { db ->
            db.execSQL("""CREATE TABLE sessions (sequence INTEGER PRIMARY KEY, id TEXT UNIQUE,
                start_epoch_ms INTEGER,last_epoch_ms INTEGER,zone TEXT,limit_minutes INTEGER,
                elapsed_ms INTEGER,frames INTEGER,state TEXT,reason TEXT,detector TEXT,
                dropped_frames INTEGER,max_latency_ms INTEGER)""")
            db.execSQL("""INSERT INTO sessions VALUES(7,'old',1,2,'UTC',15,5000,80000,
                'Stopped','Manual','yamnet-1/r1',0,12)""")
            db.execSQL("""CREATE TABLE detections(session_id TEXT REFERENCES sessions(id),
                start_frame INTEGER,end_frame INTEGER,episode_frame INTEGER,intensity TEXT,
                clip_name TEXT,clip_start INTEGER,clip_frames INTEGER,clip_bytes INTEGER)""")
            db.execSQL("INSERT INTO detections VALUES('old',3960,11640,3960,'Light','lost.m4a',0,15600,4)")
            db.version = 2
        }
        database().use { db ->
            assertEquals("lost.m4a", db.review("old").included.single().clip)
            db.annotate("old", "synthetic")
            db.correct("old", 3960, true)
        }
        database().use { db ->
            db.reconcileClips()
            assertTrue(db.review("old").included.isEmpty())
            db.correct("old", 3960, false)
            val night = db.review("old")
            assertNull(night.included.single().clip)
            assertEquals("synthetic", night.notes)
            assertEquals(DETECTOR_VERSION, night.detector)
            assertEquals(7680L, night.detected)
        }
    }

    @Test fun actualOfflinePipelineNeverWritesSilence() = runBlocking {
        database().use { db ->
            db.save(session)
            db.save(progress)
            val queue = Analysis { 0 }
            repeat(25) { queue.offer(progress, it * 3200L, ShortArray(3200), 3200) }
            queue.close()
            YamNet(context).use { model ->
                db.finishAnalysis(session.id, queue.consume(model::score, db::saveDetection))
            }
            assertEquals(0, db.report(session.id)!!.episodes)
            assertFalse(directory.exists())
        }
    }

    @Test fun positiveFixtureDrainsAfterStopAndReopensWithOnePrivateClip() = runBlocking {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        assumeTrue("Run bash scripts/prepare-fixtures.sh", !assets.list("sounds").isNullOrEmpty())
        val pcm = readFixture("snore2.pcm")
        val stopped = progress.end(EndReason.Manual)
        database().use { db ->
            db.save(session)
            db.save(session.recording())
            val queue = Analysis { 0 }
            val block = ShortArray(SAMPLE_RATE_HZ / 5)
            for (offset in pcm.indices step block.size) {
                pcm.copyInto(block, 0, offset, offset + block.size)
                queue.offer(progress, offset.toLong(), block, block.size)
            }
            // Pending detections may commit after capture has saved its terminal checkpoint.
            db.save(stopped)
            queue.close()
            YamNet(context).use { model ->
                db.finishAnalysis(session.id, queue.consume(model::score, db::saveDetection))
            }
        }
        database().use { db ->
            assertEquals(stopped, db.recover())
            db.reconcileClips()
            val report = db.report(session.id)!!
            assertFalse(report.incomplete)
            assertEquals(0L, report.droppedFrames)
            assertEquals(1, report.episodes)
            assertEquals(1, report.clips)
            val file = directory.listFiles()!!.single()
            assertTrue(file.length() > 0)
            assertEquals(file.length(), report.bytes)
            db.readableDatabase.query(
                """SELECT start_frame, end_frame, clip_start, clip_frames, clip_name
                   FROM detections WHERE session_id=?""", arrayOf(session.id)
            ).use { row ->
                assertTrue(row.moveToFirst())
                val start = row.getLong(0)
                val end = row.getLong(1)
                assertEquals(6L * HOP, end - start)
                assertEquals(start - CONTEXT, row.getLong(2))
                assertEquals(end - start + 2 * CONTEXT, row.getLong(3))
                assertEquals(file.name, row.getString(4))
                assertFalse(row.moveToNext())
            }
        }
    }

    @Test fun oneBoundedPlayableClipForContinuousHitsAndSafeRecovery() {
        database().use { db ->
            db.save(session)
            db.save(session.recording())
            val detector = Detector({ Scores(.8f, 0f) }) { detection, samples ->
                db.saveDetection(progress, detection, samples)
            }
            detector.push(0, ShortArray(80_000) { (it % 3000).toShort() })
            detector.finish()
            assertEquals(progress, db.latest())
            val file = directory.listFiles()!!.single()
            val player = MediaPlayer()
            try {
                player.setDataSource(file.path)
                player.prepare()
                assertTrue("Duration ${player.duration}", player.duration in 4250..4600)
                val completed = CountDownLatch(1)
                player.setVolume(0f, 0f)
                player.setOnCompletionListener { completed.countDown() }
                player.start()
                assertTrue(completed.await(10, TimeUnit.SECONDS))
            } finally {
                player.release()
            }
            assertTrue(file.length() in 1L..40_000L)
            assertTrue(runCatching { db.saveDetection(progress, event, ShortArray(WINDOW)) }.isFailure)
            assertEquals(1, directory.listFiles()!!.size)
            File(directory, "orphan.m4a").writeBytes(byteArrayOf(0))
        }
        database().use { db ->
            assertEquals(progress.end(EndReason.ProcessLost), db.recover())
            db.reconcileClips()
            val report = db.report(session.id)!!
            assertEquals(1, report.episodes)
            assertEquals(1, report.clips)
            assertTrue(report.incomplete)
            assertTrue(directory.listFiles()!!.single().delete())
            db.reconcileClips()
            assertEquals(report.copy(clips = 0, bytes = 0), db.report(session.id))
        }
    }

    @Test fun truncatedClipLosesOnlyItsPlaybackLinkAcrossRepeatedRecovery() {
        database().use { db ->
            db.save(session)
            db.save(progress)
            db.saveDetection(progress, event, ShortArray(WINDOW))
            val before = db.review(session.id)
            val file = db.clip(checkNotNull(before.episodes.single().clip))
            file.writeBytes(byteArrayOf(0))
            repeat(2) { db.reconcileClips() }
            assertFalse(file.exists())
            val after = db.review(session.id)
            assertEquals(before.episodes.single().copy(clip = null), after.episodes.single())
            assertEquals(before.detected, after.detected)
            assertEquals(0L, db.report(session.id)!!.bytes)
        }
    }

    @Test fun unwritableClipDirectoryLeavesDetectionAndNoReference() {
        assertTrue(directory.createNewFile())
        database().use { db ->
            db.save(session)
            db.save(progress)
            db.saveDetection(progress, event, ShortArray(WINDOW))
            db.save(progress.end(EndReason.Manual))
            db.finishAnalysis(session.id, AnalysisResult(1600, 23, false))
            val report = db.report(session.id)!!
            assertEquals(1, report.episodes)
            assertEquals(0, report.clips)
            assertEquals(1600L, report.droppedFrames)
            assertFalse(report.incomplete)
        }
    }
}
