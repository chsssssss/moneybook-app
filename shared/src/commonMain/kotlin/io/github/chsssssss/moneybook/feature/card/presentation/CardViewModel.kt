package io.github.chsssssss.moneybook.feature.card.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.feature.card.domain.usecase.CardStatus
import io.github.chsssssss.moneybook.feature.card.domain.usecase.ObserveCardOverviewUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class CardUiState(
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    val cards: List<CardStatus> = emptyList(),
)

/** 카드 탭(명세 8.3): 카드별 실적·미상환·다음 예상 청구. 사용 중인 카드를 먼저 보여 준다. */
class CardViewModel(observeOverview: ObserveCardOverviewUseCase) : ViewModel() {
    val uiState: StateFlow<CardUiState> =
        observeOverview()
            .map { list -> CardUiState(isLoading = false, cards = list.sortedByDescending { it.card.isActive }) }
            .catch { emit(CardUiState(isLoading = false, isError = true)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CardUiState())
}
