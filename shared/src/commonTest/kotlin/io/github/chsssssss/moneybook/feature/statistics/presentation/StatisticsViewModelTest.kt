package io.github.chsssssss.moneybook.feature.statistics.presentation

import io.github.chsssssss.moneybook.core.datetime.CurrentDate
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringTarget
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ConfirmScheduledResult
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ConfirmScheduledUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ObserveScheduledPeriodUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.RecurringRuleInput
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SaveRecurringRuleResult
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SaveRecurringRuleUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveMonthStartDayUseCase
import io.github.chsssssss.moneybook.feature.statistics.domain.model.ExpenseOriginTotals
import io.github.chsssssss.moneybook.feature.statistics.domain.usecase.ObserveExpenseOriginsUseCase
import io.github.chsssssss.moneybook.feature.statistics.domain.usecase.ObserveMonthlyStatisticsUseCase
import io.github.chsssssss.moneybook.feature.statistics.domain.usecase.ObserveYearlyStatisticsUseCase
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakePaymentCardSource
import io.github.chsssssss.moneybook.testing.FakeRecurringRepository
import io.github.chsssssss.moneybook.testing.FakeSettingsRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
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
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.YearMonth
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus

@OptIn(ExperimentalCoroutinesApi::class)
class StatisticsViewModelTest {
    private val today = LocalDate(2026, 12, 16)
    private val clock = FixedClock(today.atStartOfDayIn(TimeZone.UTC) + 10.hours)
    private val currentDate = CurrentDate(clock) { TimeZone.UTC }
    private val transactions = FakeTransactionRepository()
    private val accounts = FakeAccountRepository(listOf(account("bank"), account("saving", AccountType.INSTALLMENT_SAVINGS)))
    private val categories = FakeCategoryRepository(
        listOf(category("food", CategoryType.EXPENSE), category("sub", CategoryType.EXPENSE), category("salary", CategoryType.INCOME)),
    )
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

    private fun viewModel(): StatisticsViewModel {
        val scheduled = ObserveScheduledPeriodUseCase(recurring, accounts)
        val origins = ObserveExpenseOriginsUseCase(recurring)
        return StatisticsViewModel(
            currentDate = currentDate,
            observeMonthStartDay = ObserveMonthStartDayUseCase(settings),
            observeMonthly = ObserveMonthlyStatisticsUseCase(transactions, accounts, origins, scheduled),
            observeYearly = ObserveYearlyStatisticsUseCase(transactions, accounts, origins, scheduled),
            observeReferenceData = ObserveLedgerReferenceDataUseCase(accounts, categories, transactions, cards),
        )
    }

    private suspend fun monthlySubscription(day: Int): String {
        val save = SaveRecurringRuleUseCase(recurring, accounts, categories, runner, ids, clock, TimeZone.UTC)
        val input = RecurringRuleInput(
            name = "구독",
            kind = RecurringKind.SUBSCRIPTION,
            target = RecurringTarget.Expense(PaymentMethod.Account("bank"), "sub"),
            amount = 13_500,
            isVariableAmount = false,
            frequency = RecurrenceFrequency.MONTHLY,
            interval = 1,
            startDate = LocalDate(2026, 12, day),
            endDate = null,
            autoConfirm = false,
        )
        return (save(null, input) as SaveRecurringRuleResult.Saved).ruleId
    }

    private suspend fun confirmFirst(ruleId: String) {
        val first = recurring.findScheduledByRule(ruleId).first { it.status == ScheduleStatus.PENDING }
        val confirm = ConfirmScheduledUseCase(recurring, transactions, accounts, categories, runner, ids, clock)
        assertTrue(confirm(first.id) is ConfirmScheduledResult.Confirmed)
    }

    @Test
    fun monthlyShowsNamesSharesAndRates() = runTest {
        transactions.insert(income("bank", 1_000_000, LocalDate(2026, 12, 1)))
        transactions.insert(expense(PaymentMethod.Account("bank"), 30_000, LocalDate(2026, 12, 2), categoryId = "food"))
        transactions.insert(expense(PaymentMethod.CreditCard("card"), 10_000, LocalDate(2026, 12, 3), categoryId = "food"))
        transactions.insert(transfer("bank", "saving", 200_000, LocalDate(2026, 12, 5)))
        val vm = viewModel()
        vm.collectIn(this)

        val state = vm.uiState.value
        assertEquals(StatisticsMode.MONTH, state.mode)
        assertEquals(LedgerTotals(income = 1_000_000, expense = 40_000, saving = 200_000), state.monthly!!.actual)
        assertEquals(400, state.monthly!!.expenseRateBp)
        assertEquals(2_000, state.monthly!!.savingRateBp)
        assertEquals(listOf(ShareRow("food", 40_000, 10_000, id = "food")), state.categories)
        assertEquals(
            listOf(ShareRow("bank", 30_000, 7_500), ShareRow("card", 10_000, 2_500, isCard = true, cardKind = CardKind.CREDIT)),
            state.payments,
        )
        // 월별 지출 막대: 같은 해 가계부 월 12개, 고른 달(12월)에 이번 달 지출
        assertEquals((1..12).toList(), state.monthTrend.map { it.period.name.month.number })
        assertEquals(40_000L, state.monthTrend.last().totals.expense)
        assertEquals(0L, state.monthTrend.first().totals.expense)
    }

    @Test
    fun confirmedSubscriptionCountsAsRegularAndRestStaysPlanned() = runTest {
        val rule = monthlySubscription(day = 10)
        confirmFirst(rule)
        transactions.insert(expense(PaymentMethod.Account("bank"), 9_000, LocalDate(2026, 12, 11), categoryId = "food"))
        val vm = viewModel()
        vm.collectIn(this)

        val monthly = vm.uiState.value.monthly!!
        assertEquals(ExpenseOriginTotals(regular = 13_500, subscription = 13_500, irregular = 9_000), monthly.origins)
        assertTrue(monthly.planned.isEmpty)

        vm.onEvent(StatisticsUiEvent.Next)
        val january = vm.uiState.value
        assertFalse(january.isCurrent)
        assertEquals(13_500L, january.monthly!!.planned.expense)
        assertEquals(0L, january.monthly!!.actual.expense)
        assertEquals(-22_500L, january.monthly!!.expenseChange.difference)

        vm.onEvent(StatisticsUiEvent.Current)
        assertTrue(vm.uiState.value.isCurrent)
        assertEquals(2026, vm.uiState.value.monthly!!.period.name.year)
    }

    @Test
    fun yearlyModeSumsTwelveMonthsAndSubscriptions() = runTest {
        val rule = monthlySubscription(day = 10)
        confirmFirst(rule)
        transactions.insert(income("bank", 500_000, LocalDate(2026, 3, 1)))
        transactions.insert(income("bank", 700_000, LocalDate(2025, 3, 1)))
        val vm = viewModel()
        vm.collectIn(this)

        vm.onEvent(StatisticsUiEvent.ModeSelected(StatisticsMode.YEAR))
        val year = vm.uiState.value
        assertEquals(StatisticsMode.YEAR, year.mode)
        val yearly = year.yearly!!
        assertEquals(2026, yearly.year)
        assertEquals(500_000L, yearly.total.income)
        assertEquals(13_500L, yearly.subscription)
        assertEquals(12, yearly.months.size)
        assertEquals(listOf(ShareRow("sub", 13_500, 10_000, id = "sub")), year.yearlyCategories)

        vm.onEvent(StatisticsUiEvent.Previous)
        assertEquals(700_000L, vm.uiState.value.yearly!!.total.income)
        assertEquals(0L, vm.uiState.value.yearly!!.subscription)
    }

    private fun StatisticsViewModel.collectIn(scope: TestScope) {
        scope.backgroundScope.launch(UnconfinedTestDispatcher(scope.testScheduler)) { uiState.collect {} }
    }

    @Test
    fun currentMonthFollowsNewMonth() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        assertEquals(YearMonth(2026, 12), vm.uiState.value.monthly?.period?.name)

        clock.current = LocalDate(2027, 1, 1).atStartOfDayIn(TimeZone.UTC)
        currentDate.refresh()

        assertEquals(YearMonth(2027, 1), vm.uiState.value.monthly?.period?.name)
        assertTrue(vm.uiState.value.isCurrent)
    }

    @Test
    fun categoryRangeFollowsMonthStartDayInMonthAndYear() = runTest {
        settings.setMonthStartDay(25)
        val vm = viewModel()
        vm.collectIn(this)
        assertEquals(vm.uiState.value.monthly!!.period.start, vm.uiState.value.rangeStart)
        assertEquals(vm.uiState.value.monthly!!.period.endInclusive, vm.uiState.value.rangeEnd)

        vm.onEvent(StatisticsUiEvent.ModeSelected(StatisticsMode.YEAR))
        val start = vm.uiState.value.rangeStart!!
        assertEquals(25, start.day)
        assertEquals(start.plus(1, DateTimeUnit.YEAR).minus(1, DateTimeUnit.DAY), vm.uiState.value.rangeEnd)
    }
}
