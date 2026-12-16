package io.github.chsssssss.moneybook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveThemeModeUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class AppUiState(
    val isLoading: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

/** 앱 전역 상태(테마 등). */
class AppViewModel(observeThemeMode: ObserveThemeModeUseCase) : ViewModel() {
    val uiState: StateFlow<AppUiState> =
        observeThemeMode()
            .map { AppUiState(isLoading = false, themeMode = it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppUiState())
}
