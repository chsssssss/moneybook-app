package io.github.chsssssss.moneybook.feature.recurring.domain.service

import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringRule
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RuleStatus
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * 구독 등 반복 비용의 연·월 환산(사용자 결정 2026-12-16). 표시용이며 저장하지 않는다.
 *
 * - 연 환산 = 오늘부터 1년(오늘 ~ 1년 뒤 전날) 동안의 회차 수 × 규칙 금액. 종료일·간격이 그대로 반영된다.
 *   활성 규칙만 계산하고, 일시정지·종료된 규칙은 0이다.
 * - 월 환산 = 연 환산 ÷ 12, 원 단위 반올림.
 */
object RecurringCost {
    fun annual(rule: RecurringRule, today: LocalDate): Long {
        if (rule.status != RuleStatus.ACTIVE) return 0
        val end = today.plus(DatePeriod(years = 1)).minus(DatePeriod(days = 1))
        return RecurrenceEngine.occurrencesBetween(rule.pattern, today, end).size * rule.amount
    }

    /** @param annual 0 이상 */
    fun monthly(annual: Long): Long {
        require(annual >= 0) { "연 환산은 0 이상: $annual" }
        return (annual + MONTHS / 2) / MONTHS
    }

    private const val MONTHS = 12L
}
