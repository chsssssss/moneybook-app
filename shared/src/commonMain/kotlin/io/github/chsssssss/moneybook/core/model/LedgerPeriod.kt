package io.github.chsssssss.moneybook.core.model

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus

/**
 * 가계부 월(ACCOUNTING_RULES 5.1). 달력과 통계의 기간이다. 카드 실적 기간·이용기간과 섞지 않는다.
 *
 * - 월 시작일 S(1~28)인 [name] 월 = `name년 name월 S일 ~ 다음 달 (S−1)일`. S = 1이면 달력월.
 * - 이름은 시작하는 달(Q1). 예: S = 25, 이름 2026-12 → 2026-12-25 ~ 2027-01-24.
 * - 거래가 속하는 기간은 거래 날짜로 정한다.
 */
data class LedgerPeriod(val name: YearMonth, val startDay: Int) {
    init {
        require(startDay in MIN_START_DAY..MAX_START_DAY) { "월 시작일은 $MIN_START_DAY~$MAX_START_DAY: $startDay" }
    }

    val start: LocalDate get() = LocalDate(name.year, name.month.number, startDay)

    /** 다음 기간 시작 하루 전. */
    val endInclusive: LocalDate get() = next().start.minus(DatePeriod(days = 1))

    operator fun contains(date: LocalDate): Boolean = date in start..endInclusive

    /** 기간의 모든 날짜(시작일부터 순서대로). */
    fun dates(): List<LocalDate> = generateSequence(start) { it.plus(DatePeriod(days = 1)) }
        .takeWhile { it <= endInclusive }
        .toList()

    fun next(): LedgerPeriod = LedgerPeriod(name.plusMonth(), startDay)

    fun previous(): LedgerPeriod = LedgerPeriod(name.minusMonth(), startDay)

    companion object {
        const val MIN_START_DAY = 1
        const val MAX_START_DAY = 28
        const val DEFAULT_START_DAY = 1

        /** [date]가 속하는 기간. 일자가 [startDay]보다 앞이면 전달 이름의 기간이다. */
        fun containing(date: LocalDate, startDay: Int): LedgerPeriod {
            val month = YearMonth(date.year, date.month)
            return LedgerPeriod(if (date.day >= startDay) month else month.minusMonth(), startDay)
        }
    }
}

private fun YearMonth.plusMonth(): YearMonth =
    if (month.number == 12) YearMonth(year + 1, 1) else YearMonth(year, month.number + 1)

private fun YearMonth.minusMonth(): YearMonth =
    if (month.number == 1) YearMonth(year - 1, 12) else YearMonth(year, month.number - 1)
