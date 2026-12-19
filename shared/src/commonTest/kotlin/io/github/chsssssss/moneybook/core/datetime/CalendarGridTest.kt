package io.github.chsssssss.moneybook.core.datetime

import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CalendarGridTest {
    @Test
    fun cellsStartOnSundayAndPadToFullWeeks() {
        // 2026-12-01은 화요일 → 앞 빈칸 2개, 31일 + 2 = 33 → 뒤 빈칸 2개
        val cells = CalendarGrid.cells(YearMonth(2026, Month.DECEMBER))
        assertEquals(35, cells.size)
        assertNull(cells[0])
        assertNull(cells[1])
        assertEquals(LocalDate(2026, 12, 1), cells[2])
        assertEquals(LocalDate(2026, 12, 31), cells[32])
        assertNull(cells[34])
    }

    @Test
    fun monthStartingOnSundayHasNoLeadingBlank() {
        // 2026-02-01은 일요일, 28일 → 정확히 4주
        val cells = CalendarGrid.cells(YearMonth(2026, Month.FEBRUARY))
        assertEquals(28, cells.size)
        assertEquals(LocalDate(2026, 2, 1), cells.first())
        assertEquals(LocalDate(2026, 2, 28), cells.last())
    }

    @Test
    fun leapYearFebruaryIncludes29th() {
        val days = CalendarGrid.cells(YearMonth(2028, Month.FEBRUARY)).filterNotNull()
        assertEquals(29, days.size)
        assertEquals(LocalDate(2028, 2, 29), days.last())
    }

    @Test
    fun shiftCrossesYearBoundary() {
        assertEquals(YearMonth(2027, Month.JANUARY), CalendarGrid.shift(YearMonth(2026, Month.DECEMBER), 1))
        assertEquals(YearMonth(2025, Month.DECEMBER), CalendarGrid.shift(YearMonth(2026, Month.JANUARY), -1))
        assertEquals(YearMonth(2025, Month.DECEMBER), CalendarGrid.shift(YearMonth(2026, Month.DECEMBER), -12))
    }
}
