package io.github.chsssssss.moneybook.feature.card.domain.service

import io.github.chsssssss.moneybook.core.model.AssetEffect
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.assetEffectsOf
import io.github.chsssssss.moneybook.feature.card.domain.model.BillingPeriod
import io.github.chsssssss.moneybook.feature.card.domain.model.BillingStatement
import kotlinx.datetime.LocalDate

/**
 * 신용카드 예상 청구 금액 계산(ACCOUNTING_RULES 5.3, C9). 순수 함수다.
 *
 * - 이용기간 안의 이 카드 신용 결제 지출을 더하고, 이용기간 안에 한 환불을 뺀다(환불 날짜 기준).
 * - 카드 대금 상환은 청구 금액([BillingStatement.confirmedAmount])을 바꾸지 않는다. 갚은 금액은 [upcomingStatement]가 따로 뺀다.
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

    /**
     * [period]의 청구 가운데 앞으로 결제될 금액(ACCOUNTING_RULES 5.3).
     *
     * 이용기간이 끝난 뒤 기록한 상환액을 빼고, 남은 금액이 미상환 총액을 넘지 않게 한다. 이용기간 안에 갚은 금액은
     * 어느 청구분인지 알 수 없어 미상환 총액으로만 걸러진다(ADR-0019).
     *
     * 입력: [transactions]는 확정 거래. 불변식: 0 ≤ 갚은 금액 ≤ 청구 금액. 환불이 더 많아 청구 금액이 0 이하면 빼지 않는다.
     */
    fun upcomingStatement(
        cardId: String,
        period: BillingPeriod,
        transactions: List<Transaction>,
        planned: List<PlannedCardSpend>,
        today: LocalDate,
    ): BillingStatement {
        val statement = statement(cardId, period, transactions, planned)
        val billed = statement.confirmedAmount
        if (billed <= 0) return statement
        // 이용기간 안의 앞날 거래도 청구 금액에 들어 있으므로 미상환도 같은 날까지 센다.
        val unpaid = unpaidAmount(cardId, transactions, maxOf(today, period.endInclusive))
        val remaining = minOf(billed - paidAfter(cardId, period.endInclusive, transactions), unpaid).coerceIn(0, billed)
        return statement.copy(paidAmount = billed - remaining)
    }

    /** [until]까지의 확정 거래로 계산한 [cardId]의 미상환 총액. 음수면 초과 상환. */
    fun unpaidAmount(cardId: String, transactions: List<Transaction>, until: LocalDate): Long =
        transactions.filter { it.date <= until }.sumOf { transaction ->
            assetEffectsOf(transaction).filterIsInstance<AssetEffect.CardDebtDelta>()
                .filter { it.cardId == cardId }
                .sumOf { it.delta }
        }

    /** [date] 다음 날부터 기록한 [cardId]의 대금 상환 합계. */
    fun paidAfter(cardId: String, date: LocalDate, transactions: List<Transaction>): Long =
        transactions.filterIsInstance<Transaction.CardPayment>().filter { it.cardId == cardId && it.date > date }.sumOf { it.amount }

    private fun PaymentMethod.isCredit(cardId: String): Boolean =
        this is PaymentMethod.CreditCard && this.cardId == cardId
}
