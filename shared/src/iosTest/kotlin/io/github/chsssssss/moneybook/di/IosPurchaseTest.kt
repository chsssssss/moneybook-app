package io.github.chsssssss.moneybook.di

import io.github.chsssssss.moneybook.feature.purchase.data.NoPurchaseStore
import io.github.chsssssss.moneybook.feature.purchase.data.StoreKitClient
import io.github.chsssssss.moneybook.feature.purchase.data.StoreKitPurchaseStore
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseAttempt
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseQuery
import io.github.chsssssss.moneybook.feature.purchase.domain.repository.PurchaseStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.koin.core.module.Module
import org.koin.dsl.koinApplication

class IosPurchaseTest {
    private class FakeStoreKit : StoreKitClient {
        val refreshes = mutableListOf<Boolean>()

        override fun query(refresh: Boolean, onResult: (PurchaseQuery) -> Unit) {
            refreshes += refresh
            onResult(PurchaseQuery.OWNED)
        }

        override fun price(onResult: (String?) -> Unit) = onResult(null)

        override fun purchase(onResult: (PurchaseAttempt) -> Unit) = onResult(PurchaseAttempt.PENDING)

        override fun observeChanges(onChange: () -> Unit) = onChange()
    }

    private fun storeOf(purchaseModule: Module): PurchaseStore {
        val app = koinApplication { modules(appModules(iosPlatformModule) + purchaseModule) }
        return try {
            app.koin.get()
        } finally {
            app.close()
        }
    }

    @Test
    fun storeKitIsUsedOnlyWhenOnSale() {
        assertIs<NoPurchaseStore>(storeOf(iosPurchaseModule(FakeStoreKit(), isOnSale = false)))
        assertIs<StoreKitPurchaseStore>(storeOf(iosPurchaseModule(FakeStoreKit(), isOnSale = true)))
    }

    @Test
    fun passesAnswersThrough() = runTest {
        val client = FakeStoreKit()
        val store = StoreKitPurchaseStore(client)

        assertEquals(PurchaseQuery.OWNED, store.query())
        assertEquals(PurchaseQuery.OWNED, store.query(refresh = true))
        assertEquals(listOf(false, true), client.refreshes)
        assertEquals(null, store.price())
        assertEquals(PurchaseAttempt.PENDING, store.purchase())
        assertEquals(Unit, store.changes.first())
    }
}
