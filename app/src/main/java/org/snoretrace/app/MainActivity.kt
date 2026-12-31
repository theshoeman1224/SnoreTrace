package org.snoretrace.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import org.snoretrace.app.domain.Appearance
import org.snoretrace.app.recording.rememberStorage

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
                text = { Text("Private clips use ${storageLabel(data.storage.bytes)}. Review retention in Settings.") },
                confirmButton = { TextButton(onClick = dismiss) { Text("Got it") } })
        }
    }
    var current by rememberSaveable { mutableStateOf(Section.Tonight) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    Scaffold { insets ->
        Column(Modifier.fillMaxSize().padding(insets)) {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Image(painterResource(R.drawable.ic_moon), null, Modifier.size(28.dp))
                Text(stringResource(
                    when {
                        status.stopping -> R.string.stopping
                        status.active && current != Section.Tonight -> R.string.notice_title
                        else -> R.string.app_name
                    }
                ),
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
            if (data?.pendingDeletion == true) JournalWarning(
                "Some files could not be removed. Cleanup will retry.", Modifier.padding(horizontal = 20.dp)
            )
            JournalTabs(current) { selected = null; current = it }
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

@Composable
private fun JournalTabs(current: Section, select: (Section) -> Unit) {
    val style = MaterialTheme.typography.labelLarge
    val measure = rememberTextMeasurer()
    val labels = Section.entries.associateWith { stringResource(it.label) }
    val widest = labels.values.maxOf { measure.measure(it, style).size.width }
    val padding = with(LocalDensity.current) { 12.dp.roundToPx() }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Keep every destination visible, including at enlarged system font sizes.
        val columns = if (constraints.maxWidth / 4 >= widest + padding) 4 else 2
        Column(Modifier.selectableGroup()) {
            Section.entries.chunked(columns).forEach { sections ->
                Row {
                    sections.forEach { section ->
                        JournalTab(labels.getValue(section), section == current, Modifier.weight(1f)) {
                            select(section)
                        }
                    }
                }
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun JournalTab(label: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Tab(
        selected = active, onClick = onClick, modifier = modifier,
        selectedContentColor = MaterialTheme.colorScheme.primary,
        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            if (active) HorizontalDivider(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(0.55f),
                thickness = 3.dp, color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
