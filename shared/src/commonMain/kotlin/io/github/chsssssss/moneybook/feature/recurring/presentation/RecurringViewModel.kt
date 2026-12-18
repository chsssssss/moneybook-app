package io.github.chsssssss.moneybook.feature.recurring.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.util.AmountInput
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ConfirmScheduledResult
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ConfirmScheduledUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ObserveRecurringOverviewUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.RecurringOverview
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ScheduleChangeResult
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SkipScheduledUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

data class RecurringUiState(
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    val overview: RecurringOverview? = null,
    /** '확인 필요' 목록을 펼쳤는지. */
    val overdueExpanded: Boolean = false,
    val action: OverdueAction? = null,
)

/** 지난 회차를 눌렀을 때 여는 확정·건너뛰기 대화상자 상태. */
data class OverdueAction(
    val scheduleId: String,
    val ruleName: String,
    val date: LocalDate,
    val amountText: String,
    val isVariableAmount: Boolean,
    val amountInvalid: Boolean = false,
    val hasError: Boolean = false,
    val isWorking: Boolean = false,
)

sealed interface RecurringUiEvent {
    data object OverdueToggled : RecurringUiEvent
    data class OverdueClicked(val scheduleId: String) : RecurringUiEvent
    data class AmountChanged(val value: String) : RecurringUiEvent
    data object Confirm : RecurringUiEvent
    data object Skip : RecurringUiEvent
    data object Dismissed : RecurringUiEvent
}

/** 정기관리 탭: 분류별 규칙, 다음 예정일, 확인 필요 회차(바로 확정·건너뛰기), 구독 환산 비용. */
class RecurringViewModel(
    observeOverview: ObserveRecurringOverviewUseCase,
    private val confirmScheduled: ConfirmScheduledUseCase,
    private val skipScheduled: SkipScheduledUseCase,
) : ViewModel() {
    private val overdueExpanded = MutableStateFlow(false)
    private val action = MutableStateFlow<OverdueAction?>(null)
    private var latest: RecurringOverview? = null

    val uiState: StateFlow<RecurringUiState> =
        combine(observeOverview(), overdueExpanded, action) { overview, expanded, action ->
            latest = overview
            RecurringUiState(
                isLoading = false,
                overview = overview,
                overdueExpanded = expanded && overview.overdue.isNotEmpty(),
                action = action,
            )
        }
            .catch { emit(RecurringUiState(isLoading = false, isError = true)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecurringUiState())

    fun onEvent(event: RecurringUiEvent) {
        when (event) {
            RecurringUiEvent.OverdueToggled -> overdueExpanded.update { !it }
            is RecurringUiEvent.OverdueClicked ->
                latest?.overdue?.firstOrNull { it.schedule.id == event.scheduleId }?.let { overdue ->
                    action.value = OverdueAction(
                        scheduleId = overdue.schedule.id,
                        ruleName = overdue.rule.name,
                        date = overdue.schedule.date,
                        amountText = AmountInput.sanitize(overdue.schedule.amount.toString()),
                        isVariableAmount = overdue.rule.isVariableAmount,
                    )
                }
            is RecurringUiEvent.AmountChanged -> action.update {
                it?.copy(amountText = AmountInput.sanitize(event.value), amountInvalid = false, hasError = false)
            }
            RecurringUiEvent.Confirm -> confirm()
            RecurringUiEvent.Skip -> skip()
            RecurringUiEvent.Dismissed -> action.value = null
        }
    }

    private fun confirm() {
        val current = action.value ?: return
        if (current.isWorking) return
        val amount = AmountInput.parse(current.amountText)?.takeIf { it > 0 }
        if (amount == null) {
            action.value = current.copy(amountInvalid = true)
            return
        }
        action.value = current.copy(isWorking = true)
        viewModelScope.launch {
            when (confirmScheduled(current.scheduleId, amount = amount)) {
                is ConfirmScheduledResult.Confirmed,
                is ConfirmScheduledResult.AlreadySettled,
                ConfirmScheduledResult.NotFound,
                -> action.value = null
                is ConfirmScheduledResult.Invalid -> action.update { it?.copy(isWorking = false, hasError = true) }
            }
        }
    }

    private fun skip() {
        val current = action.value ?: return
        if (current.isWorking) return
        action.value = current.copy(isWorking = true)
        viewModelScope.launch {
            when (skipScheduled(current.scheduleId)) {
                ScheduleChangeResult.Done,
                ScheduleChangeResult.NotFound,
                is ScheduleChangeResult.AlreadySettled,
                ScheduleChangeResult.AmountNotPositive,
                -> action.value = null
            }
        }
    }
}
