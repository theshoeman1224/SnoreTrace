package org.snoretrace.app.domain

import kotlin.math.sqrt

const val DETECTOR_VERSION = "yamnet-1/r1"
const val WINDOW = 15_600
const val HOP = 7_680
const val CONTEXT = (WINDOW - HOP) / 2
private const val MAX_HITS = 8

data class Scores(val snoring: Float, val competitor: Float)
enum class Intensity { Light, Moderate, Loud }

// All offsets are mono frames relative to the recording origin. End is exclusive.
data class Detection(val start: Long, val end: Long, val episodeStart: Long, val intensity: Intensity)

/** A positive window owns its central hop. Only the first run in an episode gets a clip. */
class Detector(
    private val score: (ShortArray) -> Scores,
    private val emit: (Detection, ShortArray?) -> Unit,
) {
    private val window = ShortArray(WINDOW)
    private val clip = ShortArray(WINDOW + (MAX_HITS - 1) * HOP)
    private var filled = 0
    private var next = 0L
    private var episode = -1L
    private var previousEnd = -1L
    private var start = 0L
    private var hits = 0
    private var energy = 0L

    fun push(offset: Long, samples: ShortArray) {
        require(offset >= next)
        if (offset != next) {
            finish()
            next = offset
        }
        var i = 0
        while (i < samples.size) {
            val count = minOf(WINDOW - filled, samples.size - i)
            samples.copyInto(window, filled, i, i + count)
            filled += count
            i += count
            next += count
            if (filled == WINDOW) {
                classify()
                window.copyInto(window, 0, HOP)
                filled -= HOP
            }
        }
    }

    private fun classify() {
        val scores = score(window)
        if (scores.snoring !in 0.35f..1f || scores.competitor !in 0f..1f ||
            scores.snoring <= scores.competitor
        ) {
            flush()
            return
        }
        val from = next - WINDOW + CONTEXT
        if (hits == 0) {
            start = from
            if (episode < 0 || from - previousEnd > 2 * HOP) episode = from
        }
        if (start == episode) {
            if (hits == 0) window.copyInto(clip)
            else window.copyInto(clip, WINDOW + (hits - 1) * HOP, WINDOW - HOP)
        }
        for (i in CONTEXT until CONTEXT + HOP) {
            val sample = window[i].toLong()
            energy += sample * sample
        }
        previousEnd = from + HOP
        if (++hits == MAX_HITS) flush()
    }

    private fun flush() {
        if (hits == 0) return
        val rms = sqrt(energy.toDouble() / (hits * HOP)) / 32768
        val intensity = when {
            rms < 0.02 -> Intensity.Light
            rms < 0.10 -> Intensity.Moderate
            else -> Intensity.Loud
        }
        val audio = if (start == episode) clip.copyOf(hits * HOP + 2 * CONTEXT) else null
        emit(Detection(start, previousEnd, episode, intensity), audio)
        energy = 0
        hits = 0
    }

    fun finish() {
        flush()
        filled = 0
        episode = -1
    }
}
