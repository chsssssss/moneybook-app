package io.github.chsssssss.moneybook.feature.ledger.presentation

import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.ledger.domain.service.RecentSelections
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.LedgerReferenceData
import io.github.chsssssss.moneybook.testing.FakePaymentCardSource
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.adjustment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.cardPayment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import io.github.chsssssss.moneybook.testing.LedgerFixtures.transfer
import kotlin.test.Test
import kotlin.test.assertEquals

class LedgerItemFactoryTest {
    private val factory = LedgerItemFactory(
        LedgerReferenceData(
            accounts = listOf(account("bank"), account("saving")),
            categories = listOf(category("food", CategoryType.EXPENSE), category("salary", CategoryType.INCOME)),
            recent = RecentSelections(),
            cards = listOf(
                FakePaymentCardSource.credit("credit"),
                FakePaymentCardSource.check("check", linkedAccountId = "bank"),
                FakePaymentCardSource.credit("old", isActive = false),
            ),
        ),
    )

    private fun names(transaction: Transaction) = factory.create(transaction).paymentNames

    @Test
    fun cardExpenseShowsCardName() {
        assertEquals(listOf("credit"), names(expense(PaymentMethod.CreditCard("credit"), 1_000)))
        assertEquals(listOf("check"), names(expense(PaymentMethod.CheckCard("check", "bank"), 1_000)))
    }

    @Test
    fun inactiveCardStillShowsName() {
        assertEquals(listOf("old"), names(expense(PaymentMethod.CreditCard("old"), 1_000)))
    }

    @Test
    fun accountTransactionsShowAccountName() {
        assertEquals(listOf("bank"), names(expense(PaymentMethod.Account("bank"), 1_000)))
        assertEquals(listOf("bank"), names(income("bank", 1_000)))
        assertEquals(listOf("bank"), names(adjustment("bank", AdjustmentDirection.INCREASE, 1_000)))
    }

    @Test
    fun refundShowsOriginalPaymentMethod() {
        assertEquals(listOf("credit"), names(refund(expense(PaymentMethod.CreditCard("credit"), 1_000), 400)))
    }

    @Test
    fun cardPaymentShowsCardAndAccount() {
        assertEquals(listOf("credit", "bank"), names(cardPayment("bank", "credit", 1_000)))
    }

    @Test
    fun transferKeepsAccountsForTitleOnly() {
        val item = factory.create(transfer("bank", "saving", 1_000))
        assertEquals("bank", item.accountName)
        assertEquals("saving", item.toAccountName)
        assertEquals(emptyList(), item.paymentNames)
    }

    @Test
    fun unknownCardFallsBackToLinkedAccount() {
        assertEquals(listOf("bank"), names(expense(PaymentMethod.CheckCard("missing", "bank"), 1_000)))
        assertEquals(emptyList(), names(expense(PaymentMethod.CreditCard("missing"), 1_000)))
    }
}
