package org.snoretrace.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.snoretrace.app.domain.*
import org.snoretrace.app.recording.setAppearance
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> Choice(label: String, options: List<T>, render: (T) -> String, select: (T) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
        FilledTonalButton(
            onClick = { menu = true }, shape = MaterialTheme.shapes.medium,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text(label, Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(8.dp))
            ExposedDropdownMenuDefaults.TrailingIcon(expanded = menu)
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(render(option)) }, onClick = { select(option); menu = false })
            }
        }
    }
}

@Composable
fun EditEntry(initial: Entry, dismiss: () -> Unit, save: (Entry) -> Unit) {
    var entry by remember { mutableStateOf(initial) }
    Editor("Lifestyle & notes", entry.valid(), dismiss, { save(entry) }) {
        entry.factors.forEachIndexed { index, factor ->
            FactorValue(factor) { updated ->
                entry = entry.copy(factors = entry.factors.toMutableList().apply { set(index, updated) })
            }
        }
        OutlinedTextField(entry.notes, { entry = entry.copy(notes = it.take(4000)) }, label = { Text("Notes") })
    }
}

@Composable
private fun Editor(title: String, valid: Boolean, dismiss: () -> Unit, save: () -> Unit, fields: @Composable () -> Unit) {
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            fields()
        }
    }, confirmButton = { Button(onClick = { save(); dismiss() }, enabled = valid) { Text("Save") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } })
}

@Composable
private fun FactorValue(f: Factor, update: (Factor) -> Unit) {
    if (f.kind == Kind.YesNo || f.kind == Kind.Choice) {
        Choice("${f.label} · ${f.value.ifEmpty { "Unknown" }}", listOf("") + f.choices,
            { it.ifEmpty { "Unknown" } }) { update(f.copy(value = it)) }
    } else {
        OutlinedTextField(f.value, { update(f.copy(value = it.take(256))) },
            label = { Text(f.label) }, singleLine = true, isError = !f.valid(),
            supportingText = {
                Text(when {
                    f.id == "drinks" -> "Zero or more · blank if unknown"
                    f.kind == Kind.Number -> "Number · blank if unknown"
                    else -> "Up to 256 characters"
                })
            })
    }
}

@Composable
fun Settings(app: SnoreTrace) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val privacy by app.privacy.collectAsState()
        val status by app.status.collectAsState()
        privacy?.let { data ->
            if (!status.active) Choice("Theme · ${data.appearance}", Appearance.entries, { it.name }) { theme ->
                app.manage { setAppearance(theme) }
            }
            DataControls(app, data)
        }
        FactorDefaults(app)
    }
}

@Composable
private fun FactorDefaults(app: SnoreTrace) {
    var factors by remember { mutableStateOf<List<Factor>?>(null) }
    var edit by remember { mutableStateOf<Factor?>(null) }
    var update by remember { mutableStateOf<List<Factor>?>(null) }
    var error by remember { mutableStateOf(false) }
    LaunchedEffect(update) {
        val pending = update
        if (pending == null && factors != null) return@LaunchedEffect
        val result = withContext(Dispatchers.IO) {
            runCatching { pending?.let(app.store::setDefaults); app.store.defaults() }
        }
        error = result.isFailure
        result.onSuccess { factors = it }
        update = null
    }
    Text("Lifestyle defaults", style = MaterialTheme.typography.titleLarge)
    Caption("Changes apply to future recordings only.")
    if (error) JournalWarning("Could not load or save factors. Try again.")
    val all = factors ?: return
    all.forEach { f ->
        OutlinedButton(onClick = { edit = f }, enabled = update == null) {
            Text("${f.label} · ${if (f.archived) "Archived" else f.value.ifEmpty { "Unknown" }}")
        }
    }
    Button(enabled = all.size < 100 && update == null, onClick = {
        edit = Factor(UUID.randomUUID().toString(), "", Kind.YesNo)
    }) { Text("Add factor") }
    HorizontalDivider(Modifier.padding(vertical = 12.dp))
    Text("SnoreTrace · 0.7.0-rc1")
    Text("Personal estimates only. Audio quality, distance and nearby sounds affect results. No sleep or medical assessment.")
    Text("YAMNet · Google MediaPipe · LiteRT · Apache 2.0", style = MaterialTheme.typography.bodySmall)
    edit?.let { original ->
        FactorEditor(original, all, dismiss = { edit = null }) { update = it }
    }
}

@Composable
private fun FactorEditor(
    original: Factor,
    all: List<Factor>,
    dismiss: () -> Unit,
    save: (List<Factor>) -> Unit,
) {
    var f by remember(original) { mutableStateOf(original) }
    val custom = builtIns.none { it.id == f.id }
    val fresh = all.none { it.id == f.id }
    val unique = all.none { it.id != f.id && it.label.equals(f.label.trim(), true) }
    Editor("Factor default", f.valid() && unique, dismiss, {
        val saved = f.copy(label = f.label.trim())
        save(if (fresh) all + saved else all.map { if (it.id == saved.id) saved else it })
    }) {
        if (custom) {
            OutlinedTextField(f.label, { f = f.copy(label = it.take(64)) },
                label = { Text("Factor name") }, singleLine = true, isError = !unique)
            if (fresh) Choice("Type · ${f.kind}", Kind.entries, { it.name }) {
                f = f.copy(kind = it, options = emptyList(), value = "")
            }
            if (f.kind == Kind.Choice) {
                var options by remember { mutableStateOf(f.options.joinToString(", ")) }
                OutlinedTextField(options, {
                    options = it.take(2000)
                    f = f.copy(options = options.split(',').map(String::trim), value = "")
                }, label = { Text("2–30 unique choices, comma separated") })
            }
            if (!fresh) TextButton(onClick = { f = f.copy(archived = !f.archived) }) {
                Text(if (f.archived) "Reinstate" else "Archive")
            }
        }
        FactorValue(f) { f = it }
    }
}
