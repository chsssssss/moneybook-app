package io.github.chsssssss.moneybook.feature.recurring.presentation

import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringTarget
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ConfirmScheduledUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ObserveRecurringOverviewUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.RecurringRuleInput
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SaveRecurringRuleResult
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SaveRecurringRuleUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SkipScheduledUseCase
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakeRecurringRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn

@OptIn(ExperimentalCoroutinesApi::class)
class RecurringViewModelTest {
    private val today = LocalDate(2026, 12, 16)
    private val clock = FixedClock(today.atStartOfDayIn(TimeZone.UTC) + 10.hours)
    private val transactions = FakeTransactionRepository()
    private val accounts = FakeAccountRepository(listOf(account("bank")))
    private val categories = FakeCategoryRepository(listOf(category("food", CategoryType.EXPENSE)))
    private val recurring = FakeRecurringRepository()
    private val runner = FakeTransactionRunner()
    private var seq = 0
    private val ids = IdGenerator { "id-${++seq}" }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = RecurringViewModel(
        observeOverview = ObserveRecurringOverviewUseCase(recurring, clock, TimeZone.UTC),
        confirmScheduled = ConfirmScheduledUseCase(recurring, transactions, accounts, categories, runner, ids, clock),
        skipScheduled = SkipScheduledUseCase(recurring, runner, clock),
    )

    /** 매월 [day]일 지출 규칙(12월부터 회차 생성). */
    private suspend fun monthlyExpense(name: String, amount: Long, day: Int): String {
        val save = SaveRecurringRuleUseCase(recurring, accounts, categories, runner, ids, clock, TimeZone.UTC)
        val input = RecurringRuleInput(
            name = name,
            kind = RecurringKind.FIXED_EXPENSE,
            target = RecurringTarget.Expense(PaymentMethod.Account("bank"), "food"),
            amount = amount,
            isVariableAmount = false,
            frequency = RecurrenceFrequency.MONTHLY,
            interval = 1,
            startDate = LocalDate(2026, 12, day),
            endDate = null,
            autoConfirm = false,
        )
        return (save(null, input) as SaveRecurringRuleResult.Saved).ruleId
    }

    @Test
    fun overdueCanBeConfirmedFromRecurringTab() = runTest {
        monthlyExpense("관리비", 100_000, day = 10)
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        val overdue = vm.uiState.value.overview!!.overdue.single()
        assertEquals(LocalDate(2026, 12, 10), overdue.schedule.date)
        vm.onEvent(RecurringUiEvent.OverdueToggled)
        assertTrue(vm.uiState.value.overdueExpanded)

        vm.onEvent(RecurringUiEvent.OverdueClicked(overdue.schedule.id))
        assertEquals("100000", vm.uiState.value.action?.amountText)
        vm.onEvent(RecurringUiEvent.AmountChanged("98,000"))
        vm.onEvent(RecurringUiEvent.Confirm)

        assertNull(vm.uiState.value.action)
        assertTrue(vm.uiState.value.overview!!.overdue.isEmpty())
        assertFalse(vm.uiState.value.overdueExpanded) // 다 처리하면 목록이 닫힌다
        assertEquals(98_000L, transactions.state.value.values.single().amount)
    }

    @Test
    fun overdueCanBeSkippedWithoutTransaction() = runTest {
        monthlyExpense("관리비", 100_000, day = 10)
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        val overdue = vm.uiState.value.overview!!.overdue.single()
        vm.onEvent(RecurringUiEvent.OverdueClicked(overdue.schedule.id))
        vm.onEvent(RecurringUiEvent.Skip)

        assertNull(vm.uiState.value.action)
        assertEquals(ScheduleStatus.SKIPPED, recurring.byRule(overdue.rule.id).single { it.id == overdue.schedule.id }.status)
        assertTrue(transactions.state.value.values.isEmpty())
    }
}
