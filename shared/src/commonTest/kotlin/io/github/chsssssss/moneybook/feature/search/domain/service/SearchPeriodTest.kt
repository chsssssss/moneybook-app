package io.github.chsssssss.moneybook.feature.search.domain.service

import io.github.chsssssss.moneybook.feature.search.domain.model.SearchPeriod
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

class SearchPeriodTest {
    private val today = LocalDate(2027, 1, 10)

    @Test
    fun rangesFollowLedgerMonths() {
        assertNull(SearchPeriod.ALL.range(today, 1))
        assertEquals(LocalDate(2027, 1, 1)..LocalDate(2027, 1, 31), SearchPeriod.THIS_MONTH.range(today, 1))
        assertEquals(LocalDate(2026, 11, 1)..LocalDate(2027, 1, 31), SearchPeriod.LAST_3_MONTHS.range(today, 1))
        assertEquals(LocalDate(2027, 1, 1)..LocalDate(2027, 12, 31), SearchPeriod.THIS_YEAR.range(today, 1))
    }

    @Test
    fun customStartDayShiftsToPreviousYearName() {
        // 1월 10일은 시작일 25일 기준으로 2026년 12월 기간(12/25 ~ 1/24)이다.
        assertEquals(LocalDate(2026, 12, 25)..LocalDate(2027, 1, 24), SearchPeriod.THIS_MONTH.range(today, 25))
        assertEquals(LocalDate(2026, 1, 25)..LocalDate(2027, 1, 24), SearchPeriod.THIS_YEAR.range(today, 25))
    }
}
