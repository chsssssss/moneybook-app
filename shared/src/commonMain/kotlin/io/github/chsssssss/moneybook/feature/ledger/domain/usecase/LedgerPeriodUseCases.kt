package io.github.chsssssss.moneybook.feature.ledger.domain.usecase

import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

/**
 * 가계부 월 하나의 확정 거래와 합계.
 *
 * @property transactions 날짜 내림차순, 같은 날은 입력 시각 내림차순.
 * @property dailyTotals 거래가 있는 날짜만 담는다.
 */
data class LedgerMonth(
    val period: LedgerPeriod,
    val transactions: List<Transaction>,
    val totals: LedgerTotals,
    val dailyTotals: Map<LocalDate, LedgerTotals>,
)

/** [period]의 거래·합계. 거래나 계좌(저축성 여부)가 바뀌면 다시 계산한다. */
class ObserveLedgerMonthUseCase(
    private val transactions: TransactionRepository,
    private val accounts: AccountRepository,
) {
    operator fun invoke(period: LedgerPeriod): Flow<LedgerMonth> =
        combine(transactions.observeBetween(period.start, period.endInclusive), accounts.observeAccounts()) { list, accountList ->
            val accountMap = accountList.associateBy { it.id }
            LedgerMonth(
                period = period,
                transactions = list.sortedWith(newestFirst),
                totals = LedgerTotals.of(list, accountMap),
                dailyTotals = LedgerTotals.byDate(list, accountMap),
            )
        }
}

/**
 * 전체 내역: [from] 이후(포함) 모든 거래와 날짜별 합계. 화면은 한 달씩 [from]을 앞당겨 더 불러온다.
 *
 * @property hasMore [from]보다 이른 거래가 있으면 true.
 */
data class TransactionHistory(
    val from: LocalDate,
    val transactions: List<Transaction>,
    val dailyTotals: Map<LocalDate, LedgerTotals>,
    val hasMore: Boolean,
)

class ObserveTransactionHistoryUseCase(
    private val transactions: TransactionRepository,
    private val accounts: AccountRepository,
) {
    operator fun invoke(from: LocalDate): Flow<TransactionHistory> =
        combine(
            transactions.observeBetween(from, LAST_DATE),
            transactions.observeEarliestDate(),
            accounts.observeAccounts(),
        ) { list, earliest, accountList ->
            TransactionHistory(
                from = from,
                transactions = list.sortedWith(newestFirst),
                dailyTotals = LedgerTotals.byDate(list, accountList.associateBy { it.id }),
                hasMore = earliest != null && earliest < from,
            )
        }

    private companion object {
        val LAST_DATE = LocalDate(9999, 12, 31)
    }
}

/**
 * 확정 거래가 있는 가계부 월 이름. 기간 선택 시트에서 기록이 있는 달·연도를 표시할 때 쓴다.
 *
 * 월 시작일이 1이 아니면 날짜가 속하는 기간([LedgerPeriod.containing])의 이름으로 센다.
 * 예: 시작일 25, 2027-01-10 거래 → 2026-12.
 */
class ObserveRecordedPeriodsUseCase(
    private val transactions: TransactionRepository,
) {
    operator fun invoke(startDay: Int): Flow<Set<YearMonth>> =
        transactions.observeTransactionDates().map { dates ->
            dates.mapTo(mutableSetOf()) { LedgerPeriod.containing(it, startDay).name }
        }
}

private val newestFirst: Comparator<Transaction> =
    compareByDescending<Transaction> { it.date }.thenByDescending { it.createdAt }
