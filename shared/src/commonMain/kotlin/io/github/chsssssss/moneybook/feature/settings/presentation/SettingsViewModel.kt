package io.github.chsssssss.moneybook.feature.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogMetadata
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.CatalogUpdateResult
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.CheckCatalogUpdateUseCase
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.ObserveCatalogMetadataUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.model.EntryReminder
import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.IsNotificationPermittedUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveEntryReminderUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveMonthStartDayUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveThemeModeUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SetEntryReminderEnabledUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SetEntryReminderTimeUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SetMonthStartDayUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SetThemeModeUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalTime

data class SettingsUiState(
    val isLoading: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val monthStartDay: Int = LedgerPeriod.DEFAULT_START_DAY,
    val reminder: EntryReminder = EntryReminder(),
    /** 시스템 알림 권한이 없어 기록 알림을 띄울 수 없음(켜려다 거부한 경우 포함). */
    val isReminderBlocked: Boolean = false,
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
    data class ReminderToggled(val enabled: Boolean) : SettingsUiEvent
    data class ReminderTimeSelected(val time: LocalTime) : SettingsUiEvent

    /** 화면이 보일 때마다. 기기 설정에서 알림 권한을 바꾸고 돌아온 경우를 반영한다. */
    data object ScreenStarted : SettingsUiEvent
    data object CheckCatalogUpdate : SettingsUiEvent
}

class SettingsViewModel(
    observeThemeMode: ObserveThemeModeUseCase,
    private val setThemeMode: SetThemeModeUseCase,
    observeMonthStartDay: ObserveMonthStartDayUseCase,
    private val setMonthStartDay: SetMonthStartDayUseCase,
    observeCatalogMetadata: ObserveCatalogMetadataUseCase,
    private val checkCatalogUpdate: CheckCatalogUpdateUseCase,
    observeEntryReminder: ObserveEntryReminderUseCase,
    private val setEntryReminderEnabled: SetEntryReminderEnabledUseCase,
    private val setEntryReminderTime: SetEntryReminderTimeUseCase,
    private val isNotificationPermitted: IsNotificationPermittedUseCase,
) : ViewModel() {
    private data class CatalogCheck(val isChecking: Boolean = false, val result: CatalogUpdateResult? = null)

    private val catalogCheck = MutableStateFlow(CatalogCheck())

    private data class PermissionCheck(val isPermitted: Boolean = true, val wasRefused: Boolean = false)

    private val permissionCheck = MutableStateFlow(PermissionCheck())

    /** 알림 설정과 '권한이 없어 막힘' 여부. */
    private val reminder = combine(observeEntryReminder(), permissionCheck) { reminder, check ->
        reminder to (!check.isPermitted && (reminder.enabled || check.wasRefused))
    }

    val uiState: StateFlow<SettingsUiState> =
        combine(
            observeThemeMode(),
            observeMonthStartDay(),
            observeCatalogMetadata(),
            catalogCheck,
            reminder,
        ) { theme, startDay, catalog, check, (reminder, isReminderBlocked) ->
            SettingsUiState(
                isLoading = false,
                themeMode = theme,
                monthStartDay = startDay,
                reminder = reminder,
                isReminderBlocked = isReminderBlocked,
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
            is SettingsUiEvent.ReminderToggled -> toggleReminder(event.enabled)
            is SettingsUiEvent.ReminderTimeSelected -> viewModelScope.launch { setEntryReminderTime(event.time) }
            SettingsUiEvent.ScreenStarted -> viewModelScope.launch {
                val permitted = isNotificationPermitted()
                permissionCheck.update { it.copy(isPermitted = permitted) }
            }
            SettingsUiEvent.CheckCatalogUpdate -> checkCatalog()
        }
    }

    private fun toggleReminder(enabled: Boolean) {
        viewModelScope.launch {
            val applied = setEntryReminderEnabled(enabled)
            // 끌 때는 권한을 묻지 않으므로 지난 거부 안내만 지운다.
            permissionCheck.update {
                if (enabled) PermissionCheck(isPermitted = applied, wasRefused = !applied) else it.copy(wasRefused = false)
            }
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
