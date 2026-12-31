package org.snoretrace.app.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class NightTest {
    private val session = Session(1, elapsedMs = 60000, frames = 768000)
    private val a = Episode(listOf(Detection(80000, 95360, 80000, Intensity.Light)))
    private val b = Episode(listOf(Detection(320000, 343040, 320000, Intensity.Loud)))
    private val night = Night(session, DETECTOR_VERSION, 0, 1, listOf(a, b))

    @Test fun correctionsAndCoverage() {
        assertEquals(12000L, session.gapMs)
        assertEquals("2.40 s", seconds(night.detected))
        assertEquals("1.44 s", seconds(night.longest!!))
        assertEquals("5.00%", night.percent.percentage())
        val flagged = night.copy(episodes = listOf(a, b.copy(excluded = true)))
        assertEquals("2.00%", flagged.percent.percentage())
        val empty = flagged.copy(episodes = flagged.episodes.map { it.copy(excluded = true) })
        assertEquals("0.00%", empty.percent.percentage())
        assertNull(empty.longest)
        assertEquals(night, empty.copy(episodes = empty.episodes.map { it.copy(excluded = false) }))
        assertNull(night.copy(session = session.copy(frames = 0)).percent)
        assertNull(night.copy(detector = null).percent)
        assertEquals("3.46%", 3.456.percentage())
    }

    @Test fun overlapAndEpisodeMiss() {
        val first = Detection(0, HOP.toLong(), 0, Intensity.Light)
        val hits = listOf(first, first.copy(start = 4), first.copy(start = HOP * 2L, end = HOP * 3L))
        val n = night.copy(episodes = listOf(Episode(hits)))
        assertEquals("0.96 s", seconds(n.detected))
        assertEquals("1.44 s", seconds(n.longest!!))
    }

    @Test fun recordedZoneAndMidnight() {
        fun later(date: String) = session.copy(startEpochMs = Instant.parse(date).toEpochMilli(),
            zone = "America/New_York").timeAt(60L * SAMPLE_RATE_HZ)
        assertEquals(2, later("2026-01-02T04:59:30Z").dayOfMonth)
        assertEquals(3, later("2026-03-08T06:59:30Z").hour)
        assertEquals(1, later("2026-11-01T05:59:30Z").hour)
        assertEquals(-18000, later("2026-11-01T05:59:30Z").offset.totalSeconds)
    }
}
