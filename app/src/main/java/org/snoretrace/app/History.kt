package org.snoretrace.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.snoretrace.app.domain.*
import java.time.LocalDate

@Composable
fun Records(app: SnoreTrace, trends: Boolean, review: (String) -> Unit) {
    var samples by remember { mutableStateOf<List<Sample>?>(null) }
    var failed by remember { mutableStateOf(false) }
    val status by app.status.collectAsState()
    LaunchedEffect(status.active, status.loading) {
        if (status.loading) return@LaunchedEffect
        val result = withContext(Dispatchers.IO) { runCatching { app.store.history() } }
        failed = result.isFailure
        samples = result.getOrNull()
    }
    val all = samples
    when {
        failed -> Text("Could not read recordings. Reopen this tab to retry.", Modifier.padding(20.dp))
        all == null -> Text("Loading journal…", Modifier.padding(20.dp))
        all.isEmpty() -> Text("No recordings yet", Modifier.padding(20.dp))
        trends -> Trends(all)
        else -> History(all, review)
    }
}

@Composable
private fun History(all: List<Sample>, review: (String) -> Unit) {
    var ids by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val pair = all.filter { it.session.id in ids }
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Compare two recordings", style = MaterialTheme.typography.titleLarge)
            if (pair.size < 2) Text("Choose two sessions with analysis · ${pair.size} selected")
            else {
                pair.forEach { Text(it.session.label()) }
                Metric.entries.forEach { metric ->
                    Text("${metric.title} · " + pair.joinToString(" vs ") { metric.display(metric.number(it)) })
                }
                TextButton(onClick = { ids = emptyList() }) { Text("Clear comparison") }
            }
        }
        items(all, key = { it.session.id }) { sample ->
            val id = sample.session.id
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(sample.session.label(), style = MaterialTheme.typography.titleMedium)
                    Text("${sample.session.state} · ${preciseClock(sample.session.elapsedMs)} recorded")
                    Text(sample.summary())
                    Row {
                        TextButton(onClick = { review(id) }) { Text("Review") }
                        if (sample.usable) TextButton(onClick = {
                            ids = if (id in ids) ids - id else ids.takeLast(1) + id
                        }) { Text(if (id in ids) "Deselect" else "Compare") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Trends(all: List<Sample>) {
    var days by rememberSaveable { mutableStateOf<Int?>(30) }
    var metric by rememberSaveable { mutableStateOf(Metric.Share) }
    var factorId by rememberSaveable { mutableStateOf<String?>(null) }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    val factors = remember(all) { all.flatMap { it.factors }.distinctBy { it.id } }
    val factor = factors.find { it.id == factorId }
    val ranged = all.range(LocalDate.now(), days)
    val groups = if (factor == null) emptyMap() else ranged.groupBy { it.value(factor.id).orEmpty() }
    val displayed = filter?.let { groups[it].orEmpty() } ?: ranged
    val max = displayed.maxOfOrNull(metric::number)?.coerceAtLeast(1.0) ?: 1.0
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            fun period(d: Int?) = d?.let { "Last $it days" } ?: "All dates"
            Choice(period(days), listOf(7, 30, 90, null), ::period) { days = it; filter = null }
            Choice(metric.title, Metric.entries, { it.title }) { metric = it }
            Choice(factor?.label ?: "Group by factor", listOf(null) + factors, { it?.label ?: "No grouping" }) {
                factorId = it?.id
                filter = null
            }
            if (factor != null) {
                fun label(s: String?) = s?.ifEmpty { "Unknown / unset" } ?: "All values"
                Choice(label(filter), listOf(null) + groups.keys, ::label) { filter = it }
                groups.forEach { (value, samples) ->
                    Text("${label(value)} · n=${samples.size} · mean ${metric.display(samples.map(metric::number).average())}")
                }
            }
            Text("Sessions · ${displayed.size}", style = MaterialTheme.typography.titleLarge)
            Text("Excludes recordings without usable analysis. Dates use each recording’s start zone.")
            if (displayed.isEmpty()) Text("No matching sessions")
        }
        items(displayed, key = { it.session.id }) { sample ->
            val n = metric.number(sample)
            Text("${sample.session.label()} · ${metric.display(n)}")
            Box(Modifier.fillMaxWidth().height(12.dp).background(MaterialTheme.colorScheme.surfaceVariant)) {
                Box(Modifier.fillMaxWidth((n / max).toFloat()).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
            }
        }
    }
}
