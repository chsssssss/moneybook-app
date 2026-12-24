package io.github.chsssssss.moneybook.feature.purchase.data

import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseAttempt
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseMarket
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseQuery
import io.github.chsssssss.moneybook.feature.purchase.domain.repository.PurchaseStore
import io.github.chsssssss.moneybook.feature.purchase.domain.repository.UnlockCopy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** 스토어 결제를 연결하기 전까지 쓰는 구현. 모든 기능이 열려 있다. */
class NoPurchaseStore : PurchaseStore {
    override val market: PurchaseMarket? = null
    override val changes: Flow<Unit> = emptyFlow()

    override suspend fun query(refresh: Boolean) = PurchaseQuery.UNAVAILABLE

    override suspend fun price(): String? = null

    override suspend fun purchase() = PurchaseAttempt.FAILED
}

/** 사본을 남기지 않는 구현. 스토어가 구매 내역을 기기에 보관하는 플랫폼(iOS)에서도 쓴다. */
class NoUnlockCopy : UnlockCopy {
    override suspend fun isUnlocked() = false

    override suspend fun save(isUnlocked: Boolean) = Unit
}
