package io.github.chsssssss.moneybook.feature.card.domain

import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.card.domain.model.BillingCycle
import io.github.chsssssss.moneybook.feature.card.domain.model.UserCard
import io.github.chsssssss.moneybook.feature.card.domain.service.CardAutoPaymentPlan
import io.github.chsssssss.moneybook.feature.card.domain.service.CardAutoPaymentPlanner
import io.github.chsssssss.moneybook.feature.card.domain.service.PlannedCardPayment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.cardPayment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 자동 상환 계산(ACCOUNTING_RULES 5.6). 이용기간 1일~말일, 결제일 14일인 가상 카드. */
class CardAutoPaymentPlannerTest {
    private val credit = PaymentMethod.CreditCard("card")
    private val card = UserCard(
        "card", "가상 카드", CardKind.CREDIT, "bank", BillingCycle(1, 14), null, true, 0, T0, T0,
        autoPayment = true, autoPaidThrough = LocalDate(2026, 11, 20),
    )

    private fun plan(today: LocalDate, vararg transactions: Transaction, card: UserCard = this.card) =
        CardAutoPaymentPlanner.plan(card, transactions.toList(), today)

    private fun spend(amount: Long, month: Int, day: Int, year: Int = 2026) = expense(credit, amount, LocalDate(year, month, day))
    private fun pay(amount: Long, month: Int, day: Int) = cardPayment("bank", "card", amount, LocalDate(2026, month, day))
    private fun amounts(plan: CardAutoPaymentPlan?) = plan?.payments?.map { it.amount }

    @Test
    fun recordsOnPaymentDayAndNotBefore() {
        val spent = spend(50_000, 11, 5)

        assertNull(plan(LocalDate(2026, 12, 13), spent))
        val expected = CardAutoPaymentPlan(listOf(PlannedCardPayment(LocalDate(2026, 12, 14), 50_000)), LocalDate(2026, 12, 14))
        assertEquals(expected, plan(LocalDate(2026, 12, 14), spent))
        assertEquals(expected, plan(LocalDate(2027, 1, 13), spent))
    }

    @Test
    fun countsOnlyClosedPeriodWithBoundaryDays() {
        val result = plan(
            LocalDate(2026, 12, 14),
            spend(1_000, 10, 31), spend(20_000, 11, 1), spend(30_000, 11, 30), spend(4_000, 12, 1),
        )

        assertEquals(listOf(50_000L), amounts(result))
    }

    @Test
    fun fillsMissedMonthsInOrder() {
        val result = plan(
            LocalDate(2027, 2, 20),
            spend(10_000, 11, 5), spend(20_000, 12, 5), spend(30_000, 1, 5, year = 2027), spend(40_000, 2, 5, year = 2027),
        )

        assertEquals(
            listOf(
                PlannedCardPayment(LocalDate(2026, 12, 14), 10_000),
                PlannedCardPayment(LocalDate(2027, 1, 14), 20_000),
                PlannedCardPayment(LocalDate(2027, 2, 14), 30_000),
            ),
            result?.payments,
        )
        assertEquals(LocalDate(2027, 2, 14), result?.paidThrough)
    }

    @Test
    fun subtractsManualPaymentAndRefund() {
        val spent = spend(50_000, 11, 5)
        val refunded = refund(spent, 10_000, LocalDate(2026, 11, 20))

        assertEquals(listOf(25_000L), amounts(plan(LocalDate(2026, 12, 14), spent, refunded, pay(15_000, 12, 3))))
        // 결제일 뒤에 직접 기록한 상환도 같은 청구분이면 뺀다.
        assertEquals(listOf(25_000L), amounts(plan(LocalDate(2026, 12, 20), spent, refunded, pay(15_000, 12, 16))))
    }

    @Test
    fun fullyPaidMonthAdvancesWithoutPayment() {
        val result = plan(LocalDate(2026, 12, 20), spend(50_000, 11, 5), pay(50_000, 12, 3))

        assertEquals(CardAutoPaymentPlan(emptyList(), LocalDate(2026, 12, 14)), result)
        assertEquals(emptyList(), plan(LocalDate(2026, 12, 20))?.payments)
    }

    @Test
    fun manualPaymentOfNextPeriodDoesNotReduceEarlierBill() {
        val result = plan(
            LocalDate(2027, 1, 20),
            spend(10_000, 11, 5), spend(20_000, 12, 5),
            cardPayment("bank", "card", 20_000, LocalDate(2027, 1, 3)),
        )

        assertEquals(listOf(PlannedCardPayment(LocalDate(2026, 12, 14), 10_000)), result?.payments)
    }

    @Test
    fun neverExceedsUnpaidAmountOnPaymentDay() {
        // 이용기간 안에 미리 갚은 금액, 이용기간이 끝난 뒤의 환불은 미상환 총액으로 걸러진다.
        assertEquals(listOf(20_000L), amounts(plan(LocalDate(2026, 12, 14), spend(50_000, 11, 5), pay(30_000, 11, 20))))
        val spent = spend(50_000, 11, 5)
        assertEquals(listOf(5_000L), amounts(plan(LocalDate(2026, 12, 14), spent, refund(spent, 45_000, LocalDate(2026, 12, 2)))))
    }

    @Test
    fun paymentDay31FallsOnLastDayOfFebruary() {
        val monthEnd = card.copy(billingCycle = BillingCycle(1, 31), autoPaidThrough = LocalDate(2028, 2, 1))
        val spent = spend(10_000, 1, 31, year = 2028)

        assertNull(plan(LocalDate(2028, 2, 28), spent, card = monthEnd))
        assertEquals(LocalDate(2028, 2, 29), plan(LocalDate(2028, 2, 29), spent, card = monthEnd)?.payments?.single()?.date)
    }

    @Test
    fun midMonthCycleUsesItsOwnPeriods() {
        val midMonth = card.copy(billingCycle = BillingCycle(20, 14))
        val result = plan(
            LocalDate(2027, 1, 20),
            spend(10_000, 11, 19), spend(20_000, 11, 20), spend(30_000, 12, 19), spend(40_000, 12, 20),
            card = midMonth,
        )

        assertEquals(
            listOf(PlannedCardPayment(LocalDate(2026, 12, 14), 10_000), PlannedCardPayment(LocalDate(2027, 1, 14), 50_000)),
            result?.payments,
        )
    }

    @Test
    fun ignoresCardsThatCannotAutoPay() {
        val today = LocalDate(2026, 12, 20)
        val spent = spend(50_000, 11, 5)

        assertTrue(CardAutoPaymentPlanner.isDue(card, today))
        listOf(
            card.copy(autoPayment = false),
            card.copy(autoPaidThrough = null),
            card.copy(isActive = false),
            card.copy(linkedAccountId = null),
            card.copy(billingCycle = null),
            card.copy(kind = CardKind.CHECK),
        ).forEach {
            assertFalse(CardAutoPaymentPlanner.isDue(it, today))
            assertNull(plan(today, spent, card = it))
        }
    }

    @Test
    fun ignoresOtherCards() {
        val other = expense(PaymentMethod.CreditCard("other"), 90_000, LocalDate(2026, 11, 5))

        assertEquals(listOf(50_000L), amounts(plan(LocalDate(2026, 12, 14), spend(50_000, 11, 5), other)))
    }
}
