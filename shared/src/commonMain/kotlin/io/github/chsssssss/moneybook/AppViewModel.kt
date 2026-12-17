package io.github.chsssssss.moneybook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.EnsureDefaultCategoriesUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.CatchUpSchedulesUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveThemeModeUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppUiState(
    val isLoading: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

/** 앱 전역 상태(테마 등)와 시작 시 한 번 하는 준비 작업(기본 카테고리 시드, 예정 거래 따라잡기). */
class AppViewModel(
    observeThemeMode: ObserveThemeModeUseCase,
    ensureDefaultCategories: EnsureDefaultCategoriesUseCase,
    catchUpSchedules: CatchUpSchedulesUseCase,
) : ViewModel() {
    init {
        viewModelScope.launch {
            ensureDefaultCategories()
            catchUpSchedules()
        }
    }

    val uiState: StateFlow<AppUiState> =
        observeThemeMode()
            .map { AppUiState(isLoading = false, themeMode = it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppUiState())
}
