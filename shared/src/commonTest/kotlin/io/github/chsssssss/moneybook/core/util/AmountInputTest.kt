package io.github.chsssssss.moneybook.core.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AmountInputTest {
    @Test
    fun parsesDigitsAndIgnoresCommas() {
        assertEquals(0L, AmountInput.parse("0"))
        assertEquals(1_234_567L, AmountInput.parse("1,234,567"))
    }

    @Test
    fun rejectsEmptySignAndNonDigits() {
        assertNull(AmountInput.parse(""))
        assertNull(AmountInput.parse("-100"))
        assertNull(AmountInput.parse("12.5"))
        assertNull(AmountInput.parse("1 000"))
    }

    @Test
    fun maxDigitsBoundary() {
        assertEquals(999_999_999_999_999L, AmountInput.parse("9".repeat(AmountInput.MAX_DIGITS)))
        assertNull(AmountInput.parse("1" + "0".repeat(AmountInput.MAX_DIGITS)))
    }

    @Test
    fun sanitizeKeepsDigitsDropsLeadingZerosAndTruncates() {
        assertEquals("1234", AmountInput.sanitize("-1,234원"))
        assertEquals("5", AmountInput.sanitize("0005"))
        assertEquals("", AmountInput.sanitize("000"))
        assertEquals(AmountInput.MAX_DIGITS, AmountInput.sanitize("1".repeat(20)).length)
    }
}
