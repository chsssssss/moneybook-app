package io.github.chsssssss.moneybook.feature.recurring.domain.service

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrencePattern
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringRule
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringTarget
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RuleStatus
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.datetime.LocalDate

class RecurringCostTest {
    private val today = LocalDate(2026, 12, 17)

    private fun rule(
        frequency: RecurrenceFrequency,
        amount: Long,
        interval: Int = 1,
        start: LocalDate = LocalDate(2026, 12, 20),
        end: LocalDate? = null,
        status: RuleStatus = RuleStatus.ACTIVE,
    ) = RecurringRule(
        id = "r",
        name = "구독",
        kind = RecurringKind.SUBSCRIPTION,
        target = RecurringTarget.Expense(PaymentMethod.Account("bank"), "c"),
        amount = amount,
        isVariableAmount = false,
        pattern = RecurrencePattern(frequency, interval, start, end),
        autoConfirm = false,
        status = status,
        createdAt = T0,
        updatedAt = T0,
    )

    @Test
    fun monthlyAndYearlyCountActualOccurrencesInNextYear() {
        assertEquals(12 * 13_900L, RecurringCost.annual(rule(RecurrenceFrequency.MONTHLY, 13_900), today))
        assertEquals(99_000L, RecurringCost.annual(rule(RecurrenceFrequency.YEARLY, 99_000), today))
        assertEquals(6 * 10_000L, RecurringCost.annual(rule(RecurrenceFrequency.MONTHLY, 10_000, interval = 2), today))
    }

    @Test
    fun weeklyCountsOccurrencesNotFixedFiftyTwo() {
        // 2026-12-20(일)부터 1년 안의 일요일: 2027-12-12까지 52회
        assertEquals(52 * 5_000L, RecurringCost.annual(rule(RecurrenceFrequency.WEEKLY, 5_000), today))
        assertEquals(21_667L, RecurringCost.monthly(260_000))
    }

    @Test
    fun endDateAndInactiveRulesReduceCost() {
        assertEquals(3 * 13_900L, RecurringCost.annual(rule(RecurrenceFrequency.MONTHLY, 13_900, end = LocalDate(2027, 2, 28)), today))
        assertEquals(0L, RecurringCost.annual(rule(RecurrenceFrequency.MONTHLY, 13_900, status = RuleStatus.PAUSED), today))
        assertEquals(0L, RecurringCost.annual(rule(RecurrenceFrequency.MONTHLY, 13_900, status = RuleStatus.ENDED), today))
    }

    @Test
    fun monthlyRoundsHalfUp() {
        assertEquals(8_250L, RecurringCost.monthly(99_000))
        assertEquals(1L, RecurringCost.monthly(6))
        assertEquals(0L, RecurringCost.monthly(5))
        assertFailsWith<IllegalArgumentException> { RecurringCost.monthly(-1) }
    }
}
