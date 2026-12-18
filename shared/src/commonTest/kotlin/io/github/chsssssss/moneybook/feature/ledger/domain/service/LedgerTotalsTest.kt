package io.github.chsssssss.moneybook.feature.ledger.domain.service

import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.adjustment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.cardPayment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import io.github.chsssssss.moneybook.testing.LedgerFixtures.transfer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class LedgerTotalsTest {
    private val accounts = listOf(
        account("bank", AccountType.BANK),
        account("cash", AccountType.CASH),
        account("saving", AccountType.INSTALLMENT_SAVINGS),
        account("deposit", AccountType.FIXED_DEPOSIT),
    ).associateBy { it.id }

    @Test
    fun incomeAndExpenseMinusRefunds() {
        val lunch = expense(PaymentMethod.Account("bank"), 10_000)
        val totals = LedgerTotals.of(
            listOf(income("bank", 3_000_000), lunch, expense(PaymentMethod.CreditCard("card"), 5_000), refund(lunch, 4_000)),
            accounts,
        )
        assertEquals(LedgerTotals(income = 3_000_000, expense = 11_000), totals)
    }

    @Test
    fun excludedIncomeAndExpenseAreNotCounted() {
        val shared = expense(PaymentMethod.Account("bank"), 30_000).copy(excludedFromStats = true)
        val totals = LedgerTotals.of(
            listOf(
                income("bank", 100_000),
                income("bank", 50_000).copy(excludedFromStats = true),
                expense(PaymentMethod.Account("bank"), 8_000),
                shared,
                refund(shared, 10_000).copy(excludedFromStats = true),
            ),
            accounts,
        )
        assertEquals(LedgerTotals(income = 100_000, expense = 8_000), totals)
    }

    @Test
    fun savingCountsOnlyNonSavingsToSavingsTransfers() {
        val totals = LedgerTotals.of(
            listOf(
                transfer("bank", "saving", 500_000),
                transfer("saving", "bank", 100_000),
                transfer("saving", "deposit", 300_000),
                transfer("bank", "cash", 50_000),
            ),
            accounts,
        )
        assertEquals(LedgerTotals(saving = 500_000, savingWithdrawal = 100_000), totals)
    }

    @Test
    fun cardPaymentAndAdjustmentAreNotCounted() {
        val totals = LedgerTotals.of(
            listOf(cardPayment("bank", "card", 200_000), adjustment("bank", AdjustmentDirection.INCREASE, 1_000)),
            accounts,
        )
        assertTrue(totals.isEmpty)
    }

    @Test
    fun refundOnlyDayHasNegativeExpenseAndDailyGroupingByDate() {
        val original = expense(PaymentMethod.Account("bank"), 10_000, date = LocalDate(2026, 12, 1))
        val byDate = LedgerTotals.byDate(
            listOf(original, refund(original, 3_000, date = LocalDate(2026, 12, 5)), income("bank", 1, date = LocalDate(2026, 12, 5))),
            accounts,
        )
        assertEquals(LedgerTotals(expense = 10_000), byDate[LocalDate(2026, 12, 1)])
        assertEquals(LedgerTotals(income = 1, expense = -3_000), byDate[LocalDate(2026, 12, 5)])
        assertEquals(2, byDate.size)
    }

    @Test
    fun unknownAccountIsTreatedAsNonSavings() {
        assertTrue(LedgerTotals.of(listOf(transfer("ghost", "bank", 1_000)), accounts).isEmpty)
    }

    @Test
    fun byAccountCountsIncomeAndPaidExpensesPerAccount() {
        val lunch = expense(PaymentMethod.Account("bank"), 10_000)
        val coffee = expense(PaymentMethod.CheckCard("check", "cash"), 4_000)
        val byAccount = LedgerTotals.byAccount(
            listOf(
                income("bank", 3_000_000),
                lunch,
                refund(lunch, 3_000),
                coffee,
                expense(PaymentMethod.CreditCard("credit"), 50_000),
                transfer("bank", "saving", 100_000),
                cardPayment("bank", "credit", 50_000),
                adjustment("cash", AdjustmentDirection.INCREASE, 1_000),
            ),
        )

        assertEquals(
            mapOf(
                "bank" to LedgerTotals(income = 3_000_000, expense = 7_000),
                "cash" to LedgerTotals(expense = 4_000),
            ),
            byAccount,
        )
    }

    @Test
    fun byAccountSkipsExcludedTransactions() {
        val byAccount = LedgerTotals.byAccount(
            listOf(
                income("bank", 1_000).copy(excludedFromStats = true),
                expense(PaymentMethod.Account("bank"), 300),
                expense(PaymentMethod.Account("bank"), 200).copy(excludedFromStats = true),
            ),
        )

        assertEquals(mapOf("bank" to LedgerTotals(expense = 300)), byAccount)
    }
}
