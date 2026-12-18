package io.github.chsssssss.moneybook.feature.asset.domain.usecase

import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.feature.asset.domain.model.MonthlyFlow
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.feature.settings.domain.repository.SettingsRepository
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/** 오늘이 속한 가계부 월(월 시작일 설정 반영)의 수입·지출. 확정 거래만 원본에서 다시 계산한다. */
class ObserveMonthlyFlowUseCase(
    private val accountRepository: AccountRepository,
    private val transactionRepository: TransactionRepository,
    private val settingsRepository: SettingsRepository,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    operator fun invoke(): Flow<MonthlyFlow> =
        combine(
            accountRepository.observeAccounts(),
            transactionRepository.observeAll(),
            settingsRepository.observeMonthStartDay(),
        ) { accounts, transactions, startDay ->
            val period = LedgerPeriod.containing(clock.todayIn(timeZone), startDay)
            val inPeriod = transactions.filter { it.date in period }
            MonthlyFlow(
                period = period,
                totals = LedgerTotals.of(inPeriod, accounts.associateBy { it.id }),
                byAccount = LedgerTotals.byAccount(inPeriod),
            )
        }
}
