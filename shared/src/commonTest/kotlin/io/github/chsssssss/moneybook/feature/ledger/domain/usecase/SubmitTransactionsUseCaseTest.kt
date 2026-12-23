package io.github.chsssssss.moneybook.feature.ledger.domain.usecase

import io.github.chsssssss.moneybook.core.database.AppDatabase
import io.github.chsssssss.moneybook.core.database.RoomTransactionRunner
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.feature.asset.data.repository.RoomAccountRepository
import io.github.chsssssss.moneybook.feature.ledger.data.repository.RoomCategoryRepository
import io.github.chsssssss.moneybook.feature.ledger.data.repository.RoomTransactionRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionForm
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionFormField
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.DAY
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.createTestDatabase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** 되돌리기는 메모리 저장소로 확인할 수 없어 실제 DB(인메모리)를 쓴다. */
class SubmitTransactionsUseCaseTest {
    private lateinit var db: AppDatabase
    private lateinit var transactions: RoomTransactionRepository
    private lateinit var submitAll: SubmitTransactionsUseCase
    private var seq = 0

    @BeforeTest
    fun setUp() = runTest {
        db = createTestDatabase()
        val accounts = RoomAccountRepository(db.accountDao())
        val categories = RoomCategoryRepository(db.categoryDao())
        transactions = RoomTransactionRepository(db.ledgerTransactionDao())
        accounts.insert(account("bank"))
        categories.insert(category("food", CategoryType.EXPENSE))
        categories.insert(category("salary", CategoryType.INCOME))
        val runner = RoomTransactionRunner(db)
        val save = SaveTransactionUseCase(transactions, accounts, categories, runner)
        submitAll = SubmitTransactionsUseCase(SubmitTransactionUseCase(transactions, save, { "tx-${++seq}" }, FixedClock(T0)), runner)
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun allFormsAreSaved() = runTest {
        val result = submitAll(
            listOf(
                TransactionForm.Expense(12_000, DAY, "bank", "food", "점심"),
                TransactionForm.Income(3_000_000, DAY, "bank", "salary", "월급"),
            ),
        )
        assertEquals(SubmitTransactionsResult.Saved(listOf("tx-1", "tx-2")), result)
        assertEquals(setOf("점심", "월급"), transactions.observeAll().first().map { it.description }.toSet())
    }

    @Test
    fun oneFailureRollsBackEverything() = runTest {
        val good = TransactionForm.Expense(12_000, DAY, "bank", "food", "점심")
        val result = submitAll(listOf(good, good.copy(categoryId = null), good))
        assertEquals(
            SubmitTransactionsResult.Failed(1, SubmitTransactionResult.Missing(setOf(TransactionFormField.CATEGORY))),
            result,
        )
        assertEquals(emptyList(), transactions.observeAll().first())
        // 되돌린 뒤에도 다시 저장할 수 있다.
        assertEquals(1, (submitAll(listOf(good)) as SubmitTransactionsResult.Saved).transactionIds.size)
        assertEquals(1, transactions.observeAll().first().size)
    }
}
