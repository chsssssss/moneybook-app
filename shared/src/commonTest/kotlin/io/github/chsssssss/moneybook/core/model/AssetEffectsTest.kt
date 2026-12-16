package io.github.chsssssss.moneybook.core.model

import io.github.chsssssss.moneybook.core.model.AssetEffect.AccountDelta
import io.github.chsssssss.moneybook.core.model.AssetEffect.CardDebtDelta
import io.github.chsssssss.moneybook.testing.LedgerFixtures.adjustment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.cardPayment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import io.github.chsssssss.moneybook.testing.LedgerFixtures.transfer
import kotlin.test.Test
import kotlin.test.assertEquals

class AssetEffectsTest {
    @Test
    fun incomeIncreasesAccount() {
        assertEquals(listOf(AccountDelta("bank", 3_000_000)), assetEffectsOf(income("bank", 3_000_000)))
    }

    @Test
    fun accountExpenseDecreasesAccount() {
        assertEquals(listOf(AccountDelta("cash", -12_000)), assetEffectsOf(expense(PaymentMethod.Account("cash"), 12_000)))
    }

    @Test
    fun checkCardExpenseDecreasesSnapshotAccount() {
        val tx = expense(PaymentMethod.CheckCard(cardId = "check", accountId = "bank"), 8_000)
        assertEquals(listOf(AccountDelta("bank", -8_000)), assetEffectsOf(tx))
    }

    @Test
    fun creditCardExpenseIncreasesCardDebtOnly() {
        val tx = expense(PaymentMethod.CreditCard("credit"), 100_000)
        assertEquals(listOf(CardDebtDelta("credit", 100_000)), assetEffectsOf(tx))
    }

    @Test
    fun transferEffectsSumToZero() {
        val effects = assetEffectsOf(transfer("bank", "savings", 500_000))
        assertEquals(listOf(AccountDelta("bank", -500_000), AccountDelta("savings", 500_000)), effects)
        assertEquals(0L, effects.filterIsInstance<AccountDelta>().sumOf { it.delta })
    }

    @Test
    fun refundReversesOriginalPayment() {
        val byAccount = expense(PaymentMethod.Account("bank"), 30_000)
        val byCheck = expense(PaymentMethod.CheckCard("check", "bank"), 30_000)
        val byCredit = expense(PaymentMethod.CreditCard("credit"), 30_000)
        assertEquals(listOf(AccountDelta("bank", 10_000)), assetEffectsOf(refund(byAccount, 10_000)))
        assertEquals(listOf(AccountDelta("bank", 10_000)), assetEffectsOf(refund(byCheck, 10_000)))
        assertEquals(listOf(CardDebtDelta("credit", -10_000)), assetEffectsOf(refund(byCredit, 10_000)))
    }

    @Test
    fun cardPaymentDecreasesAccountAndDebt() {
        assertEquals(
            listOf(AccountDelta("bank", -100_000), CardDebtDelta("credit", -100_000)),
            assetEffectsOf(cardPayment("bank", "credit", 100_000)),
        )
    }

    @Test
    fun balanceAdjustmentFollowsDirection() {
        assertEquals(listOf(AccountDelta("bank", 700)), assetEffectsOf(adjustment("bank", AdjustmentDirection.INCREASE, 700)))
        assertEquals(listOf(AccountDelta("bank", -700)), assetEffectsOf(adjustment("bank", AdjustmentDirection.DECREASE, 700)))
    }
}
