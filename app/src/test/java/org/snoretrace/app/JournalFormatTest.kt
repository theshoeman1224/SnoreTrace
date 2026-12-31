package org.snoretrace.app

import org.junit.Assert.*
import org.junit.Test
import org.snoretrace.app.domain.*
import java.time.Instant
import java.util.Locale

class JournalFormatTest {
    private val clock = JournalClock(true, Locale.US, 2026)
    private fun session(instant: String) = Session(
        720, startEpochMs = Instant.parse(instant).toEpochMilli(), zone = "America/New_York"
    )

    @Test fun durationBoundariesAndUnits() {
        assertEquals("0 sec", elapsedLabel(0))
        assertEquals("<1 sec", audioLabel(1))
        assertEquals("<1 sec", elapsedLabel(999))
        assertEquals("1 sec", elapsedLabel(1000))
        assertEquals("59 sec", elapsedLabel(59499))
        assertEquals("1 min", elapsedLabel(59500))
        assertEquals("21 min 15 sec", Metric.Duration.display(1274.52))
        assertEquals("1 hr", elapsedLabel(3599999))
        assertEquals("7 hr 43 min", elapsedLabel(27780400))
        assertEquals("8 hr", elapsedLabel(28770000))
        assertEquals("1 min 1 sec", audioLabel(61L * SAMPLE_RATE_HZ))
    }

    @Test fun resultsKeepZeroMissingAndSmallValuesDistinct() {
        assertEquals("Unavailable", null.percentage())
        assertEquals("0%", 0.0.percentage())
        assertEquals("<0.1%", 0.0004.percentage())
        assertEquals(">99.9%", 99.999.percentage())
        assertEquals("100%", 100.0.percentage())
        assertEquals("12.4%", Metric.Share.display(12.38))
        assertEquals("14", Metric.Episodes.display(14.0))
        assertEquals("1.5", Metric.Episodes.display(1.5))
        assertEquals("<0.1", Metric.Episodes.display(0.02))
        assertEquals("0 B", storageLabel(0))
        assertEquals("1.5 KiB", storageLabel(1536))
        assertEquals("512 MiB", storageLabel(BAND_BYTES))
        assertEquals("1 GiB", storageLabel(2 * BAND_BYTES))
    }

    @Test fun reviewHistoryAndTrendsAgreeWithoutChangingFrames() {
        val s = Session(1, elapsedMs = 60000, frames = 768000)
        val hit = Detection(0, 38401, 0, Intensity.Light)
        val n = Night(s, DETECTOR_VERSION, 0, 0, listOf(Episode(listOf(hit))))
        val sample = n.sample()
        assertEquals("5% · 2 sec · 1 episode", sample.summary())
        assertEquals(n.percent.percentage(), Metric.Share.display(Metric.Share.number(sample)))
        assertEquals(audioLabel(n.detected), Metric.Duration.display(Metric.Duration.number(sample)))
        assertEquals(38401L, sample.detected)
        assertTrue(sample.percent!! > 5.0)
    }

    @Test fun localClockUsesRecordedZoneAndShowsYearAcrossMidnight() {
        val s = session("2026-01-01T04:59:30Z").copy(elapsedMs = 120000)
        assertEquals("Dec 31, 2025, 23:59 → Jan 1, 00:01", clock.range(s))
        assertEquals("Dec 31, 2025, 11:59 PM", JournalClock(false, Locale.US, 2026).start(s))
        assertEquals("Jan 1, 00:00:30", clock.event(s, 60L * SAMPLE_RATE_HZ))
    }

    @Test fun changesOfOffsetAndRepeatedHoursRemainUnambiguous() {
        val spring = session("2026-03-08T06:59:00Z").copy(elapsedMs = 120000)
        assertEquals("Mar 8, 01:59 -05:00 → Mar 8, 03:01 -04:00", clock.range(spring))
        val a = session("2026-11-01T05:20:00Z")
        val b = session("2026-11-01T06:20:00Z")
        assertEquals("Nov 1, 01:20 -04:00", clock.start(a))
        assertEquals("Nov 1, 01:20 -05:00", clock.start(b))
    }

    @Test fun onlyCollidingLabelsGainPrecision() {
        val a = session("2026-06-01T06:20:01Z")
        val b = session("2026-06-01T06:20:41Z")
        val c = session("2026-06-01T06:21:41Z")
        val d = session("2026-06-01T06:20:41.900Z")
        val labels = clock.recordingLabels(listOf(a, b, c, d))
        assertEquals(4, labels.values.distinct().size)
        assertEquals("Jun 1, 02:20:01", labels[a.id])
        assertEquals("Jun 1, 02:21", labels[c.id])
    }
}
