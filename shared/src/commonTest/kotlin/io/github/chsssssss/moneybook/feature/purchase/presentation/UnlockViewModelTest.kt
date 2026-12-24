package io.github.chsssssss.moneybook.feature.purchase.presentation

import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseAttempt
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseQuery
import io.github.chsssssss.moneybook.feature.purchase.domain.model.UnlockStatus
import io.github.chsssssss.moneybook.feature.purchase.domain.service.UnlockTracker
import io.github.chsssssss.moneybook.feature.purchase.domain.usecase.GetPurchaseOfferUseCase
import io.github.chsssssss.moneybook.feature.purchase.domain.usecase.ObserveUnlockStatusUseCase
import io.github.chsssssss.moneybook.feature.purchase.domain.usecase.PurchaseUnlockUseCase
import io.github.chsssssss.moneybook.feature.purchase.domain.usecase.RestorePurchaseUseCase
import io.github.chsssssss.moneybook.testing.FakePurchaseStore
import io.github.chsssssss.moneybook.testing.FakeUnlockCopy
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class UnlockViewModelTest {
    private val store = FakePurchaseStore()
    private lateinit var viewModel: UnlockViewModel
    private val state get() = viewModel.uiState.value

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val tracker = UnlockTracker(store, FakeUnlockCopy())
        viewModel = UnlockViewModel(
            ObserveUnlockStatusUseCase(tracker),
            GetPurchaseOfferUseCase(store),
            PurchaseUnlockUseCase(tracker),
            RestorePurchaseUseCase(tracker),
        )
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun priceComesFromStoreAndCanBeRetried() {
        store.price = null
        viewModel.onEvent(UnlockUiEvent.OfferShown)
        assertNull(state.price)
        assertFalse(state.isLoadingPrice)

        store.price = "9,900원"
        viewModel.onEvent(UnlockUiEvent.OfferShown)
        assertEquals("9,900원", state.price)
    }

    @Test
    fun purchaseUnlocksWithoutMessage() {
        viewModel.onEvent(UnlockUiEvent.Purchase)
        assertEquals(UnlockStatus.UNLOCKED, state.status)
        assertNull(state.message)
        assertFalse(state.isWorking)
    }

    @Test
    fun cancelIsSilentAndFailureIsShown() {
        store.attempt = PurchaseAttempt.CANCELLED
        viewModel.onEvent(UnlockUiEvent.Purchase)
        assertNull(state.message)

        store.attempt = PurchaseAttempt.FAILED
        viewModel.onEvent(UnlockUiEvent.Purchase)
        assertEquals(UnlockMessage.PURCHASE_FAILED, state.message)
    }

    @Test
    fun restoreExplainsEachResult() {
        mapOf(
            PurchaseQuery.NONE to UnlockMessage.NOTHING_TO_RESTORE,
            PurchaseQuery.UNAVAILABLE to UnlockMessage.RESTORE_FAILED,
            PurchaseQuery.PENDING to null,
            PurchaseQuery.OWNED to UnlockMessage.RESTORED,
        ).forEach { (query, message) ->
            store.owned = query
            viewModel.onEvent(UnlockUiEvent.Restore)
            assertEquals(message, state.message, query.name)
        }
        assertEquals(UnlockStatus.UNLOCKED, state.status)
    }
}
