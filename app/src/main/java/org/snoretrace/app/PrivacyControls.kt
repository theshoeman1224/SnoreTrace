package org.snoretrace.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.snoretrace.app.domain.*
import org.snoretrace.app.recording.*

@Composable
fun Confirm(title: String, detail: String, cancel: () -> Unit, accept: () -> Unit) {
    AlertDialog(onDismissRequest = cancel, title = { Text(title) }, text = { Text(detail) },
        dismissButton = { TextButton(onClick = cancel) { Text("Cancel") } },
        confirmButton = { Button(onClick = accept) { Text("Confirm") } })
}

private fun days(d: Int) = if (d == 0) "No limit" else if (d == 1) "1 day" else "$d days"

@Composable
fun RetentionControls(app: SnoreTrace, current: RetentionPolicy?) {
    var choice by remember(current) { mutableStateOf(current ?: RetentionPolicy()) }
    var preview by remember { mutableStateOf<Preview?>(null) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Text("How long to keep data", style = MaterialTheme.typography.headlineSmall)
    Text("Audio expiry keeps your statistics. Statistics expiry also deletes notes and clips. Android may delay cleanup.")
    Choice("Audio · ${days(choice.audio)}", audioChoices, ::days) { choice = choice.copy(audio = it) }
    Choice("Statistics · ${days(choice.stats)}", statsChoices, ::days) { choice = choice.copy(stats = it) }
    Button(enabled = choice != current, onClick = {
        val proposed = choice
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { app.store.preview(proposed, System.currentTimeMillis()) }
            }
            failed = result.isFailure
            if (choice == proposed) result.onSuccess {
                if (current == null && it.clips == 0 && it.sessions == 0) app.manage { setPolicy(proposed) }
                else preview = it
            }
        }
    }) { Text(if (current == null) "Use these settings" else "Preview changes") }
    if (failed) JournalWarning("Could not check storage. Try again.")
    preview?.let {
        Confirm("Apply retention?", "Currently due for permanent deletion · ${it.sessions} recordings and ${it.clips} clips. Future cleanup uses these limits.",
            { preview = null }) { preview = null; app.manage { setPolicy(choice) } }
    }
}

@Composable
fun Setup(app: SnoreTrace) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("SnoreTrace", style = MaterialTheme.typography.headlineLarge)
        Moonrise()
        Text("Your private recording journal. Get consent from everyone nearby. Suspected snoring clips can include speech.")
        Text("Recording starts only when you tap Start and grant permissions. Snoring estimates can be wrong and cannot diagnose sleep conditions.")
        RetentionControls(app, null)
    }
}

@Composable
fun DataControls(app: SnoreTrace, privacy: Privacy) {
    var open by rememberSaveable { mutableStateOf(false) }
    val status by app.status.collectAsState()
    OutlinedButton(onClick = { open = !open }, enabled = !status.active && !status.loading) {
        Text(if (open) "Close data controls" else "Retention, export & backup")
    }
    if (status.active) Text("Stop recording before managing data.")
    if (!open || status.active || status.loading) return
    Text("Audio storage · ${storageLabel(privacy.storage.bytes)}")
    RetentionControls(app, privacy.policy)
    Transfers(app)
    var erasing by remember { mutableStateOf(false) }
    TextButton(onClick = { erasing = true }) { Text("Delete all data") }
    if (erasing) Confirm("Delete everything?", "Permanently remove recordings, clips, notes, defaults and settings on this device.",
        { erasing = false }) { app.manage { erase() } }
}

@Composable
private fun Transfers(app: SnoreTrace) {
    val resolver = app.contentResolver
    val scope = rememberCoroutineScope()
    var selected by rememberSaveable { mutableStateOf(Document.JSON) }
    var share by rememberSaveable { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<Backup?>(null) }
    var busy by remember { mutableStateOf(false) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        checkNotNull(resolver.openOutputStream(uri, "wt")).use { app.store.writeDocument(it, selected, share) }
                    }.isSuccess
                }
                message = if (ok) "Saved document" else "Save failed. Discard any partial file and check space or backup size."
                busy = false
            }
        }
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                preview = withContext(Dispatchers.IO) {
                    runCatching { checkNotNull(resolver.openInputStream(uri)).use(::readBackup) }.getOrNull()
                }
                message = if (preview == null) "Invalid, oversized or unreadable backup" else ""
                busy = false
            }
        }
    }
    Text("Save a copy", style = MaterialTheme.typography.titleLarge)
    Text("No audio. Choose a trusted destination. Providers may sync files. Copies are unencrypted and outside app deletion controls.")
    Row {
        Checkbox(share, onCheckedChange = { share = it }, enabled = !busy,
                modifier = Modifier.semantics { contentDescription = "Include structured factors in exports" })
        Text("Include structured factors in exports. Notes and text factors stay out.")
    }
    Document.entries.forEach { type ->
        Button(enabled = !busy, onClick = {
            selected = type
            save.launch("SnoreTrace-${type.name}." + if (type == Document.CSV) "csv" else "json")
        }) { Text(if (type == Document.Backup) "Back up with notes & settings" else "Export ${type.name}") }
    }
    Text("Backups include all factors, notes and settings. Size limit 8 MiB.")
    OutlinedButton(enabled = !busy, onClick = { load.launch(arrayOf("*/*")) }) { Text("Preview restore") }
    if (busy) Text("Working…")
    if (message.isNotEmpty()) Text(message)
    preview?.let { backup ->
        val count = backup.nights.count {
            backup.policy.expiry(it.session.startEpochMs, System.currentTimeMillis()) != Expiry.Session
        }
        Confirm("Replace all local data?",
            "All current recordings, clips and settings will be deleted. Restore $count of ${backup.nights.size} recordings with notes, no audio. Audio · ${days(backup.policy.audio)}. Statistics · ${days(backup.policy.stats)}.",
            { preview = null }) {
            preview = null
            app.manage { replace(backup, System.currentTimeMillis()) }
        }
    }
}
