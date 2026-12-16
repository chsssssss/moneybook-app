package io.github.chsssssss.moneybook.feature.asset.domain.usecase

import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveTransactionUseCase
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.transfer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

class AccountDetailUseCasesTest {
    private val clock = FixedClock(T0)
    private val today = clock.todayIn(TimeZone.UTC)
    private val accounts = FakeAccountRepository(
        listOf(account("bank", initialBalance = 100_000), account("cash"), account("old", initialBalance = 5_000, isActive = false)),
    )
    private val transactions = FakeTransactionRepository()
    private val categories = FakeCategoryRepository(listOf(category("food", CategoryType.EXPENSE), category("salary", CategoryType.INCOME)))
    private val observe = ObserveAccountDetailUseCase(accounts, transactions, clock, TimeZone.UTC)
    private val adjust = AdjustBalanceUseCase(
        accounts,
        transactions,
        SaveTransactionUseCase(transactions, accounts, categories, FakeTransactionRunner()),
        { "adj-1" },
        clock,
    )

    @Test
    fun detailListsOnlyThisAccountsEntriesWithSignedDeltas() = runTest {
        transactions.insert(income("bank", 50_000, date = today, id = "in"))
        transactions.insert(expense(PaymentMethod.Account("bank"), 8_000, date = today, id = "ex").copy(createdAt = T0 + 1.minutes))
        transactions.insert(transfer("bank", "cash", 20_000, date = today, id = "tr").copy(createdAt = T0 + 2.minutes))
        transactions.insert(expense(PaymentMethod.Account("cash"), 1_000, date = today, id = "other"))

        val detail = observe("bank").first()!!
        assertEquals(listOf("tr" to -20_000L, "ex" to -8_000L, "in" to 50_000L), detail.entries.map { it.transaction.id to it.delta })
        assertEquals(122_000L, detail.balance)
        assertEquals(today, detail.asOf)
    }

    @Test
    fun futureTransactionsAreListedButNotInTodaysBalance() = runTest {
        transactions.insert(income("bank", 1_000, date = today.plus(DatePeriod(days = 1)), id = "future"))
        val detail = observe("bank").first()!!
        assertEquals(100_000L, detail.balance)
        assertEquals(listOf("future"), detail.entries.map { it.transaction.id })
    }

    @Test
    fun missingAccountGivesNull() = runTest {
        assertNull(observe("missing").first())
    }

    @Test
    fun adjustCreatesIncreaseOrDecreaseForDifference() = runTest {
        assertEquals(AdjustBalanceResult.Adjusted("adj-1", -3_000), adjust("bank", 97_000, today, memo = " 현금 인출 누락 "))
        val adjustment = transactions.findById("adj-1") as Transaction.BalanceAdjustment
        assertEquals(AdjustmentDirection.DECREASE, adjustment.direction)
        assertEquals(3_000L, adjustment.amount)
        assertEquals("현금 인출 누락", adjustment.memo)
        assertEquals(97_000L, observe("bank").first()!!.balance)
    }

    @Test
    fun adjustToNegativeActualBalanceIncreasesAbsoluteDifference() = runTest {
        assertEquals(AdjustBalanceResult.Adjusted("adj-1", 10_000), adjust("cash", 10_000, today))
        transactions.delete("adj-1")
        assertEquals(AdjustBalanceResult.Adjusted("adj-1", -150_000), adjust("bank", -50_000, today))
        assertEquals(-50_000L, observe("bank").first()!!.balance)
    }

    @Test
    fun noChangeWhenEqualAndErrorsForMissingOrInactive() = runTest {
        assertEquals(AdjustBalanceResult.NoChange, adjust("bank", 100_000, today))
        assertEquals(AdjustBalanceResult.AccountNotFound, adjust("missing", 1, today))
        assertEquals(
            AdjustBalanceResult.Invalid(listOf(TransactionValidationError.AccountInactive("old"))),
            adjust("old", 0, today),
        )
        assertEquals(0, transactions.state.value.size)
    }

    @Test
    fun adjustmentUsesBalanceAsOfGivenDate() = runTest {
        transactions.insert(income("bank", 1_000, date = today.plus(DatePeriod(days = 3)), id = "later"))
        // 오늘 기준 계산 잔액은 100,000(미래 거래 제외)이므로 차액은 +500.
        assertEquals(AdjustBalanceResult.Adjusted("adj-1", 500), adjust("bank", 100_500, today))
    }
}
