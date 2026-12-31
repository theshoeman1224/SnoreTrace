package org.snoretrace.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.snoretrace.app.domain.Appearance

class JournalTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val app get() = compose.activity.application as SnoreTrace

    @Before fun setup() = compose.enterJournal()

    private fun checkLoaded(text: String) {
        compose.waitUntil(5000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    private fun checkRecords(populated: String) {
        checkLoaded(if (app.store.history().isEmpty()) "No recordings yet" else populated)
    }

    @Test fun opensTonightAndNavigatesBetweenSections() {
        val hint = compose.activity.getString(R.string.tonight_hint)
        checkLoaded(hint)
        for (tab in listOf("History", "Trends", "Settings", "Tonight")) {
            compose.onNode(hasText(tab) and hasClickAction()).performClick().assertIsSelected()
            when (tab) {
                "History" -> checkRecords("Compare two recordings")
                "Trends" -> checkRecords("Last 30 days")
                "Settings" -> checkLoaded("Lifestyle defaults")
                else -> checkLoaded(hint)
            }
        }
    }

    @Test fun recreationKeepsSelectedTab() {
        val trends = hasText("Trends") and hasClickAction()
        compose.onNode(trends).performClick()
        compose.activityRule.scenario.recreate()
        compose.onNode(trends).assertIsSelected()
        checkRecords("Last 30 days")
    }

    @Test fun changingThemePersistsThroughRecreation() {
        compose.onNodeWithText("Settings").performClick()
        var current = app.privacy.value!!.appearance
        val original = current
        for (choice in listOf(Appearance.Dark, Appearance.Light, original)) {
            if (current == choice) continue
            checkLoaded("Theme · $current")
            compose.onNodeWithText("Theme · $current").performClick()
            compose.onNodeWithText(choice.name).performClick()
            checkLoaded("Theme · $choice")
            compose.activityRule.scenario.recreate()
            checkLoaded("Theme · $choice")
            current = choice
        }
    }
}
