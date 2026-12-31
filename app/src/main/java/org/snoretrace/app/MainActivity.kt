package org.snoretrace.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.luminance
import org.snoretrace.app.domain.Appearance
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Image
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.material3.PrimaryScrollableTabRow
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
            val app = application as SnoreTrace
            val privacy by app.privacy.collectAsState()
            JournalTheme(privacy?.appearance ?: Appearance.System) {
                val light = MaterialTheme.colorScheme.background.luminance() > 0.5f
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = light
                        isAppearanceLightNavigationBars = light
                    }
                }
                Journal(app)
            }
        }
    }
}

private enum class Section(val label: Int) {
    Tonight(R.string.tonight), History(R.string.history), Trends(R.string.trends), Settings(R.string.settings),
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
            Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.ic_moon), null, Modifier.size(34.dp))
                Text(stringResource(
                    when {
                        status.stopping -> R.string.stopping
                        status.active && current != Section.Tonight -> R.string.notice_title
                        else -> R.string.app_name
                    }
                ),
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
            if (data?.pendingDeletion == true) Text("Some files could not be removed. Cleanup will retry.")
            val tabs: @Composable () -> Unit = {
                Section.entries.forEach { section ->
                    Tab(
                        selected = current == section,
                        onClick = { selected = null; current = section },
                        text = { Text(stringResource(section.label)) },
                    )
                }
            }
            if (LocalDensity.current.fontScale > 1.1f) {
                PrimaryScrollableTabRow(current.ordinal, edgePadding = 8.dp, tabs = tabs)
            } else PrimaryTabRow(current.ordinal, tabs = tabs)
            val reviewId = selected
            when {
                reviewId != null -> Review(app, reviewId) { selected = null }
                current == Section.Tonight -> Tonight(app, status) { selected = it }
                current == Section.Settings && status.loading -> Text("Updating journal…")
                current == Section.Settings -> Settings(app)
                else -> Records(app, current == Section.Trends) { selected = it }
            }
        }
    }
}
