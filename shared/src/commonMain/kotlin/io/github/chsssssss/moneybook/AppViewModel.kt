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
import kotlinx.coroutines.sync.Mutex

data class AppUiState(
    val isLoading: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

/**
 * 앱 전역 상태(테마 등)와 준비 작업. 시작 시 기본 카테고리 시드, 앱이 보일 때마다([onForeground])
 * 예정 거래 따라잡기(빠진 회차 생성·자동 확정, ADR-0005). 따라잡기는 멱등이고 한 번에 하나만 돈다.
 */
class AppViewModel(
    observeThemeMode: ObserveThemeModeUseCase,
    ensureDefaultCategories: EnsureDefaultCategoriesUseCase,
    private val catchUpSchedules: CatchUpSchedulesUseCase,
) : ViewModel() {
    private val catchUpLock = Mutex()

    init {
        viewModelScope.launch { ensureDefaultCategories() }
    }

    /** 앱 시작·포그라운드 복귀(ON_START) 때 부른다. 이미 도는 중이면 건너뛴다. */
    fun onForeground() {
        viewModelScope.launch {
            if (!catchUpLock.tryLock()) return@launch
            try {
                catchUpSchedules()
            } finally {
                catchUpLock.unlock()
            }
        }
    }

    val uiState: StateFlow<AppUiState> =
        observeThemeMode()
            .map { AppUiState(isLoading = false, themeMode = it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppUiState())
}
