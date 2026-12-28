package io.github.chsssssss.moneybook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.datetime.CurrentDate
import io.github.chsssssss.moneybook.core.navigation.NewEntryRequests
import io.github.chsssssss.moneybook.core.navigation.UnlockRequests
import io.github.chsssssss.moneybook.feature.card.domain.usecase.EnsureDefaultCardsUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.RecordDueCardPaymentsUseCase
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.CheckCatalogUpdateUseCase
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.LoadBundledCatalogUseCase
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.ObserveCatalogSearchAvailableUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.EnsureDefaultCategoriesUseCase
import io.github.chsssssss.moneybook.feature.purchase.domain.usecase.ObserveUnlockStatusUseCase
import io.github.chsssssss.moneybook.feature.purchase.domain.usecase.RefreshUnlockUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.CatchUpSchedulesUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveThemeModeUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SyncEntryReminderUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

data class AppUiState(
    val isLoading: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isPaidLocked: Boolean = false,
    /** 카드 추가에서 상품 검색을 먼저 열지. */
    val isCatalogSearchAvailable: Boolean = false,
)

/**
 * 앱 전역 상태(테마 등)와 준비 작업. 시작 시 기본 카테고리·기본 통장과 카드(처음 설치 때만) 시드, 앱이 보일 때마다([onForeground])
 * 예정 거래 따라잡기(빠진 회차 생성·자동 확정, ADR-0005)와 카드 대금 자동 상환 기록(ADR-0023). 둘 다 멱등이고 한 번에 하나만 돈다.
 * 오늘 날짜: 포그라운드마다 새로 읽어 켜 둔 채 날이 바뀐 화면을 고친다([CurrentDate]).
 * 카드 카탈로그: 시작 시 내장 파일 적재, 포그라운드마다 24시간 주기 업데이트 확인(ADR-0007).
 * 기록 알림: 설정·거래가 바뀔 때와 포그라운드마다 예약을 다시 맞춘다(ADR-0016).
 * 유료 기능: 포그라운드마다 구매 상태를 확인한다(ADR-0022).
 * 카탈로그 확인은 실패해도 가계부 기능에 영향이 없다.
 */
class AppViewModel(
    observeThemeMode: ObserveThemeModeUseCase,
    ensureDefaultCategories: EnsureDefaultCategoriesUseCase,
    ensureDefaultCards: EnsureDefaultCardsUseCase,
    private val catchUpSchedules: CatchUpSchedulesUseCase,
    private val recordDueCardPayments: RecordDueCardPaymentsUseCase,
    private val loadBundledCatalog: LoadBundledCatalogUseCase,
    private val checkCatalogUpdate: CheckCatalogUpdateUseCase,
    private val syncEntryReminder: SyncEntryReminderUseCase,
    private val newEntryRequests: NewEntryRequests,
    observeUnlockStatus: ObserveUnlockStatusUseCase,
    private val refreshUnlock: RefreshUnlockUseCase,
    private val unlockRequests: UnlockRequests,
    private val currentDate: CurrentDate,
    observeCatalogSearchAvailable: ObserveCatalogSearchAvailableUseCase,
) : ViewModel() {
    private val catchUpLock = Mutex()
    private val catalogLock = Mutex()
    private val bundledCatalogLoaded = CompletableDeferred<Unit>()

    init {
        viewModelScope.launch { ensureDefaultCategories() }
        viewModelScope.launch { ensureDefaultCards() }
        viewModelScope.launch { refreshUnlock.followChanges() }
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
        currentDate.refresh()
        viewModelScope.launch { syncEntryReminder() }
        viewModelScope.launch { refreshUnlock() }
        viewModelScope.launch {
            if (!catchUpLock.tryLock()) return@launch
            try {
                catchUpSchedules()
                // 자동 확정된 카드 지출까지 청구액에 들어가도록 뒤에 부른다.
                recordDueCardPayments()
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

    /** 잠긴 위젯을 눌러 결제 안내를 열어야 하는지. 연 뒤 [onUnlockOpened]를 부른다. */
    val unlockRequested: StateFlow<Boolean> = unlockRequests.pending

    fun onUnlockOpened() = unlockRequests.consume()

    val uiState: StateFlow<AppUiState> =
        combine(
            observeThemeMode(),
            observeUnlockStatus(),
            observeCatalogSearchAvailable().catch { emit(false) },
        ) { themeMode, unlock, isCatalogSearchAvailable ->
            AppUiState(
                isLoading = false,
                themeMode = themeMode,
                isPaidLocked = unlock.isLocked,
                isCatalogSearchAvailable = isCatalogSearchAvailable,
            )
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppUiState())
}
