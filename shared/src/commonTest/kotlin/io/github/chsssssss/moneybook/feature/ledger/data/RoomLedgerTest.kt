package io.github.chsssssss.moneybook.feature.ledger.data

import io.github.chsssssss.moneybook.core.database.AppDatabase
import io.github.chsssssss.moneybook.core.database.RoomTransactionRunner
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.asset.data.repository.RoomAccountRepository
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.ObserveAssetSummaryUseCase
import io.github.chsssssss.moneybook.feature.ledger.data.repository.RoomCategoryRepository
import io.github.chsssssss.moneybook.feature.ledger.data.repository.RoomTransactionRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.DeleteTransactionResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.DeleteTransactionUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveTransactionResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveTransactionUseCase
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import io.github.chsssssss.moneybook.testing.LedgerFixtures.transfer
import io.github.chsssssss.moneybook.testing.createTestDatabase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/** Room 저장소 + 트랜잭션 + 자산 요약을 실제 DB(인메모리)로 확인한다. */
class RoomLedgerTest {
    private lateinit var db: AppDatabase
    private lateinit var accounts: RoomAccountRepository
    private lateinit var categories: RoomCategoryRepository
    private lateinit var transactions: RoomTransactionRepository
    private lateinit var save: SaveTransactionUseCase

    @BeforeTest
    fun setUp() = runTest {
        db = createTestDatabase()
        accounts = RoomAccountRepository(db.accountDao())
        categories = RoomCategoryRepository(db.categoryDao())
        transactions = RoomTransactionRepository(db.ledgerTransactionDao())
        save = SaveTransactionUseCase(transactions, accounts, categories, RoomTransactionRunner(db))
        accounts.insert(account("bank", AccountType.BANK, initialBalance = 1_000_000))
        accounts.insert(account("savings", AccountType.INSTALLMENT_SAVINGS))
        categories.insert(category("salary", CategoryType.INCOME))
        categories.insert(category("food", CategoryType.EXPENSE))
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun savedTransactionsReadBackAndDriveAssetSummary() = runTest {
        val all = listOf(
            income("bank", 3_000_000, id = "t1"),
            expense(PaymentMethod.Account("bank"), 12_000, id = "t2"),
            transfer("bank", "savings", 500_000, id = "t3"),
        )
        all.forEach { assertEquals(SaveTransactionResult.Saved, save(it)) }
        assertEquals(all.toSet(), transactions.observeAll().first().toSet())

        val summary = ObserveAssetSummaryUseCase(accounts, transactions, FixedClock(T0), TimeZone.UTC)().first()
        assertEquals(3_488_000, summary.accountBalances["bank"])
        assertEquals(500_000, summary.accountBalances["savings"])
        assertEquals(3_988_000, summary.netWorth)
    }

    @Test
    fun refundTotalQueryExcludesSelf() = runTest {
        val original = expense(PaymentMethod.Account("bank"), 50_000, id = "e1")
        save(original)
        save(refund(original, 10_000, id = "r1"))
        save(refund(original, 15_000, id = "r2"))
        assertEquals(25_000, transactions.refundTotal("e1"))
        assertEquals(10_000, transactions.refundTotal("e1", excludeRefundId = "r2"))
    }

    @Test
    fun excludedFlagIsStoredAndFollowedByRefundsButBalanceUnchanged() = runTest {
        val original = expense(PaymentMethod.Account("bank"), 50_000, id = "e1").copy(excludedFromStats = true)
        save(original)
        save(refund(original, 10_000, id = "r1").copy(excludedFromStats = true))
        assertTrue((transactions.findById("e1") as Transaction.Expense).excludedFromStats)

        save(original.copy(excludedFromStats = false))
        assertFalse((transactions.findById("e1") as Transaction.Expense).excludedFromStats)
        assertFalse((transactions.findById("r1") as Transaction.Refund).excludedFromStats)

        // 잔액은 제외 표시와 상관없이 원본 거래로 계산한다
        save(original.copy(excludedFromStats = true))
        val summary = ObserveAssetSummaryUseCase(accounts, transactions, FixedClock(T0), TimeZone.UTC)().first()
        assertEquals(960_000, summary.accountBalances["bank"])
    }

    @Test
    fun deleteBlockedByRefundAlsoAtDatabaseLevel() = runTest {
        val original = expense(PaymentMethod.Account("bank"), 50_000, id = "e1")
        save(original)
        save(refund(original, 10_000, id = "r1"))
        val delete = DeleteTransactionUseCase(transactions, RoomTransactionRunner(db))
        assertEquals(DeleteTransactionResult.HasRefunds(10_000), delete("e1"))
        // FK RESTRICT: UseCase를 거치지 않아도 원거래는 지워지지 않는다.
        assertFails { transactions.delete("e1") }
        assertEquals(DeleteTransactionResult.Deleted, delete("r1"))
        assertEquals(DeleteTransactionResult.Deleted, delete("e1"))
    }

    @Test
    fun foreignKeyRejectsUnknownAccount() = runTest {
        assertFails { transactions.insert(income("ghost", 1_000, id = "t1")) }
    }

    @Test
    fun failedTransactionRollsBack() = runTest {
        val runner = RoomTransactionRunner(db)
        assertFails {
            runner.inTransaction {
                transactions.insert(income("bank", 1_000, id = "t1"))
                error("boom")
            }
        }
        assertEquals(null, transactions.findById("t1"))
    }

    @Test
    fun observeBetweenIncludesBothEndsAndEarliestDateTracksMinimum() = runTest {
        listOf(
            income("bank", 1, date = LocalDate(2026, 11, 30), id = "before"),
            income("bank", 2, date = LocalDate(2026, 12, 1), id = "first"),
            income("bank", 3, date = LocalDate(2026, 12, 31), id = "last"),
            income("bank", 4, date = LocalDate(2027, 1, 1), id = "after"),
        ).forEach { assertEquals(SaveTransactionResult.Saved, save(it)) }

        val december = transactions.observeBetween(LocalDate(2026, 12, 1), LocalDate(2026, 12, 31)).first()
        assertEquals(listOf("first", "last"), december.map { it.id })
        assertEquals(LocalDate(2026, 11, 30), transactions.observeEarliestDate().first())
    }

    @Test
    fun earliestDateIsNullWithoutTransactions() = runTest {
        assertEquals(null, transactions.observeEarliestDate().first())
        assertEquals(emptySet(), transactions.observeTransactionDates().first())
    }

    @Test
    fun transactionDatesAreDistinct() = runTest {
        listOf(
            income("bank", 1, date = LocalDate(2026, 12, 1), id = "a"),
            income("bank", 2, date = LocalDate(2026, 12, 1), id = "b"),
            income("bank", 3, date = LocalDate(2027, 1, 5), id = "c"),
        ).forEach { assertEquals(SaveTransactionResult.Saved, save(it)) }

        assertEquals(setOf(LocalDate(2026, 12, 1), LocalDate(2027, 1, 5)), transactions.observeTransactionDates().first())
    }
}
