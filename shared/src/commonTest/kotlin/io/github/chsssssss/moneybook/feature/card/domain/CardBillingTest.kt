package io.github.chsssssss.moneybook.feature.card.domain

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.card.domain.model.BillingCycle
import io.github.chsssssss.moneybook.feature.card.domain.model.BillingStatement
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

    /** 이용기간 11/22~12/21, 결제일 1/5. 오늘은 12/23. */
    private fun upcoming(vararg transactions: Transaction, planned: List<PlannedCardSpend> = emptyList()): BillingStatement {
        val today = LocalDate(2026, 12, 23)
        val period = BillingCycle(startDay = 22, paymentDay = 5).nextBilledPeriod(today)
        return CardBillingCalculator.upcomingStatement(card, period, transactions.toList(), planned, today)
    }

    private fun pay(amount: Long, month: Int, day: Int) = cardPayment("bank", card, amount, LocalDate(2026, month, day))

    @Test
    fun upcomingStatementSubtractsPaymentAfterPeriodEnd() {
        val billed = expense(credit, 115_550, LocalDate(2026, 12, 21))
        val nextPeriod = expense(credit, 36_600, LocalDate(2026, 12, 22))

        assertEquals(115_550, upcoming(billed, nextPeriod).expectedAmount)
        assertEquals(0, upcoming(billed, nextPeriod).paidAmount)

        val partial = upcoming(billed, nextPeriod, pay(15_550, 12, 22))
        assertEquals(100_000, partial.expectedAmount)
        assertEquals(15_550, partial.paidAmount)
        assertEquals(115_550, partial.confirmedAmount)

        assertEquals(0, upcoming(billed, nextPeriod, pay(115_550, 12, 23)).expectedAmount)
    }

    @Test
    fun upcomingStatementNeverGoesBelowZeroAndKeepsPlanned() {
        val billed = expense(credit, 50_000, LocalDate(2026, 12, 1))
        val overpaid = upcoming(billed, pay(60_000, 12, 23), planned = listOf(PlannedCardSpend("s", LocalDate(2026, 12, 10), 13_900)))

        assertEquals(50_000, overpaid.paidAmount)
        assertEquals(13_900, overpaid.expectedAmount)
    }

    @Test
    fun paymentInsidePeriodOnlyCapsAtUnpaidAmount() {
        val earlier = expense(credit, 70_000, LocalDate(2026, 11, 5))
        val billed = expense(credit, 50_000, LocalDate(2026, 12, 1))

        // 이용기간 마지막 날 낸 돈은 지난 청구분이다.
        assertEquals(50_000, upcoming(earlier, billed, pay(70_000, 12, 21)).expectedAmount)
        // 지난 청구분보다 30,000원 더 냈으면 미상환 20,000원만 남는다.
        assertEquals(20_000, upcoming(earlier, billed, pay(100_000, 12, 21)).expectedAmount)
    }

    @Test
    fun upcomingStatementIgnoresOtherCardsAndKeepsRefundSurplus() {
        val billed = expense(credit, 50_000, LocalDate(2026, 12, 1))
        assertEquals(50_000, upcoming(billed, cardPayment("bank", "other", 50_000, LocalDate(2026, 12, 23))).expectedAmount)

        val old = expense(credit, 30_000, LocalDate(2026, 11, 1))
        val refunded = upcoming(old, refund(old, 30_000, LocalDate(2026, 12, 1)), pay(10_000, 12, 23))
        assertEquals(-30_000, refunded.expectedAmount)
        assertEquals(0, refunded.paidAmount)
    }

    @Test
    fun cycleRejectsOutOfRangeDays() {
        assertFailsWith<IllegalArgumentException> { BillingCycle(startDay = 29, paymentDay = 1) }
        assertFailsWith<IllegalArgumentException> { BillingCycle(startDay = 1, paymentDay = 32) }
    }
}
