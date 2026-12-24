package io.github.chsssssss.moneybook.feature.purchase.domain

import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseQuery
import io.github.chsssssss.moneybook.feature.purchase.domain.model.UnlockStatus
import io.github.chsssssss.moneybook.feature.purchase.domain.service.UnlockRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UnlockRulesTest {
    @Test
    fun ownedUnlocksRegardlessOfCopy() {
        assertEquals(UnlockStatus.UNLOCKED, UnlockRules.decide(PurchaseQuery.OWNED, wasUnlocked = false))
        assertEquals(UnlockStatus.UNLOCKED, UnlockRules.decide(PurchaseQuery.OWNED, wasUnlocked = true))
    }

    @Test
    fun noPurchaseLocksEvenAfterEarlierUnlock() {
        assertEquals(UnlockStatus.LOCKED, UnlockRules.decide(PurchaseQuery.NONE, wasUnlocked = false))
        assertEquals(UnlockStatus.LOCKED, UnlockRules.decide(PurchaseQuery.NONE, wasUnlocked = true))
    }

    @Test
    fun pendingPaymentStaysLocked() {
        assertEquals(UnlockStatus.PAYMENT_PENDING, UnlockRules.decide(PurchaseQuery.PENDING, wasUnlocked = false))
        assertEquals(UnlockStatus.PAYMENT_PENDING, UnlockRules.decide(PurchaseQuery.PENDING, wasUnlocked = true))
    }

    @Test
    fun failedQueryKeepsEarlierState() {
        assertEquals(UnlockStatus.UNLOCKED, UnlockRules.decide(PurchaseQuery.UNAVAILABLE, wasUnlocked = true))
        assertEquals(UnlockStatus.UNVERIFIED, UnlockRules.decide(PurchaseQuery.UNAVAILABLE, wasUnlocked = false))
    }

    @Test
    fun onlyConfirmedMissingPurchaseCountsAsLocked() {
        val locked = setOf(UnlockStatus.LOCKED, UnlockStatus.PAYMENT_PENDING, UnlockStatus.UNVERIFIED)
        UnlockStatus.entries.forEach { if (it in locked) assertTrue(it.isLocked, it.name) else assertFalse(it.isLocked, it.name) }
    }
}
