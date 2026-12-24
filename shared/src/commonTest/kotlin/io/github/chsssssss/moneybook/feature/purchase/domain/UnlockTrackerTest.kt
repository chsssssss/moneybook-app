package io.github.chsssssss.moneybook.feature.purchase.domain

import io.github.chsssssss.moneybook.feature.purchase.data.NoPurchaseStore
import io.github.chsssssss.moneybook.feature.purchase.data.NoUnlockCopy
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseAttempt
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseQuery
import io.github.chsssssss.moneybook.feature.purchase.domain.model.UnlockStatus
import io.github.chsssssss.moneybook.feature.purchase.domain.service.UnlockTracker
import io.github.chsssssss.moneybook.testing.FakePurchaseStore
import io.github.chsssssss.moneybook.testing.FakeUnlockCopy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class UnlockTrackerTest {
    private val store = FakePurchaseStore()
    private val copy = FakeUnlockCopy()

    private fun tracker() = UnlockTracker(store, copy)

    @Test
    fun everythingIsOpenBeforeBillingIsConnected() = runTest {
        val tracker = UnlockTracker(NoPurchaseStore(), NoUnlockCopy())
        assertEquals(UnlockStatus.NOT_ON_SALE, tracker.status.value)
        tracker.refresh()
        tracker.refresh(restore = true)
        assertEquals(UnlockStatus.NOT_ON_SALE, tracker.status.value)
        assertFalse(tracker.status.value.isLocked)
    }

    @Test
    fun ownedPurchaseIsRememberedForOfflineUse() = runTest {
        store.owned = PurchaseQuery.OWNED
        tracker().refresh()
        assertTrue(copy.value)

        store.owned = PurchaseQuery.UNAVAILABLE
        val restarted = tracker()
        restarted.refresh()
        assertEquals(UnlockStatus.UNLOCKED, restarted.status.value)
    }

    @Test
    fun refundLocksAndForgetsCopy() = runTest {
        copy.value = true
        val tracker = tracker()
        tracker.refresh()
        assertEquals(UnlockStatus.LOCKED, tracker.status.value)
        assertFalse(copy.value)
    }

    @Test
    fun failureThenSuccessUnlocks() = runTest {
        val tracker = tracker()
        store.owned = PurchaseQuery.UNAVAILABLE
        tracker.refresh()
        assertEquals(UnlockStatus.UNVERIFIED, tracker.status.value)
        store.owned = PurchaseQuery.OWNED
        tracker.refresh(restore = true)
        assertEquals(UnlockStatus.UNLOCKED, tracker.status.value)
        assertEquals(listOf(false, true), store.refreshes)
    }

    @Test
    fun pendingPaymentUnlocksWhenStoreReportsCompletion() = runTest {
        val tracker = tracker()
        backgroundScope.launch { tracker.followChanges() }
        runCurrent()
        store.attempt = PurchaseAttempt.PENDING
        tracker.purchase()
        assertEquals(UnlockStatus.PAYMENT_PENDING, tracker.status.value)
        assertFalse(copy.value)

        store.owned = PurchaseQuery.OWNED
        store.changes.emit(Unit)
        runCurrent()
        assertEquals(UnlockStatus.UNLOCKED, tracker.status.value)
    }

    @Test
    fun repeatedDeliverySavesCopyOnce() = runTest {
        val tracker = tracker()
        store.owned = PurchaseQuery.OWNED
        tracker.purchase()
        tracker.refresh()
        tracker.refresh()
        assertEquals(UnlockStatus.UNLOCKED, tracker.status.value)
        assertEquals(1, copy.saveCount)
    }

    @Test
    fun cancelledOrFailedPurchaseChangesNothing() = runTest {
        val tracker = tracker()
        tracker.refresh()
        listOf(PurchaseAttempt.CANCELLED, PurchaseAttempt.FAILED).forEach {
            store.attempt = it
            tracker.purchase()
            assertEquals(UnlockStatus.LOCKED, tracker.status.value)
        }
        assertEquals(0, copy.saveCount)
    }

    @Test
    fun slowQueryDoesNotOverwriteFinishedPurchase() = runTest {
        val tracker = tracker()
        val answer = CompletableDeferred<Unit>()
        store.beforeAnswer = { answer.await() }
        launch { tracker.refresh() }
        runCurrent()
        launch { tracker.purchase() }
        runCurrent()
        answer.complete(Unit)
        testScheduler.advanceUntilIdle()
        assertEquals(UnlockStatus.UNLOCKED, tracker.status.value)
    }

    @Test
    fun hangingQueryFallsBackToCopy() = runTest {
        store.beforeAnswer = { awaitCancellation() }
        val fresh = tracker()
        fresh.refresh()
        assertEquals(UnlockStatus.UNVERIFIED, fresh.status.value)

        copy.value = true
        val bought = tracker()
        bought.refresh()
        assertEquals(UnlockStatus.UNLOCKED, bought.status.value)
    }

    @Test
    fun savedCopyOpensBeforeStoreAnswers() = runTest {
        copy.value = true
        store.beforeAnswer = { awaitCancellation() }
        val tracker = tracker()
        backgroundScope.launch { tracker.refresh() }
        runCurrent()
        assertEquals(UnlockStatus.UNLOCKED, tracker.status.value)
    }
}
