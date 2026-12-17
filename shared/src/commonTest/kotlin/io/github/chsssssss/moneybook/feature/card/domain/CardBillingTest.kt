package io.github.chsssssss.moneybook.feature.card.domain

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.feature.card.domain.model.BillingCycle
import io.github.chsssssss.moneybook.feature.card.domain.service.CardBillingCalculator
import io.github.chsssssss.moneybook.feature.card.domain.service.PlannedCardSpend
import io.github.chsssssss.moneybook.testing.LedgerFixtures.cardPayment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CardBillingTest {
    private val card = "sample-card"
    private val credit = PaymentMethod.CreditCard(card)

    @Test
    fun calendarMonthCycleIsBilledNextMonth() {
        val period = BillingCycle(startDay = 1, paymentDay = 14).periodContaining(LocalDate(2026, 12, 17))

        assertEquals(LocalDate(2026, 12, 1), period.start)
        assertEquals(LocalDate(2026, 12, 31), period.endInclusive)
        assertEquals(LocalDate(2027, 1, 14), period.paymentDate)
    }

    @Test
    fun midMonthCycleIsBilledInEndMonthWhenPaymentDayIsLater() {
        val cycle = BillingCycle(startDay = 13, paymentDay = 25)

        val period = cycle.periodContaining(LocalDate(2026, 12, 5))

        assertEquals(LocalDate(2026, 11, 13), period.start)
        assertEquals(LocalDate(2026, 12, 12), period.endInclusive)
        assertEquals(LocalDate(2026, 12, 25), period.paymentDate)
    }

    @Test
    fun paymentDayClampsToMonthEnd() {
        val cycle = BillingCycle(startDay = 1, paymentDay = 31)

        assertEquals(LocalDate(2027, 2, 28), cycle.periodContaining(LocalDate(2027, 1, 10)).paymentDate)
        assertEquals(LocalDate(2028, 2, 29), cycle.periodContaining(LocalDate(2028, 1, 10)).paymentDate)
    }

    @Test
    fun nextBilledPeriodPrefersClosedUnpaidPeriod() {
        val cycle = BillingCycle(startDay = 1, paymentDay = 14)

        assertEquals(LocalDate(2026, 11, 1), cycle.nextBilledPeriod(LocalDate(2026, 12, 10)).start)
        assertEquals(LocalDate(2026, 11, 1), cycle.nextBilledPeriod(LocalDate(2026, 12, 14)).start)
        assertEquals(LocalDate(2026, 12, 1), cycle.nextBilledPeriod(LocalDate(2026, 12, 15)).start)
    }

    @Test
    fun previousAndNextPeriodsAreContiguous() {
        val period = BillingCycle(startDay = 13, paymentDay = 25).periodContaining(LocalDate(2026, 12, 20))

        assertEquals(LocalDate(2026, 12, 12), period.previous().endInclusive)
        assertEquals(LocalDate(2027, 1, 13), period.next().start)
    }

    @Test
    fun statementSumsCreditSpendMinusRefundsAndIgnoresPayments() {
        val cycle = BillingCycle(startDay = 1, paymentDay = 14)
        val period = cycle.periodContaining(LocalDate(2026, 12, 1))
        val spend = expense(credit, 50_000, LocalDate(2026, 12, 3))
        val novSpend = expense(credit, 70_000, LocalDate(2026, 11, 30))
        val transactions = listOf(
            spend,
            novSpend,
            refund(spend, 10_000, LocalDate(2026, 12, 4)),
            refund(novSpend, 20_000, LocalDate(2026, 12, 5)),
            expense(PaymentMethod.CheckCard(card, "bank"), 9_000, LocalDate(2026, 12, 6)),
            expense(PaymentMethod.CreditCard("other"), 8_000, LocalDate(2026, 12, 7)),
            cardPayment("bank", card, 70_000, LocalDate(2026, 12, 14)),
        )

        val statement = CardBillingCalculator.statement(
            card,
            period,
            transactions,
            planned = listOf(PlannedCardSpend("s1", LocalDate(2026, 12, 20), 13_900), PlannedCardSpend("s2", LocalDate(2027, 1, 1), 1_000)),
        )

        assertEquals(20_000, statement.confirmedAmount)
        assertEquals(13_900, statement.scheduledAmount)
        assertEquals(33_900, statement.expectedAmount)
    }

    @Test
    fun cycleRejectsOutOfRangeDays() {
        assertFailsWith<IllegalArgumentException> { BillingCycle(startDay = 29, paymentDay = 1) }
        assertFailsWith<IllegalArgumentException> { BillingCycle(startDay = 1, paymentDay = 32) }
    }
}
