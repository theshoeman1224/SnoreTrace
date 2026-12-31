package org.snoretrace.app.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class LifestyleTest {
    private val choice = Factor("custom", "Routine", Kind.Choice, listOf("A","B"), "A")

    @Test fun validationAndSnapshots() {
        assertFalse(builtIns.first().copy(value = "-1").valid())
        assertTrue(builtIns.first().copy(value = "0.5").valid())
        assertFalse(choice.copy(value = "C").valid())
        assertFalse(choice.copy(options = listOf("A","A")).valid())
        assertFalse(Factor("n","Count",Kind.Number, value = "NaN").valid())
        assertFalse(Factor("x","Walk",Kind.YesNo, value = "Maybe").valid())
        assertFalse(Factor("x","Walk",Kind.Text, value = "a".repeat(257)).valid())
        val original = Entry(builtIns + choice).snapshot()
        val changed = choice.copy(label = "Other", archived = true)
        assertEquals(builtIns, Entry(builtIns + changed).snapshot().factors)
        assertEquals(choice, original.factors.last())
    }

    @Test fun boundariesCorrectionsAndGroups() {
        val day = LocalDate.of(2026, 1, 1)
        fun sample(offset: Long, flagged: Boolean = false) = Night(
            Session(1, zone = "UTC", startEpochMs = day.plusDays(offset).toEpochDay() * 86400000,
                elapsedMs = 10000, frames = 160000), DETECTOR_VERSION, 0, 0,
            listOf(Episode(listOf(Detection(0,16000,0,Intensity.Light)), flagged)),
            factors = if (offset == 0L) listOf(choice) else emptyList()).sample()
        val week = listOf(sample(-7), sample(-6), sample(0), sample(0,true), sample(1)).range(day,7)
        assertEquals(3, week.size)
        assertEquals(1, week.count { it.value("custom") == null })
        assertEquals(5.0, week.filter { it.value("custom") == "A" }.map(Metric.Share::number).average(), 0.0)
        assertTrue(week.range(day.minusYears(1),7).isEmpty())
    }
}
