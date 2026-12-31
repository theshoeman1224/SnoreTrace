package org.snoretrace.app

import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo

fun AndroidComposeTestRule<*, MainActivity>.enterJournal() {
    val app = activity.application as SnoreTrace
    waitUntil(5000) { !app.status.value.loading }
    if (app.privacy.value?.policy == null) {
        onNodeWithText("Use these settings").performScrollTo().performClick()
        waitUntil(5000) { app.privacy.value?.policy != null && !app.status.value.loading }
    }
    waitForIdle()
}
