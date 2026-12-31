package org.snoretrace.app

import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.snoretrace.app.domain.*
import org.snoretrace.app.recording.SessionDatabase

@Composable
fun Review(app: SnoreTrace, id: String, back: () -> Unit) {
    BackHandler(onBack = back)
    var night by remember(id) { mutableStateOf<Night?>(null) }
    var change by remember { mutableStateOf<(() -> Unit)?>(null) }
    var error by remember { mutableStateOf(false) }
    val action = change
    LaunchedEffect(id, action) {
        if (action == null && night != null) return@LaunchedEffect
        val result = withContext(Dispatchers.IO) {
            runCatching { action?.invoke(); app.store.review(id) }
        }
        error = result.isFailure
        result.onSuccess { night = it }
        if (action != null) app.refreshReport()
        change = null
    }
    var selected by rememberSaveable(id) { mutableStateOf<Long?>(null) }
    val data = night
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    if (data == null && !error) {
        Text("Loading recording…", Modifier.padding(20.dp))
        return
    }
    LazyColumn(state = list, contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TextButton(onClick = back) { Text("Back to journal") } }
        if (error) item {
            JournalWarning("Could not read or update this recording.")
            TextButton(onClick = { change = {} }) { Text("Reload") }
        }
        if (data == null) {
            return@LazyColumn
        }
        item {
            var exact by rememberSaveable(id) { mutableStateOf(false) }
            Progress(data.session, exact) { exact = !exact }
        }
        item { DeleteSession(app, id, back) }
        item {
            EditLifestyle(data, enabled = action == null) { entry ->
                change = { app.store.edit(id, entry) }
            }
        }
        if (data.detector == null) item { Text("Recorded before detection was available.") }
        else {
            item { Summary(data) }
            if (data.included.isEmpty()) item { Text("No included episodes") }
            else item { Timeline(data) }
            val excluded = data.episodes.filter { it.excluded }
            for (group in listOf(data.included, excluded)) {
                if (group === excluded && group.isNotEmpty()) item { Text("Marked as false positives") }
                items(group, key = { it.start }) { episode ->
                    val start = episode.start
                    EpisodeRow(
                        app.store, data.session, episode,
                        selected = selected == start,
                        enabled = action == null,
                        toggle = { selected = if (selected == start) null else start },
                        correct = { change = { app.store.correct(id, start, !episode.excluded) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun DeleteSession(app: SnoreTrace, id: String, back: () -> Unit) {
    val status by app.status.collectAsState()
    var deleting by remember { mutableStateOf(false) }
    TextButton(onClick = { deleting = true }, enabled = !status.active && !status.loading) { Text("Delete recording") }
    if (deleting) Confirm("Delete recording?", "Permanently delete these statistics, notes and clips.",
        { deleting = false }) { if (app.manage { dao.delete(id) }) back() }
}

@Composable
private fun EditLifestyle(data: Night, enabled: Boolean, save: (Entry) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    TextButton(enabled = enabled, onClick = { editing = true }) { Text("Edit lifestyle & notes") }
    if (editing) EditEntry(Entry(data.factors.ifEmpty { builtIns }, data.notes), { editing = false }, save)
}

@Composable
private fun EpisodeRow(
    store: SessionDatabase,
    session: Session,
    episode: Episode,
    selected: Boolean,
    enabled: Boolean,
    toggle: () -> Unit,
    correct: () -> Unit,
) {
    Column {
        OutlinedButton(onClick = toggle) {
            Text("${journalClock().event(session, episode.start)} · ${episode.peak} · ${audioLabel(episode.span)}")
        }
        if (selected) {
            Playback(store, episode)
            Button(enabled = enabled, onClick = correct) {
                Text(if (episode.excluded) "Restore episode" else "Mark false positive")
            }
        }
    }
}

@Composable
fun Summary(data: Night) {
    Text("${data.percent.percentage()} of valid capture", style = MaterialTheme.typography.titleLarge)
    Text("Estimated snoring ${audioLabel(data.detected)} · Episodes ${data.included.size}")
    Caption("Longest span ${data.longest?.let(::audioLabel) ?: "—"}")
    Caption(Intensity.entries.joinToString(" · ") { "$it ${audioLabel(data.byIntensity[it] ?: 0)}" })
    if (data.dropped == null) JournalWarning("Detection incomplete. Only saved results are shown.")
    else if (data.dropped > 0) JournalWarning("Detector skipped ${audioLabel(data.dropped)}")
}

@Composable
private fun Timeline(data: Night) {
    val ink = MaterialTheme.colorScheme.primary
    val axis = MaterialTheme.colorScheme.outline
    val frames = data.session.elapsedMs.coerceAtLeast(1) * 16
    Text("Relative intensity · Taller marks are louder")
    Canvas(Modifier.fillMaxWidth().height(80.dp).semantics {
        contentDescription = "Timeline of ${data.included.size} episodes. Times and intensities follow."
    }) {
        drawLine(axis, Offset(0f, size.height), Offset(size.width, size.height))
        data.included.forEach { episode ->
            episode.hits.forEach { hit ->
                val x = size.width * hit.start / frames
                val width = (size.width * (hit.end - hit.start) / frames).coerceAtLeast(2f)
                val top = size.height * (2 - hit.intensity.ordinal) / 3
                drawLine(ink, Offset(x + width / 2, top), Offset(x + width / 2, size.height), width)
            }
        }
    }
    Caption(journalClock().range(data.session))
    Caption("Select an episode to listen or correct")
}

@Composable
private fun Playback(store: SessionDatabase, episode: Episode) {
    val name = episode.clip
    if (name == null) {
        Text(if (episode.expired) "Clip expired" else "Clip unavailable")
        return
    }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var failed by remember { mutableStateOf(false) }
    fun stop() {
        player?.release()
        player = null
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, name) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_PAUSE) stop() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); stop() }
    }
    TextButton(onClick = {
        if (player != null) stop()
        else try {
            failed = false
            val next = MediaPlayer()
            player = next
            next.setOnErrorListener { _, _, _ -> failed = true; stop(); true }
            next.setOnCompletionListener { stop() }
            next.setOnPreparedListener { if (player === it) it.start() }
            next.setDataSource(store.clip(name).path)
            next.prepareAsync()
        } catch (_: Exception) {
            failed = true
            stop()
        }
    }) { Text(if (player == null) "Play clip" else "Stop playback") }
    if (failed) Text("Clip unavailable or damaged")
}
