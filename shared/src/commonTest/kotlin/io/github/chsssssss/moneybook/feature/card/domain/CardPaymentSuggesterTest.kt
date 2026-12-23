package io.github.chsssssss.moneybook.feature.card.domain

import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.card.domain.model.BillingCycle
import io.github.chsssssss.moneybook.feature.card.domain.model.UserCard
import io.github.chsssssss.moneybook.feature.card.domain.service.CardPaymentSuggester
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.cardPayment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 상환 제안(ACCOUNTING_RULES 5.5). 이용기간 1일~말일, 결제일 14일인 가상 카드. */
class CardPaymentSuggesterTest {
    private val credit = PaymentMethod.CreditCard("card")
    private val november = LocalDate(2026, 11, 1)..LocalDate(2026, 11, 30)
    private val december = LocalDate(2026, 12, 1)..LocalDate(2026, 12, 31)

    private fun card(cycle: BillingCycle? = BillingCycle(startDay = 1, paymentDay = 14)) =
        UserCard("card", "가상 카드", CardKind.CREDIT, "bank", cycle, null, true, 0, T0, T0)

    private fun suggest(today: LocalDate, vararg transactions: Transaction, card: UserCard = card()) =
        CardPaymentSuggester.suggest(card, transactions.toList(), today)

    private fun spend(amount: Long, month: Int, day: Int) = expense(credit, amount, LocalDate(2026, month, day))
    private fun pay(amount: Long, month: Int, day: Int) = cardPayment("bank", "card", amount, LocalDate(2026, month, day))

    @Test
    fun suggestsLastClosedPeriodWithBoundaryDays() {
        val result = suggest(
            LocalDate(2026, 12, 10),
            spend(1_000, 10, 31), spend(20_000, 11, 1), spend(30_000, 11, 30), spend(4_000, 12, 1),
        )

        assertEquals(50_000L, result.amount)
        assertEquals(november, result.billedPeriod)
        assertEquals(LocalDate(2026, 12, 10), result.date) // 결제일 전이면 오늘
        assertEquals("bank", result.accountId)
        assertEquals(55_000L, result.unpaidAmount)
    }

    @Test
    fun dateIsPaymentDayOnceItHasPassed() {
        val transaction = spend(50_000, 11, 5)

        assertEquals(LocalDate(2026, 12, 13), suggest(LocalDate(2026, 12, 13), transaction).date)
        assertEquals(LocalDate(2026, 12, 14), suggest(LocalDate(2026, 12, 14), transaction).date)
        assertEquals(LocalDate(2026, 12, 14), suggest(LocalDate(2026, 12, 31), transaction).date)
    }

    @Test
    fun subtractsPartialPaymentAndRefundOfClosedPeriod() {
        val spent = spend(50_000, 11, 5)
        val result = suggest(LocalDate(2026, 12, 16), spent, refund(spent, 10_000, LocalDate(2026, 11, 20)), pay(15_000, 12, 14))

        assertEquals(25_000L, result.amount)
        assertEquals(november, result.billedPeriod)
    }

    @Test
    fun paymentOnLastDayOfClosedPeriodBelongsToEarlierBill() {
        val result = suggest(LocalDate(2026, 12, 10), spend(70_000, 10, 5), spend(50_000, 11, 5), pay(70_000, 11, 30))

        assertEquals(50_000L, result.amount)
    }

    @Test
    fun suggestsCurrentPeriodWhenClosedOneIsPaid() {
        val result = suggest(LocalDate(2026, 12, 16), spend(50_000, 11, 5), pay(50_000, 12, 14), spend(8_000, 12, 15))

        assertEquals(8_000L, result.amount)
        assertEquals(december, result.billedPeriod)
        assertEquals(LocalDate(2026, 12, 16), result.date)
    }

    @Test
    fun neverSuggestsMoreThanUnpaidAmount() {
        // 11월에 미리 갚은 30,000원은 이용기간 안의 상환이라 청구액에서 빠지지 않지만, 미상환 총액으로 막힌다.
        val result = suggest(LocalDate(2026, 12, 10), spend(50_000, 11, 5), pay(30_000, 11, 20))

        assertEquals(20_000L, result.amount)
    }

    @Test
    fun noAmountWhenNothingIsOwed() {
        val overpaid = suggest(LocalDate(2026, 12, 16), spend(50_000, 11, 5), pay(60_000, 12, 14))

        assertNull(overpaid.amount)
        assertNull(overpaid.billedPeriod)
        assertEquals(LocalDate(2026, 12, 16), overpaid.date)
        assertEquals(-10_000L, overpaid.unpaidAmount)
        assertNull(suggest(LocalDate(2026, 12, 16)).amount)
    }

    @Test
    fun cardWithoutBillingCycleOnlyKnowsUnpaidTotal() {
        val result = suggest(LocalDate(2026, 12, 16), spend(50_000, 10, 5), spend(8_000, 12, 15), card = card(cycle = null))

        assertNull(result.amount)
        assertEquals(LocalDate(2026, 12, 16), result.date)
        assertEquals(58_000L, result.unpaidAmount)
    }

    @Test
    fun ignoresOtherCards() {
        val other = expense(PaymentMethod.CreditCard("other"), 9_000, LocalDate(2026, 11, 5))
        val result = suggest(
            LocalDate(2026, 12, 16), spend(50_000, 11, 5), other, cardPayment("bank", "other", 9_000, LocalDate(2026, 12, 14)),
        )

        assertEquals(50_000L, result.amount)
        assertEquals(50_000L, result.unpaidAmount)
    }

    @Test
    fun leapDayBelongsToFebruaryBill() {
        val leap = expense(credit, 5_000, LocalDate(2028, 2, 29))

        assertEquals(LocalDate(2028, 2, 1)..LocalDate(2028, 2, 29), suggest(LocalDate(2028, 3, 1), leap).billedPeriod)
    }
}
