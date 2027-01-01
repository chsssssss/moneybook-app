package io.github.chsssssss.moneybook.feature.search.presentation

import io.github.chsssssss.moneybook.core.datetime.CurrentDate
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.TransactionType
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.search.domain.model.FilterError
import io.github.chsssssss.moneybook.feature.search.domain.model.SearchPeriod
import io.github.chsssssss.moneybook.feature.search.domain.usecase.SearchTransactionsUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveMonthStartDayUseCase
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakePaymentCardSource
import io.github.chsssssss.moneybook.testing.FakeSettingsRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val today = LocalDate(2026, 12, 16)
    private val clock = FixedClock(today.atStartOfDayIn(TimeZone.UTC) + 10.hours)
    private val currentDate = CurrentDate(clock) { TimeZone.UTC }
    private val transactions = FakeTransactionRepository(
        listOf(
            expense(PaymentMethod.CreditCard("card"), 45_000, LocalDate(2026, 12, 3), categoryId = "food", id = "dinner")
                .copy(description = "저녁 식사"),
            expense(PaymentMethod.Account("bank"), 12_000, LocalDate(2026, 10, 3), categoryId = "food", id = "lunch")
                .copy(description = "점심 식사"),
            income("bank", 3_000_000, LocalDate(2026, 12, 10), id = "salary").copy(description = "월급"),
        ),
    )
    private val accounts = FakeAccountRepository(listOf(account("bank")))
    private val categories = FakeCategoryRepository(listOf(category("food", CategoryType.EXPENSE), category("salary", CategoryType.INCOME)))
    private val cards = FakePaymentCardSource(listOf(FakePaymentCardSource.credit("card")))

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = SearchViewModel(
        currentDate = currentDate,
        observeMonthStartDay = ObserveMonthStartDayUseCase(FakeSettingsRepository()),
        searchTransactions = SearchTransactionsUseCase(transactions, accounts, categories),
        observeReferenceData = ObserveLedgerReferenceDataUseCase(accounts, categories, transactions, cards),
    )

    @Test
    fun idleUntilQueryOrFilter() = runTest {
        val vm = viewModel()
        vm.collectIn(this)
        assertTrue(vm.uiState.value.isIdle)
        assertEquals(listOf("food", "salary"), vm.uiState.value.categories.map { it.id })
        assertEquals(listOf("card"), vm.uiState.value.cards.map { it.id })
    }

    @Test
    fun queryFindsAndNamesResults() = runTest {
        val vm = viewModel()
        vm.collectIn(this)
        vm.onEvent(SearchUiEvent.QueryChanged("식사"))
        val state = vm.uiState.value
        assertFalse(state.isIdle)
        assertEquals(listOf("dinner", "lunch"), state.results.map { it.transaction.id })
        assertEquals("food", state.results.first().categoryName)
        assertEquals(listOf(listOf("card"), listOf("bank")), state.results.map { it.paymentNames })
        assertEquals(57_000L, state.totals.expense)
    }

    @Test
    fun thisMonthFilterFollowsNewMonth() = runTest {
        val vm = viewModel()
        vm.collectIn(this)
        vm.onEvent(SearchUiEvent.QueryChanged("식사"))
        vm.onEvent(SearchUiEvent.PeriodSelected(SearchPeriod.THIS_MONTH))
        assertEquals(listOf("dinner"), vm.uiState.value.results.map { it.transaction.id })

        clock.current += 31.days
        currentDate.refresh()

        assertEquals(emptyList(), vm.uiState.value.results)
    }

    @Test
    fun periodAndCardFiltersNarrowResults() = runTest {
        val vm = viewModel()
        vm.collectIn(this)
        vm.onEvent(SearchUiEvent.QueryChanged("식사"))
        vm.onEvent(SearchUiEvent.PeriodSelected(SearchPeriod.THIS_MONTH))
        assertEquals(listOf("dinner"), vm.uiState.value.results.map { it.transaction.id })

        vm.onEvent(SearchUiEvent.PeriodSelected(SearchPeriod.ALL))
        vm.onEvent(SearchUiEvent.CardSelected("card"))
        assertEquals(listOf("dinner"), vm.uiState.value.results.map { it.transaction.id })
        assertTrue(vm.uiState.value.input.hasFilters)

        vm.onEvent(SearchUiEvent.ClearFilters)
        assertEquals("식사", vm.uiState.value.input.query)
        assertEquals(2, vm.uiState.value.results.size)
    }

    @Test
    fun typeFilterAloneSearches() = runTest {
        val vm = viewModel()
        vm.collectIn(this)
        vm.onEvent(SearchUiEvent.TypeToggled(TransactionType.INCOME))
        assertEquals(listOf("salary"), vm.uiState.value.results.map { it.transaction.id })
        vm.onEvent(SearchUiEvent.TypeToggled(TransactionType.INCOME))
        assertTrue(vm.uiState.value.isIdle)
    }

    @Test
    fun amountInputsAreSanitizedAndReversedRangeIsError() = runTest {
        val vm = viewModel()
        vm.collectIn(this)
        vm.onEvent(SearchUiEvent.MinAmountChanged("20,000원"))
        assertEquals("20000", vm.uiState.value.input.minText)
        assertEquals(listOf("salary", "dinner"), vm.uiState.value.results.map { it.transaction.id })

        vm.onEvent(SearchUiEvent.MaxAmountChanged("10000"))
        assertEquals(FilterError.AmountRangeReversed, vm.uiState.value.error)
        assertTrue(vm.uiState.value.results.isEmpty())
    }

    private fun SearchViewModel.collectIn(scope: TestScope) {
        scope.backgroundScope.launch(UnconfinedTestDispatcher(scope.testScheduler)) { uiState.collect {} }
    }

    @Test
    fun queryFindsByCategoryName() = runTest {
        val vm = viewModel()
        vm.collectIn(this)
        vm.onEvent(SearchUiEvent.QueryChanged("food"))
        assertEquals(listOf("dinner", "lunch"), vm.uiState.value.results.map { it.transaction.id })
    }
}
