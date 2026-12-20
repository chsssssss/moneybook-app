package io.github.chsssssss.moneybook.feature.ledger.presentation

import io.github.chsssssss.moneybook.core.model.CategoryIcon
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.LedgerMonth
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.LedgerReferenceData
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerMonthUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveRecordedPeriodsUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveTransactionHistoryUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.TransactionHistory
import io.github.chsssssss.moneybook.core.util.AmountInput
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ConfirmScheduledResult
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ConfirmScheduledUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ObserveScheduledPeriodUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.PendingSchedule
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ScheduleChangeResult
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ScheduledPeriod
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SkipScheduledUseCase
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
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

enum class LedgerViewMode { CALENDAR, LIST }

/**
 * 같은 날짜의 거래 묶음(날짜 내림차순). [scheduled]는 그날의 예정 거래(달력에서 고른 날만 채운다).
 */
data class LedgerDay(
    val date: LocalDate,
    val totals: LedgerTotals,
    val items: List<LedgerItem>,
    val scheduled: List<ScheduledLedgerItem> = emptyList(),
    val scheduledTotals: LedgerTotals = LedgerTotals(),
)

/** 예정 거래 한 줄. [item]의 거래는 확정하면 생길 모양(미리보기)이다. */
data class ScheduledLedgerItem(
    val scheduleId: String,
    val ruleName: String,
    val item: LedgerItem,
    val isVariableAmount: Boolean,
    val isOverdue: Boolean,
)

/** 예정 거래를 눌렀을 때 여는 확정·건너뛰기 대화상자 상태. */
data class ScheduledAction(
    val scheduleId: String,
    val ruleName: String,
    val date: LocalDate,
    val amountText: String,
    val isVariableAmount: Boolean,
    val amountInvalid: Boolean = false,
    val errors: List<TransactionValidationError> = emptyList(),
    val isWorking: Boolean = false,
)

/** 목록 한 줄. 이름은 표시용으로 미리 찾아 둔다(없는 ID면 null). */
data class LedgerItem(
    val transaction: Transaction,
    val categoryName: String?,
    val accountName: String?,
    val toAccountName: String?,
    /** 카테고리 아이콘(지출·수입·환불). 없으면 첫 글자로 표시한다. */
    val categoryIcon: CategoryIcon? = null,
)

data class LedgerUiState(
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    val mode: LedgerViewMode = LedgerViewMode.CALENDAR,
    val today: LocalDate? = null,
    val period: LedgerPeriod? = null,
    val totals: LedgerTotals = LedgerTotals(),
    val dailyTotals: Map<LocalDate, LedgerTotals> = emptyMap(),
    /** 통계 제외 거래가 있는 날(달력에 점으로 표시). */
    val excludedDates: Set<LocalDate> = emptySet(),
    /** 달력에서 고른 날짜(기간 안). */
    val selectedDate: LocalDate? = null,
    val selectedDay: LedgerDay? = null,
    /** 전체 내역(최신순). */
    val history: List<LedgerDay> = emptyList(),
    val historyHasMore: Boolean = false,
    /** 보고 있는 기간의 예정 합계(확정 합계와 따로). */
    val scheduledTotals: LedgerTotals = LedgerTotals(),
    val scheduledDailyTotals: Map<LocalDate, LedgerTotals> = emptyMap(),
    val scheduledAction: ScheduledAction? = null,
    /** 확정 거래가 있는 가계부 월(기간 선택에서 표시). */
    val recordedPeriods: Set<YearMonth> = emptySet(),
)

sealed interface LedgerUiEvent {
    data object PreviousPeriod : LedgerUiEvent
    data object NextPeriod : LedgerUiEvent
    data object GoToToday : LedgerUiEvent

    /** 월 선택 창에서 고른 기간으로 바로 이동한다. */
    data class PeriodSelected(val name: YearMonth) : LedgerUiEvent
    data class DateSelected(val date: LocalDate) : LedgerUiEvent
    data class ModeSelected(val mode: LedgerViewMode) : LedgerUiEvent
    data object LoadMoreHistory : LedgerUiEvent
    data class ScheduledClicked(val scheduleId: String) : LedgerUiEvent
    data class ScheduledAmountChanged(val value: String) : LedgerUiEvent
    data object ConfirmScheduled : LedgerUiEvent
    data object SkipScheduled : LedgerUiEvent
    data object ScheduledDismissed : LedgerUiEvent
}

/**
 * 가계부 탭: 가계부 월 달력(날짜별 합계)·일별 내역·전체 내역.
 * 기간은 월 시작일 설정을 따른다. 합계는 도메인([LedgerTotals])이 계산한다.
 * 예정 거래는 달력·고른 날 내역에 따로 표시하고, 그 자리에서 확정·건너뛸 수 있다.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LedgerViewModel(
    getToday: GetTodayUseCase,
    observeMonthStartDay: ObserveMonthStartDayUseCase,
    private val observeLedgerMonth: ObserveLedgerMonthUseCase,
    private val observeHistory: ObserveTransactionHistoryUseCase,
    observeReferenceData: ObserveLedgerReferenceDataUseCase,
    private val observeScheduledPeriod: ObserveScheduledPeriodUseCase,
    private val confirmScheduled: ConfirmScheduledUseCase,
    private val skipScheduled: SkipScheduledUseCase,
    observeRecordedPeriods: ObserveRecordedPeriodsUseCase,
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

    private val month = period.flatMapLatest { p ->
        combine(observeLedgerMonth(p), observeScheduledPeriod(p.start, p.endInclusive)) { m, s -> m to s }
    }

    private val scheduledAction = MutableStateFlow<ScheduledAction?>(null)

    private val history = combine(period, extraHistoryPeriods) { p, extra ->
        (0 until extra).fold(p) { acc, _ -> acc.previous() }.start
    }.flatMapLatest { observeHistory(it) }

    private val recordedPeriods = observeMonthStartDay().flatMapLatest { observeRecordedPeriods(it) }

    val uiState: StateFlow<LedgerUiState> =
        combine(
            month,
            history,
            observeReferenceData(),
            combine(selectedDate, mode, scheduledAction) { selected, mode, action -> Triple(selected, mode, action) },
            recordedPeriods,
        ) { (month, scheduled), history, reference, (selected, mode, action), recorded ->
            buildState(month, scheduled, history, reference, selected, mode)
                .copy(scheduledAction = action, recordedPeriods = recorded)
        }
            .catch { emit(LedgerUiState(isLoading = false, isError = true)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LedgerUiState())

    private fun buildState(
        month: LedgerMonth,
        scheduled: ScheduledPeriod,
        history: TransactionHistory,
        reference: LedgerReferenceData,
        selected: LocalDate?,
        mode: LedgerViewMode,
    ): LedgerUiState {
        val names = Names(reference, today)
        // 오늘이 이 기간에 있으면 오늘, 아니면 기간 첫날을 기본 선택.
        val selectedDate = selected?.takeIf { it in month.period }
            ?: today.takeIf { it in month.period }
            ?: month.period.start
        val selectedItems = month.transactions.filter { it.date == selectedDate }.map(names::item)
        val selectedScheduled = scheduled.entries.filter { it.schedule.date == selectedDate }.map { names.scheduled(it) }
        pendingById = scheduled.entries.associateBy { it.schedule.id }
        return LedgerUiState(
            isLoading = false,
            mode = mode,
            today = today,
            period = month.period,
            totals = month.totals,
            dailyTotals = month.dailyTotals,
            excludedDates = month.transactions.filter { it.excludedFromStats }.mapTo(mutableSetOf()) { it.date },
            selectedDate = selectedDate,
            selectedDay = LedgerDay(
                date = selectedDate,
                totals = month.dailyTotals[selectedDate] ?: LedgerTotals(),
                items = selectedItems,
                scheduled = selectedScheduled,
                scheduledTotals = scheduled.dailyTotals[selectedDate] ?: LedgerTotals(),
            ),
            history = history.transactions
                .groupBy { it.date }
                .map { (date, list) -> LedgerDay(date, history.dailyTotals[date] ?: LedgerTotals(), list.map(names::item)) },
            historyHasMore = history.hasMore,
            scheduledTotals = scheduled.totals,
            scheduledDailyTotals = scheduled.dailyTotals,
        )
    }

    /** 마지막으로 그린 기간의 예정 거래(대화상자를 열 때 찾는다). */
    private var pendingById: Map<String, PendingSchedule> = emptyMap()

    fun onEvent(event: LedgerUiEvent) {
        val current = uiState.value.period
        when (event) {
            LedgerUiEvent.PreviousPeriod -> current?.let { moveTo(it.previous().name) }
            LedgerUiEvent.NextPeriod -> current?.let { moveTo(it.next().name) }
            is LedgerUiEvent.PeriodSelected -> moveTo(event.name)
            LedgerUiEvent.GoToToday -> {
                periodName.value = null
                selectedDate.value = today
                extraHistoryPeriods.value = 0
            }
            is LedgerUiEvent.DateSelected -> selectedDate.value = event.date
            is LedgerUiEvent.ModeSelected -> mode.value = event.mode
            LedgerUiEvent.LoadMoreHistory -> extraHistoryPeriods.update { it + 1 }
            is LedgerUiEvent.ScheduledClicked -> pendingById[event.scheduleId]?.let { pending ->
                scheduledAction.value = ScheduledAction(
                    scheduleId = pending.schedule.id,
                    ruleName = pending.rule.name,
                    date = pending.schedule.date,
                    amountText = AmountInput.sanitize(pending.schedule.amount.toString()),
                    isVariableAmount = pending.rule.isVariableAmount,
                )
            }
            is LedgerUiEvent.ScheduledAmountChanged -> scheduledAction.update {
                it?.copy(amountText = AmountInput.sanitize(event.value), amountInvalid = false, errors = emptyList())
            }
            LedgerUiEvent.ConfirmScheduled -> confirm()
            LedgerUiEvent.SkipScheduled -> skip()
            LedgerUiEvent.ScheduledDismissed -> scheduledAction.value = null
        }
    }

    private fun confirm() {
        val action = scheduledAction.value ?: return
        if (action.isWorking) return
        val amount = AmountInput.parse(action.amountText)?.takeIf { it > 0 }
        if (amount == null) {
            scheduledAction.value = action.copy(amountInvalid = true)
            return
        }
        scheduledAction.value = action.copy(isWorking = true)
        viewModelScope.launch {
            when (val result = confirmScheduled(action.scheduleId, amount = amount)) {
                is ConfirmScheduledResult.Confirmed,
                is ConfirmScheduledResult.AlreadySettled,
                ConfirmScheduledResult.NotFound,
                -> scheduledAction.value = null
                is ConfirmScheduledResult.Invalid ->
                    scheduledAction.update { it?.copy(isWorking = false, errors = result.errors) }
            }
        }
    }

    private fun skip() {
        val action = scheduledAction.value ?: return
        if (action.isWorking) return
        scheduledAction.value = action.copy(isWorking = true)
        viewModelScope.launch {
            when (skipScheduled(action.scheduleId)) {
                ScheduleChangeResult.Done,
                ScheduleChangeResult.NotFound,
                is ScheduleChangeResult.AlreadySettled,
                ScheduleChangeResult.AmountNotPositive,
                -> scheduledAction.value = null
            }
        }
    }

    private fun moveTo(name: YearMonth) {
        periodName.value = name
        selectedDate.value = null
        extraHistoryPeriods.value = 0
    }

    private class Names(reference: LedgerReferenceData, private val today: LocalDate) {
        private val accounts = reference.accounts.associate { it.id to it.name }
        private val categories = reference.categories.associate { it.id to it.name }
        private val icons = reference.categories.associate { it.id to it.icon }

        fun item(transaction: Transaction): LedgerItem = when (transaction) {
            is Transaction.Expense ->
                LedgerItem(transaction, categories[transaction.categoryId], account(transaction.payment), null, icons[transaction.categoryId])
            is Transaction.Income ->
                LedgerItem(transaction, categories[transaction.categoryId], accounts[transaction.accountId], null, icons[transaction.categoryId])
            is Transaction.Transfer ->
                LedgerItem(transaction, null, accounts[transaction.fromAccountId], accounts[transaction.toAccountId])
            is Transaction.Refund ->
                LedgerItem(transaction, categories[transaction.categoryId], account(transaction.payment), null, icons[transaction.categoryId])
            is Transaction.CardPayment -> LedgerItem(transaction, null, accounts[transaction.accountId], null)
            is Transaction.BalanceAdjustment -> LedgerItem(transaction, null, accounts[transaction.accountId], null)
        }

        fun scheduled(pending: PendingSchedule): ScheduledLedgerItem = ScheduledLedgerItem(
            scheduleId = pending.schedule.id,
            ruleName = pending.rule.name,
            item = item(pending.preview),
            isVariableAmount = pending.rule.isVariableAmount,
            isOverdue = pending.schedule.isOverdue(today),
        )

        private fun account(payment: PaymentMethod): String? = when (payment) {
            is PaymentMethod.Account -> accounts[payment.accountId]
            is PaymentMethod.CheckCard -> accounts[payment.accountId]
            is PaymentMethod.CreditCard -> null
        }
    }
}
