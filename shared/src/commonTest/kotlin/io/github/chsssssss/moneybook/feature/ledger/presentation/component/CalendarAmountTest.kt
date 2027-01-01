package io.github.chsssssss.moneybook.feature.ledger.presentation.component

import kotlin.test.Test
import kotlin.test.assertEquals

class CalendarAmountTest {
    @Test
    fun expenseShowsMinusAndRefundSurplusShowsPlus() {
        assertEquals("-59,000", calendarExpense(59_000))
        assertEquals("+59,000", calendarExpense(-59_000))
        assertEquals("0", calendarExpense(0))
    }

    @Test
    fun dayTotalShowsPlusOnlyForRefundSurplus() {
        assertEquals("59,000원", dayExpense(59_000))
        assertEquals("+59,000원", dayExpense(-59_000))
    }

    @Test
    fun incomeShowsPlus() {
        assertEquals("+3,000", calendarIncome(3_000))
    }
}
