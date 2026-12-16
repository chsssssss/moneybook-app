package io.github.chsssssss.moneybook.core.datetime

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class UtcDateMillisTest {
    @Test
    fun roundTripsDatesIncludingLeapDayAndBeforeEpoch() {
        listOf(LocalDate(2028, 2, 29), LocalDate(1970, 1, 1), LocalDate(1969, 12, 31), LocalDate(2026, 12, 31)).forEach {
            assertEquals(it, UtcDateMillis.toDate(UtcDateMillis.fromDate(it)))
        }
    }

    @Test
    fun anyMillisWithinDayMapsToThatDay() {
        val start = UtcDateMillis.fromDate(LocalDate(2026, 12, 16))
        assertEquals(LocalDate(2026, 12, 16), UtcDateMillis.toDate(start + 86_399_999))
        assertEquals(LocalDate(1969, 12, 31), UtcDateMillis.toDate(-1))
    }
}
