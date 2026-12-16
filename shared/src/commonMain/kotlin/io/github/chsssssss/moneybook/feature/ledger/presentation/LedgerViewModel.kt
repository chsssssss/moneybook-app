package io.github.chsssssss.moneybook.feature.ledger.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.LedgerMonth
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.LedgerReferenceData
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerMonthUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveTransactionHistoryUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.TransactionHistory
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveMonthStartDayUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

enum class LedgerViewMode { CALENDAR, LIST }

/** 같은 날짜의 거래 묶음(날짜 내림차순). */
data class LedgerDay(val date: LocalDate, val totals: LedgerTotals, val items: List<LedgerItem>)

/** 목록 한 줄. 이름은 표시용으로 미리 찾아 둔다(없는 ID면 null). */
data class LedgerItem(
    val transaction: Transaction,
    val categoryName: String?,
    val accountName: String?,
    val toAccountName: String?,
)

data class LedgerUiState(
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    val mode: LedgerViewMode = LedgerViewMode.CALENDAR,
    val today: LocalDate? = null,
    val period: LedgerPeriod? = null,
    val totals: LedgerTotals = LedgerTotals(),
    val dailyTotals: Map<LocalDate, LedgerTotals> = emptyMap(),
    /** 달력에서 고른 날짜(기간 안). */
    val selectedDate: LocalDate? = null,
    val selectedDay: LedgerDay? = null,
    /** 전체 내역(최신순). */
    val history: List<LedgerDay> = emptyList(),
    val historyHasMore: Boolean = false,
)

sealed interface LedgerUiEvent {
    data object PreviousPeriod : LedgerUiEvent
    data object NextPeriod : LedgerUiEvent
    data object GoToToday : LedgerUiEvent
    data class DateSelected(val date: LocalDate) : LedgerUiEvent
    data class ModeSelected(val mode: LedgerViewMode) : LedgerUiEvent
    data object LoadMoreHistory : LedgerUiEvent
}

/**
 * 가계부 탭: 가계부 월 달력(날짜별 합계)·일별 내역·전체 내역.
 * 기간은 월 시작일 설정을 따른다. 합계는 도메인([LedgerTotals])이 계산한다.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LedgerViewModel(
    getToday: GetTodayUseCase,
    observeMonthStartDay: ObserveMonthStartDayUseCase,
    private val observeLedgerMonth: ObserveLedgerMonthUseCase,
    private val observeHistory: ObserveTransactionHistoryUseCase,
    observeReferenceData: ObserveLedgerReferenceDataUseCase,
) : ViewModel() {

    private val today = getToday()

    /** 보고 있는 기간의 이름(월). null이면 오늘이 속한 기간. */
    private val periodName = MutableStateFlow<YearMonth?>(null)
    private val selectedDate = MutableStateFlow<LocalDate?>(null)
    private val mode = MutableStateFlow(LedgerViewMode.CALENDAR)

    /** 전체 내역에서 더 불러온 기간 수(0 = 보고 있는 기간부터). */
    private val extraHistoryPeriods = MutableStateFlow(0)

    private val period = combine(observeMonthStartDay(), periodName) { startDay, name ->
        if (name == null) LedgerPeriod.containing(today, startDay) else LedgerPeriod(name, startDay)
    }

    private val month = period.flatMapLatest { observeLedgerMonth(it) }

    private val history = combine(period, extraHistoryPeriods) { p, extra ->
        (0 until extra).fold(p) { acc, _ -> acc.previous() }.start
    }.flatMapLatest { observeHistory(it) }

    val uiState: StateFlow<LedgerUiState> =
        combine(month, history, observeReferenceData(), selectedDate, mode) { month, history, reference, selected, mode ->
            buildState(month, history, reference, selected, mode)
        }
            .catch { emit(LedgerUiState(isLoading = false, isError = true)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LedgerUiState())

    private fun buildState(
        month: LedgerMonth,
        history: TransactionHistory,
        reference: LedgerReferenceData,
        selected: LocalDate?,
        mode: LedgerViewMode,
    ): LedgerUiState {
        val names = Names(reference)
        // 오늘이 이 기간에 있으면 오늘, 아니면 기간 첫날을 기본 선택.
        val selectedDate = selected?.takeIf { it in month.period }
            ?: today.takeIf { it in month.period }
            ?: month.period.start
        val selectedItems = month.transactions.filter { it.date == selectedDate }.map(names::item)
        return LedgerUiState(
            isLoading = false,
            mode = mode,
            today = today,
            period = month.period,
            totals = month.totals,
            dailyTotals = month.dailyTotals,
            selectedDate = selectedDate,
            selectedDay = LedgerDay(selectedDate, month.dailyTotals[selectedDate] ?: LedgerTotals(), selectedItems),
            history = history.transactions
                .groupBy { it.date }
                .map { (date, list) -> LedgerDay(date, history.dailyTotals[date] ?: LedgerTotals(), list.map(names::item)) },
            historyHasMore = history.hasMore,
        )
    }

    fun onEvent(event: LedgerUiEvent) {
        val current = uiState.value.period
        when (event) {
            LedgerUiEvent.PreviousPeriod -> current?.let { moveTo(it.previous().name) }
            LedgerUiEvent.NextPeriod -> current?.let { moveTo(it.next().name) }
            LedgerUiEvent.GoToToday -> {
                periodName.value = null
                selectedDate.value = today
                extraHistoryPeriods.value = 0
            }
            is LedgerUiEvent.DateSelected -> selectedDate.value = event.date
            is LedgerUiEvent.ModeSelected -> mode.value = event.mode
            LedgerUiEvent.LoadMoreHistory -> extraHistoryPeriods.update { it + 1 }
        }
    }

    private fun moveTo(name: YearMonth) {
        periodName.value = name
        selectedDate.value = null
        extraHistoryPeriods.value = 0
    }

    private class Names(reference: LedgerReferenceData) {
        private val accounts = reference.accounts.associate { it.id to it.name }
        private val categories = reference.categories.associate { it.id to it.name }

        fun item(transaction: Transaction): LedgerItem = when (transaction) {
            is Transaction.Expense -> LedgerItem(transaction, categories[transaction.categoryId], account(transaction.payment), null)
            is Transaction.Income -> LedgerItem(transaction, categories[transaction.categoryId], accounts[transaction.accountId], null)
            is Transaction.Transfer ->
                LedgerItem(transaction, null, accounts[transaction.fromAccountId], accounts[transaction.toAccountId])
            is Transaction.Refund -> LedgerItem(transaction, categories[transaction.categoryId], account(transaction.payment), null)
            is Transaction.CardPayment -> LedgerItem(transaction, null, accounts[transaction.accountId], null)
            is Transaction.BalanceAdjustment -> LedgerItem(transaction, null, accounts[transaction.accountId], null)
        }

        private fun account(payment: PaymentMethod): String? = when (payment) {
            is PaymentMethod.Account -> accounts[payment.accountId]
            is PaymentMethod.CheckCard -> accounts[payment.accountId]
            is PaymentMethod.CreditCard -> null
        }
    }
}
