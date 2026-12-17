package io.github.chsssssss.moneybook.core.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LongMathTest {

    @Test
    fun mulDivHandlesProductBeyondLong() {
        assertEquals(Long.MAX_VALUE / 2, LongMath.mulDiv(Long.MAX_VALUE, 2, 4))
        assertEquals(83_333_333_333_333_333L, LongMath.mulDiv(1_000_000_000_000_000_000L, 10_000, 120_000))
    }

    @Test
    fun mulDivFloors() {
        assertEquals(1_728L, LongMath.mulDiv(12_345, 1_400, 10_000))
        assertEquals(0L, LongMath.mulDiv(0, 5, 3))
        assertEquals(3L, LongMath.mulDiv(10, 1, 3))
    }

    @Test
    fun mulDivRejectsOverflowAndBadArguments() {
        assertFailsWith<ArithmeticException> { LongMath.mulDiv(Long.MAX_VALUE, 3, 2) }
        assertFailsWith<IllegalArgumentException> { LongMath.mulDiv(-1, 1, 1) }
        assertFailsWith<IllegalArgumentException> { LongMath.mulDiv(1, 1, 0) }
    }

    @Test
    fun addExactDetectsOverflow() {
        assertEquals(5L, LongMath.addExact(2, 3))
        assertFailsWith<ArithmeticException> { LongMath.addExact(Long.MAX_VALUE, 1) }
        assertFailsWith<ArithmeticException> { LongMath.addExact(Long.MIN_VALUE, -1) }
    }
}
