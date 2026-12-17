package io.github.chsssssss.moneybook.feature.savings.presentation.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.ObserveSavingsSummaryUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.SavingsSummary
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class SavingsDetailArgs(val productId: String)

data class SavingsDetailUiState(
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    val notFound: Boolean = false,
    val summary: SavingsSummary? = null,
)

class SavingsDetailViewModel(args: SavingsDetailArgs, observeSummary: ObserveSavingsSummaryUseCase) : ViewModel() {
    val uiState: StateFlow<SavingsDetailUiState> =
        observeSummary(args.productId)
            .map { SavingsDetailUiState(isLoading = false, notFound = it == null, summary = it) }
            .catch { emit(SavingsDetailUiState(isLoading = false, isError = true)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SavingsDetailUiState())
}
