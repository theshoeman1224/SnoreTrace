package org.snoretrace.app

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.snoretrace.app.domain.Appearance

private val paper = Color(0xfff4f8fb)
private val midnight = Color(0xff11233a)
private val lagoon = Color(0xff00695f)
private val foam = Color(0xff9be7d8)
private val dusk = Color(0xff25395b)
private val mist = Color(0xffdcebef)

private val light = lightColorScheme(
    primary = lagoon, onPrimary = Color.White, background = paper, onBackground = midnight,
    surface = paper, onSurface = midnight, surfaceVariant = mist, onSurfaceVariant = dusk,
    surfaceContainerHighest = mist, secondaryContainer = mist, onSecondaryContainer = midnight,
)
private val dark = darkColorScheme(
    primary = foam, onPrimary = midnight, background = midnight, onBackground = paper,
    surface = midnight, onSurface = paper, surfaceVariant = dusk, onSurfaceVariant = mist,
    surfaceContainerHighest = dusk, secondaryContainer = dusk, onSecondaryContainer = paper,
    surfaceContainer = dusk, surfaceContainerHigh = dusk, surfaceContainerLow = midnight,
)

@Composable
fun JournalTheme(appearance: Appearance, content: @Composable () -> Unit) {
    val night = appearance == Appearance.Dark || (appearance == Appearance.System && isSystemInDarkTheme())
    val base = Typography()
    val type = base.copy(
        headlineMedium = base.headlineMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium),
        headlineSmall = base.headlineSmall.copy(fontFamily = FontFamily.Serif),
        displaySmall = base.displaySmall.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.Medium),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        bodyMedium = base.bodyMedium.copy(fontFeatureSettings = "tnum"),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Medium),
    )
    MaterialTheme(colorScheme = if (night) dark else light, typography = type) {
        Surface(Modifier.fillMaxSize(), content = content)
    }
}

@Composable
fun journalClock(): JournalClock {
    val locale = LocalConfiguration.current.locales[0]
    val use24Hour = DateFormat.is24HourFormat(LocalContext.current)
    return remember(locale, use24Hour) { JournalClock(use24Hour, locale) }
}

@Composable
fun Caption(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun JournalWarning(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
}

/** Decorative night landscape. No measured values. */
@Composable
fun Moonrise() {
    Canvas(Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(22.dp))) {
        drawRect(midnight)
        val w = size.width
        val h = size.height
        val moon = Offset(w * .72f, h * .38f)
        drawCircle(foam, h * .21f, moon)
        drawCircle(midnight, h * .19f, moon + Offset(h * .09f, -h * .07f))
        repeat(21) { i ->
            val x = ((i * 47 + 9) % 101) / 101f
            val y = ((i * 11 + 5) % 23) / 42f + .05f
            if (x !in 0.60f..0.84f) drawCircle(mist, (if (i % 3 == 0) 1.3f else .7f).dp.toPx(), Offset(x * w, y * h))
        }
        fun ridge(start: Float, a: Float, b: Float, end: Float, color: Color) {
            drawPath(Path().apply {
                moveTo(0f, h * start)
                cubicTo(w * .32f, h * a, w * .63f, h * b, w, h * end)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }, color)
        }
        ridge(.44f, .12f, 1.28f, .46f, dusk)
        ridge(.78f, .98f, .45f, .68f, lagoon)
        ridge(.83f, .42f, 1.29f, .74f, foam)
    }
}
