package io.github.chsssssss.moneybook.feature.asset.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.feature.asset.domain.model.AccountOverview
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.ObserveAccountOverviewUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class AssetUiState(
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    val overview: AccountOverview? = null,
)

class AssetViewModel(observeAccountOverview: ObserveAccountOverviewUseCase) : ViewModel() {
    val uiState: StateFlow<AssetUiState> =
        observeAccountOverview()
            .map { AssetUiState(isLoading = false, overview = it) }
            .catch { emit(AssetUiState(isLoading = false, isError = true)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AssetUiState())
}
