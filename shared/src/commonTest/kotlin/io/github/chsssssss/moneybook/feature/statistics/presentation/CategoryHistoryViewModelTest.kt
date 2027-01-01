package io.github.chsssssss.moneybook.feature.statistics.presentation

import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.search.domain.usecase.SearchTransactionsUseCase
import io.github.chsssssss.moneybook.feature.statistics.presentation.category.CategoryHistoryArgs
import io.github.chsssssss.moneybook.feature.statistics.presentation.category.CategoryHistoryViewModel
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakePaymentCardSource
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryHistoryViewModelTest {
    private val bank = PaymentMethod.Account("bank")
    private fun d(day: Int) = LocalDate(2026, 12, day)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun listsPeriodsCategoryNewestFirstAndTotalMatchesStatistics() = runTest {
        val first = expense(bank, 30_000, d(1), categoryId = "food", id = "first")
        val transactions = FakeTransactionRepository(
            listOf(
                first,
                expense(bank, 10_000, d(31), categoryId = "food", id = "last"),
                refund(first, 5_000, d(20), id = "back"),
                expense(bank, 7_000, d(5), categoryId = "food", id = "excluded").copy(excludedFromStats = true),
                expense(bank, 8_000, d(5), categoryId = "cafe", id = "other"),
                expense(bank, 9_000, LocalDate(2026, 11, 30), categoryId = "food", id = "before"),
            ),
        )
        val accounts = FakeAccountRepository(listOf(account("bank")))
        val categories = FakeCategoryRepository(listOf(category("food", CategoryType.EXPENSE), category("cafe", CategoryType.EXPENSE)))
        val vm = CategoryHistoryViewModel(
            CategoryHistoryArgs("food", d(1), d(31)),
            SearchTransactionsUseCase(transactions, accounts, categories),
            ObserveLedgerReferenceDataUseCase(accounts, categories, transactions, FakePaymentCardSource(emptyList())),
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertEquals("food", state.categoryName)
        assertEquals(listOf(d(31), d(20), d(1)), state.days.map { it.first })
        assertEquals(listOf("last", "back", "first"), state.days.flatMap { it.second }.map { it.transaction.id })
        assertEquals(35_000L, state.total)
    }
}
