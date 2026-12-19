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

    @Test
    fun koreanUnitsSkipEmptyGroups() {
        assertEquals("0원", MoneyFormatter.formatKorean(0))
        assertEquals("9,999원", MoneyFormatter.formatKorean(9_999))
        assertEquals("1만원", MoneyFormatter.formatKorean(10_000))
        assertEquals("1만 2,000원", MoneyFormatter.formatKorean(12_000))
        assertEquals("320만원", MoneyFormatter.formatKorean(3_200_000))
        assertEquals("1억 2,345만 6,789원", MoneyFormatter.formatKorean(123_456_789))
        assertEquals("1억 5원", MoneyFormatter.formatKorean(100_000_005))
        assertEquals("1조원", MoneyFormatter.formatKorean(1_000_000_000_000))
    }

    @Test
    fun koreanUnitsHandleNegativeAndExtremes() {
        assertEquals("-1만 500원", MoneyFormatter.formatKorean(-10_500))
        assertEquals("922경 3,372조 368억 5,477만 5,807원", MoneyFormatter.formatKorean(Long.MAX_VALUE))
        assertEquals("-922경 3,372조 368억 5,477만 5,808원", MoneyFormatter.formatKorean(Long.MIN_VALUE))
    }

    @Test
    fun compactKeepsSmallAmountsAndShortensFromOneMillion() {
        assertEquals("980,000", MoneyFormatter.formatCompact(980_000))
        assertEquals("999,999", MoneyFormatter.formatCompact(999_999))
        assertEquals("100만", MoneyFormatter.formatCompact(1_000_000))
        assertEquals("300만", MoneyFormatter.formatCompact(3_000_000))
        assertEquals("1,234만", MoneyFormatter.formatCompact(12_345_678))
        assertEquals("-250만", MoneyFormatter.formatCompact(-2_509_999))
        assertEquals("0", MoneyFormatter.formatCompact(0))
    }
}
