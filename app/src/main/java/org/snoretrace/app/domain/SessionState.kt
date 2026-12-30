package org.snoretrace.app.domain

/** One session. Late callbacks cannot overwrite a terminal outcome. */
enum class SessionState {
    Idle, Starting, Recording, Stopped, Interrupted, Failed;

    fun canTransitionTo(next: SessionState): Boolean = when (this) {
        Idle -> next == Starting
        Starting -> next == Recording || next == Stopped || next == Interrupted || next == Failed
        Recording -> next == Stopped || next == Interrupted || next == Failed
        Stopped, Interrupted, Failed -> false
    }
}
