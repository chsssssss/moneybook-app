package io.github.chsssssss.moneybook.feature.asset.domain.service

import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.testing.LedgerFixtures.DAY
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.adjustment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.cardPayment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import io.github.chsssssss.moneybook.testing.LedgerFixtures.transfer
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** 명세 17.1 거래·자산 테스트(카드 실적 제외). */
class AssetAccountingEngineTest {
    private val bank = account("bank", AccountType.BANK, initialBalance = 1_000_000)
    private val cash = account("cash", AccountType.CASH, initialBalance = 50_000)
    private val savings = account("savings", AccountType.INSTALLMENT_SAVINGS)
    private val accounts = listOf(bank, cash, savings)

    private fun summary(vararg transactions: Transaction, asOf: LocalDate = DAY) =
        AssetAccountingEngine.summarize(accounts, transactions.toList(), asOf)

    @Test
    fun initialBalanceWithoutTransactions() {
        val s = summary()
        assertEquals(mapOf("bank" to 1_000_000L, "cash" to 50_000L, "savings" to 0L), s.accountBalances)
        assertEquals(1_050_000, s.totalAssets)
        assertEquals(1_050_000, s.netWorth)
    }

    @Test
    fun incomeIncreasesBalance() {
        val s = summary(income("bank", 3_000_000))
        assertEquals(4_000_000, s.accountBalances["bank"])
        assertEquals(4_000_000, AssetAccountingEngine.accountBalance(bank, listOf(income("bank", 3_000_000)), DAY))
    }

    @Test
    fun expenseDecreasesBalance() {
        val s = summary(expense(PaymentMethod.Account("cash"), 12_000))
        assertEquals(38_000, s.accountBalances["cash"])
    }

    @Test
    fun editAndDeleteRecalculateFromSource() {
        val original = expense(PaymentMethod.Account("bank"), 100_000, id = "e1")
        assertEquals(900_000, summary(original).accountBalances["bank"])
        val edited = original.copy(amount = 40_000)
        assertEquals(960_000, summary(edited).accountBalances["bank"])
        assertEquals(1_000_000, summary().accountBalances["bank"])
    }

    @Test
    fun transferKeepsTotalAssets() {
        val before = summary().totalAssets
        val s = summary(transfer("bank", "cash", 200_000))
        assertEquals(800_000, s.accountBalances["bank"])
        assertEquals(250_000, s.accountBalances["cash"])
        assertEquals(before, s.totalAssets)
    }

    @Test
    fun savingsDepositIsTransferNotExpense() {
        val s = summary(transfer("bank", "savings", 500_000))
        assertEquals(500_000, s.accountBalances["bank"])
        assertEquals(500_000, s.accountBalances["savings"])
        assertEquals(1_050_000, s.totalAssets)
    }

    @Test
    fun maturitySeparatesPrincipalAndInterest() {
        val deposits = (1..12).map { m -> transfer("bank", "savings", 100_000, date = LocalDate(2026, m, 10)) }
        val principalBack = transfer("savings", "bank", 1_200_000, date = DAY)
        val interest = income("bank", 23_456, categoryId = "interest")
        val s = summary(*(deposits + principalBack + interest).toTypedArray())
        assertEquals(0, s.accountBalances["savings"])
        assertEquals(1_023_456, s.accountBalances["bank"])
        assertEquals(1_050_000 + 23_456, s.totalAssets)
    }

    @Test
    fun creditCardExpenseIncreasesDebtNotAccount() {
        val s = summary(expense(PaymentMethod.CreditCard("credit"), 100_000, date = LocalDate(2026, 12, 16)))
        assertEquals(1_000_000, s.accountBalances["bank"])
        assertEquals(100_000, s.cardDebts["credit"])
        assertEquals(100_000, s.totalLiabilities)
        assertEquals(1_050_000 - 100_000, s.netWorth)
    }

    @Test
    fun cardPaymentSettlesDebtWithoutChangingNetWorth() {
        val use = expense(PaymentMethod.CreditCard("credit"), 100_000, date = LocalDate(2026, 12, 16))
        val pay = cardPayment("bank", "credit", 100_000, date = LocalDate(2027, 1, 14))
        val beforePay = summary(use, pay, asOf = LocalDate(2027, 1, 13))
        val afterPay = summary(use, pay, asOf = LocalDate(2027, 1, 14))
        assertEquals(100_000, beforePay.cardDebts["credit"])
        assertEquals(0, afterPay.cardDebts["credit"])
        assertEquals(900_000, afterPay.accountBalances["bank"])
        assertEquals(beforePay.netWorth, afterPay.netWorth)
    }

    @Test
    fun overpaidCardShowsNegativeDebt() {
        val s = summary(
            expense(PaymentMethod.CreditCard("credit"), 30_000),
            cardPayment("bank", "credit", 50_000),
        )
        assertEquals(-20_000, s.cardDebts["credit"])
    }

    @Test
    fun checkCardDecreasesLinkedAccount() {
        val s = summary(expense(PaymentMethod.CheckCard("check", "bank"), 8_000))
        assertEquals(992_000, s.accountBalances["bank"])
        assertEquals(emptyMap(), s.cardDebts)
    }

    @Test
    fun checkCardKeepsSnapshotAccountAfterRelink() {
        // 연결 계좌를 cash로 바꾼 뒤의 거래는 cash에서, 이전 거래는 저장된 bank에서 빠진다.
        val before = expense(PaymentMethod.CheckCard("check", "bank"), 8_000)
        val after = expense(PaymentMethod.CheckCard("check", "cash"), 2_000)
        val s = summary(before, after)
        assertEquals(992_000, s.accountBalances["bank"])
        assertEquals(48_000, s.accountBalances["cash"])
    }

    @Test
    fun fullAndPartialRefunds() {
        val credit = expense(PaymentMethod.CreditCard("credit"), 90_000)
        val byAccount = expense(PaymentMethod.Account("bank"), 60_000)
        val s = summary(
            credit, refund(credit, 30_000), refund(credit, 20_000),
            byAccount, refund(byAccount, 60_000),
        )
        assertEquals(40_000, s.cardDebts["credit"])
        assertEquals(1_000_000, s.accountBalances["bank"])
    }

    @Test
    fun refundOfPreviousMonthCardSpendAppliesOnRefundDate() {
        val use = expense(PaymentMethod.CreditCard("credit"), 50_000, date = LocalDate(2026, 11, 28))
        val back = refund(use, 50_000, date = LocalDate(2026, 12, 3))
        assertEquals(50_000, summary(use, back, asOf = LocalDate(2026, 12, 2)).cardDebts["credit"])
        assertEquals(0, summary(use, back, asOf = LocalDate(2026, 12, 3)).cardDebts["credit"])
    }

    @Test
    fun balanceAdjustment() {
        val computed = summary(expense(PaymentMethod.Account("bank"), 3_300)).accountBalances.getValue("bank")
        val delta = AssetAccountingEngine.adjustmentDelta(actualBalance = 1_000_000, computedBalance = computed)
        assertEquals(3_300, delta)
        val s = summary(
            expense(PaymentMethod.Account("bank"), 3_300),
            adjustment("bank", AdjustmentDirection.INCREASE, delta),
        )
        assertEquals(1_000_000, s.accountBalances["bank"])
        assertEquals(0, AssetAccountingEngine.adjustmentDelta(1_000, 1_000))
    }

    @Test
    fun futureDatedTransactionsAppliedFromTheirDate() {
        val future = income("bank", 3_000_000, date = LocalDate(2026, 12, 25))
        assertEquals(1_000_000, summary(future).accountBalances["bank"])
        assertEquals(4_000_000, summary(future, asOf = LocalDate(2026, 12, 25)).accountBalances["bank"])
    }

    @Test
    fun negativeBalanceCountsAsNegativeAsset() {
        val s = summary(expense(PaymentMethod.Account("cash"), 80_000))
        assertEquals(-30_000, s.accountBalances["cash"])
        assertEquals(970_000, s.totalAssets)
    }

    @Test
    fun inactiveAccountStillCountsInTotal() {
        val inactive = account("old", AccountType.BANK, initialBalance = 10_000, isActive = false)
        val s = AssetAccountingEngine.summarize(accounts + inactive, emptyList(), DAY)
        assertEquals(1_060_000, s.totalAssets)
    }
}
