package io.github.chsssssss.moneybook.core.util

import kotlin.test.Test
import kotlin.test.assertEquals

class PercentFormatterTest {
    @Test
    fun truncatesToOneDecimal() {
        assertEquals("33.3%", PercentFormatter.format(3_333))
        assertEquals("100.0%", PercentFormatter.format(10_000))
        assertEquals("0.0%", PercentFormatter.format(9))
    }

    @Test
    fun signs() {
        assertEquals("-25.5%", PercentFormatter.format(-2_559))
        assertEquals("+12.0%", PercentFormatter.format(1_200, MoneyFormatter.SignStyle.ALWAYS))
        assertEquals("0.0%", PercentFormatter.format(0, MoneyFormatter.SignStyle.ALWAYS))
        assertEquals("-21474836.4%", PercentFormatter.format(Int.MIN_VALUE))
    }
}
