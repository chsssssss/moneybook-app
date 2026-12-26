package io.github.chsssssss.moneybook.feature.purchase.data

import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseAttempt
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseMarket
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseQuery
import io.github.chsssssss.moneybook.feature.purchase.domain.repository.PurchaseStore
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * StoreKit 2 호출. StoreKit 2는 Swift 전용이라 `iosApp`의 Swift 코드가 구현한다(ADR-0027).
 * 결과는 어느 스레드에서 알려도 되지만 한 번씩 꼭 알려야 한다.
 */
interface StoreKitClient {
    fun query(refresh: Boolean, onResult: (PurchaseQuery) -> Unit)

    fun price(onResult: (String?) -> Unit)

    fun purchase(onResult: (PurchaseAttempt) -> Unit)

    /** 앱 밖에서 생긴 거래를 앱이 켜져 있는 동안 계속 알린다. */
    fun observeChanges(onChange: () -> Unit)
}

/** App Store 결제. 구매 내역은 StoreKit이 기기에 보관한다. */
class StoreKitPurchaseStore(private val client: StoreKitClient) : PurchaseStore {
    override val market = PurchaseMarket.APP_STORE

    override val changes: Flow<Unit> = callbackFlow {
        client.observeChanges { trySend(Unit) }
        awaitClose()
    }

    override suspend fun query(refresh: Boolean): PurchaseQuery = answer { client.query(refresh, it) }

    override suspend fun price(): String? = answer { client.price(it) }

    override suspend fun purchase(): PurchaseAttempt = answer { client.purchase(it) }

    private suspend fun <T> answer(ask: ((T) -> Unit) -> Unit): T = suspendCancellableCoroutine { continuation: CancellableContinuation<T> ->
        ask { continuation.resume(it) }
    }
}
