package org.snoretrace.app.domain

import org.snoretrace.app.domain.SessionState.*
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionStateTest {
    @Test fun recordingRequiresStartupAndCanStop() {
        assertFalse(Idle.canTransitionTo(Recording))
        assertTrue(Idle.canTransitionTo(Starting))
        assertTrue(Starting.canTransitionTo(Recording))
        assertTrue(Recording.canTransitionTo(Stopped))
    }

    @Test fun pendingAndActiveSessionsRejectRepeatedStartsAndAllowEarlyTermination() {
        for (state in listOf(Starting, Recording)) {
            assertFalse(state.canTransitionTo(Starting))
            assertFalse(state.canTransitionTo(Idle))
            assertTrue(state.canTransitionTo(Stopped))
            assertTrue(state.canTransitionTo(Interrupted))
            assertTrue(state.canTransitionTo(Failed))
        }
    }

    @Test fun lateEventsCannotResumeOrRelabelEndedSessions() {
        for (state in listOf(Stopped, Interrupted, Failed)) {
            assertTrue(SessionState.entries.none(state::canTransitionTo))
        }
    }
}
