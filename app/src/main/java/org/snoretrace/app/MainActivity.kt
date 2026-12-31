package org.snoretrace.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import org.snoretrace.app.recording.rememberStorage
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val colors = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
            MaterialTheme(colorScheme = colors) { Journal(application as SnoreTrace) }
        }
    }
}

private enum class Section(val label: Int, val hint: Int) {
    Tonight(R.string.tonight, R.string.tonight_hint),
    History(R.string.history, R.string.history_hint),
    Trends(R.string.trends, R.string.trends_hint),
    Settings(R.string.settings, R.string.settings_hint),
}

@Composable
private fun Journal(app: SnoreTrace) {
    val status by app.status.collectAsState()
    val privacy by app.privacy.collectAsState()
    val data = privacy
    if (data != null && status.error != R.string.storage_error) {
        if (data.policy == null) {
            Box(Modifier.safeDrawingPadding()) { Setup(app) }
            return
        }
        if (data.storage.warn) {
            val dismiss = { app.manage { rememberStorage(data.storage.copy(warn = false)) }; Unit }
            AlertDialog(onDismissRequest = dismiss, title = { Text("Audio storage increased") },
                text = { Text("Private clips use ${data.storage.bytes / 1048576} MiB. Review retention in Settings.") },
                confirmButton = { TextButton(onClick = dismiss) { Text("Got it") } })
        }
    }
    var current by rememberSaveable { mutableStateOf(Section.Tonight) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    Scaffold { insets ->
        Column(Modifier.fillMaxSize().padding(insets)) {
            Text(
                stringResource(
                    when {
                        status.stopping -> R.string.stopping
                        status.active && current != Section.Tonight -> R.string.notice_title
                        else -> R.string.app_name
                    }
                ),
                modifier = Modifier.padding(20.dp),
                style = MaterialTheme.typography.headlineMedium,
            )
            if (data?.pendingDeletion == true) Text("Some files could not be removed. Cleanup will retry.")
            PrimaryTabRow(selectedTabIndex = current.ordinal) {
                Section.entries.forEach { section ->
                    Tab(
                        selected = current == section,
                        onClick = { selected = null; current = section },
                        text = { Text(stringResource(section.label)) },
                    )
                }
            }
            if (selected != null) {
                Review(app, selected!!) { selected = null }
            } else if (current == Section.Tonight) {
                Tonight(app, status) { selected = it }
            } else if (current == Section.Settings) {
                if (!status.loading) Settings(app) else Text("Updating journal…")
            } else {
                Records(app, current == Section.Trends) { selected = it }
            }
        }
    }
}
