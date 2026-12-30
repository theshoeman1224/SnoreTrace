package org.snoretrace.app

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.snoretrace.app.domain.EndReason
import org.snoretrace.app.domain.Recording
import org.snoretrace.app.domain.Session
import org.snoretrace.app.domain.recover
import org.snoretrace.app.recording.AndroidMicrophone
import org.snoretrace.app.recording.RecordingService
import org.snoretrace.app.recording.SessionDatabase
import java.util.concurrent.atomic.AtomicReference

data class RecorderStatus(
    val session: Session? = null,
    val loading: Boolean = false,
    val stopping: Boolean = false,
    val error: Int? = null,
) {
    val active get() = error == null && session?.active == true
}

/** Process lifetime, independent of Activity recreation. All commands run on the main thread. */
class SnoreTrace : Application() {
    private val scope = MainScope()
    private val store by lazy { SessionDatabase(this) }
    private val mutable = MutableStateFlow(RecorderStatus())
    val status = mutable.asStateFlow()
    private var pending: Session? = null
    private var end: AtomicReference<EndReason?>? = null

    override fun onCreate() {
        super.onCreate()
        restore()
    }

    fun restore() {
        if (status.value.loading || end != null) return
        mutable.value = RecorderStatus(loading = true)
        scope.launch {
            mutable.value = withContext(Dispatchers.IO) {
                try {
                    RecorderStatus(store.recover())
                } catch (_: Exception) {
                    RecorderStatus(error = R.string.storage_error)
                }
            }
        }
    }

    fun start(minutes: Int) {
        val previous = status.value
        if (previous.loading || previous.active || previous.error == R.string.storage_error) return
        try {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED ||
                !RecordingService.canNotify(this)
            ) {
                mutable.value = previous.copy(error = R.string.permission_error)
                return
            }
            val session = Session(minutes)
            pending = session
            end = AtomicReference(null)
            mutable.value = RecorderStatus(session)
            startForegroundService(Intent(this, RecordingService::class.java).putExtra("id", session.id))
        } catch (_: RuntimeException) {
            startupFailed()
        }
    }

    fun startupFailed() {
        pending = null
        end = null
        mutable.value = RecorderStatus(error = R.string.start_error)
    }

    fun stop(id: String, reason: EndReason = EndReason.Manual) {
        if (status.value.session?.id == id && end?.compareAndSet(null, reason) == true) {
            mutable.value = status.value.copy(stopping = true)
        }
    }

    // An intent alone can never open the microphone after a process restart.
    fun claim(id: String?): Session? {
        val session = pending ?: return null
        if (session.id != id) return null
        pending = null
        return session
    }

    fun record(session: Session, onReleased: () -> Unit) {
        val requested = checkNotNull(end)
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                Recording(
                    store, { AndroidMicrophone(this@SnoreTrace, session.limitMs) },
                    SystemClock::elapsedRealtime,
                ).run(session, requested::get) { progress ->
                    scope.launch {
                        if (end === requested) mutable.value = status.value.copy(session = progress)
                    }
                }
            }
            onReleased()
            end = null
            mutable.value = RecorderStatus(
                result.session, error = if (result.storageFailed) R.string.storage_error else null
            )
        }
    }
}
