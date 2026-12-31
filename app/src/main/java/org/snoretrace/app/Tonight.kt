package org.snoretrace.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.LaunchedEffect
import org.snoretrace.app.domain.Entry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import org.snoretrace.app.domain.DEFAULT_MINUTES
import org.snoretrace.app.domain.EndReason
import org.snoretrace.app.domain.Session
import org.snoretrace.app.domain.SAMPLE_RATE_HZ
import org.snoretrace.app.domain.SessionState
import org.snoretrace.app.domain.durationMinutes
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun Tonight(app: SnoreTrace, status: RecorderStatus, review: (String) -> Unit) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (status.loading) {
            Text(stringResource(R.string.loading))
            return
        }
        if (status.error == R.string.storage_error) {
            Text(stringResource(R.string.storage_error), color = MaterialTheme.colorScheme.error)
            Button(onClick = app::restore) { Text(stringResource(R.string.retry)) }
            return
        }
        val session = status.session
        if (session == null) {
            Moonrise()
            Text("Ready for tonight?", style = MaterialTheme.typography.headlineMedium)
        } else Progress(session)
        status.report?.let { report ->
            Text(stringResource(R.string.detections, report.episodes, report.clips, report.bytes))
            if (report.clips < report.episodes) Text(stringResource(R.string.missing_clip))
            if (report.incomplete) Text(stringResource(R.string.incomplete))
            else Text(stringResource(R.string.detection_timing,
                preciseClock(report.droppedFrames * 1000 / SAMPLE_RATE_HZ), report.maxLatencyMs))
        }
        if (status.active && session != null) {
            Button(
                onClick = { app.stop(session.id) },
                enabled = !status.stopping,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Text(stringResource(if (status.stopping) R.string.stopping else R.string.stop))
            }
            Text(stringResource(R.string.auto_stop, durationLabel(session.limitMinutes)))
        } else {
            if (session != null) {
                OutlinedButton(onClick = { review(session.id) }) { Text("Review recording") }
                HorizontalDivider()
            }
            Text(stringResource(R.string.tonight_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
            StartControls(app, session?.limitMinutes ?: DEFAULT_MINUTES, status.error)
        }
    }
}

@Composable
private fun StartControls(app: SnoreTrace, initialMinutes: Int, error: Int?) {
    val context = LocalContext.current
    var entry by remember { mutableStateOf<Entry?>(null) }
    var defaults by remember { mutableStateOf<Entry?>(null) }
    var editing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        defaults = withContext(Dispatchers.IO) {
            runCatching { Entry(app.store.defaults()).snapshot() }.getOrNull()
        }
    }
    defaults?.let { initial ->
        TextButton(onClick = { editing = true }) { Text(if (entry == null) "Lifestyle & notes" else "Edit tonight’s values") }
        if (editing) EditEntry(entry ?: initial, { editing = false }) { entry = it }
    }
    var minutes by rememberSaveable { mutableIntStateOf(initialMinutes) }
    var expanded by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    // Never restore an outstanding Start request from saved UI state.
    var requesting by remember { mutableStateOf(false) }
    val required = remember {
        if (Build.VERSION.SDK_INT >= 33) {
            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
        } else arrayOf(Manifest.permission.RECORD_AUDIO)
    }
    fun permitted() = required.all { app.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (requesting) {
            requesting = false
            denied = !permitted()
            if (!denied) app.start(minutes, entry)
        }
    }

    Column {
        OutlinedButton(onClick = { expanded = true }) {
            Text(stringResource(R.string.auto_stop, durationLabel(minutes)))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            durationMinutes.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(durationLabel(choice)) },
                    onClick = { minutes = choice; expanded = false },
                )
            }
        }
    }
    Button(
        onClick = {
            if (permitted()) app.start(minutes, entry)
            else {
                requesting = true
                launcher.launch(required)
            }
        },
        enabled = !requesting,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) { Text(stringResource(R.string.start)) }
    if (denied || error != null) {
        Text(stringResource(error ?: R.string.permission_error), color = MaterialTheme.colorScheme.error)
        TextButton(onClick = {
            val uri = "package:${app.packageName}".toUri()
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri))
        }) { Text(stringResource(R.string.settings_link)) }
    } else if (!permitted()) {
        Text(stringResource(R.string.permissions))
    }
}

@Composable
fun Progress(session: Session) {
    val title = when (session.reason) {
        EndReason.Manual -> R.string.manual
        EndReason.Limit -> R.string.limit
        EndReason.ProcessLost, EndReason.ServiceLost -> R.string.interrupted
        EndReason.Permission -> R.string.permission_lost
        EndReason.Notification -> R.string.notification_lost
        EndReason.Microphone -> R.string.failed
        EndReason.Detection -> R.string.detection_error
        null -> if (session.state == SessionState.Starting) R.string.starting else R.string.recording
    }
    val start = remember(session.id) {
        val time = Instant.ofEpochMilli(session.startEpochMs).atZone(ZoneId.of(session.zone))
        time.format(DateTimeFormatter.ofPattern("MMM d, HH:mm z"))
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(clock(session.elapsedMs), style = MaterialTheme.typography.displaySmall)
            Text("Recorded time", style = MaterialTheme.typography.labelLarge)
            Text(stringResource(R.string.started, start))
            Text(stringResource(R.string.coverage, preciseClock(session.coveredMs), preciseClock(session.gapMs)))
        }
    }
}

@Composable
private fun durationLabel(minutes: Int) = if (minutes < 60) stringResource(R.string.minutes, minutes)
    else stringResource(R.string.hours, minutes / 60)

fun preciseClock(ms: Long) = clock(ms) + String.format(Locale.ROOT, ".%03d", ms % 1000)

private fun clock(ms: Long): String {
    val seconds = ms / 1000
    return String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
}
