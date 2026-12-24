package io.github.chsssssss.moneybook.feature.card.domain.service

import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.card.domain.model.BillingPeriod
import io.github.chsssssss.moneybook.feature.card.domain.model.UserCard
import kotlinx.datetime.LocalDate

/** 기록할 상환 1건. */
data class PlannedCardPayment(val date: LocalDate, val amount: Long)

/**
 * 자동 상환 계산 결과.
 *
 * @property payments 기록할 상환, 날짜 오름차순. 갚을 금액이 없는 결제일은 들어 있지 않다.
 * @property paidThrough 처리를 마친 마지막 결제일. 카드의 `autoPaidThrough`로 저장한다.
 */
data class CardAutoPaymentPlan(val payments: List<PlannedCardPayment>, val paidThrough: LocalDate)

/** 결제일이 지난 카드 대금의 자동 상환 계산(ACCOUNTING_RULES 5.6, ADR-0023). 순수 함수다. */
object CardAutoPaymentPlanner {

    /** [card]에서 [today]까지 처리하지 않은 결제일이 있는지. 거래를 읽기 전에 거르는 데 쓴다. */
    fun isDue(card: UserCard, today: LocalDate): Boolean = duePeriods(card, today).isNotEmpty()

    /**
     * 처리하지 않은 결제일마다 기록할 상환을 결제일 순서로 계산한다. 처리할 결제일이 없으면 null.
     *
     * 금액 = 이용기간의 청구액 − 이용기간이 끝난 뒤 다음 이용기간이 끝날 때까지 기록한 상환액.
     * 결제일의 미상환 총액보다 크지 않고, 0 이하면 기록하지 않는다.
     *
     * 입력: [transactions]는 확정 거래(다른 카드 거래가 섞여도 된다).
     * 불변식: 상환 금액은 양수, 날짜는 `autoPaidThrough` < 날짜 ≤ [today]. 결과를 저장한 뒤 다시 부르면 null이다.
     */
    fun plan(card: UserCard, transactions: List<Transaction>, today: LocalDate): CardAutoPaymentPlan? {
        val periods = duePeriods(card, today)
        if (periods.isEmpty()) return null
        val payments = mutableListOf<PlannedCardPayment>()
        for (period in periods) {
            val billed = CardBillingCalculator.statement(card.id, period, transactions).confirmedAmount
            // 다음 이용기간이 끝난 뒤의 상환은 그다음 청구분을 갚은 것으로 본다.
            val paid = CardBillingCalculator.paidAfter(card.id, period.endInclusive, transactions) -
                CardBillingCalculator.paidAfter(card.id, period.next().endInclusive, transactions)
            // 방금 계산한 앞선 상환도 미상환에서 뺀다.
            val unpaid = CardBillingCalculator.unpaidAmount(card.id, transactions, period.paymentDate) - payments.sumOf { it.amount }
            val amount = minOf(billed - paid, unpaid)
            if (amount > 0) payments += PlannedCardPayment(period.paymentDate, amount)
        }
        return CardAutoPaymentPlan(payments, periods.last().paymentDate)
    }

    /** `autoPaidThrough` < 결제일 ≤ [today]인 이용기간, 결제일 순서. */
    private fun duePeriods(card: UserCard, today: LocalDate): List<BillingPeriod> {
        val cycle = card.billingCycle
        val paidThrough = card.autoPaidThrough
        if (!card.autoPayment || !card.canAutoPay || cycle == null || paidThrough == null) return emptyList()
        return generateSequence(cycle.periodContaining(today)) { it.previous() }
            .dropWhile { it.paymentDate > today }
            .takeWhile { it.paymentDate > paidThrough }
            .toList()
            .reversed()
    }
}
