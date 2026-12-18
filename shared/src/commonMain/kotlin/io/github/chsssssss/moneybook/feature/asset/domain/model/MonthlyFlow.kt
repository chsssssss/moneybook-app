package io.github.chsssssss.moneybook.feature.asset.domain.model

import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals

/**
 * 오늘이 속한 가계부 월의 수입·지출(자산 탭 위쪽 요약과 계좌별 금액).
 *
 * @property totals 기간 전체 합계. 신용카드 지출도 들어가므로 [byAccount] 합과 다를 수 있다.
 * @property byAccount 계좌 ID → 그 계좌의 수입·지출([LedgerTotals.byAccount]). 거래가 없는 계좌는 없다.
 */
data class MonthlyFlow(
    val period: LedgerPeriod,
    val totals: LedgerTotals,
    val byAccount: Map<String, LedgerTotals>,
) {
    fun of(accountId: String): LedgerTotals = byAccount[accountId] ?: LedgerTotals()
}
