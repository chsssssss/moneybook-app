package io.github.chsssssss.moneybook.feature.recurring.domain.service

import io.github.chsssssss.moneybook.feature.recurring.domain.model.Occurrence
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringRule
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RuleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduledTransaction
import kotlinx.datetime.LocalDate

/** 예정 거래를 언제 만들고 무엇을 자동 확정할지 정하는 순수 함수(ADR-0005 초안의 따라잡기 순서). */
object RecurringScheduler {

    /**
     * [rule]에 대해 새로 만들어야 할 회차. 활성 규칙만 대상이다.
     *
     * - 처음(회차가 하나도 없음): `max(시작일, 이번 달 1일)` ~ 생성 기간 끝.
     *   규칙을 과거 시작일로 등록해도 지난달 이전 회차는 만들지 않는다.
     * - 그 뒤: 마지막 회차 번호 다음부터 생성 기간 끝까지. 앱을 몇 달 안 열었어도 빠진 회차를 채운다.
     * - 이미 있는 회차 번호는 만들지 않는다(저장소의 UNIQUE와 함께 이중으로 막는다).
     */
    fun occurrencesToCreate(
        rule: RecurringRule,
        existing: List<ScheduledTransaction>,
        today: LocalDate,
    ): List<Occurrence> {
        if (rule.status != RuleStatus.ACTIVE) return emptyList()
        val window = RecurrenceEngine.materializationWindow(today)
        val lastIndex = existing.maxOfOrNull { it.occurrenceIndex }
        val from = if (lastIndex == null) maxOf(rule.pattern.startDate, window.start) else rule.pattern.startDate
        return RecurrenceEngine.occurrencesBetween(rule.pattern, from, window.endInclusive)
            .filter { lastIndex == null || it.index > lastIndex }
    }

    /** 오늘까지 날짜가 된 PENDING 회차 중 자동 확정할 것. 규칙이 활성이고 [RecurringRule.confirmsAutomatically]여야 한다. */
    fun dueForAutoConfirm(
        rule: RecurringRule,
        schedules: List<ScheduledTransaction>,
        today: LocalDate,
    ): List<ScheduledTransaction> {
        if (rule.status != RuleStatus.ACTIVE || !rule.confirmsAutomatically) return emptyList()
        return schedules.filter { it.status == ScheduleStatus.PENDING && it.date <= today }.sortedBy { it.occurrenceIndex }
    }
}
