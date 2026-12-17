package io.github.chsssssss.moneybook.feature.recurring.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ObserveRecurringOverviewUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.RecurringOverview
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class RecurringUiState(
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    val overview: RecurringOverview? = null,
)

/** 정기관리 탭: 분류별 규칙, 다음 예정일, 확인 필요 회차, 구독 환산 비용. */
class RecurringViewModel(observeOverview: ObserveRecurringOverviewUseCase) : ViewModel() {
    val uiState: StateFlow<RecurringUiState> =
        observeOverview()
            .map { RecurringUiState(isLoading = false, overview = it) }
            .catch { emit(RecurringUiState(isLoading = false, isError = true)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecurringUiState())
}
