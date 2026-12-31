package org.snoretrace.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.snoretrace.app.domain.*

class LifestyleTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    @org.junit.Before fun setup() = ui.enterJournal()

    @Test fun duplicateLabelIsRejectedAndArchiveCanBeUndone() {
        val app = ui.activity.application as SnoreTrace
        val original = app.store.defaults()
        fun open(text: String) {
            ui.waitUntil(5000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText(text).performScrollTo().performClick()
        }
        fun save() = ui.onNodeWithText("Save").performClick()
        try {
            ui.onNodeWithText("Settings").performClick()
            open("Add factor")
            val name = ui.onNode(hasSetTextAction())
            name.performTextInput(" exercise ")
            ui.onNodeWithText("Save").assertIsNotEnabled()
            name.performTextReplacement("Test routine")
            save()
            open("Test routine · Unknown")
            val created = app.store.defaults().last()
            open("Archive")
            save()
            open("Test routine · Archived")
            assertEquals(created.copy(archived = true), app.store.defaults().last())
            open("Reinstate")
            save()
            open("Test routine · Unknown")
            assertEquals(original + created, app.store.defaults())
            ui.onNodeWithText("Cancel").performClick()
        } finally {
            app.store.setDefaults(original)
        }
    }

    @Test fun weekOfSnapshotsAndComparison() {
        val app = ui.activity.application as SnoreTrace
        ui.waitUntil(5000) { !app.status.value.loading }
        fun click(text: String) = ui.onNodeWithText(text).performClick()
        fun waitFor(text: String) = ui.waitUntil(5000) {
            ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        val sessions = mutableListOf<Session>()
        val defaults = app.store.defaults()
        try {
            click("Settings")
            waitFor("Add factor")
            ui.onNodeWithText("Add factor").performScrollTo().performClick()
            ui.onNode(hasSetTextAction()).performTextInput("Routine")
            click("Save")
            waitFor("Routine · Unknown")
            val custom = app.store.defaults().last()
            for (i in 0..6) {
                val value = listOf("", "Yes", "No", "Yes", "No", "Yes", "No")[i]
                app.store.setDefaults(defaults + custom.copy(value = value))
                val s = Session(1, startEpochMs = System.currentTimeMillis() - i * 86400000L)
                sessions.add(s)
                val finished = s.recording().copy(elapsedMs = 10000, frames = 160000).end(EndReason.Manual)
                app.store.save(s)
                app.store.save(finished)
                app.store.saveDetection(finished, Detection(4000, 4000 + (i+1)*16000L, 4000, Intensity.Light), null)
                app.store.finishAnalysis(s.id, AnalysisResult(0, 0, false))
            }
            app.store.setDefaults(defaults + custom.copy(label = "Renamed", archived = true))
            assertEquals(custom.copy(value = "Yes"), app.store.review(sessions[1].id).factors.last())
            app.store.correct(sessions[1].id, 4000, true)
            click("History")
            waitFor("Compare two recordings")
            repeat(2) { ui.onAllNodesWithText("Compare")[0].performScrollTo().performClick() }
            waitFor("10.00% vs 0.00%")
            click("Trends")
            waitFor("Group by factor")
            click("Group by factor")
            click("Routine")
            waitFor("Yes · n=3 · mean 33.33%")
            click("All values")
            click("Yes")
            waitFor("Sessions · 3")
        } finally {
            app.store.setDefaults(defaults)
            sessions.forEach { app.store.readableDatabase.execSQL("DELETE FROM sessions WHERE id=?", arrayOf(it.id)) }
        }
    }
}
