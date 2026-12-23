package io.github.chsssssss.moneybook.core.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AmountFitterTest {
    private fun fit(amount: Long, width: Float, fontScale: Float = 1f) =
        fitAmount(amount, widthDp = width, maxSp = 22f, minSp = 14f, fontScale = fontScale)

    @Test
    fun shortAmountUsesTheLargestSize() {
        assertEquals(FittedAmount("0원", 22f), fit(0, 140f))
        assertEquals(FittedAmount("23,000원", 22f), fit(23_000, 140f))
    }

    @Test
    fun longAmountShrinksButKeepsEveryDigit() {
        val fitted = fit(123_456_789, 140f)
        assertEquals("123,456,789원", fitted.text)
        assertTrue(fitted.sizeSp in 14f..21.9f)
    }

    @Test
    fun amountThatWouldBeTooSmallIsWrittenInManUnits() {
        assertEquals("12,345만원", fit(123_456_789, 90f).text)
        assertEquals("-12,345만원", fit(-123_456_789, 90f).text)
    }

    @Test
    fun largerFontScaleGivesSmallerSpSize() {
        val normal = fit(12_345_678, 140f)
        val large = fit(12_345_678, 140f, fontScale = 1.3f)
        assertEquals(normal.text, large.text)
        assertTrue(large.sizeSp < normal.sizeSp)
    }

    @Test
    fun extremeAmountStillHasAPositiveSize() {
        assertTrue(fit(Long.MIN_VALUE, 90f).sizeSp > 0f)
        assertTrue(fit(1, 0f).sizeSp > 0f)
    }
}
