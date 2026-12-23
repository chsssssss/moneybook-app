package io.github.chsssssss.moneybook.feature.card.domain.service

import io.github.chsssssss.moneybook.core.model.AssetEffect
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.assetEffectsOf
import io.github.chsssssss.moneybook.feature.card.domain.model.BillingPeriod
import io.github.chsssssss.moneybook.feature.card.domain.model.UserCard
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CardPaymentSuggestion
import kotlinx.datetime.LocalDate

/** 카드 대금 상환 입력의 제안 값 계산(ACCOUNTING_RULES 5.5). 순수 함수다. */
object CardPaymentSuggester {

    /** [today]까지의 확정 거래로 계산한 [cardId]의 미상환 총액. 음수면 초과 상환. */
    fun unpaidAmount(cardId: String, transactions: List<Transaction>, today: LocalDate): Long =
        transactions.filter { it.date <= today }.sumOf { transaction ->
            assetEffectsOf(transaction).filterIsInstance<AssetEffect.CardDebtDelta>()
                .filter { it.cardId == cardId }
                .sumOf { it.delta }
        }

    /**
     * [card]의 상환 제안.
     *
     * 1. 가장 최근에 끝난 이용기간의 청구액에서 그 기간이 끝난 뒤 기록한 상환액을 뺀다.
     * 2. 남은 금액이 없으면 지금 이용기간의 사용액을 제안한다.
     *
     * 입력: [transactions]는 확정 거래(다른 카드 거래가 섞여도 된다).
     * 불변식: 제안 금액은 양수이고 미상환 총액을 넘지 않는다. 이용기간이 없는 카드는 금액을 제안하지 않는다.
     */
    fun suggest(card: UserCard, transactions: List<Transaction>, today: LocalDate): CardPaymentSuggestion {
        val unpaid = unpaidAmount(card.id, transactions, today)
        val current = card.billingCycle?.periodContaining(today)
        val closed = current?.previous()

        val closedRemaining = closed?.let { billed(card.id, it, transactions) - paidAfter(card.id, it.endInclusive, transactions) } ?: 0L
        val (period, remaining) = when {
            closed != null && closedRemaining > 0 -> closed to closedRemaining
            current != null -> current to billed(card.id, current, transactions)
            else -> null to 0L
        }
        val amount = minOf(remaining, unpaid).takeIf { it > 0 }
        val suggested = period.takeIf { amount != null }
        return CardPaymentSuggestion(
            amount = amount,
            billedPeriod = suggested?.let { it.start..it.endInclusive },
            date = suggested?.let { minOf(it.paymentDate, today) } ?: today,
            accountId = card.linkedAccountId,
            unpaidAmount = unpaid,
        )
    }

    private fun billed(cardId: String, period: BillingPeriod, transactions: List<Transaction>): Long =
        CardBillingCalculator.statement(cardId, period, transactions).confirmedAmount

    private fun paidAfter(cardId: String, date: LocalDate, transactions: List<Transaction>): Long =
        transactions.filterIsInstance<Transaction.CardPayment>().filter { it.cardId == cardId && it.date > date }.sumOf { it.amount }
}
