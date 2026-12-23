package io.github.chsssssss.moneybook.feature.ledger.domain.usecase

import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.feature.settings.domain.repository.SettingsRepository
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

/**
 * 홈 화면 위젯에 보이는 합계. 모두 원 단위.
 *
 * @property month 오늘이 속한 가계부 월의 이름(1~12). 월 시작일이 1이 아니면 달력의 달과 다를 수 있다.
 * @property monthExpense 지출 − 환불. 음수가 될 수 있다.
 */
data class SpendingSummary(
    val month: Int,
    val monthExpense: Long,
    val monthIncome: Long,
    val todayExpense: Long,
)

/**
 * 이번 가계부 월과 오늘의 합계. 확정 거래만 [LedgerTotals] 규칙으로 원본에서 다시 계산한다.
 *
 * 오늘 날짜는 월 시작일이 바뀌거나 `refresh`가 값을 낼 때 새로 읽는다. 자정·시간대 변경 때 `refresh`로 알려야 한다.
 */
class ObserveSpendingSummaryUseCase(
    private val transactions: TransactionRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
    private val timeZone: () -> TimeZone,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(refresh: Flow<Any> = flowOf(Unit)): Flow<SpendingSummary> =
        combine(settings.observeMonthStartDay(), refresh) { startDay, _ ->
            val today = clock.todayIn(timeZone())
            today to LedgerPeriod.containing(today, startDay)
        }
            .distinctUntilChanged()
            .flatMapLatest { (today, period) ->
                transactions.observeBetween(period.start, period.endInclusive).map { list ->
                    // 계좌 정보는 저축 구분에만 쓰이고 여기서는 수입·지출만 보므로 넘기지 않는다.
                    val totals = LedgerTotals.of(list, emptyMap())
                    SpendingSummary(
                        month = period.name.month.number,
                        monthExpense = totals.expense,
                        monthIncome = totals.income,
                        todayExpense = LedgerTotals.of(list.filter { it.date == today }, emptyMap()).expense,
                    )
                }
            }
            .distinctUntilChanged()
}

/** 다음 날이 시작되는 시각. 날짜가 바뀔 때 위젯을 다시 그리는 예약에 쓴다. */
class GetNextDayStartUseCase(
    private val clock: Clock,
    private val timeZone: () -> TimeZone,
) {
    operator fun invoke(): Instant {
        val zone = timeZone()
        return clock.todayIn(zone).plus(DatePeriod(days = 1)).atStartOfDayIn(zone)
    }
}
