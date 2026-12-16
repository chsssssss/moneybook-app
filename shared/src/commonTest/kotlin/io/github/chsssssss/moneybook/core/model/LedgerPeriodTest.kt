package io.github.chsssssss.moneybook.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

class LedgerPeriodTest {
    @Test
    fun startDayOneIsCalendarMonthIncludingLeapFebruary() {
        val feb = LedgerPeriod(YearMonth(2028, 2), 1)
        assertEquals(LocalDate(2028, 2, 1), feb.start)
        assertEquals(LocalDate(2028, 2, 29), feb.endInclusive)
        assertEquals(29, feb.dates().size)
        assertEquals(LocalDate(2027, 2, 28), LedgerPeriod(YearMonth(2027, 2), 1).endInclusive)
    }

    @Test
    fun startDay25SpansIntoNextMonthAndYear() {
        val december = LedgerPeriod(YearMonth(2026, 12), 25)
        assertEquals(LocalDate(2026, 12, 25), december.start)
        assertEquals(LocalDate(2027, 1, 24), december.endInclusive)
        assertTrue(LocalDate(2027, 1, 24) in december)
        assertFalse(LocalDate(2027, 1, 25) in december)
        assertEquals(LedgerPeriod(YearMonth(2027, 1), 25), december.next())
        assertEquals(LedgerPeriod(YearMonth(2026, 11), 25), december.previous())
    }

    @Test
    fun startDay28EndsBeforeNextStartEvenAroundFebruary() {
        val january = LedgerPeriod(YearMonth(2027, 1), 28)
        assertEquals(LocalDate(2027, 2, 27), january.endInclusive)
        val february = january.next()
        assertEquals(LocalDate(2027, 2, 28), february.start)
        assertEquals(LocalDate(2027, 3, 27), february.endInclusive)
    }

    @Test
    fun containingUsesStartingMonthName() {
        assertEquals(YearMonth(2026, 12), LedgerPeriod.containing(LocalDate(2026, 12, 25), 25).name)
        assertEquals(YearMonth(2026, 12), LedgerPeriod.containing(LocalDate(2027, 1, 24), 25).name)
        assertEquals(YearMonth(2027, 1), LedgerPeriod.containing(LocalDate(2027, 1, 25), 25).name)
        assertEquals(YearMonth(2026, 12), LedgerPeriod.containing(LocalDate(2026, 12, 31), 1).name)
        assertEquals(YearMonth(2025, 12), LedgerPeriod.containing(LocalDate(2026, 1, 1), 2).name)
    }

    @Test
    fun consecutivePeriodsCoverEveryDayExactlyOnce() {
        listOf(1, 15, 28).forEach { startDay ->
            var period = LedgerPeriod(YearMonth(2027, 11), startDay)
            repeat(14) {
                val next = period.next()
                assertEquals(period.endInclusive.toEpochDays() + 1, next.start.toEpochDays())
                period = next
            }
        }
    }

    @Test
    fun startDayOutsideOneToTwentyEightIsRejected() {
        assertFailsWith<IllegalArgumentException> { LedgerPeriod(YearMonth(2026, 1), 0) }
        assertFailsWith<IllegalArgumentException> { LedgerPeriod(YearMonth(2026, 1), 29) }
    }
}
