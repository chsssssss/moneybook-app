package io.github.chsssssss.moneybook.feature.recurring.domain.usecase

import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringRule
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RuleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduledTransaction
import io.github.chsssssss.moneybook.feature.recurring.domain.repository.RecurringRepository
import io.github.chsssssss.moneybook.feature.recurring.domain.service.RecurringCost
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.todayIn

/**
 * 정기관리 목록의 한 줄.
 *
 * @property next 오늘 이후(당일 포함) 첫 PENDING 회차. 없으면 null.
 * @property overdueCount 날짜가 지났는데 확정·건너뛰기 하지 않은 회차 수("확인 필요").
 */
data class RecurringRuleSummary(
    val rule: RecurringRule,
    val next: ScheduledTransaction?,
    val overdueCount: Int,
    val annualCost: Long,
    val monthlyCost: Long,
)

/**
 * 다가오는 일정 한 줄: 활성 규칙의 다음 회차.
 * @property daysUntil 오늘부터 [date]까지 남은 날 수(오늘이면 0, D-day 표시용).
 */
data class UpcomingSchedule(
    val summary: RecurringRuleSummary,
    val date: LocalDate,
    val amount: Long,
    val daysUntil: Int,
)

/** 날짜가 지났는데 확정·건너뛰기 하지 않은 회차 하나("확인 필요"). */
data class OverdueSchedule(val rule: RecurringRule, val schedule: ScheduledTransaction)

data class RecurringGroup(val kind: RecurringKind, val items: List<RecurringRuleSummary>)

/**
 * 정기관리 탭 화면 데이터. 분류 순서는 [RecurringKind] 선언 순서.
 * [subscriptionAnnual]·[subscriptionMonthly]는 활성 구독의 환산 합계.
 * [overdue]는 확인 필요 회차를 오래된 날짜순으로 모은 것.
 * [upcoming]은 오늘부터 [UPCOMING_DAYS]일 안에 다음 회차가 있는 활성 규칙을 날짜·이름 순으로 모은 것.
 */
data class RecurringOverview(
    val groups: List<RecurringGroup>,
    val subscriptionAnnual: Long,
    val subscriptionMonthly: Long,
    val overdueCount: Int,
    val upcoming: List<UpcomingSchedule> = emptyList(),
    val overdue: List<OverdueSchedule> = emptyList(),
) {
    val isEmpty: Boolean get() = groups.isEmpty()

    companion object {
        /** 다가오는 일정에 넣는 기간(오늘 포함, 오늘 + 이 일수까지). */
        const val UPCOMING_DAYS = 30

        /** 그룹 안 순서: 활성 → 일시정지 → 종료, 같은 상태면 다음 회차 날짜(없으면 뒤), 이름. */
        fun of(rules: List<RecurringRule>, schedules: List<ScheduledTransaction>, today: LocalDate): RecurringOverview {
            val byRule = schedules.groupBy { it.ruleId }
            val summaries = rules.map { rule ->
                val own = byRule[rule.id].orEmpty()
                val annual = RecurringCost.annual(rule, today)
                RecurringRuleSummary(
                    rule = rule,
                    next = own.filter { it.status == ScheduleStatus.PENDING && it.date >= today }.minByOrNull { it.date },
                    overdueCount = own.count { it.isOverdue(today) },
                    annualCost = annual,
                    monthlyCost = RecurringCost.monthly(annual),
                )
            }
            val order = compareBy<RecurringRuleSummary> { it.rule.status.ordinal }
                .thenBy(nullsLast()) { it.next?.date }
                .thenBy { it.rule.name }
            val groups = RecurringKind.entries.mapNotNull { kind ->
                summaries.filter { it.rule.kind == kind }.sortedWith(order).takeIf { it.isNotEmpty() }?.let { RecurringGroup(kind, it) }
            }
            val subscriptionAnnual = summaries
                .filter { it.rule.kind == RecurringKind.SUBSCRIPTION && it.rule.status == RuleStatus.ACTIVE }
                .sumOf { it.annualCost }
            return RecurringOverview(
                groups = groups,
                subscriptionAnnual = subscriptionAnnual,
                subscriptionMonthly = RecurringCost.monthly(subscriptionAnnual),
                overdueCount = summaries.sumOf { it.overdueCount },
                upcoming = upcoming(summaries, today),
                overdue = overdue(rules, schedules, today),
            )
        }

        private fun overdue(
            rules: List<RecurringRule>,
            schedules: List<ScheduledTransaction>,
            today: LocalDate,
        ): List<OverdueSchedule> {
            val ruleById = rules.associateBy { it.id }
            return schedules.filter { it.isOverdue(today) }
                .mapNotNull { schedule -> ruleById[schedule.ruleId]?.let { OverdueSchedule(it, schedule) } }
                .sortedWith(compareBy<OverdueSchedule> { it.schedule.date }.thenBy { it.rule.name })
        }

        private fun upcoming(summaries: List<RecurringRuleSummary>, today: LocalDate): List<UpcomingSchedule> =
            summaries.mapNotNull { summary ->
                val next = summary.next ?: return@mapNotNull null
                if (summary.rule.status != RuleStatus.ACTIVE) return@mapNotNull null
                val days = today.daysUntil(next.date)
                if (days > UPCOMING_DAYS) return@mapNotNull null
                UpcomingSchedule(summary, next.date, next.amount, days)
            }.sortedWith(compareBy<UpcomingSchedule> { it.date }.thenBy { it.summary.rule.name })
    }
}

class ObserveRecurringOverviewUseCase(
    private val recurring: RecurringRepository,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    operator fun invoke(): Flow<RecurringOverview> =
        combine(recurring.observeRules(), recurring.observeScheduledBetween(MIN_DATE, MAX_DATE)) { rules, schedules ->
            RecurringOverview.of(rules, schedules, clock.todayIn(timeZone))
        }

    private companion object {
        val MIN_DATE = LocalDate(1, 1, 1)
        val MAX_DATE = LocalDate(9999, 12, 31)
    }
}

class GetRecurringRuleUseCase(private val recurring: RecurringRepository) {
    suspend operator fun invoke(id: String): RecurringRule? = recurring.findRule(id)
}
