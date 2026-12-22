package io.github.chsssssss.moneybook.feature.yearend.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.feature.yearend.domain.model.YearEndTaxSummary
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.ObserveYearEndTaxUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class YearEndTaxArgs(val year: Int)

data class YearEndTaxUiState(
    val year: Int,
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    val summary: YearEndTaxSummary? = null,
)

sealed interface YearEndTaxUiEvent {
    data object PreviousYear : YearEndTaxUiEvent
    data object NextYear : YearEndTaxUiEvent
}

/** 연말정산 화면: 고른 해의 사용액과 예상 공제액. 계산은 도메인 엔진이 한다. */
@OptIn(ExperimentalCoroutinesApi::class)
class YearEndTaxViewModel(
    args: YearEndTaxArgs,
    private val observeYearEndTax: ObserveYearEndTaxUseCase,
) : ViewModel() {
    private val year = MutableStateFlow(args.year)

    val uiState: StateFlow<YearEndTaxUiState> =
        year.flatMapLatest { selected ->
            observeYearEndTax(selected)
                .map { YearEndTaxUiState(selected, isLoading = false, summary = it) }
                .catch { emit(YearEndTaxUiState(selected, isLoading = false, isError = true)) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), YearEndTaxUiState(args.year))

    fun onEvent(event: YearEndTaxUiEvent) {
        when (event) {
            YearEndTaxUiEvent.PreviousYear -> year.update { it - 1 }
            YearEndTaxUiEvent.NextYear -> year.update { it + 1 }
        }
    }
}
