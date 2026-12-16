package io.github.chsssssss.moneybook.core.util

import io.github.chsssssss.moneybook.core.util.MoneyFormatter.SignStyle
import kotlin.test.Test
import kotlin.test.assertEquals

class MoneyFormatterTest {
    @Test
    fun zero() {
        assertEquals("0원", MoneyFormatter.format(0))
        assertEquals("0원", MoneyFormatter.format(0, SignStyle.ALWAYS))
    }

    @Test
    fun groupsEveryThreeDigits() {
        assertEquals("1원", MoneyFormatter.format(1))
        assertEquals("999원", MoneyFormatter.format(999))
        assertEquals("1,000원", MoneyFormatter.format(1_000))
        assertEquals("12,345원", MoneyFormatter.format(12_345))
        assertEquals("123,456원", MoneyFormatter.format(123_456))
        assertEquals("1,234,567원", MoneyFormatter.format(1_234_567))
    }

    @Test
    fun negativeAmounts() {
        assertEquals("-1,500원", MoneyFormatter.format(-1_500))
        assertEquals("-999원", MoneyFormatter.format(-999))
    }

    @Test
    fun alwaysSignAddsPlusToPositive() {
        assertEquals("+10,000원", MoneyFormatter.format(10_000, SignStyle.ALWAYS))
        assertEquals("-10,000원", MoneyFormatter.format(-10_000, SignStyle.ALWAYS))
    }

    @Test
    fun extremeValues() {
        assertEquals("9,223,372,036,854,775,807원", MoneyFormatter.format(Long.MAX_VALUE))
        assertEquals("-9,223,372,036,854,775,808원", MoneyFormatter.format(Long.MIN_VALUE))
    }

    @Test
    fun formatNumberHasNoUnit() {
        assertEquals("1,234", MoneyFormatter.formatNumber(1_234))
        assertEquals("-1,234", MoneyFormatter.formatNumber(-1_234))
        assertEquals("0", MoneyFormatter.formatNumber(0))
    }
}
