package io.github.chsssssss.moneybook.feature.card.domain.service

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformance
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformancePolicy
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceAdjustment
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceOverride
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformancePeriod
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceTag
import io.github.chsssssss.moneybook.feature.card.domain.model.RefundMonthRule
import kotlinx.datetime.LocalDate

/** 아직 확정하지 않은 카드 지출(예정 거래). 실적에는 [CardPerformance.scheduledEligibleAmount]로만 들어간다. */
data class PlannedCardSpend(
    val id: String,
    val date: LocalDate,
    val amount: Long,
    val tag: PerformanceTag = PerformanceTag.None,
)

/**
 * 한 카드의 실적 계산 입력.
 *
 * @property transactions 이 카드의 확정 거래. 기간 밖 거래가 섞여도 된다. 환불을 계산하려면 원거래도 함께 넘긴다
 *   (원거래가 없는 환불은 계산에서 빠진다).
 * @property tags 거래 ID별 실적 태그. 없으면 [PerformanceTag.None].
 * @property policies 사용자가 입력한 실적 정책의 모든 버전.
 */
data class CardPerformanceInput(
    val cardId: String,
    val transactions: List<Transaction>,
    val tags: Map<String, PerformanceTag> = emptyMap(),
    val planned: List<PlannedCardSpend> = emptyList(),
    val policies: List<CardPerformancePolicy> = emptyList(),
    val adjustments: List<PerformanceAdjustment> = emptyList(),
)

/** 전월 실적(이번 달 혜택 판단)과 이번 달 실적(다음 달 혜택 판단)을 나눠 담는다(명세 9.7). */
data class CardPerformanceComparison(val previous: CardPerformance, val current: CardPerformance)

/** 거래 하나의 실적 분류. */
enum class PerformanceClass { ELIGIBLE, EXCLUDED, UNKNOWN }

/**
 * Card Performance Engine(명세 9, ACCOUNTING_RULES 5.4). UI·DB 없이 동작하는 순수 함수다.
 *
 * 규칙
 * - 대상은 이 카드로 결제한 지출과 그 환불뿐이다. 수입·이체·카드 대금 상환·잔액 보정은 실적에 들어가지 않는다.
 * - 지출 분류 순서: 수동 제외 → 수동 포함 → 정책 없음·지원하지 않는 방식이면 미확인 → 정책의 제외 항목 태그가
 *   있으면 제외 → 그 밖에는 인정. 정책은 지출 날짜가 속한 달에 적용되는 버전을 쓴다.
 * - 환불은 원거래와 같은 분류에서 뺀다(환불 자체의 태그는 보지 않는다). 다른 달에 환불하면 원거래 달 정책의
 *   [RefundMonthRule]을 따른다(정책이 없으면 원거래 달).
 * - 예정 거래는 같은 규칙으로 분류하되 인정 금액만 따로 합산한다. 확정 실적에는 섞지 않는다.
 * - 구간: 현재 실적(인정 + 보정) 이상인 가장 높은 구간이 달성 구간, 현재 실적보다 큰 첫 구간이 다음 구간.
 *   경계 금액과 같으면 달성이다.
 */
object CardPerformanceEngine {

    /**
     * [period]의 실적. 합계는 매번 원본 거래에서 다시 계산한다(명세 9.9).
     *
     * 불변식: totalAmount = eligibleAmount + excludedAmount + unknownAmount.
     */
    fun calculate(input: CardPerformanceInput, period: PerformancePeriod): CardPerformance {
        val policy = CardPerformancePolicy.effectiveAt(input.policies, period.month)
        val spends = input.transactions.filterIsInstance<Transaction.Expense>()
            .filter { it.payment.cardIdOrNull() == input.cardId }
        val spendById = spends.associateBy { it.id }

        val sums = LongArray(PerformanceClass.entries.size)
        spends.filter { it.date in period }.forEach { spend ->
            sums[classify(spend, input).ordinal] += spend.amount
        }
        input.transactions.filterIsInstance<Transaction.Refund>()
            .filter { it.payment.cardIdOrNull() == input.cardId }
            .forEach { refund ->
                val original = spendById[refund.originalTransactionId] ?: return@forEach
                if (attributedPeriod(refund, original, input) == period) {
                    sums[classify(original, input).ordinal] -= refund.amount
                }
            }

        val scheduledEligible = input.planned.filter { it.date in period }
            .filter { classify(it.tag, policy) == PerformanceClass.ELIGIBLE }
            .sumOf { it.amount }
        val adjustment = input.adjustments.filter { it.month == period.month }.sumOf { it.amount }

        val eligible = sums[PerformanceClass.ELIGIBLE.ordinal]
        val current = eligible + adjustment
        val tiers = policy?.takeIf { it.basis.isSupported }?.tiers.orEmpty()
        val achieved = tiers.lastOrNull { it.amount <= current }
        val next = tiers.firstOrNull { it.amount > current }

        return CardPerformance(
            cardId = input.cardId,
            period = period,
            totalAmount = sums.sum(),
            eligibleAmount = eligible,
            excludedAmount = sums[PerformanceClass.EXCLUDED.ordinal],
            unknownAmount = sums[PerformanceClass.UNKNOWN.ordinal],
            scheduledEligibleAmount = scheduledEligible,
            adjustmentAmount = adjustment,
            targetAmount = (next ?: tiers.lastOrNull())?.amount ?: 0L,
            achievedTier = achieved,
            nextTier = next,
            isPolicyUnknown = policy == null || !policy.basis.isSupported,
        )
    }

    /** [today]가 속한 달과 그 전달의 실적. */
    fun previousAndCurrent(input: CardPerformanceInput, today: LocalDate): CardPerformanceComparison {
        val current = PerformancePeriod.containing(today)
        return CardPerformanceComparison(
            previous = calculate(input, current.previous()),
            current = calculate(input, current),
        )
    }

    /**
     * [transaction]에 [override]를 지정할 수 있는지(명세 9.4).
     * 수동 포함은 카드 지출에만 허용한다. 환불은 원거래 분류를 따르므로 수동 포함을 허용하지 않는다.
     */
    fun isOverrideAllowed(transaction: Transaction, override: PerformanceOverride): Boolean = when (override) {
        PerformanceOverride.AUTO, PerformanceOverride.EXCLUDE -> true
        PerformanceOverride.INCLUDE -> transaction is Transaction.Expense && transaction.payment.cardIdOrNull() != null
    }

    private fun classify(spend: Transaction.Expense, input: CardPerformanceInput): PerformanceClass {
        val policy = CardPerformancePolicy.effectiveAt(input.policies, PerformancePeriod.containing(spend.date).month)
        return classify(input.tags[spend.id] ?: PerformanceTag.None, policy)
    }

    private fun classify(tag: PerformanceTag, policy: CardPerformancePolicy?): PerformanceClass = when {
        tag.override == PerformanceOverride.EXCLUDE -> PerformanceClass.EXCLUDED
        tag.override == PerformanceOverride.INCLUDE -> PerformanceClass.ELIGIBLE
        policy == null || !policy.basis.isSupported -> PerformanceClass.UNKNOWN
        tag.exclusions.any { it in policy.excludedTypes } -> PerformanceClass.EXCLUDED
        else -> PerformanceClass.ELIGIBLE
    }

    private fun attributedPeriod(
        refund: Transaction.Refund,
        original: Transaction.Expense,
        input: CardPerformanceInput,
    ): PerformancePeriod {
        val originalPeriod = PerformancePeriod.containing(original.date)
        val rule = CardPerformancePolicy.effectiveAt(input.policies, originalPeriod.month)?.refundMonthRule
            ?: RefundMonthRule.ORIGINAL_MONTH
        return when (rule) {
            RefundMonthRule.ORIGINAL_MONTH -> originalPeriod
            RefundMonthRule.REFUND_MONTH -> PerformancePeriod.containing(refund.date)
        }
    }
}

internal fun PaymentMethod.cardIdOrNull(): String? = when (this) {
    is PaymentMethod.Account -> null
    is PaymentMethod.CheckCard -> cardId
    is PaymentMethod.CreditCard -> cardId
}
