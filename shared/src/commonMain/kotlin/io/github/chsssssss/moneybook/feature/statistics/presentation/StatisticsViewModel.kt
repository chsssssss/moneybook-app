package io.github.chsssssss.moneybook.feature.statistics.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.datetime.CurrentDate
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.LedgerReferenceData
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveMonthStartDayUseCase
import io.github.chsssssss.moneybook.feature.statistics.domain.model.AmountShare
import io.github.chsssssss.moneybook.feature.statistics.domain.model.MonthTotals
import io.github.chsssssss.moneybook.feature.statistics.domain.model.MonthlyStatistics
import io.github.chsssssss.moneybook.feature.statistics.domain.model.PaymentKey
import io.github.chsssssss.moneybook.feature.statistics.domain.model.YearlyStatistics
import io.github.chsssssss.moneybook.feature.statistics.domain.usecase.ObserveMonthlyStatisticsUseCase
import io.github.chsssssss.moneybook.feature.statistics.domain.usecase.ObserveYearlyStatisticsUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

enum class StatisticsMode { MONTH, YEAR }

/**
 * 비중 목록 한 줄. [name]이 null이면 지워졌거나 알 수 없는 항목이다.
 *
 * @property id 누르면 내역을 열 카테고리 ID(카테고리 목록에서만).
 * @property cardKind 결제수단 목록에서 카드 묶음이면 그 카드 종류(카드가 지워졌으면 null이어도 [isCard]는 true).
 */
data class ShareRow(
    val name: String?,
    val amount: Long,
    val shareBp: Int?,
    val isCard: Boolean = false,
    val cardKind: CardKind? = null,
    val id: String? = null,
)

data class StatisticsUiState(
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    val mode: StatisticsMode = StatisticsMode.MONTH,
    /** 오늘이 속한 기간(월간) 또는 해(연간)를 보고 있으면 true. */
    val isCurrent: Boolean = true,
    val monthly: MonthlyStatistics? = null,
    /** 월간 화면의 월별 지출 막대: 고른 달이 속한 해의 가계부 월 12개. */
    val monthTrend: List<MonthTotals> = emptyList(),
    val categories: List<ShareRow> = emptyList(),
    val payments: List<ShareRow> = emptyList(),
    val yearly: YearlyStatistics? = null,
    val yearlyCategories: List<ShareRow> = emptyList(),
    /** 보고 있는 기간의 첫날과 마지막 날. 카테고리 내역을 같은 기간으로 연다. */
    val rangeStart: LocalDate? = null,
    val rangeEnd: LocalDate? = null,
)

sealed interface StatisticsUiEvent {
    data class ModeSelected(val mode: StatisticsMode) : StatisticsUiEvent
    data object Previous : StatisticsUiEvent
    data object Next : StatisticsUiEvent
    data object Current : StatisticsUiEvent
}

/**
 * 통계 탭: 가계부 월(월 시작일 설정을 따름) 또는 한 해의 통계. 계산은 모두 도메인 엔진이 하고,
 * 여기서는 ID를 이름으로 바꾸기만 한다.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StatisticsViewModel(
    currentDate: CurrentDate,
    observeMonthStartDay: ObserveMonthStartDayUseCase,
    private val observeMonthly: ObserveMonthlyStatisticsUseCase,
    private val observeYearly: ObserveYearlyStatisticsUseCase,
    observeReferenceData: ObserveLedgerReferenceDataUseCase,
) : ViewModel() {

    private val mode = MutableStateFlow(StatisticsMode.MONTH)

    /** 현재 기간·해에서 몇 칸 옮겼는지. 월간은 달 수, 연간은 해 수. */
    private val monthOffset = MutableStateFlow(0)
    private val yearOffset = MutableStateFlow(0)

    private sealed interface Content {
        data class Month(val statistics: MonthlyStatistics, val isCurrent: Boolean, val trend: List<MonthTotals>) : Content
        data class Year(val statistics: YearlyStatistics, val isCurrent: Boolean, val startDay: Int) : Content
    }

    private val content: Flow<Content> =
        combine(mode, observeMonthStartDay(), monthOffset, yearOffset, currentDate.today, ::Selection).flatMapLatest { selection ->
            val current = LedgerPeriod.containing(selection.today, selection.startDay)
            when (selection.mode) {
                StatisticsMode.MONTH -> {
                    val period = current.shift(selection.months)
                    combine(observeMonthly(period), observeYearly(period.name.year, selection.startDay)) { monthly, yearly ->
                        Content.Month(monthly, selection.months == 0, yearly.months)
                    }
                }
                StatisticsMode.YEAR ->
                    observeYearly(current.name.year + selection.years, selection.startDay)
                        .map { Content.Year(it, selection.years == 0, selection.startDay) }
            }
        }

    val uiState: StateFlow<StatisticsUiState> =
        combine(content, observeReferenceData()) { content, reference -> buildState(content, reference) }
            .catch { emit(StatisticsUiState(isLoading = false, isError = true, mode = mode.value)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatisticsUiState())

    fun onEvent(event: StatisticsUiEvent) {
        val offset = if (mode.value == StatisticsMode.MONTH) monthOffset else yearOffset
        when (event) {
            is StatisticsUiEvent.ModeSelected -> mode.value = event.mode
            StatisticsUiEvent.Previous -> offset.update { it - 1 }
            StatisticsUiEvent.Next -> offset.update { it + 1 }
            StatisticsUiEvent.Current -> offset.value = 0
        }
    }

    private fun buildState(content: Content, reference: LedgerReferenceData): StatisticsUiState {
        val categories = reference.categories.associate { it.id to it.name }
        val accounts = reference.accounts.associate { it.id to it.name }
        val cards = reference.cards.associateBy { it.id }
        fun categoryRows(list: List<AmountShare<String>>) = list.map { ShareRow(categories[it.key], it.amount, it.shareBp, id = it.key) }
        return when (content) {
            is Content.Month -> StatisticsUiState(
                isLoading = false,
                mode = StatisticsMode.MONTH,
                isCurrent = content.isCurrent,
                monthly = content.statistics,
                rangeStart = content.statistics.period.start,
                rangeEnd = content.statistics.period.endInclusive,
                monthTrend = content.trend,
                categories = categoryRows(content.statistics.expenseByCategory),
                payments = content.statistics.expenseByPayment.map { share ->
                    when (val key = share.key) {
                        is PaymentKey.Account -> ShareRow(accounts[key.accountId], share.amount, share.shareBp)
                        is PaymentKey.Card -> ShareRow(cards[key.cardId]?.name, share.amount, share.shareBp, isCard = true, cardKind = cards[key.cardId]?.kind)
                    }
                },
            )
            is Content.Year -> StatisticsUiState(
                isLoading = false,
                mode = StatisticsMode.YEAR,
                isCurrent = content.isCurrent,
                yearly = content.statistics,
                rangeStart = LedgerPeriod(YearMonth(content.statistics.year, 1), content.startDay).start,
                rangeEnd = LedgerPeriod(YearMonth(content.statistics.year, 12), content.startDay).endInclusive,
                yearlyCategories = categoryRows(content.statistics.expenseByCategory),
            )
        }
    }

    private data class Selection(
        val mode: StatisticsMode,
        val startDay: Int,
        val months: Int,
        val years: Int,
        val today: LocalDate,
    )
}

private fun LedgerPeriod.shift(months: Int): LedgerPeriod {
    var period = this
    repeat(if (months >= 0) months else -months) { period = if (months >= 0) period.next() else period.previous() }
    return period
}

