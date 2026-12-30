package org.snoretrace.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class JournalTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun opensTonightAndNavigatesBetweenSections() {
        compose.onNodeWithText(compose.activity.getString(R.string.tonight_hint)).assertIsDisplayed()
        for ((tab, hint) in listOf(
            "History" to R.string.history_hint,
            "Trends" to R.string.trends_hint,
            "Settings" to R.string.settings_hint,
            "Tonight" to R.string.tonight_hint,
        )) {
            compose.onNode(hasText(tab) and hasClickAction()).performClick().assertIsSelected()
            compose.onNodeWithText(compose.activity.getString(hint)).assertIsDisplayed()
        }
    }

    @Test fun recreationKeepsSelectedTab() {
        val trends = hasText("Trends") and hasClickAction()
        compose.onNode(trends).performClick()
        compose.activityRule.scenario.recreate()
        compose.onNode(trends).assertIsSelected()
        compose.onNodeWithText(compose.activity.getString(R.string.trends_hint)).assertIsDisplayed()
    }
}
