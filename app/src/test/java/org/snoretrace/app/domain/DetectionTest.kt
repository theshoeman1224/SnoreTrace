package org.snoretrace.app.domain

import org.junit.Assert.*
import org.junit.Test
import kotlinx.coroutines.runBlocking

class DetectionTest {
    private val events = mutableListOf<Detection>()
    private val clips = mutableListOf<ShortArray?>()
    private val hit = Scores(0.8f, 0.1f)

    @Test fun saturatedQueueDropsInputAndOwnsOnlyAcceptedCopies() = runBlocking {
        val analysis = Analysis { 0 }
        val session = Session(1).recording()
        val samples = ShortArray(1600) { 100 }
        repeat(34) { analysis.offer(session, it * 1600L, samples, samples.size) }
        samples.fill(0)
        analysis.close()
        val result = analysis.consume({
            assertTrue(it.all { value -> value == 100.toShort() })
            hit
        }) { _, _, clip -> clips += clip }
        assertEquals(3200L, result.droppedFrames)
        assertEquals(1, clips.size)
    }

    private fun analyze(audio: ShortArray, vararg scores: Scores) {
        val decisions = scores.iterator()
        val detector = Detector({ decisions.next() }) { event, clip ->
            events += event
            clips += clip
        }
        detector.push(0, audio)
        detector.finish()
        assertFalse(decisions.hasNext())
    }

    @Test fun overlapIsCountedOnceAndOnlyCentralHopsAreDetected() {
        analyze(ShortArray(23_280) { 2000 }, hit, hit)
        val event = events.single()
        assertEquals(3960L, event.start)
        assertEquals(19_320L, event.end)
        assertEquals(Intensity.Moderate, event.intensity)
        assertEquals(23_280, clips.single()!!.size)
    }

    @Test fun incompleteWindowAndCompetingNoiseSaveNothing() {
        analyze(ShortArray(WINDOW - 1))
        analyze(ShortArray(WINDOW), Scores(Float.NaN, 0f))
        analyze(ShortArray(WINDOW), Scores(.9f, Float.NaN))
        analyze(ShortArray(WINDOW + HOP), Scores(.34f, 0f), Scores(.9f, .9f))
        assertTrue(events.isEmpty())
        assertTrue(clips.isEmpty())
    }

    @Test fun oneClipForGappedEpisodeAndNewClipAfterThreeMisses() {
        val miss = Scores(.1f, .2f)
        analyze(ShortArray(WINDOW + 7 * HOP) { 100 },
            hit, miss, miss, hit, miss, miss, miss, hit)
        assertEquals(3, events.size)
        assertEquals(events[0].episodeStart, events[1].episodeStart)
        assertNotEquals(events[1].episodeStart, events[2].episodeStart)
        assertEquals(listOf(WINDOW, null, WINDOW), clips.map { it?.size })
        assertTrue(events.all { it.end - it.start == HOP.toLong() && it.intensity == Intensity.Light })
    }

    @Test fun longRunHasBoundedClipAndNoDoubleCountingAcrossChunks() {
        val waveform = ShortArray(WINDOW + 19 * HOP) { it.toShort() }
        analyze(waveform, *Array(20) { hit })
        assertEquals(20L * HOP, events.sumOf { it.end - it.start })
        assertEquals(1, events.map { it.episodeStart }.distinct().size)
        assertArrayEquals(waveform.copyOf(69_360), clips.filterNotNull().single())
        assertTrue(events.all { it.intensity == Intensity.Loud })
    }

    @Test fun missingFramesBreakWindowAndEpisodeEvenAcrossShortGap() {
        val detector = Detector({ hit }) { event, clip ->
            events += event
            clips += clip
        }
        detector.push(0, ShortArray(100))
        detector.push(100, ShortArray(WINDOW - 100))
        detector.push(WINDOW + 1L, ShortArray(WINDOW - 1))
        assertEquals(1, events.size)
        detector.push(2L * WINDOW, shortArrayOf(1))
        detector.finish()
        assertEquals(2, clips.filterNotNull().size)
        assertEquals(WINDOW + 1L + CONTEXT, events.last().start)
    }
}
