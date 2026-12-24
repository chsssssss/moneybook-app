package io.github.chsssssss.moneybook.feature.purchase.domain.service

import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseAttempt
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseQuery
import io.github.chsssssss.moneybook.feature.purchase.domain.model.UnlockStatus
import io.github.chsssssss.moneybook.feature.purchase.domain.repository.PurchaseStore
import io.github.chsssssss.moneybook.feature.purchase.domain.repository.UnlockCopy
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** 앱 전체의 잠금 상태를 든다. 화면과 위젯이 같은 값을 보도록 앱에 하나만 둔다. */
class UnlockTracker(
    private val store: PurchaseStore,
    private val copy: UnlockCopy,
) {
    // 늦게 끝난 조회가 방금 마친 구매를 덮지 않게 한 번에 하나만 반영한다.
    private val lock = Mutex()
    private val _status = MutableStateFlow(if (store.market == null) UnlockStatus.NOT_ON_SALE else UnlockStatus.CHECKING)
    val status: StateFlow<UnlockStatus> = _status.asStateFlow()

    /** 스토어에 다시 물어본다. [restore]는 사용자가 '구매 복원'을 눌렀을 때만 true다. */
    suspend fun refresh(restore: Boolean = false): PurchaseQuery = lock.withLock {
        if (store.market == null) return@withLock PurchaseQuery.UNAVAILABLE
        if (_status.value == UnlockStatus.CHECKING && copy.isUnlocked()) _status.value = UnlockStatus.UNLOCKED
        // 복원은 로그인 창을 기다릴 수 있어 시간을 제한하지 않는다.
        val query = if (restore) store.query(refresh = true) else withTimeoutOrNull(QUERY_TIMEOUT) { store.query() }
        (query ?: PurchaseQuery.UNAVAILABLE).also { reflect(it) }
    }

    /** 스토어가 알리는 변화를 계속 따라간다. */
    suspend fun followChanges() = store.changes.collect { refresh() }

    suspend fun purchase(): PurchaseAttempt {
        val attempt = store.purchase()
        // 결제 직후에는 다시 물어보지 않고 결과를 바로 반영한다(그 사이 인터넷이 끊겨도 열리게).
        when (attempt) {
            PurchaseAttempt.COMPLETED -> lock.withLock { reflect(PurchaseQuery.OWNED) }
            PurchaseAttempt.PENDING -> lock.withLock { reflect(PurchaseQuery.PENDING) }
            PurchaseAttempt.CANCELLED, PurchaseAttempt.FAILED -> Unit
        }
        return attempt
    }

    private suspend fun reflect(query: PurchaseQuery) {
        val wasUnlocked = copy.isUnlocked()
        val next = UnlockRules.decide(query, wasUnlocked)
        val isUnlocked = next == UnlockStatus.UNLOCKED
        if (isUnlocked != wasUnlocked) copy.save(isUnlocked)
        _status.value = next
    }

    private companion object {
        val QUERY_TIMEOUT = 5.seconds
    }
}
