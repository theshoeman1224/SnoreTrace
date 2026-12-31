package org.snoretrace.app

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.snoretrace.app.domain.EndReason
import org.snoretrace.app.domain.Session
import org.snoretrace.app.domain.SessionState
import org.snoretrace.app.domain.recover
import org.snoretrace.app.recording.RecordingService
import org.snoretrace.app.recording.SessionDatabase
import java.util.UUID

class RecordingTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @org.junit.Before fun setup() = compose.enterJournal()
    private val app get() = compose.activity.application as SnoreTrace

    @Test fun permissionGrantRecreationAndBothStopControls() {
        val application = app
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        if (Build.VERSION.SDK_INT >= 33) {
            automation.grantRuntimePermission(application.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        automation.grantRuntimePermission(application.packageName, Manifest.permission.RECORD_AUDIO)
        val manager = application.getSystemService(NotificationManager::class.java)
        fun notification() = manager.activeNotifications
            .firstOrNull { it.id == RecordingService.NOTIFICATION_ID }?.notification
        fun start(): Session {
            compose.waitUntil(5000) { !application.status.value.loading }
            compose.onNodeWithText("Start recording").performScrollTo().performClick()
            compose.waitUntil(10000) {
                val current = application.status.value.session
                current?.state == SessionState.Recording && current.frames > 0 && notification() != null
            }
            return application.status.value.session!!
        }
        fun awaitStopped() {
            compose.waitUntil(5000) {
                application.status.value.session?.reason == EndReason.Manual && notification() == null
            }
            compose.onNodeWithText("Stopped manually").performScrollTo().assertIsDisplayed()
            val report = application.status.value.report!!
            assertFalse(report.incomplete)
            assertEquals(0L, report.droppedFrames)
        }

        try {
            val first = start()
            val notice = notification()!!
            assertTrue(notice.flags and Notification.FLAG_ONGOING_EVENT != 0)
            assertTrue(notice.flags and Notification.FLAG_FOREGROUND_SERVICE != 0)
            val stop = notice.actions.single().actionIntent
            compose.runOnIdle { application.start(1) }
            compose.activityRule.scenario.recreate()
            assertEquals(first.id, application.status.value.session?.id)
            compose.onNodeWithText("Stop recording").performScrollTo().assertIsDisplayed()
            stop.send()
            awaitStopped()

            val second = start()
            assertNotEquals(first.id, second.id)
            compose.runOnIdle {
                application.stop(first.id)
                assertFalse(application.status.value.stopping)
            }
            compose.onNodeWithText("Stop recording").performScrollTo().performClick()
            awaitStopped()
            assertEquals(second.id, application.status.value.session?.id)
            compose.runOnIdle {
                application.stop(second.id)
                assertFalse(application.status.value.stopping)
                assertNull(application.claim(second.id))
            }
        } finally {
            compose.runOnIdle {
                application.status.value.session?.let { application.stop(it.id) }
            }
        }
    }

    @Test fun reopenRecoversOnlyLatestCheckpointRegardlessOfWallClock() {
        val context = app
        val name = "test-${UUID.randomUUID()}.db"
        val first = Session(15, startEpochMs = 5000)
        val next = Session(30, startEpochMs = 1000)
        val checkpoint = next.recording().copy(lastEpochMs = 900, elapsedMs = 12_345, frames = 32_000)
        try {
            SessionDatabase(context, name).use { db ->
                assertNull(db.recover())
                db.save(first)
                db.save(first.end(EndReason.Manual))
                db.save(next)
                db.save(checkpoint)
            }
            SessionDatabase(context, name).use { db ->
                assertEquals(checkpoint.end(EndReason.ProcessLost), db.recover())
                assertTrue(runCatching { db.save(checkpoint) }.isFailure)
            }
            SessionDatabase(context, name).use { db ->
                assertEquals(checkpoint.end(EndReason.ProcessLost), db.recover())
                db.readableDatabase.query("SELECT count(*) FROM sessions").use {
                    assertTrue(it.moveToFirst())
                    assertEquals(2, it.getInt(0))
                }
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
