package org.snoretrace.app

import android.Manifest
import org.snoretrace.app.recording.Privacy
import org.snoretrace.app.recording.maintain
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.snoretrace.app.domain.Analysis
import org.snoretrace.app.domain.AnalysisResult
import org.snoretrace.app.domain.EndReason
import org.snoretrace.app.domain.Recording
import org.snoretrace.app.domain.Session
import org.snoretrace.app.domain.recover
import org.snoretrace.app.recording.AndroidMicrophone
import org.snoretrace.app.recording.DetectionReport
import org.snoretrace.app.recording.RecordingService
import org.snoretrace.app.recording.SessionDatabase
import org.snoretrace.app.recording.YamNet
import java.util.concurrent.atomic.AtomicReference

data class RecorderStatus(
    val session: Session? = null,
    val loading: Boolean = false,
    val stopping: Boolean = false,
    val error: Int? = null,
    val report: DetectionReport? = null,
) {
    val active get() = error == null && session?.active == true
}

/** Process lifetime, independent of Activity recreation. All commands run on the main thread. */
class SnoreTrace : Application() {
    private val scope = MainScope()
    internal val store by lazy { SessionDatabase(this) }
    private val privacyState = MutableStateFlow<Privacy?>(null)
    val privacy = privacyState.asStateFlow()
    private val mutable = MutableStateFlow(RecorderStatus())
    val status = mutable.asStateFlow()
    private var draft: org.snoretrace.app.domain.Entry? = null
    private var pending: Session? = null
    private var end: AtomicReference<EndReason?>? = null

    override fun onCreate() {
        super.onCreate()
        runCatching { scheduleCleanup() }
        restore()
    }

    fun restore() {
        manage { recover() }
    }

    fun manage(finished: (Boolean) -> Unit = {}, change: SessionDatabase.() -> Unit): Boolean {
        if (status.value.loading || end != null) return false
        mutable.value = RecorderStatus(loading = true)
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    store.change()
                    privacyState.value = store.maintain()
                    val session = store.latest()
                    RecorderStatus(session, report = session?.let { store.report(it.id) })
                } catch (_: Exception) {
                    RecorderStatus(error = R.string.storage_error)
                }
            }
            mutable.value = result
            finished(result.error == null)
        }
        return true
    }

    fun refreshReport() {
        val session = status.value.session ?: return
        if (session.active) return
        scope.launch {
            val report = withContext(Dispatchers.IO) { runCatching { store.report(session.id) }.getOrNull() }
            if (status.value.session == session) mutable.value = status.value.copy(report = report)
        }
    }

    fun start(minutes: Int, entry: org.snoretrace.app.domain.Entry? = null) {
        val previous = status.value
        if (privacy.value?.policy == null || previous.loading || previous.active || previous.error == R.string.storage_error) return
        try {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED ||
                !RecordingService.canNotify(this)
            ) {
                mutable.value = previous.copy(error = R.string.permission_error)
                return
            }
            val session = Session(minutes)
            pending = session
            draft = entry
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
        val entry = draft
        draft = null
        scope.launch {
            val result = try {
                withContext(Dispatchers.IO) {
                    val analysis = Analysis(SystemClock::elapsedRealtime)
                    val worker = async { analyze(analysis, requested) }
                    val capture = try {
                        Recording(
                            object : org.snoretrace.app.domain.SessionStore by store {
                                override fun save(session: Session) = store.save(session, entry)
                            }, { AndroidMicrophone(this@SnoreTrace, session.limitMs) },
                            SystemClock::elapsedRealtime, analysis = analysis,
                        ).run(session, requested::get) { progress ->
                            scope.launch {
                                if (end === requested) mutable.value = status.value.copy(session = progress)
                            }
                        }
                    } finally {
                        analysis.close()
                    }
                    val stats = worker.await()
                    if (capture.storageFailed) RecorderStatus(error = R.string.storage_error)
                    else {
                        store.finishAnalysis(session.id, stats)
                        RecorderStatus(capture.session, report = store.report(session.id))
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                RecorderStatus(error = R.string.storage_error)
            } finally {
                onReleased()
                end = null
            }
            mutable.value = result
            if (result.error == null) manage {}
        }
    }

    private suspend fun analyze(analysis: Analysis, requested: AtomicReference<EndReason?>): AnalysisResult {
        try {
            YamNet(this).use { return analysis.consume(it::score, store::saveDetection) }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: LinkageError) {
            // An unsupported native runtime must not leave the microphone running.
        } catch (_: Exception) {
            // Model or metadata failure. A clip-only failure is handled by Clips.
        }
        requested.compareAndSet(null, EndReason.Detection)
        return AnalysisResult(0, 0, failed = true)
    }
}
