package org.snoretrace.app

import org.snoretrace.app.domain.Metric
import org.snoretrace.app.domain.SAMPLE_RATE_HZ
import org.snoretrace.app.domain.Sample
import org.snoretrace.app.domain.Session
import org.snoretrace.app.domain.timeAt
import java.time.Year
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

fun elapsedLabel(ms: Long) = durationLabel(ms / 1000.0)
fun audioLabel(frames: Long) = durationLabel(frames.toDouble() / SAMPLE_RATE_HZ)

private fun durationLabel(seconds: Double): String {
    if (seconds == 0.0) return "0 sec"
    if (seconds < 1) return "<1 sec"
    val rounded = seconds.roundToLong()
    if (rounded < 60) return "$rounded sec"
    return if (rounded < 3600) durationParts(rounded, "min", "sec")
    else durationParts((seconds / 60).roundToLong(), "hr", "min")
}

private fun durationParts(units: Long, major: String, minor: String): String {
    val remainder = units % 60
    return "${units / 60} $major" + if (remainder == 0L) "" else " $remainder $minor"
}

private fun concise(value: Double): String {
    val tenths = (value * 10).roundToLong()
    return if (tenths % 10 == 0L) (tenths / 10).toString()
    else String.format(Locale.getDefault(), "%.1f", tenths / 10.0)
}

fun Double?.percentage() = when {
    this == null -> "Unavailable"
    this > 0 && this < 0.1 -> "<${concise(0.1)}%"
    this > 99.9 && this < 100 -> ">${concise(99.9)}%"
    else -> "${concise(this)}%"
}

fun Metric.display(value: Double) = when (this) {
    Metric.Share -> value.percentage()
    Metric.Episodes -> if (value > 0 && value < 0.1) "<${concise(0.1)}" else concise(value)
    else -> durationLabel(value)
}

fun Sample.summary() = if (!usable) "Analysis unavailable or incomplete"
    else "${percent.percentage()} · ${audioLabel(detected)} · $count " + if (count == 1) "episode" else "episodes"

fun storageLabel(bytes: Long): String {
    var amount = bytes.toDouble()
    val units = listOf("B", "KiB", "MiB", "GiB", "TiB")
    var index = 0
    while (amount >= 1024 && index < units.lastIndex) {
        amount /= 1024
        index++
    }
    return "${concise(amount)} ${units[index]}"
}

/** All clock labels use the recording's zone, even after travel. */
class JournalClock(use24Hour: Boolean, locale: Locale, private val year: Int = Year.now().value) {
    private val date = DateTimeFormatter.ofPattern("MMM d", locale)
    private val time = DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a", locale)
    private val precise = DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm:ss" else "h:mm:ss a", locale)

    private fun stamp(at: ZonedDateTime, seconds: Boolean, offset: Boolean): String {
        val day = at.format(date) + if (at.year == year) "" else ", ${at.year}"
        val clock = at.format(if (seconds) precise else time)
        val repeated = at.zone.rules.getValidOffsets(at.toLocalDateTime()).size > 1
        return "$day, $clock" + if (offset || repeated) " ${at.offset}" else ""
    }

    fun start(session: Session, exact: Boolean = false) = stamp(session.timeAt(), exact, exact)

    fun event(session: Session, frame: Long) = stamp(session.timeAt(frame), seconds = true, offset = false)

    fun range(session: Session): String {
        val start = session.timeAt()
        val end = start.plusNanos(session.elapsedMs * 1_000_000)
        val seconds = session.elapsedMs < 60_000
        val offset = start.offset != end.offset
        return "${stamp(start, seconds, offset)} → ${stamp(end, seconds, offset)}"
    }

    // Add precision only to labels that collide, keeping the same names across filters.
    fun recordingLabels(sessions: List<Session>): Map<String, String> {
        val labels = mutableMapOf<String, String>()
        for ((label, group) in sessions.groupBy { start(it) }) {
            if (group.size == 1) {
                labels[group.single().id] = label
                continue
            }
            val mixedOffsets = group.map { it.timeAt().offset }.distinct().size > 1
            for ((full, matches) in group.groupBy { stamp(it.timeAt(), seconds = true, offset = mixedOffsets) }) {
                matches.sortedBy { it.startEpochMs }.forEachIndexed { i, session ->
                    labels[session.id] = if (matches.size == 1) full else "$full · ${i + 1}"
                }
            }
        }
        return labels
    }
}
