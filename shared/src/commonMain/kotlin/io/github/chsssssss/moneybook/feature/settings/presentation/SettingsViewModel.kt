package io.github.chsssssss.moneybook.feature.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveThemeModeUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SetThemeModeUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val isLoading: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

sealed interface SettingsUiEvent {
    data class ThemeModeSelected(val mode: ThemeMode) : SettingsUiEvent
}

class SettingsViewModel(
    observeThemeMode: ObserveThemeModeUseCase,
    private val setThemeMode: SetThemeModeUseCase,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> =
        observeThemeMode()
            .map { SettingsUiState(isLoading = false, themeMode = it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun onEvent(event: SettingsUiEvent) {
        when (event) {
            is SettingsUiEvent.ThemeModeSelected -> viewModelScope.launch { setThemeMode(event.mode) }
        }
    }
}
