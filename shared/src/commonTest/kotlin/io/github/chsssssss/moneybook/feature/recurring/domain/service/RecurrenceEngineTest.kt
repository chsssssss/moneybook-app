package io.github.chsssssss.moneybook.feature.recurring.domain.service

import io.github.chsssssss.moneybook.feature.recurring.domain.model.Occurrence
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency.DAILY
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency.MONTHLY
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency.WEEKLY
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency.YEARLY
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrencePattern
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrencePatternError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

class RecurrenceEngineTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate(y, m, day)

    private fun dates(pattern: RecurrencePattern, from: LocalDate, to: LocalDate) =
        RecurrenceEngine.occurrencesBetween(pattern, from, to).map { it.date }

    @Test
    fun dailyRepeatsEveryDayAndEveryNDays() {
        val daily = RecurrencePattern(DAILY, 1, d(2026, 12, 30))
        assertEquals(listOf(d(2026, 12, 30), d(2026, 12, 31), d(2027, 1, 1)), dates(daily, d(2026, 12, 1), d(2027, 1, 1)))

        val every3 = RecurrencePattern(DAILY, 3, d(2026, 12, 30))
        assertEquals(listOf(d(2026, 12, 30), d(2027, 1, 2), d(2027, 1, 5)), dates(every3, d(2026, 12, 30), d(2027, 1, 7)))
    }

    @Test
    fun weeklyKeepsStartWeekdayAndInterval() {
        val biweekly = RecurrencePattern(WEEKLY, 2, d(2026, 12, 16))
        val result = RecurrenceEngine.occurrencesBetween(biweekly, d(2026, 12, 17), d(2027, 1, 31))
        assertEquals(listOf(Occurrence(1, d(2026, 12, 30)), Occurrence(2, d(2027, 1, 13)), Occurrence(3, d(2027, 1, 27))), result)
        assertTrue(result.all { it.date.dayOfWeek == DayOfWeek.WEDNESDAY })
    }

    @Test
    fun monthly31stClampsToMonthEndWithoutDrifting() {
        val rent = RecurrencePattern(MONTHLY, 1, d(2027, 1, 31))
        assertEquals(
            listOf(d(2027, 1, 31), d(2027, 2, 28), d(2027, 3, 31), d(2027, 4, 30)),
            dates(rent, d(2027, 1, 1), d(2027, 4, 30)),
        )
        // 윤년 2월은 29일
        assertEquals(d(2028, 2, 29), RecurrenceEngine.dateOf(rent, 13))
    }

    @Test
    fun monthlyIntervalSpansYearBoundary() {
        val quarterly = RecurrencePattern(MONTHLY, 3, d(2026, 11, 30))
        assertEquals(
            listOf(Occurrence(1, d(2027, 2, 28)), Occurrence(2, d(2027, 5, 30)), Occurrence(3, d(2027, 8, 30))),
            RecurrenceEngine.occurrencesBetween(quarterly, d(2027, 1, 1), d(2027, 8, 30)),
        )
    }

    @Test
    fun yearlyLeapDayFallsBackToFeb28InCommonYears() {
        val leap = RecurrencePattern(YEARLY, 1, d(2028, 2, 29))
        assertEquals(
            listOf(d(2028, 2, 29), d(2029, 2, 28), d(2030, 2, 28), d(2031, 2, 28), d(2032, 2, 29)),
            dates(leap, d(2028, 1, 1), d(2032, 12, 31)),
        )
        val everyTwoYears = RecurrencePattern(YEARLY, 2, d(2026, 12, 16))
        assertEquals(listOf(d(2028, 12, 16)), dates(everyTwoYears, d(2027, 1, 1), d(2029, 12, 31)))
    }

    @Test
    fun startAndEndDateBoundTheOccurrences() {
        val pattern = RecurrencePattern(MONTHLY, 1, d(2027, 1, 10), endDate = d(2027, 3, 10))
        // 시작일 이전 범위부터 물어도 시작일부터, 종료일 당일 포함
        assertEquals(listOf(d(2027, 1, 10), d(2027, 2, 10), d(2027, 3, 10)), dates(pattern, d(2026, 1, 1), d(2027, 12, 31)))
        assertEquals(emptyList(), dates(pattern, d(2027, 3, 11), d(2027, 12, 31)))
        assertEquals(emptyList(), dates(pattern, d(2026, 1, 1), d(2027, 1, 9)))
        assertEquals(emptyList(), dates(pattern, d(2027, 2, 1), d(2027, 1, 1)))
    }

    @Test
    fun validationRejectsBadIntervalAndEndBeforeStart() {
        assertEquals(RecurrencePatternError.IntervalOutOfRange, RecurrencePattern.validate(0, d(2027, 1, 1), null))
        assertEquals(RecurrencePatternError.IntervalOutOfRange, RecurrencePattern.validate(100, d(2027, 1, 1), null))
        assertEquals(RecurrencePatternError.EndBeforeStart, RecurrencePattern.validate(1, d(2027, 1, 2), d(2027, 1, 1)))
        assertNull(RecurrencePattern.validate(1, d(2027, 1, 1), d(2027, 1, 1)))
        assertFailsWith<IllegalArgumentException> { RecurrencePattern(DAILY, 1, d(2027, 1, 2), d(2027, 1, 1)) }
        assertFailsWith<IllegalArgumentException> { RecurrenceEngine.dateOf(RecurrencePattern(DAILY, 1, d(2027, 1, 1)), -1) }
    }

    @Test
    fun sameIndexAlwaysMapsToSameDateAcrossOverlappingQueries() {
        val pattern = RecurrencePattern(MONTHLY, 1, d(2027, 1, 31))
        val first = RecurrenceEngine.occurrencesBetween(pattern, d(2027, 1, 1), d(2027, 6, 30))
        val second = RecurrenceEngine.occurrencesBetween(pattern, d(2027, 3, 15), d(2027, 12, 31))
        val overlap = second.filter { it.date <= d(2027, 6, 30) }
        assertEquals(first.filter { it.date >= d(2027, 3, 15) }, overlap)
        assertEquals((0..11).toList(), (first + second).map { it.index }.distinct())
    }

    @Test
    fun indicesAreConsecutiveAndDatesStrictlyIncrease() {
        val patterns = listOf(
            RecurrencePattern(DAILY, 5, d(2027, 2, 27)),
            RecurrencePattern(WEEKLY, 3, d(2028, 2, 29)),
            RecurrencePattern(MONTHLY, 1, d(2027, 1, 29)),
            RecurrencePattern(MONTHLY, 7, d(2027, 5, 31)),
            RecurrencePattern(YEARLY, 1, d(2028, 2, 29)),
        )
        for (pattern in patterns) {
            val all = RecurrenceEngine.occurrencesBetween(pattern, pattern.startDate, d(2040, 12, 31))
            assertEquals((0 until all.size).toList(), all.map { it.index }, "$pattern")
            assertTrue(all.zipWithNext().all { (a, b) -> a.date < b.date }, "$pattern")
            // 임의 시작점에서 물어도 전체 목록의 일부와 같다
            val mid = d(2033, 7, 15)
            assertEquals(all.filter { it.date >= mid }, RecurrenceEngine.occurrencesBetween(pattern, mid, d(2040, 12, 31)), "$pattern")
        }
    }

    @Test
    fun nextOccurrenceIncludesSameDayAndStopsAfterEnd() {
        val pattern = RecurrencePattern(MONTHLY, 1, d(2027, 1, 25), endDate = d(2027, 3, 1))
        assertEquals(Occurrence(0, d(2027, 1, 25)), RecurrenceEngine.nextOccurrence(pattern, d(2026, 12, 16)))
        assertEquals(Occurrence(1, d(2027, 2, 25)), RecurrenceEngine.nextOccurrence(pattern, d(2027, 2, 25)))
        assertNull(RecurrenceEngine.nextOccurrence(pattern, d(2027, 2, 26)))
    }

    @Test
    fun materializationWindowCoversThisMonthAndTwelveMore() {
        assertEquals(d(2026, 12, 1)..d(2027, 12, 31), RecurrenceEngine.materializationWindow(d(2026, 12, 16)))
        assertEquals(d(2027, 1, 1)..d(2028, 1, 31), RecurrenceEngine.materializationWindow(d(2027, 1, 31)))
        assertEquals(d(2027, 3, 1)..d(2028, 3, 31), RecurrenceEngine.materializationWindow(d(2027, 3, 1)))
    }

    @Test
    fun nextDatesStartFromTodayAndStopAtEndDate() {
        val monthly = RecurrencePattern(MONTHLY, 1, LocalDate(2026, 12, 31))
        assertEquals(
            listOf(LocalDate(2027, 1, 31), LocalDate(2027, 2, 28), LocalDate(2027, 3, 31)),
            RecurrenceEngine.nextDates(monthly, LocalDate(2027, 1, 1), 3),
        )
        val ending = monthly.copy(endDate = LocalDate(2027, 2, 28))
        assertEquals(listOf(LocalDate(2027, 2, 28)), RecurrenceEngine.nextDates(ending, LocalDate(2027, 2, 1), 3))
        assertEquals(emptyList(), RecurrenceEngine.nextDates(ending, LocalDate(2027, 3, 1), 3))
    }
}
