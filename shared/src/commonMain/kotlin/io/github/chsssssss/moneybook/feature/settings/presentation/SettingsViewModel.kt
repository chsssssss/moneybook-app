package io.github.chsssssss.moneybook.feature.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveMonthStartDayUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveThemeModeUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SetMonthStartDayUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SetThemeModeUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val isLoading: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val monthStartDay: Int = LedgerPeriod.DEFAULT_START_DAY,
)

sealed interface SettingsUiEvent {
    data class ThemeModeSelected(val mode: ThemeMode) : SettingsUiEvent
    data class MonthStartDaySelected(val day: Int) : SettingsUiEvent
}

class SettingsViewModel(
    observeThemeMode: ObserveThemeModeUseCase,
    private val setThemeMode: SetThemeModeUseCase,
    observeMonthStartDay: ObserveMonthStartDayUseCase,
    private val setMonthStartDay: SetMonthStartDayUseCase,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> =
        combine(observeThemeMode(), observeMonthStartDay()) { theme, startDay ->
            SettingsUiState(isLoading = false, themeMode = theme, monthStartDay = startDay)
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun onEvent(event: SettingsUiEvent) {
        when (event) {
            is SettingsUiEvent.ThemeModeSelected -> viewModelScope.launch { setThemeMode(event.mode) }
            is SettingsUiEvent.MonthStartDaySelected -> viewModelScope.launch { setMonthStartDay(event.day) }
        }
    }
}
