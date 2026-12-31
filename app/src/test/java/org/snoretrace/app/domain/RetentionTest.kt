package org.snoretrace.app.domain

import org.junit.Assert.*
import org.junit.Test

class RetentionTest {
    @Test fun independentExpiryWithPolicyChanges() {
        val p = RetentionPolicy()
        assertEquals(Expiry.Keep, p.expiry(1, DAY_MS * 7))
        assertEquals(Expiry.Audio, p.expiry(0, DAY_MS * 7))
        assertEquals(Expiry.Session, p.expiry(0, DAY_MS * 365))
        assertEquals(Expiry.Keep, RetentionPolicy(0, 0).expiry(0, DAY_MS * 999))
        assertEquals(Expiry.Session, RetentionPolicy(30, 7).expiry(0, DAY_MS * 7))
    }

    @Test fun warningsPersistUntilSeenAndRearm() {
        val below = Storage().measured(BAND_BYTES - 1)
        assertFalse(below.warn)
        val first = below.measured(BAND_BYTES)
        assertTrue(first.warn)
        assertTrue(first.measured(BAND_BYTES + 1).warn)
        val seen = first.copy(warn = false).measured(BAND_BYTES + 1)
        assertFalse(seen.warn)
        assertTrue(seen.measured(BAND_BYTES * 4).warn)
        assertTrue(seen.measured(0).measured(BAND_BYTES).warn)
    }

    @Test fun quotesCommasLineBreaksAndSpreadsheetFormula() {
        assertEquals("\"a,\"\"\nb\",\"'=2\",\"\"\r\n", csvRow(listOf("a,\"\nb", "=2", null)))
    }
}
