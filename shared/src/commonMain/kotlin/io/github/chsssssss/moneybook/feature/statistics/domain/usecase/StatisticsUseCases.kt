package io.github.chsssssss.moneybook.feature.statistics.domain.usecase

import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.repository.RecurringRepository
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ObserveScheduledPeriodUseCase
import io.github.chsssssss.moneybook.feature.statistics.domain.model.ExpenseOrigin
import io.github.chsssssss.moneybook.feature.statistics.domain.model.MonthlyStatistics
import io.github.chsssssss.moneybook.feature.statistics.domain.model.YearlyStatistics
import io.github.chsssssss.moneybook.feature.statistics.domain.service.StatisticsEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.YearMonth

/**
 * 확정 거래 ID → 지출 출처(ACCOUNTING_RULES 6.1). 반복 규칙 회차에서 확정된 거래만 담는다.
 * 구독 규칙이면 [ExpenseOrigin.SUBSCRIPTION], 다른 규칙이면 [ExpenseOrigin.REGULAR].
 */
class ObserveExpenseOriginsUseCase(private val recurring: RecurringRepository) {
    operator fun invoke(): Flow<Map<String, ExpenseOrigin>> =
        combine(recurring.observeLinkedScheduled(), recurring.observeRules()) { schedules, rules ->
            val kinds = rules.associate { it.id to it.kind }
            schedules.mapNotNull { schedule ->
                val transactionId = schedule.transactionId ?: return@mapNotNull null
                val kind = kinds[schedule.ruleId] ?: return@mapNotNull null
                transactionId to originOf(kind)
            }.toMap()
        }
}

internal fun originOf(kind: RecurringKind): ExpenseOrigin =
    if (kind == RecurringKind.SUBSCRIPTION) ExpenseOrigin.SUBSCRIPTION else ExpenseOrigin.REGULAR

/** 가계부 월 [period]의 통계. 확정 거래·계좌·반복 규칙·예정 거래가 바뀌면 다시 계산한다. */
class ObserveMonthlyStatisticsUseCase(
    private val transactions: TransactionRepository,
    private val accounts: AccountRepository,
    private val origins: ObserveExpenseOriginsUseCase,
    private val scheduledPeriod: ObserveScheduledPeriodUseCase,
) {
    operator fun invoke(period: LedgerPeriod): Flow<MonthlyStatistics> =
        combine(
            transactions.observeBetween(period.previous().start, period.endInclusive),
            accounts.observeAccounts(),
            origins(),
            scheduledPeriod(period.start, period.endInclusive),
        ) { list, accountList, originMap, scheduled ->
            val planned = scheduled.entries.map { it.preview }
            val plannedOrigins = scheduled.entries.associate { it.preview.id to originOf(it.rule.kind) }
            StatisticsEngine.monthly(
                period = period,
                transactions = list,
                accounts = accountList.associateBy { it.id },
                origins = originMap + plannedOrigins,
                planned = planned,
            )
        }
}

/** [year]년 이름을 가진 가계부 월 12개의 통계. 월 시작일은 [startDay]. */
class ObserveYearlyStatisticsUseCase(
    private val transactions: TransactionRepository,
    private val accounts: AccountRepository,
    private val origins: ObserveExpenseOriginsUseCase,
    private val scheduledPeriod: ObserveScheduledPeriodUseCase,
) {
    operator fun invoke(year: Int, startDay: Int): Flow<YearlyStatistics> {
        val first = LedgerPeriod(YearMonth(year, 1), startDay).start
        val last = LedgerPeriod(YearMonth(year, 12), startDay).endInclusive
        return combine(
            transactions.observeBetween(first, last),
            accounts.observeAccounts(),
            origins(),
            scheduledPeriod(first, last),
        ) { list, accountList, originMap, scheduled ->
            StatisticsEngine.yearly(
                year = year,
                startDay = startDay,
                transactions = list,
                accounts = accountList.associateBy { it.id },
                origins = originMap + scheduled.entries.associate { it.preview.id to originOf(it.rule.kind) },
                planned = scheduled.entries.map { it.preview },
            )
        }
    }
}
