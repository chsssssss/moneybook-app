package io.github.chsssssss.moneybook.feature.recurring.presentation

import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringTarget
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RuleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ConfirmScheduledUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.GetRecurringRuleUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ObserveRecurringOverviewUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.RecurringRuleError
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SaveRecurringRuleUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SetRuleStatusUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SkipScheduledUseCase
import io.github.chsssssss.moneybook.feature.recurring.presentation.edit.RecurringEditArgs
import io.github.chsssssss.moneybook.feature.recurring.presentation.edit.RecurringEditUiEvent
import io.github.chsssssss.moneybook.feature.recurring.presentation.edit.RecurringEditViewModel
import io.github.chsssssss.moneybook.feature.recurring.presentation.edit.RecurringField
import io.github.chsssssss.moneybook.feature.recurring.presentation.edit.RecurringType
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakePaymentCardSource
import io.github.chsssssss.moneybook.testing.FakeRecurringRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/** 오늘 = 2026-12-17(UTC). */
@OptIn(ExperimentalCoroutinesApi::class)
class RecurringEditViewModelTest {
    private val clock = FixedClock(T0)
    private val tz = TimeZone.UTC
    private var seq = 0
    private val ids = IdGenerator { "id-${++seq}" }
    private val accounts = FakeAccountRepository(
        listOf(account("bank", AccountType.BANK), account("old", isActive = false), account("savings", AccountType.INSTALLMENT_SAVINGS)),
    )
    private val categories = FakeCategoryRepository(
        listOf(category("rent", CategoryType.EXPENSE), category("ott", CategoryType.EXPENSE), category("salary", CategoryType.INCOME)),
    )
    private val recurring = FakeRecurringRepository()
    private val runner = FakeTransactionRunner()
    private val cards = FakePaymentCardSource(
        listOf(FakePaymentCardSource.credit("credit"), FakePaymentCardSource.check("check", "bank"), FakePaymentCardSource.credit("old-card", isActive = false)),
    )

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(ruleId: String?) = RecurringEditViewModel(
        args = RecurringEditArgs(ruleId),
        getRule = GetRecurringRuleUseCase(recurring),
        observeReferenceData = ObserveLedgerReferenceDataUseCase(accounts, categories, FakeTransactionRepository(), cards),
        saveRule = SaveRecurringRuleUseCase(recurring, accounts, categories, runner, ids, clock, tz, cards),
        setRuleStatus = SetRuleStatusUseCase(recurring, runner, ids, clock, tz),
        getToday = GetTodayUseCase(clock, tz),
    )

    private fun subscription(vm: RecurringEditViewModel) {
        vm.onEvent(RecurringEditUiEvent.KindSelected(RecurringKind.SUBSCRIPTION))
        vm.onEvent(RecurringEditUiEvent.NameChanged("영상 구독"))
        vm.onEvent(RecurringEditUiEvent.AmountChanged("13,900"))
        vm.onEvent(RecurringEditUiEvent.CategorySelected("ott"))
        vm.onEvent(RecurringEditUiEvent.StartDateSelected(LocalDate(2026, 12, 20)))
        vm.onEvent(RecurringEditUiEvent.TrialEndDateSelected(LocalDate(2026, 12, 31)))
    }

    @Test
    fun newRuleDefaultsToTodayAndFirstActiveAccountAndHidesInactive() = runTest {
        val state = viewModel(null).uiState.value
        assertEquals(LocalDate(2026, 12, 17), state.startDate)
        assertEquals("bank", state.accountId)
        assertEquals(listOf("bank", "savings"), state.accounts.map { it.id })
        assertEquals(listOf("rent", "ott"), state.categories.map { it.id })
        assertEquals(RecurringKind.FIXED_EXPENSE, state.kind)
    }

    @Test
    fun savesSubscriptionAndCreatesSchedules() = runTest {
        val vm = viewModel(null)
        subscription(vm)
        vm.onEvent(RecurringEditUiEvent.Save)

        assertTrue(vm.uiState.value.isDone)
        val rule = recurring.rules.value.values.single()
        assertEquals(RecurringKind.SUBSCRIPTION, rule.kind)
        assertEquals(13_900L, rule.amount)
        assertEquals(LocalDate(2026, 12, 31), rule.trialEndDate)
        assertEquals(13, recurring.byRule(rule.id).size)
    }

    @Test
    fun expenseCanBePaidByCardAndIncomeHidesCards() = runTest {
        val vm = viewModel(null)
        assertEquals(listOf("credit", "check"), vm.uiState.value.cards.map { it.id })
        subscription(vm)
        vm.onEvent(RecurringEditUiEvent.CardSelected("credit"))
        assertEquals(null, vm.uiState.value.accountId)
        vm.onEvent(RecurringEditUiEvent.Save)

        assertTrue(vm.uiState.value.isDone)
        val rule = recurring.rules.value.values.single()
        assertEquals(RecurringTarget.Expense(PaymentMethod.CreditCard("credit"), "ott"), rule.target)

        val income = viewModel(null)
        income.onEvent(RecurringEditUiEvent.TypeSelected(RecurringType.INCOME))
        assertTrue(income.uiState.value.cards.isEmpty())
    }

    @Test
    fun checkCardSavesLinkedAccountAndEditRestoresCard() = runTest {
        val vm = viewModel(null)
        subscription(vm)
        vm.onEvent(RecurringEditUiEvent.CardSelected("check"))
        vm.onEvent(RecurringEditUiEvent.Save)
        val rule = recurring.rules.value.values.single()
        assertEquals(RecurringTarget.Expense(PaymentMethod.CheckCard("check", "bank"), "ott"), rule.target)

        val edit = viewModel(rule.id)
        assertEquals("check", edit.uiState.value.cardId)
        assertEquals(null, edit.uiState.value.accountId)
        edit.onEvent(RecurringEditUiEvent.AccountSelected("bank"))
        assertEquals(null, edit.uiState.value.cardId)
    }

    @Test
    fun switchingFromCardExpenseToTransferPicksAnAccount() = runTest {
        val vm = viewModel(null)
        vm.onEvent(RecurringEditUiEvent.CardSelected("credit"))
        vm.onEvent(RecurringEditUiEvent.TypeSelected(RecurringType.TRANSFER))
        assertEquals("bank", vm.uiState.value.accountId)
        assertEquals(null, vm.uiState.value.cardId)
    }

    @Test
    fun missingFieldsAreMarkedWithoutSaving() = runTest {
        val vm = viewModel(null)
        vm.onEvent(RecurringEditUiEvent.TypeSelected(RecurringType.TRANSFER))
        vm.onEvent(RecurringEditUiEvent.Save)
        assertEquals(setOf(RecurringField.AMOUNT, RecurringField.TO_ACCOUNT), vm.uiState.value.missing)
        assertFalse(vm.uiState.value.isDone)
        assertEquals(RecurringKind.TRANSFER, vm.uiState.value.kind)
    }

    @Test
    fun domainErrorsAreShown() = runTest {
        val vm = viewModel(null)
        vm.onEvent(RecurringEditUiEvent.AmountChanged("1000"))
        vm.onEvent(RecurringEditUiEvent.CategorySelected("rent"))
        vm.onEvent(RecurringEditUiEvent.IntervalChanged(""))
        vm.onEvent(RecurringEditUiEvent.Save)
        val errors = vm.uiState.value.errors
        assertTrue(RecurringRuleError.NameBlank in errors)
        assertTrue(errors.any { it is RecurringRuleError.Pattern })
    }

    @Test
    fun variableAmountDisablesAutoConfirm() = runTest {
        val vm = viewModel(null)
        vm.onEvent(RecurringEditUiEvent.AutoConfirmChanged(true))
        assertTrue(vm.uiState.value.autoConfirm)
        vm.onEvent(RecurringEditUiEvent.VariableAmountChanged(true))
        assertFalse(vm.uiState.value.autoConfirm)
        vm.onEvent(RecurringEditUiEvent.AutoConfirmChanged(true))
        assertFalse(vm.uiState.value.autoConfirm)
    }

    @Test
    fun editLoadsRuleShowsSplitNoticeAndChangesStatus() = runTest {
        val create = viewModel(null)
        subscription(create)
        create.onEvent(RecurringEditUiEvent.Save)
        val ruleId = recurring.rules.value.keys.single()

        val vm = viewModel(ruleId)
        val loaded = vm.uiState.value
        assertEquals("영상 구독", loaded.name)
        assertEquals("13900", loaded.amountText)
        assertEquals("ott", loaded.categoryId)
        assertFalse(loaded.willSplit)
        vm.onEvent(RecurringEditUiEvent.FrequencySelected(RecurrenceFrequency.YEARLY))
        assertTrue(vm.uiState.value.willSplit)
        vm.onEvent(RecurringEditUiEvent.FrequencySelected(RecurrenceFrequency.MONTHLY))

        vm.onEvent(RecurringEditUiEvent.Pause)
        assertEquals(RuleStatus.PAUSED, vm.uiState.value.status)
        vm.onEvent(RecurringEditUiEvent.End)
        assertTrue(vm.uiState.value.confirmEnd)
        vm.onEvent(RecurringEditUiEvent.EndConfirmed)
        assertEquals(RuleStatus.ENDED, vm.uiState.value.status)
        assertTrue(vm.uiState.value.isReadOnly)
        vm.onEvent(RecurringEditUiEvent.NameChanged("바뀜"))
        assertEquals("영상 구독", vm.uiState.value.name)
    }

    @Test
    fun listViewModelGroupsRulesWithSubscriptionTotals() = runTest {
        val create = viewModel(null)
        subscription(create)
        create.onEvent(RecurringEditUiEvent.Save)

        val vm = RecurringViewModel(
            ObserveRecurringOverviewUseCase(recurring, clock, tz),
            ConfirmScheduledUseCase(recurring, FakeTransactionRepository(), accounts, categories, runner, ids, clock),
            SkipScheduledUseCase(recurring, runner, clock),
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        val overview = vm.uiState.value.overview!!
        assertEquals(listOf(RecurringKind.SUBSCRIPTION), overview.groups.map { it.kind })
        val item = overview.groups.single().items.single()
        assertEquals(LocalDate(2026, 12, 20), item.next?.date)
        assertEquals(12 * 13_900L, overview.subscriptionAnnual)
        assertEquals(13_900L, overview.subscriptionMonthly)
        assertIs<RecurringTarget.Expense>(item.rule.target)
    }
}
