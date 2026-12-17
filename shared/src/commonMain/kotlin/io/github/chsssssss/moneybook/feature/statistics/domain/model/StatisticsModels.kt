package io.github.chsssssss.moneybook.feature.statistics.domain.model

import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals

/**
 * 지출이 어디서 왔는지(ACCOUNTING_RULES 6.1). 확정 거래와 반복 규칙의 연결로 정한다.
 *
 * - [SUBSCRIPTION]: 구독 규칙에서 확정된 지출.
 * - [REGULAR]: 구독 외 반복 규칙(고정 지출·기타)에서 확정된 지출.
 * - [IRREGULAR]: 반복 규칙과 연결되지 않은 지출.
 */
enum class ExpenseOrigin { IRREGULAR, REGULAR, SUBSCRIPTION }

/** 결제수단별 지출의 묶음. 현금·계좌 지출은 계좌별, 카드 지출(체크·신용)은 카드별. */
sealed interface PaymentKey {
    data class Account(val accountId: String) : PaymentKey
    data class Card(val cardId: String) : PaymentKey
}

/**
 * 묶음 하나의 지출과 비중.
 *
 * @property shareBp [amount] ÷ 양수 묶음 합계, basis point, 버림. [amount]가 0 이하면 null(차트에서 뺀다).
 */
data class AmountShare<K>(val key: K, val amount: Long, val shareBp: Int?)

/**
 * 전월 대비 변화.
 *
 * @property difference 이번 달 − 전월(원).
 * @property rateBp [difference] ÷ 전월, basis point, 0 쪽으로 버림. 전월이 0 이하이거나 Int 범위를 넘으면 null.
 */
data class Change(val difference: Long, val rateBp: Int?)

/**
 * 정기·구독·비정기 지출(환불 차감 후).
 *
 * 불변식: [regular] + [irregular] = 지출 합계. [subscription]은 [regular]의 일부다.
 */
data class ExpenseOriginTotals(
    val regular: Long = 0,
    val subscription: Long = 0,
    val irregular: Long = 0,
)

/**
 * 가계부 월 하나의 통계(명세 11.1). 금액은 원, 비율은 basis point.
 *
 * @property actual 확정 거래 합계.
 * @property planned 그 달의 대기 중 예정 거래 합계(실제 통계와 섞지 않는다).
 * @property expenseRateBp 지출 ÷ 수입. 수입이 0 이하면 null.
 * @property savingRateBp 저축 ÷ 수입. 수입이 0 이하면 null.
 * @property expenseByCategory 카테고리 ID → 지출. 금액 큰 순. 음수(전월 결제 환불)도 그대로 둔다. 0원은 뺀다.
 * @property expenseByPayment 결제수단 → 지출. 금액 큰 순.
 */
data class MonthlyStatistics(
    val period: LedgerPeriod,
    val actual: LedgerTotals,
    val planned: LedgerTotals,
    val expenseRateBp: Int?,
    val savingRateBp: Int?,
    val expenseByCategory: List<AmountShare<String>>,
    val expenseByPayment: List<AmountShare<PaymentKey>>,
    val origins: ExpenseOriginTotals,
    val previous: LedgerTotals,
    val incomeChange: Change,
    val expenseChange: Change,
)

/** 연간 통계의 한 달. */
data class MonthTotals(val period: LedgerPeriod, val totals: LedgerTotals)

/**
 * 한 해의 통계(명세 11.2 중 PLAN 3.1 범위). 1년 = 그 해 이름을 가진 가계부 월 12개(ACCOUNTING_RULES 5.1).
 *
 * @property subscription 확정된 구독 지출(환불 차감 후).
 * @property plannedSubscription 아직 대기 중인 구독 예정 지출.
 */
data class YearlyStatistics(
    val year: Int,
    val months: List<MonthTotals>,
    val total: LedgerTotals,
    val expenseByCategory: List<AmountShare<String>>,
    val subscription: Long,
    val plannedSubscription: Long,
)
