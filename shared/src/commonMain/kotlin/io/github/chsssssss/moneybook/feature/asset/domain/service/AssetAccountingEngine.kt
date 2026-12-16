package io.github.chsssssss.moneybook.feature.asset.domain.service

import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.AssetEffect
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.assetEffectsOf
import kotlinx.datetime.LocalDate

/**
 * 기준일의 자산·부채 요약.
 *
 * @property accountBalances 계좌 ID → 잔액. 비활성 계좌 포함.
 * @property cardDebts 신용카드 ID → 미상환 부채. 음수면 선결제·초과 상환.
 */
data class AssetSummary(
    val asOf: LocalDate,
    val accountBalances: Map<String, Long>,
    val cardDebts: Map<String, Long>,
) {
    /** 전체 금융자산 = 모든 계좌 잔액의 합(음수 잔액 포함). */
    val totalAssets: Long get() = accountBalances.values.sum()

    /** 전체 부채 = 카드 부채의 합. */
    val totalLiabilities: Long get() = cardDebts.values.sum()

    /** 순자산 = 전체 금융자산 − 전체 부채. */
    val netWorth: Long get() = totalAssets - totalLiabilities
}

/**
 * Asset Accounting Engine (ACCOUNTING_RULES 4장). UI·DB 없이 동작하는 순수 계산.
 *
 * 불변식
 * - 확정 거래만 입력으로 받는다(예정 거래는 넘기지 않는다).
 * - 날짜가 [asOf] 이후인 거래는 반영하지 않는다.
 * - 저장된 누적값 없이 원본 거래에서 매번 계산한다.
 */
object AssetAccountingEngine {

    /** 계좌 잔액 = 초기 잔액 + 날짜 ≤ [asOf]인 거래의 그 계좌 효과 합. */
    fun accountBalance(account: Account, transactions: Iterable<Transaction>, asOf: LocalDate): Long =
        account.initialBalance + transactions
            .filter { it.date <= asOf }
            .sumOf { transaction ->
                assetEffectsOf(transaction)
                    .filterIsInstance<AssetEffect.AccountDelta>()
                    .filter { it.accountId == account.id }
                    .sumOf { it.delta }
            }

    /**
     * 모든 계좌 잔액과 카드 부채를 한 번에 계산한다.
     *
     * - [accounts]에 없는 계좌를 가리키는 효과는 무시한다(검증을 통과한 거래라면 생기지 않는다).
     * - 카드 부채는 거래에 나타난 신용카드마다 계산한다(카드 목록은 Phase 5).
     */
    fun summarize(accounts: Iterable<Account>, transactions: Iterable<Transaction>, asOf: LocalDate): AssetSummary {
        val balances = accounts.associate { it.id to it.initialBalance }.toMutableMap()
        val debts = mutableMapOf<String, Long>()
        for (transaction in transactions) {
            if (transaction.date > asOf) continue
            for (effect in assetEffectsOf(transaction)) {
                when (effect) {
                    is AssetEffect.AccountDelta -> balances[effect.accountId]?.let {
                        balances[effect.accountId] = it + effect.delta
                    }
                    is AssetEffect.CardDebtDelta ->
                        debts[effect.cardId] = (debts[effect.cardId] ?: 0L) + effect.delta
                }
            }
        }
        return AssetSummary(asOf = asOf, accountBalances = balances, cardDebts = debts)
    }

    /**
     * 잔액 보정에 쓸 차액 = 실제 잔액 − 계산 잔액. 0이면 보정 거래를 만들지 않는다.
     * 양수면 INCREASE, 음수면 DECREASE 보정 거래(금액은 절댓값)를 만든다.
     */
    fun adjustmentDelta(actualBalance: Long, computedBalance: Long): Long = actualBalance - computedBalance
}
