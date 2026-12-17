package io.github.chsssssss.moneybook.feature.card.domain.service

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.card.domain.model.BillingPeriod
import io.github.chsssssss.moneybook.feature.card.domain.model.BillingStatement

/**
 * 신용카드 예상 청구 금액 계산(ACCOUNTING_RULES 5.3, C9). 순수 함수다.
 *
 * - 이용기간 안의 이 카드 신용 결제 지출을 더하고, 이용기간 안에 한 환불을 뺀다(환불 날짜 기준).
 * - 카드 대금 상환은 청구 금액을 바꾸지 않는다(미상환 총액은 카드 부채로 따로 계산한다).
 * - 할부·수수료·매입일 차이는 반영하지 않는다(v1.1). 그래서 결과는 항상 예상이다.
 */
object CardBillingCalculator {

    fun statement(
        cardId: String,
        period: BillingPeriod,
        transactions: List<Transaction>,
        planned: List<PlannedCardSpend> = emptyList(),
    ): BillingStatement {
        val confirmed = transactions.sumOf { transaction ->
            when {
                transaction.date !in period -> 0L
                transaction is Transaction.Expense && transaction.payment.isCredit(cardId) -> transaction.amount
                transaction is Transaction.Refund && transaction.payment.isCredit(cardId) -> -transaction.amount
                else -> 0L
            }
        }
        val scheduled = planned.filter { it.date in period }.sumOf { it.amount }
        return BillingStatement(period, confirmed, scheduled)
    }

    private fun PaymentMethod.isCredit(cardId: String): Boolean =
        this is PaymentMethod.CreditCard && this.cardId == cardId
}
