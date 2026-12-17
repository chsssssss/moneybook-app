package io.github.chsssssss.moneybook.feature.recurring.domain.usecase

import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrencePattern
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringRule
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringTarget
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RuleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.repository.RecurringRepository
import io.github.chsssssss.moneybook.feature.savings.domain.repository.SavingsPaymentPlan
import io.github.chsssssss.moneybook.feature.savings.domain.repository.SavingsPaymentRules
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/**
 * 예적금 월 납입 규칙(명세 15.2). 정기관리의 이체 규칙과 같다: 매달 1회, 고정 금액, 자동 확정 안 함
 * (사용자가 확정하면 계좌 간 이체가 생긴다).
 */
class RecurringSavingsPaymentRules(
    private val recurring: RecurringRepository,
    private val ids: IdGenerator,
    private val clock: Clock,
    private val timeZone: TimeZone,
) : SavingsPaymentRules {

    override suspend fun create(plan: SavingsPaymentPlan): String {
        val now = clock.now()
        val rule = RecurringRule(
            id = ids.newId(),
            name = plan.name,
            kind = RecurringKind.TRANSFER,
            target = RecurringTarget.Transfer(plan.fromAccountId, plan.toAccountId),
            amount = plan.amount,
            isVariableAmount = false,
            pattern = RecurrencePattern(RecurrenceFrequency.MONTHLY, 1, plan.firstDate, plan.lastDate),
            autoConfirm = false,
            status = RuleStatus.ACTIVE,
            createdAt = now,
            updatedAt = now,
        )
        recurring.insertRule(rule)
        materialize(recurring, rule, clock.todayIn(timeZone), ids, clock)
        return rule.id
    }

    override suspend fun end(ruleId: String, cancelFrom: LocalDate) {
        val now = clock.now()
        recurring.findScheduledByRule(ruleId)
            .filter { it.status == ScheduleStatus.PENDING && it.date >= cancelFrom }
            .forEach { recurring.updateScheduled(it.copy(status = ScheduleStatus.CANCELED, updatedAt = now)) }
        val rule = recurring.findRule(ruleId) ?: return
        if (rule.status != RuleStatus.ENDED) recurring.updateRule(rule.copy(status = RuleStatus.ENDED, updatedAt = now))
    }
}
