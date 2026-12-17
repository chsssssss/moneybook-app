package io.github.chsssssss.moneybook.feature.savings.presentation.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.ObserveSavingsSummariesUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.SavingsSummary
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class SavingsListUiState(
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    val items: List<SavingsSummary> = emptyList(),
)

class SavingsListViewModel(observeSummaries: ObserveSavingsSummariesUseCase) : ViewModel() {
    val uiState: StateFlow<SavingsListUiState> =
        observeSummaries()
            .map { SavingsListUiState(isLoading = false, items = it) }
            .catch { emit(SavingsListUiState(isLoading = false, isError = true)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SavingsListUiState())
}
