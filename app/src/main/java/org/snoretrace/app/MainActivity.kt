package org.snoretrace.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.res.painterResource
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
            } else Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
                Image(painterResource(R.drawable.ic_moon), null, Modifier.size(64.dp))
                Text(
                    stringResource(current.label),
                    modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(stringResource(current.hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
