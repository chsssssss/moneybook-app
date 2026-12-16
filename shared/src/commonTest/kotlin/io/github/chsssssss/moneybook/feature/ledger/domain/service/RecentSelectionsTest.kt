package io.github.chsssssss.moneybook.feature.ledger.domain.service

import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.adjustment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.cardPayment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import io.github.chsssssss.moneybook.testing.LedgerFixtures.transfer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.LocalDate

class RecentSelectionsTest {
    @Test
    fun ordersByEntryTimeNotTransactionDateAndDropsDuplicates() {
        val old = expense(PaymentMethod.Account("a"), 100, categoryId = "food")
        val backdated = expense(PaymentMethod.Account("b"), 100, date = LocalDate(2026, 1, 1), categoryId = "cafe")
            .copy(createdAt = T0 + 2.minutes)
        val again = expense(PaymentMethod.Account("a"), 100, categoryId = "food").copy(createdAt = T0 + 1.minutes)

        val recent = RecentSelections.from(listOf(old, backdated, again))

        assertEquals(listOf("cafe", "food"), recent.expenseCategoryIds)
        assertEquals(listOf("b", "a"), recent.accountIds)
    }

    @Test
    fun separatesIncomeAndExpenseCategoriesAndCountsTransferSource() {
        val recent = RecentSelections.from(
            listOf(
                income("salary-account", 1_000, categoryId = "salary").copy(createdAt = T0 + 1.minutes),
                transfer("from", "to", 10).copy(createdAt = T0 + 2.minutes),
                expense(PaymentMethod.CreditCard("card"), 10, categoryId = "food"),
            ),
        )
        assertEquals(listOf("salary"), recent.incomeCategoryIds)
        assertEquals(listOf("food"), recent.expenseCategoryIds)
        assertEquals(listOf("from", "salary-account"), recent.accountIds)
    }

    @Test
    fun ignoresRefundCardPaymentAndAdjustment() {
        val original = expense(PaymentMethod.Account("a"), 100, categoryId = "food")
        val recent = RecentSelections.from(
            listOf(
                refund(original, 10).copy(createdAt = T0 + 1.minutes),
                cardPayment("pay", "card", 10).copy(createdAt = T0 + 2.minutes),
                adjustment("adj", AdjustmentDirection.INCREASE, 10).copy(createdAt = T0 + 3.minutes),
            ),
        )
        assertEquals(RecentSelections(), recent)
    }

    @Test
    fun limitsEachList() {
        val transactions = (1..8).map { i ->
            expense(PaymentMethod.Account("acc$i"), 10, categoryId = "cat$i").copy(createdAt = T0 + i.minutes)
        }
        val recent = RecentSelections.from(transactions, limit = 3)
        assertEquals(listOf("cat8", "cat7", "cat6"), recent.expenseCategoryIds)
        assertEquals(listOf("acc8", "acc7", "acc6"), recent.accountIds)
    }
}
