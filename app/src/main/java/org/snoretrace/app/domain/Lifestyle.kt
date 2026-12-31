package org.snoretrace.app.domain

import java.time.LocalDate
import java.util.Locale

enum class Kind { YesNo, Choice, Number, Text }

data class Factor(
    val id: String, val label: String, val kind: Kind, val options: List<String> = emptyList(),
    val value: String = "", val archived: Boolean = false,
) {
    val choices get() = if (kind == Kind.YesNo) listOf("Yes", "No") else options
    fun valid(): Boolean {
        if (label.isBlank() || label.length > 64 || value.length > 256) return false
        if (kind == Kind.Choice) {
            if (options.size !in 2..30 || options.distinct().size != options.size ||
                options.any { it.isBlank() || it.length > 64 || ',' in it }) return false
        } else if (options.isNotEmpty()) return false
        if (value.isEmpty()) return true
        return when (kind) {
            Kind.Choice, Kind.YesNo -> value in choices
            Kind.Number -> value.toDoubleOrNull()?.let { it.isFinite() && (id != "drinks" || it >= 0) } == true
            Kind.Text -> value.isNotBlank()
        }
    }
}

val builtIns = listOf(
    Factor("drinks", "Alcohol (drinks)", Kind.Number),
    Factor("position", "Sleep position", Kind.Choice, listOf("Side", "Back", "Stomach", "Mixed", "Unspecified")),
    Factor("exercise", "Exercise", Kind.YesNo),
    Factor("strips", "Nasal strips", Kind.YesNo),
)

data class Entry(val factors: List<Factor>, val notes: String = "") {
    fun valid() = notes.length <= 4000 && factors.size <= 100 && factors.all { it.valid() } &&
        factors.map { it.id }.distinct().size == factors.size
    fun snapshot() = copy(factors = factors.filterNot { it.archived })
}

data class Sample(
    val session: Session, val factors: List<Factor>, val usable: Boolean, val percent: Double?,
    val detected: Long, val count: Int, val longest: Long?, val intensity: Map<Intensity, Long>,
) {
    val date = session.timeAt().toLocalDate()
    fun value(id: String) = factors.find { it.id == id }?.value?.takeIf { it.isNotBlank() }
    fun summary() = if (!usable) "Analysis unavailable or incomplete"
        else "${percent.percentage()} · ${seconds(detected)} · $count episodes"
}

fun Night.sample() = Sample(session, factors, complete, percent, detected, included.size, longest, byIntensity)

enum class Metric(val title: String, val unit: String) {
    Share("Snoring share", "%"), Duration("Detected", " s"), Episodes("Episodes", ""),
    Longest("Longest span", " s"), Loud("Loud", " s");

    fun number(sample: Sample): Double = when (this) {
        Share -> sample.percent!!
        Duration -> sample.detected.toDouble() / SAMPLE_RATE_HZ
        Episodes -> sample.count.toDouble()
        Longest -> (sample.longest ?: 0).toDouble() / SAMPLE_RATE_HZ
        Loud -> (sample.intensity[Intensity.Loud] ?: 0).toDouble() / SAMPLE_RATE_HZ
    }
    fun display(number: Double) = String.format(Locale.ROOT, "%.2f", number) + unit
}

fun List<Sample>.range(today: LocalDate, days: Int?) = filter {
    it.usable && (days == null || it.date in today.minusDays(days - 1L)..today)
}.sortedBy { it.session.startEpochMs }
