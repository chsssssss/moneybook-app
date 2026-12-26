package io.github.chsssssss.moneybook

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import io.github.chsssssss.moneybook.feature.purchase.data.PurchaseConfig
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseAttempt
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseMarket
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseQuery
import io.github.chsssssss.moneybook.feature.purchase.domain.repository.PurchaseStore
import java.lang.ref.WeakReference
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Google Play 결제(ADR-0027). 상품은 [PurchaseConfig.UNLOCK_PRODUCT_ID] 하나이고 소비하지 않는다.
 * 처음 물어볼 때 연결하고, 끊기면 라이브러리가 다시 연결한다. 결제 창에는 액티비티가 필요해 [MainActivity.onCreate]에서 [attach]한다.
 */
class PlayPurchaseStore(context: Context) : PurchaseStore {
    override val market = PurchaseMarket.GOOGLE_PLAY
    override val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private class PurchaseUpdate(val code: Int, val purchases: List<Purchase>)

    private var activity = WeakReference<Activity>(null)

    // Play가 다른 스레드에서 답하므로 @Volatile로 둔다.
    @Volatile
    private var pendingPurchase: CompletableDeferred<PurchaseUpdate>? = null
    private var connection: CompletableDeferred<Boolean>? = null

    private val purchasesListener = PurchasesUpdatedListener { result, purchases ->
        val delivered = pendingPurchase?.complete(PurchaseUpdate(result.responseCode, purchases.orEmpty())) ?: false
        // 결제 창을 거치지 않은 변화(대기하던 결제 완료 등)는 다시 물어보게 한다.
        if (!delivered) changes.tryEmit(Unit)
    }

    private val client = BillingClient.newBuilder(context)
        .setListener(purchasesListener)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    fun attach(activity: Activity) {
        this.activity = WeakReference(activity)
    }

    /** Play는 구매를 계정에서 바로 조회하므로 [refresh]와 상관없이 같은 방법으로 확인한다. */
    override suspend fun query(refresh: Boolean): PurchaseQuery {
        if (!connect()) return PurchaseQuery.UNAVAILABLE
        val answer = CompletableDeferred<PurchaseUpdate>()
        client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
        ) { result, purchases -> answer.complete(PurchaseUpdate(result.responseCode, purchases)) }
        val update = answer.await()
        return if (update.code == BillingResponseCode.OK) stateOf(update.purchases) else PurchaseQuery.UNAVAILABLE
    }

    override suspend fun price(): String? = productDetails()?.oneTimePurchaseOfferDetails?.formattedPrice

    override suspend fun purchase(): PurchaseAttempt {
        val product = productDetails() ?: return PurchaseAttempt.FAILED
        val answer = CompletableDeferred<PurchaseUpdate>()
        val update = withContext(Dispatchers.Main) {
            val activity = activity.get() ?: return@withContext null
            if (pendingPurchase != null) return@withContext null
            pendingPurchase = answer
            try {
                val launched = client.launchBillingFlow(activity, flowParams(product))
                if (launched.responseCode == BillingResponseCode.OK) answer.await() else PurchaseUpdate(launched.responseCode, emptyList())
            } finally {
                pendingPurchase = null
            }
        } ?: return PurchaseAttempt.FAILED
        val state = when (update.code) {
            BillingResponseCode.OK -> stateOf(update.purchases)
            BillingResponseCode.USER_CANCELED -> return PurchaseAttempt.CANCELLED
            // 이미 산 계정이면 결제하지 않고 그대로 연다.
            BillingResponseCode.ITEM_ALREADY_OWNED -> query()
            else -> return PurchaseAttempt.FAILED
        }
        return when (state) {
            PurchaseQuery.OWNED -> PurchaseAttempt.COMPLETED
            PurchaseQuery.PENDING -> PurchaseAttempt.PENDING
            PurchaseQuery.NONE, PurchaseQuery.UNAVAILABLE -> PurchaseAttempt.FAILED
        }
    }

    /** 결제가 끝난 구매는 3일 안에 확인(acknowledge)하지 않으면 자동 환불된다. 실패하면 다음 조회 때 다시 한다. */
    private fun stateOf(purchases: List<Purchase>): PurchaseQuery {
        val ours = purchases.filter { purchase -> purchase.productsList.any { it.productId == PurchaseConfig.UNLOCK_PRODUCT_ID } }
        val completed = ours.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
        completed.filterNot { it.isAcknowledged }.forEach { purchase ->
            client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()) {}
        }
        return when {
            completed.isNotEmpty() -> PurchaseQuery.OWNED
            ours.any { it.purchaseState == Purchase.PurchaseState.PENDING } -> PurchaseQuery.PENDING
            else -> PurchaseQuery.NONE
        }
    }

    /** 상품 정보. 인터넷이나 스토어 문제로 받지 못하면 null. */
    private suspend fun productDetails(): ProductDetails? = withTimeoutOrNull(PRODUCT_TIMEOUT) {
        if (!connect()) return@withTimeoutOrNull null
        val answer = CompletableDeferred<ProductDetails?>()
        val product = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(PurchaseConfig.UNLOCK_PRODUCT_ID)
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        client.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(listOf(product)).build()) { result, details ->
            answer.complete(details.productDetailsList.firstOrNull().takeIf { result.responseCode == BillingResponseCode.OK })
        }
        answer.await()
    }

    private fun flowParams(product: ProductDetails): BillingFlowParams {
        val details = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product)
        product.oneTimePurchaseOfferDetails?.offerToken?.let { details.setOfferToken(it) }
        return BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(details.build())).build()
    }

    /** 연결을 하나만 만들고 함께 기다린다. 기다리던 쪽이 그만둬도 연결은 계속된다. */
    private suspend fun connect(): Boolean {
        if (client.isReady) return true
        val waiting = synchronized(this) { connection?.takeIf { it.isActive } ?: startConnection().also { connection = it } }
        return waiting.await()
    }

    private fun startConnection(): CompletableDeferred<Boolean> {
        val connected = CompletableDeferred<Boolean>()
        client.startConnection(
            object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    connected.complete(result.responseCode == BillingResponseCode.OK)
                }

                override fun onBillingServiceDisconnected() {
                    connected.complete(false)
                }
            },
        )
        return connected
    }

    private companion object {
        val PRODUCT_TIMEOUT = 10.seconds
    }
}
