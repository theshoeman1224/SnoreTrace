package org.snoretrace.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.snoretrace.app.domain.*

class ReviewTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    @org.junit.Before fun setup() = ui.enterJournal()

    @Test fun playCorrectRecreateAndRestore() {
        val app = ui.activity.application as SnoreTrace
        ui.waitUntil(5000) { !app.status.value.loading }
        val s = Session(1)
        val done = s.recording().copy(elapsedMs = 60000, frames = 768000).end(EndReason.Manual)
        with(app.store) {
            save(s)
            save(done)
            saveDetection(done, Detection(80000, 95360, 80000, Intensity.Light), null)
            saveDetection(done, Detection(320000, 343040, 320000, Intensity.Loud), ShortArray(31000))
            finishAnalysis(s.id, AnalysisResult(0, 1, false))
        }
        ui.runOnIdle { app.restore() }
        ui.waitUntil(5000) { !app.status.value.loading }
        fun click(text: String) = ui.onNodeWithText(text).performScrollTo().performClick()
        fun waitFor(text: String) = ui.waitUntil(5000) {
            ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        fun open() {
            click("Review recording")
            waitFor("5% of valid")
        }
        fun select(loud: Boolean) {
            val matcher = hasText(if (loud) "· Loud ·" else "· Light ·", substring = true)
            ui.onNode(hasScrollToIndexAction()).performScrollToNode(matcher)
            ui.onNode(matcher).performClick()
        }
        waitFor("1 min")
        click("Show exact values")
        waitFor("00:00:48.000")
        waitFor("00:00:12.000")
        click("Show rounded values")
        waitFor("Estimated gap 12 sec")
        open()
        waitFor("Estimated snoring 2 sec")
        select(false)
        ui.onNodeWithText("Clip unavailable").assertExists()
        select(true)
        click("Play clip")
        waitFor("Stop playback")
        click("Mark false positive")
        waitFor("Restore episode")
        assertEquals(2.0, app.store.review(s.id).percent!!, 0.001)
        ui.activityRule.scenario.recreate()
        ui.waitUntil(5000) { ui.onAllNodesWithText("Loading recording…").fetchSemanticsNodes().isEmpty() }
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Restore episode"))
        waitFor("Restore episode")
        click("Restore episode")
        waitFor("Mark false positive")
        assertEquals(5.0, app.store.review(s.id).percent!!, 0.001)
        val clip = app.store.review(s.id).episodes.last().clip!!
        app.store.clip(clip).writeBytes(byteArrayOf(1))
        click("Play clip")
        waitFor("Clip unavailable or damaged")
        ui.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        click("Back to journal")
        waitFor("Review recording")
        app.store.dao.expire(s.id)
        open()
        select(true)
        ui.onNodeWithText("Clip expired").assertExists()
        ui.onNodeWithText("Play clip").assertDoesNotExist()
        ui.onNodeWithText("Settings").performClick()
        waitFor("Lifestyle defaults")
    }
}
