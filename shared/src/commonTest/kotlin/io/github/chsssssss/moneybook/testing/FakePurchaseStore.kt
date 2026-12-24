package io.github.chsssssss.moneybook.testing

import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseAttempt
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseMarket
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseQuery
import io.github.chsssssss.moneybook.feature.purchase.domain.repository.PurchaseStore
import io.github.chsssssss.moneybook.feature.purchase.domain.repository.UnlockCopy
import kotlinx.coroutines.flow.MutableSharedFlow

class FakePurchaseStore(
    var owned: PurchaseQuery = PurchaseQuery.NONE,
    override val market: PurchaseMarket? = PurchaseMarket.GOOGLE_PLAY,
) : PurchaseStore {
    override val changes = MutableSharedFlow<Unit>()
    var attempt = PurchaseAttempt.COMPLETED
    var price: String? = "9,900원"
    val refreshes = mutableListOf<Boolean>()

    /** 조회가 끝나기 전에 끼워 넣을 일(느린 응답 흉내). */
    var beforeAnswer: suspend () -> Unit = {}

    override suspend fun query(refresh: Boolean): PurchaseQuery {
        refreshes += refresh
        val answer = owned
        beforeAnswer()
        return answer
    }

    override suspend fun price(): String? = price

    override suspend fun purchase(): PurchaseAttempt = attempt
}

class FakeUnlockCopy(var value: Boolean = false) : UnlockCopy {
    var saveCount = 0

    override suspend fun isUnlocked() = value

    override suspend fun save(isUnlocked: Boolean) {
        saveCount++
        value = isUnlocked
    }
}
