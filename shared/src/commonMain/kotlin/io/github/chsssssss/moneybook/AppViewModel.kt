package io.github.chsssssss.moneybook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.navigation.NewEntryRequests
import io.github.chsssssss.moneybook.feature.card.domain.usecase.EnsureDefaultCardsUseCase
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.CheckCatalogUpdateUseCase
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.LoadBundledCatalogUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.EnsureDefaultCategoriesUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.CatchUpSchedulesUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveThemeModeUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SyncEntryReminderUseCase
import kotlinx.coroutines.CompletableDeferred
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
 * 앱 전역 상태(테마 등)와 준비 작업. 시작 시 기본 카테고리·기본 통장과 카드(처음 설치 때만) 시드, 앱이 보일 때마다([onForeground])
 * 예정 거래 따라잡기(빠진 회차 생성·자동 확정, ADR-0005). 따라잡기는 멱등이고 한 번에 하나만 돈다.
 * 카드 카탈로그: 시작 시 내장 파일 적재, 포그라운드마다 24시간 주기 업데이트 확인(ADR-0007).
 * 기록 알림: 설정·거래가 바뀔 때와 포그라운드마다 예약을 다시 맞춘다(ADR-0016).
 * 카탈로그 확인은 실패해도 가계부 기능에 영향이 없다.
 */
class AppViewModel(
    observeThemeMode: ObserveThemeModeUseCase,
    ensureDefaultCategories: EnsureDefaultCategoriesUseCase,
    ensureDefaultCards: EnsureDefaultCardsUseCase,
    private val catchUpSchedules: CatchUpSchedulesUseCase,
    private val loadBundledCatalog: LoadBundledCatalogUseCase,
    private val checkCatalogUpdate: CheckCatalogUpdateUseCase,
    private val syncEntryReminder: SyncEntryReminderUseCase,
    private val newEntryRequests: NewEntryRequests,
) : ViewModel() {
    private val catchUpLock = Mutex()
    private val catalogLock = Mutex()
    private val bundledCatalogLoaded = CompletableDeferred<Unit>()

    init {
        viewModelScope.launch { ensureDefaultCategories() }
        viewModelScope.launch { ensureDefaultCards() }
        viewModelScope.launch { syncEntryReminder.changes().collect { syncEntryReminder() } }
        viewModelScope.launch {
            try {
                loadBundledCatalog()
            } finally {
                bundledCatalogLoaded.complete(Unit)
            }
        }
    }

    /** 앱 시작·포그라운드 복귀(ON_START) 때 부른다. 이미 도는 중이면 건너뛴다. */
    fun onForeground() {
        viewModelScope.launch { syncEntryReminder() }
        viewModelScope.launch {
            if (!catchUpLock.tryLock()) return@launch
            try {
                catchUpSchedules()
            } finally {
                catchUpLock.unlock()
            }
        }
        viewModelScope.launch {
            bundledCatalogLoaded.await()
            if (!catalogLock.tryLock()) return@launch
            try {
                checkCatalogUpdate(force = false)
            } finally {
                catalogLock.unlock()
            }
        }
    }

    /** 기록 알림을 눌러 새 거래 입력을 열어야 하는지. 연 뒤 [onNewEntryOpened]를 부른다. */
    val newEntryRequested: StateFlow<Boolean> = newEntryRequests.pending

    fun onNewEntryOpened() = newEntryRequests.consume()

    val uiState: StateFlow<AppUiState> =
        observeThemeMode()
            .map { AppUiState(isLoading = false, themeMode = it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppUiState())
}
