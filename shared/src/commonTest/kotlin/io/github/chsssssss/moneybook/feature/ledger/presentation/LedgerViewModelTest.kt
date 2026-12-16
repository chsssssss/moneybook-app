package io.github.chsssssss.moneybook.feature.ledger.presentation

import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerMonthUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveTransactionHistoryUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveMonthStartDayUseCase
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakeSettingsRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.transfer
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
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
import kotlinx.datetime.YearMonth
import kotlinx.datetime.atStartOfDayIn

@OptIn(ExperimentalCoroutinesApi::class)
class LedgerViewModelTest {
    private val today = LocalDate(2026, 12, 16)
    private val clock = FixedClock(today.atStartOfDayIn(TimeZone.UTC) + 10.hours)
    private val transactions = FakeTransactionRepository()
    private val accounts = FakeAccountRepository(listOf(account("bank"), account("saving", AccountType.INSTALLMENT_SAVINGS)))
    private val categories = FakeCategoryRepository(listOf(category("food", CategoryType.EXPENSE), category("salary", CategoryType.INCOME)))
    private val settings = FakeSettingsRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = LedgerViewModel(
        getToday = GetTodayUseCase(clock, TimeZone.UTC),
        observeMonthStartDay = ObserveMonthStartDayUseCase(settings),
        observeLedgerMonth = ObserveLedgerMonthUseCase(transactions, accounts),
        observeHistory = ObserveTransactionHistoryUseCase(transactions, accounts),
        observeReferenceData = ObserveLedgerReferenceDataUseCase(accounts, categories, transactions),
    )

    @Test
    fun startsAtTodaysPeriodWithTotalsAndTodaySelected() = runTest {
        transactions.insert(income("bank", 3_000_000, date = LocalDate(2026, 12, 10), categoryId = "salary"))
        transactions.insert(expense(PaymentMethod.Account("bank"), 12_000, date = today, categoryId = "food"))
        transactions.insert(transfer("bank", "saving", 500_000, date = today))
        transactions.insert(expense(PaymentMethod.Account("bank"), 99, date = LocalDate(2026, 11, 30), categoryId = "food"))
        val vm = viewModel()
        vm.collectIn(this)

        val state = vm.uiState.value
        assertEquals(YearMonth(2026, 12), state.period!!.name)
        assertEquals(LedgerTotals(income = 3_000_000, expense = 12_000, saving = 500_000), state.totals)
        assertEquals(today, state.selectedDate)
        assertEquals(2, state.selectedDay!!.items.size)
        assertEquals("food", state.selectedDay!!.items.first { it.categoryName != null }.categoryName)
        assertEquals(LedgerTotals(expense = 12_000, saving = 500_000), state.dailyTotals[today])
    }

    @Test
    fun monthStartDayChangesPeriod() = runTest {
        settings.monthStartDay.value = 20
        val vm = viewModel()
        vm.collectIn(this)
        val period = vm.uiState.value.period!!
        assertEquals(LocalDate(2026, 11, 20), period.start)
        assertEquals(LocalDate(2026, 12, 19), period.endInclusive)
    }

    @Test
    fun movingPeriodsSelectsFirstDayAndTodayReturns() = runTest {
        val vm = viewModel()
        vm.collectIn(this)

        vm.onEvent(LedgerUiEvent.NextPeriod)
        assertEquals(YearMonth(2027, 1), vm.uiState.value.period!!.name)
        assertEquals(LocalDate(2027, 1, 1), vm.uiState.value.selectedDate)

        vm.onEvent(LedgerUiEvent.PreviousPeriod)
        vm.onEvent(LedgerUiEvent.PreviousPeriod)
        assertEquals(YearMonth(2026, 11), vm.uiState.value.period!!.name)

        vm.onEvent(LedgerUiEvent.GoToToday)
        assertEquals(YearMonth(2026, 12), vm.uiState.value.period!!.name)
        assertEquals(today, vm.uiState.value.selectedDate)
    }

    @Test
    fun historyLoadsMorePeriodsUntilEarliest() = runTest {
        transactions.insert(income("bank", 1, date = LocalDate(2026, 12, 2), categoryId = "salary", id = "dec"))
        transactions.insert(income("bank", 2, date = LocalDate(2026, 10, 5), categoryId = "salary", id = "oct"))
        transactions.insert(income("bank", 3, date = LocalDate(2027, 2, 1), categoryId = "salary", id = "future"))
        val vm = viewModel()
        vm.collectIn(this)
        vm.onEvent(LedgerUiEvent.ModeSelected(LedgerViewMode.LIST))

        assertEquals(listOf("future", "dec"), vm.uiState.value.history.flatMap { d -> d.items.map { it.transaction.id } })
        assertTrue(vm.uiState.value.historyHasMore)

        vm.onEvent(LedgerUiEvent.LoadMoreHistory)
        assertTrue(vm.uiState.value.historyHasMore)
        vm.onEvent(LedgerUiEvent.LoadMoreHistory)
        assertEquals(listOf("future", "dec", "oct"), vm.uiState.value.history.flatMap { d -> d.items.map { it.transaction.id } })
        assertFalse(vm.uiState.value.historyHasMore)
    }

    @Test
    fun selectingDateShowsThatDaysItems() = runTest {
        transactions.insert(expense(PaymentMethod.Account("bank"), 5_000, date = LocalDate(2026, 12, 3), categoryId = "food", id = "d3"))
        val vm = viewModel()
        vm.collectIn(this)
        vm.onEvent(LedgerUiEvent.DateSelected(LocalDate(2026, 12, 3)))
        assertEquals(listOf("d3"), vm.uiState.value.selectedDay!!.items.map { it.transaction.id })
    }

    /** stateIn(WhileSubscribed)이 값을 만들도록 테스트 동안 구독해 둔다. */
    private fun LedgerViewModel.collectIn(scope: TestScope) {
        scope.backgroundScope.launch(UnconfinedTestDispatcher(scope.testScheduler)) { uiState.collect {} }
    }
}
