package io.github.chsssssss.moneybook.feature.recurring.domain.usecase

import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringRule
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduledTransaction
import io.github.chsssssss.moneybook.feature.recurring.domain.repository.RecurringRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.LocalDate

/**
 * 아직 확정하지 않은 회차 하나. [preview]는 확정하면 생길 거래 모양(ID는 회차 ID)으로,
 * 표시와 예정 합계 계산에만 쓰고 저장하지 않는다.
 */
data class PendingSchedule(
    val schedule: ScheduledTransaction,
    val rule: RecurringRule,
    val preview: Transaction,
)

/**
 * 기간의 예정 거래와 예정 합계. 확정 거래 합계와 같은 정의(ACCOUNTING_RULES 6장)를 적용하되 따로 합산한다.
 *
 * @property entries 날짜 오름차순.
 * @property dailyTotals 예정 거래가 있는 날짜만.
 */
data class ScheduledPeriod(
    val entries: List<PendingSchedule>,
    val totals: LedgerTotals,
    val dailyTotals: Map<LocalDate, LedgerTotals>,
)

/** [start] ~ [endInclusive]의 PENDING 회차(확정·건너뛰기·취소 제외). */
class ObserveScheduledPeriodUseCase(
    private val recurring: RecurringRepository,
    private val accounts: AccountRepository,
) {
    operator fun invoke(start: LocalDate, endInclusive: LocalDate): Flow<ScheduledPeriod> =
        combine(
            recurring.observeScheduledBetween(start, endInclusive),
            recurring.observeRules(),
            accounts.observeAccounts(),
        ) { schedules, rules, accountList ->
            val ruleMap = rules.associateBy { it.id }
            val entries = schedules
                .filter { it.status == ScheduleStatus.PENDING }
                .mapNotNull { schedule ->
                    val rule = ruleMap[schedule.ruleId] ?: return@mapNotNull null
                    PendingSchedule(schedule, rule, rule.toTransaction(schedule.id, schedule.amount, schedule.date, schedule.createdAt))
                }
                .sortedWith(compareBy({ it.schedule.date }, { it.rule.name }))
            val previews = entries.map { it.preview }
            val accountMap = accountList.associateBy { it.id }
            ScheduledPeriod(entries, LedgerTotals.of(previews, accountMap), LedgerTotals.byDate(previews, accountMap))
        }
}
