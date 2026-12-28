package io.github.chsssssss.moneybook.feature.ledger.presentation

import io.github.chsssssss.moneybook.core.datetime.CurrentDate
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerMonthUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveRecordedPeriodsUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveTransactionHistoryUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveMonthStartDayUseCase
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringTarget
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ConfirmScheduledUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ObserveScheduledPeriodUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.RecurringRuleInput
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SaveRecurringRuleResult
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SaveRecurringRuleUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SkipScheduledUseCase
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeRecurringRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakePaymentCardSource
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
    private val currentDate = CurrentDate(clock) { TimeZone.UTC }
    private val transactions = FakeTransactionRepository()
    private val accounts = FakeAccountRepository(listOf(account("bank"), account("saving", AccountType.INSTALLMENT_SAVINGS)))
    private val categories = FakeCategoryRepository(listOf(category("food", CategoryType.EXPENSE), category("salary", CategoryType.INCOME)))
    private val cards = FakePaymentCardSource(listOf(FakePaymentCardSource.credit("card")))
    private val settings = FakeSettingsRepository()
    private val recurring = FakeRecurringRepository()
    private val runner = FakeTransactionRunner()
    private var seq = 0
    private val ids = IdGenerator { "id-${++seq}" }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = LedgerViewModel(
        currentDate = currentDate,
        observeMonthStartDay = ObserveMonthStartDayUseCase(settings),
        observeLedgerMonth = ObserveLedgerMonthUseCase(transactions, accounts),
        observeHistory = ObserveTransactionHistoryUseCase(transactions, accounts),
        observeReferenceData = ObserveLedgerReferenceDataUseCase(accounts, categories, transactions, cards),
        observeScheduledPeriod = ObserveScheduledPeriodUseCase(recurring, accounts),
        confirmScheduled = ConfirmScheduledUseCase(recurring, transactions, accounts, categories, runner, ids, clock),
        skipScheduled = SkipScheduledUseCase(recurring, runner, clock),
        observeRecordedPeriods = ObserveRecordedPeriodsUseCase(transactions),
    )

    /** 매월 [day]일 지출 규칙(12월부터 회차 생성). */
    private suspend fun monthlyExpense(name: String, amount: Long, day: Int, variable: Boolean = false): String {
        val save = SaveRecurringRuleUseCase(recurring, accounts, categories, runner, ids, clock, TimeZone.UTC)
        val input = RecurringRuleInput(
            name = name,
            kind = RecurringKind.FIXED_EXPENSE,
            target = RecurringTarget.Expense(PaymentMethod.Account("bank"), "food"),
            amount = amount,
            isVariableAmount = variable,
            frequency = RecurrenceFrequency.MONTHLY,
            interval = 1,
            startDate = LocalDate(2026, 12, day),
            endDate = null,
            autoConfirm = false,
        )
        return (save(null, input) as SaveRecurringRuleResult.Saved).ruleId
    }

    @Test
    fun scheduledShownSeparatelyFromConfirmedTotals() = runTest {
        transactions.insert(expense(PaymentMethod.Account("bank"), 5_000, date = LocalDate(2026, 12, 20), categoryId = "food", id = "real"))
        monthlyExpense("월세", 500_000, day = 20)
        val vm = viewModel()
        vm.collectIn(this)

        val state = vm.uiState.value
        assertEquals(5_000L, state.totals.expense)
        assertEquals(500_000L, state.scheduledTotals.expense)
        assertEquals(500_000L, state.scheduledDailyTotals[LocalDate(2026, 12, 20)]?.expense)
        vm.onEvent(LedgerUiEvent.DateSelected(LocalDate(2026, 12, 20)))
        val day = vm.uiState.value.selectedDay!!
        assertEquals(listOf("real"), day.items.map { it.transaction.id })
        assertEquals(listOf("월세"), day.scheduled.map { it.ruleName })
        assertEquals("food", day.scheduled.single().item.categoryName)
        assertFalse(day.scheduled.single().isOverdue)
    }

    @Test
    fun newDayMovesSelectionToToday() = runTest {
        val vm = viewModel()
        vm.collectIn(this)
        // 어제의 '오늘'을 눌러 뒀거나 다른 날을 보고 있어도 새 오늘로 옮긴다.
        vm.onEvent(LedgerUiEvent.GoToToday)
        assertEquals(today, vm.uiState.value.selectedDate)
        vm.onEvent(LedgerUiEvent.DateSelected(LocalDate(2026, 12, 3)))

        clock.current += 24.hours
        currentDate.refresh()

        assertEquals(LocalDate(2026, 12, 17), vm.uiState.value.today)
        assertEquals(LocalDate(2026, 12, 17), vm.uiState.value.selectedDate)
    }

    @Test
    fun newMonthMovesPeriodToToday() = runTest {
        val vm = viewModel()
        vm.collectIn(this)
        vm.onEvent(LedgerUiEvent.PeriodSelected(YearMonth(2026, 12)))

        clock.current = LocalDate(2027, 1, 1).atStartOfDayIn(TimeZone.UTC)
        currentDate.refresh()

        assertEquals(YearMonth(2027, 1), vm.uiState.value.period?.name)
        assertEquals(LocalDate(2027, 1, 1), vm.uiState.value.selectedDate)
    }

    @Test
    fun refreshOnSameDayKeepsSelection() = runTest {
        val vm = viewModel()
        vm.collectIn(this)
        vm.onEvent(LedgerUiEvent.DateSelected(LocalDate(2026, 12, 3)))

        clock.current += 13.hours
        currentDate.refresh()

        assertEquals(LocalDate(2026, 12, 3), vm.uiState.value.selectedDate)
    }

    @Test
    fun scheduledBecomesOverdueWhenDayChanges() = runTest {
        monthlyExpense("월세", 500_000, day = 16)
        val vm = viewModel()
        vm.collectIn(this)
        assertFalse(vm.uiState.value.selectedDay!!.scheduled.single().isOverdue)

        clock.current += 24.hours
        currentDate.refresh()
        vm.onEvent(LedgerUiEvent.DateSelected(today))

        assertTrue(vm.uiState.value.selectedDay!!.scheduled.single().isOverdue)
    }

    @Test
    fun cardExpenseShowsCardNameInDayAndHistory() = runTest {
        transactions.insert(expense(PaymentMethod.CreditCard("card"), 8_000, date = today, categoryId = "food"))
        val vm = viewModel()
        vm.collectIn(this)

        val state = vm.uiState.value
        assertEquals(listOf("card"), state.selectedDay!!.items.single().paymentNames)
        assertEquals(listOf("card"), state.history.single().items.single().paymentNames)
    }

    @Test
    fun excludedOnlyDayIsMarkedButNotCounted() = runTest {
        transactions.insert(
            expense(PaymentMethod.Account("bank"), 100_000, date = LocalDate(2026, 12, 8), id = "gift").copy(excludedFromStats = true),
        )
        val vm = viewModel()
        vm.collectIn(this)

        val state = vm.uiState.value
        assertEquals(setOf(LocalDate(2026, 12, 8)), state.excludedDates)
        assertEquals(0L, state.totals.expense)
    }

    @Test
    fun confirmingScheduledWithActualAmountMovesItToConfirmed() = runTest {
        monthlyExpense("관리비", 100_000, day = 10, variable = true)
        val vm = viewModel()
        vm.collectIn(this)
        vm.onEvent(LedgerUiEvent.DateSelected(LocalDate(2026, 12, 10)))
        val scheduled = vm.uiState.value.selectedDay!!.scheduled.single()
        assertTrue(scheduled.isOverdue)

        vm.onEvent(LedgerUiEvent.ScheduledClicked(scheduled.scheduleId))
        assertEquals("100000", vm.uiState.value.scheduledAction?.amountText)
        vm.onEvent(LedgerUiEvent.ScheduledAmountChanged(""))
        vm.onEvent(LedgerUiEvent.ConfirmScheduled)
        assertTrue(vm.uiState.value.scheduledAction!!.amountInvalid)
        vm.onEvent(LedgerUiEvent.ScheduledAmountChanged("123,450"))
        vm.onEvent(LedgerUiEvent.ConfirmScheduled)

        val state = vm.uiState.value
        assertEquals(null, state.scheduledAction)
        assertEquals(123_450L, state.totals.expense)
        assertEquals(LedgerTotals(), state.scheduledDailyTotals[LocalDate(2026, 12, 10)] ?: LedgerTotals())
        assertEquals(listOf("관리비"), state.selectedDay!!.items.map { it.transaction.description })
        assertTrue(state.selectedDay!!.scheduled.isEmpty())
    }

    @Test
    fun skippingScheduledRemovesItWithoutTransaction() = runTest {
        monthlyExpense("월세", 500_000, day = 20)
        val vm = viewModel()
        vm.collectIn(this)
        vm.onEvent(LedgerUiEvent.DateSelected(LocalDate(2026, 12, 20)))
        vm.onEvent(LedgerUiEvent.ScheduledClicked(vm.uiState.value.selectedDay!!.scheduled.single().scheduleId))
        vm.onEvent(LedgerUiEvent.SkipScheduled)

        assertEquals(null, vm.uiState.value.scheduledAction)
        assertTrue(vm.uiState.value.selectedDay!!.scheduled.isEmpty())
        assertTrue(transactions.state.value.isEmpty())
        assertEquals(0L, vm.uiState.value.scheduledTotals.expense)
    }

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
    fun pickingMonthJumpsAcrossYears() = runTest {
        val vm = viewModel()
        vm.collectIn(this)

        vm.onEvent(LedgerUiEvent.PeriodSelected(YearMonth(2025, 3)))
        assertEquals(YearMonth(2025, 3), vm.uiState.value.period!!.name)
        assertEquals(LocalDate(2025, 3, 1), vm.uiState.value.selectedDate)

        vm.onEvent(LedgerUiEvent.PeriodSelected(YearMonth(2026, 12)))
        assertEquals(YearMonth(2026, 12), vm.uiState.value.period!!.name)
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
