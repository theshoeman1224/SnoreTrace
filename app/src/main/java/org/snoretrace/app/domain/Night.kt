package org.snoretrace.app.domain

import java.time.Instant
import java.time.ZoneId

data class Episode(
    val hits: List<Detection>,
    val excluded: Boolean = false,
    val expired: Boolean = false,
    val clip: String? = null,
) {
    val start = hits.first().episodeStart
    val span = hits.maxOf { it.end } - start
    val peak = hits.maxOf { it.intensity }
}

data class Night(
    val session: Session,
    val detector: String?,
    val dropped: Long?,
    val latency: Long?,
    val episodes: List<Episode>,
    val notes: String = "",
    val factors: List<Factor> = emptyList(),
) {
    val included = episodes.filterNot { it.excluded }
    val longest = included.maxOfOrNull { it.span }
    val byIntensity = mutableMapOf<Intensity, Long>().apply {
        var end = 0L
        for (hit in included.flatMap { it.hits }.sortedBy { it.start }) {
            val frames = (hit.end - maxOf(end, hit.start)).coerceAtLeast(0)
            put(hit.intensity, getOrDefault(hit.intensity, 0L) + frames)
            end = maxOf(end, hit.end)
        }
    }.toMap()
    val detected = byIntensity.values.sum()
    val validFrames = minOf(session.frames, session.elapsedMs * SAMPLE_RATE_HZ / 1000)
    val percent = if (detector == null || validFrames == 0L) null
        else 100.0 * minOf(detected, validFrames) / validFrames
    val complete get() = detector != null && dropped != null && validFrames > 0
}

fun Session.timeAt(frame: Long = 0) = Instant.ofEpochMilli(startEpochMs)
    .plusMillis(frame * 1000 / SAMPLE_RATE_HZ).atZone(ZoneId.of(zone))
