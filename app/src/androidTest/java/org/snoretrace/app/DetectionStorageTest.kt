package org.snoretrace.app

import android.media.MediaPlayer
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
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
            assertEquals(2, db.readableDatabase.version)
            val recovered = db.recover()!!
            assertEquals(EndReason.ProcessLost, recovered.reason)
            assertEquals(16_000L, recovered.frames)
            assertNull(db.report(recovered.id))
            db.save(session)
            assertTrue(db.report(session.id)!!.incomplete)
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
