package io.github.chsssssss.moneybook.feature.purchase.domain.usecase

import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseAttempt
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseMarket
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseQuery
import io.github.chsssssss.moneybook.feature.purchase.domain.model.UnlockStatus
import io.github.chsssssss.moneybook.feature.purchase.domain.repository.PurchaseStore
import io.github.chsssssss.moneybook.feature.purchase.domain.service.UnlockTracker
import kotlinx.coroutines.flow.StateFlow

/** 유료 기능 잠금 상태. */
class ObserveUnlockStatusUseCase(private val tracker: UnlockTracker) {
    operator fun invoke(): StateFlow<UnlockStatus> = tracker.status
}

/** 앱이 보일 때마다 구매 상태를 확인하고([invoke]), 스토어가 알리는 변화를 따라간다([followChanges]). */
class RefreshUnlockUseCase(private val tracker: UnlockTracker) {
    suspend operator fun invoke() {
        tracker.refresh()
    }

    suspend fun followChanges() = tracker.followChanges()
}

/** 사용자가 누른 '구매 복원'. */
class RestorePurchaseUseCase(private val tracker: UnlockTracker) {
    suspend operator fun invoke(): PurchaseQuery = tracker.refresh(restore = true)
}

class PurchaseUnlockUseCase(private val tracker: UnlockTracker) {
    suspend operator fun invoke(): PurchaseAttempt = tracker.purchase()
}

/** 안내 화면에 보일 스토어 정보. 가격은 앱에 적어 두지 않고 스토어 값만 쓴다. */
class GetPurchaseOfferUseCase(private val store: PurchaseStore) {
    val market: PurchaseMarket? get() = store.market

    suspend fun price(): String? = store.price()
}
