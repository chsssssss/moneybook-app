package io.github.chsssssss.moneybook.feature.card.domain.model

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus

/**
 * 신용카드 이용기간 설정(ACCOUNTING_RULES 5.3, C9). 사용자가 카드별로 입력한다.
 *
 * @property startDay 이용기간 시작일 B(1~28). 이용기간 = B일 ~ 다음 달 (B−1)일.
 * @property paymentDay 결제일(1~31). 달에 그 날이 없으면 말일.
 */
data class BillingCycle(val startDay: Int, val paymentDay: Int) {
    init {
        require(startDay in MIN_DAY..MAX_START_DAY) { "이용기간 시작일은 $MIN_DAY~$MAX_START_DAY: $startDay" }
        require(paymentDay in MIN_DAY..MAX_PAYMENT_DAY) { "결제일은 $MIN_DAY~$MAX_PAYMENT_DAY: $paymentDay" }
    }

    /** [date]가 속한 이용기간. */
    fun periodContaining(date: LocalDate): BillingPeriod {
        val month = YearMonth(date.year, date.month)
        return periodStartingIn(if (date.day >= startDay) month else month.shift(-1))
    }

    /**
     * [today] 이후(오늘 포함) 가장 먼저 결제일이 오는 이용기간. 이미 끝났지만 아직 결제일 전인 기간이 있으면 그 기간이다.
     */
    fun nextBilledPeriod(today: LocalDate): BillingPeriod {
        val current = periodContaining(today)
        val previous = current.previous()
        return if (previous.paymentDate >= today) previous else current
    }

    private fun periodStartingIn(month: YearMonth): BillingPeriod {
        val start = LocalDate(month.year, month.month.number, startDay)
        val endInclusive = periodStart(month.shift(1)).minus(DatePeriod(days = 1))
        return BillingPeriod(this, start, endInclusive, firstPaymentDateAfter(endInclusive))
    }

    private fun periodStart(month: YearMonth): LocalDate = LocalDate(month.year, month.month.number, startDay)

    /** 이용기간이 끝난 다음 날부터 처음 오는 결제일. */
    private fun firstPaymentDateAfter(endInclusive: LocalDate): LocalDate {
        val endMonth = YearMonth(endInclusive.year, endInclusive.month)
        val sameMonth = paymentDateIn(endMonth)
        return if (sameMonth > endInclusive) sameMonth else paymentDateIn(endMonth.shift(1))
    }

    private fun paymentDateIn(month: YearMonth): LocalDate {
        val lastDay = periodStartOfMonth(month.shift(1)).minus(DatePeriod(days = 1)).day
        return LocalDate(month.year, month.month.number, minOf(paymentDay, lastDay))
    }

    private fun periodStartOfMonth(month: YearMonth): LocalDate = LocalDate(month.year, month.month.number, 1)

    companion object {
        const val MIN_DAY = 1
        const val MAX_START_DAY = 28
        const val MAX_PAYMENT_DAY = 31
    }
}

/**
 * 카드 이용기간(ACCOUNTING_RULES 5.3). 가계부 월·실적 기간과 섞지 않는다.
 * [paymentDate]에 청구된다고 가정한 값이라 화면에는 항상 "예상"으로 보여준다.
 */
data class BillingPeriod(
    val cycle: BillingCycle,
    val start: LocalDate,
    val endInclusive: LocalDate,
    val paymentDate: LocalDate,
) {
    operator fun contains(date: LocalDate): Boolean = date in start..endInclusive

    fun previous(): BillingPeriod = cycle.periodContaining(start.minus(DatePeriod(days = 1)))
    fun next(): BillingPeriod = cycle.periodContaining(endInclusive.plus(DatePeriod(days = 1)))
}

/**
 * 이용기간 하나의 예상 청구 금액.
 *
 * @property confirmedAmount 확정 거래 합계(지출 − 환불).
 * @property scheduledAmount 예정 거래 합계.
 * @property paidAmount 확정 거래 가운데 이미 갚은 금액. 0 이상이고 [confirmedAmount]를 넘지 않는다.
 */
data class BillingStatement(
    val period: BillingPeriod,
    val confirmedAmount: Long,
    val scheduledAmount: Long,
    val paidAmount: Long = 0,
) {
    /** 앞으로 결제될 예상 금액. */
    val expectedAmount: Long get() = confirmedAmount + scheduledAmount - paidAmount
}
