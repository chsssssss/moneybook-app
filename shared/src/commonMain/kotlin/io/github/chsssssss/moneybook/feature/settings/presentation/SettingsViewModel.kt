package io.github.chsssssss.moneybook.feature.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogMetadata
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.CatalogUpdateResult
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.CheckCatalogUpdateUseCase
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.ObserveCatalogMetadataUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveMonthStartDayUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveThemeModeUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SetMonthStartDayUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SetThemeModeUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val isLoading: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val monthStartDay: Int = LedgerPeriod.DEFAULT_START_DAY,
    /** 저장된 카드 상품 데이터 버전(없으면 아직 적재 전). */
    val catalog: CatalogMetadata? = null,
    val catalogUpdateAvailable: Boolean = false,
    val isCheckingCatalog: Boolean = false,
    /** 마지막 수동 확인 결과(화면에 한 번 보여 준다). */
    val catalogResult: CatalogUpdateResult? = null,
)

sealed interface SettingsUiEvent {
    data class ThemeModeSelected(val mode: ThemeMode) : SettingsUiEvent
    data class MonthStartDaySelected(val day: Int) : SettingsUiEvent
    data object CheckCatalogUpdate : SettingsUiEvent
}

class SettingsViewModel(
    observeThemeMode: ObserveThemeModeUseCase,
    private val setThemeMode: SetThemeModeUseCase,
    observeMonthStartDay: ObserveMonthStartDayUseCase,
    private val setMonthStartDay: SetMonthStartDayUseCase,
    observeCatalogMetadata: ObserveCatalogMetadataUseCase,
    private val checkCatalogUpdate: CheckCatalogUpdateUseCase,
) : ViewModel() {
    private data class CatalogCheck(val isChecking: Boolean = false, val result: CatalogUpdateResult? = null)

    private val catalogCheck = MutableStateFlow(CatalogCheck())

    val uiState: StateFlow<SettingsUiState> =
        combine(observeThemeMode(), observeMonthStartDay(), observeCatalogMetadata(), catalogCheck) { theme, startDay, catalog, check ->
            SettingsUiState(
                isLoading = false,
                themeMode = theme,
                monthStartDay = startDay,
                catalog = catalog,
                catalogUpdateAvailable = checkCatalogUpdate.isAvailable,
                isCheckingCatalog = check.isChecking,
                catalogResult = check.result,
            )
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun onEvent(event: SettingsUiEvent) {
        when (event) {
            is SettingsUiEvent.ThemeModeSelected -> viewModelScope.launch { setThemeMode(event.mode) }
            is SettingsUiEvent.MonthStartDaySelected -> viewModelScope.launch { setMonthStartDay(event.day) }
            SettingsUiEvent.CheckCatalogUpdate -> checkCatalog()
        }
    }

    private fun checkCatalog() {
        if (catalogCheck.value.isChecking) return
        catalogCheck.value = CatalogCheck(isChecking = true)
        viewModelScope.launch {
            catalogCheck.value = CatalogCheck(result = checkCatalogUpdate(force = true))
        }
    }
}
