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

    @Test
    fun keypadAppendAndBackspace() {
        assertEquals("1", AmountInput.append("", "1"))
        assertEquals("", AmountInput.append("", "0"))
        assertEquals("", AmountInput.append("", "00"))
        assertEquals("500", AmountInput.append("5", "00"))
        assertEquals("50", AmountInput.backspace("500"))
        assertEquals("", AmountInput.backspace(""))
    }

    @Test
    fun keypadIgnoresInputBeyondMaxDigits() {
        val full = "9".repeat(AmountInput.MAX_DIGITS)
        assertEquals(full, AmountInput.append(full, "1"))
        val almost = "9".repeat(AmountInput.MAX_DIGITS - 1)
        assertEquals(almost, AmountInput.append(almost, "00"))
        assertEquals(almost + "0", AmountInput.append(almost, "0"))
    }

    @Test
    fun sanitizeCanKeepSingleZero() {
        assertEquals("0", AmountInput.sanitize("000", keepZero = true))
        assertEquals("", AmountInput.sanitize("", keepZero = true))
        assertEquals("12", AmountInput.sanitize("012", keepZero = true))
    }

    @Test
    fun quickAddAddsToCurrentAmount() {
        assertEquals("10000", AmountInput.add("", 10_000))
        assertEquals("62000", AmountInput.add("12000", 50_000))
        assertEquals("1000000", AmountInput.add("0", 1_000_000))
        assertEquals("12", AmountInput.add("12", 0))
    }

    @Test
    fun quickAddIgnoredBeyondMaxDigits() {
        val full = "9".repeat(AmountInput.MAX_DIGITS)
        assertEquals(full, AmountInput.add(full, 10_000))
        val nearlyFull = "9".repeat(AmountInput.MAX_DIGITS - 1) + "0"
        assertEquals("9".repeat(AmountInput.MAX_DIGITS), AmountInput.add(nearlyFull, 9))
    }

    @Test
    fun replacingAppendStartsOver() {
        assertEquals("7", AmountInput.append("12000", "7", replaces = true))
        assertEquals("120000", AmountInput.append("12000", "0", replaces = true)) // 0은 지우지 않고 붙인다
        assertEquals("", AmountInput.append("", "00", replaces = true))
    }
}
