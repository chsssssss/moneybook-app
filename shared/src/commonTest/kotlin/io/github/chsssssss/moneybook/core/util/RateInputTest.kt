package io.github.chsssssss.moneybook.core.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RateInputTest {

    @Test
    fun parsesPercentToBasisPoints() {
        assertEquals(350, RateInput.parseBp("3.5"))
        assertEquals(1200, RateInput.parseBp("12"))
        assertEquals(305, RateInput.parseBp("3.05"))
        assertEquals(50, RateInput.parseBp(".5"))
        assertEquals(300, RateInput.parseBp("3."))
        assertEquals(0, RateInput.parseBp("0"))
        assertEquals(10_000, RateInput.parseBp("100"))
    }

    @Test
    fun rejectsMalformedRates() {
        assertNull(RateInput.parseBp(""))
        assertNull(RateInput.parseBp("."))
        assertNull(RateInput.parseBp("3.555"))
        assertNull(RateInput.parseBp("1.2.3"))
        assertNull(RateInput.parseBp("1000"))
        assertNull(RateInput.parseBp("-1"))
    }

    @Test
    fun sanitizeKeepsDigitsAndFirstDot() {
        assertEquals("3.55", RateInput.sanitize("3.555"))
        assertEquals("12.51", RateInput.sanitize("1a2.5.1"))
        assertEquals("123", RateInput.sanitize("12345"))
    }

    @Test
    fun formatRoundTrips() {
        assertEquals("3.5", RateInput.format(350))
        assertEquals("3.05", RateInput.format(305))
        assertEquals("12", RateInput.format(1200))
        listOf(0, 1, 50, 305, 350, 1200, 10_000).forEach { assertEquals(it, RateInput.parseBp(RateInput.format(it))) }
    }
}
