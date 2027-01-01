package io.github.chsssssss.moneybook.feature.recurring.presentation

import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveCategoryUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrencePatternError
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringTarget
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RuleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.CatchUpSchedulesUseCase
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
import io.github.chsssssss.moneybook.feature.recurring.presentation.edit.RecurringStep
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
import kotlinx.coroutines.flow.first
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
    private val transactions = FakeTransactionRepository()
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
        observeReferenceData = ObserveLedgerReferenceDataUseCase(accounts, categories, transactions, cards),
        saveRule = SaveRecurringRuleUseCase(recurring, accounts, categories, runner, ids, clock, tz, cards),
        setRuleStatus = SetRuleStatusUseCase(recurring, runner, ids, clock, tz),
        getToday = GetTodayUseCase(clock, tz),
        saveCategory = SaveCategoryUseCase(categories, ids, clock, runner),
        catchUpSchedules = CatchUpSchedulesUseCase(recurring, transactions, accounts, categories, runner, ids, clock, tz, cards),
    )

    private fun RecurringEditViewModel.send(vararg events: RecurringEditUiEvent) = events.forEach(::onEvent)

    private fun RecurringEditViewModel.next() = onEvent(RecurringEditUiEvent.StepConfirmed)

    /** 구독 지출을 결제수단 단계까지 적는다. */
    private fun subscription(vm: RecurringEditViewModel) {
        vm.send(
            RecurringEditUiEvent.Digits("13900"),
            RecurringEditUiEvent.TypeConfirmed(RecurringType.EXPENSE),
            RecurringEditUiEvent.KindSelected(RecurringKind.SUBSCRIPTION),
            RecurringEditUiEvent.NameChanged("영상 구독"),
            RecurringEditUiEvent.CategorySelected("ott"),
            RecurringEditUiEvent.TrialEndDateSelected(LocalDate(2026, 12, 31)),
        )
        vm.next()
        vm.onEvent(RecurringEditUiEvent.StartDateSelected(LocalDate(2026, 12, 20)))
        vm.next()
        assertEquals(RecurringStep.PAYMENT, vm.uiState.value.step)
    }

    @Test
    fun newRuleDefaultsToTodayAndFirstActiveAccountAndHidesInactive() = runTest {
        val state = viewModel(null).uiState.value
        assertEquals(LocalDate(2026, 12, 17), state.startDate)
        assertEquals("bank", state.accountId)
        assertEquals(listOf("bank", "savings"), state.accounts.map { it.id })
        assertEquals(listOf("rent", "ott"), state.categories.map { it.id })
        assertEquals(RecurringKind.FIXED_EXPENSE, state.kind)
        assertEquals(RecurringStep.AMOUNT, state.step)
        assertEquals(null, state.endDate)
        assertFalse(state.hasUnsavedChanges)
    }

    @Test
    fun savesSubscriptionAndCreatesSchedules() = runTest {
        val vm = viewModel(null)
        subscription(vm)
        vm.next()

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
        vm.next()

        assertTrue(vm.uiState.value.isDone)
        val rule = recurring.rules.value.values.single()
        assertEquals(RecurringTarget.Expense(PaymentMethod.CreditCard("credit"), "ott"), rule.target)

        val income = viewModel(null)
        income.send(RecurringEditUiEvent.Digits("1"), RecurringEditUiEvent.TypeConfirmed(RecurringType.INCOME))
        assertTrue(income.uiState.value.cards.isEmpty())
    }

    @Test
    fun checkCardSavesLinkedAccountAndEditRestoresCard() = runTest {
        val vm = viewModel(null)
        subscription(vm)
        vm.onEvent(RecurringEditUiEvent.CardSelected("check"))
        vm.next()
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
        subscription(vm)
        vm.send(
            RecurringEditUiEvent.CardSelected("credit"),
            RecurringEditUiEvent.StepOpened(RecurringStep.AMOUNT),
            RecurringEditUiEvent.TypeConfirmed(RecurringType.TRANSFER),
        )
        val state = vm.uiState.value
        assertEquals("bank", state.accountId)
        assertEquals(null, state.cardId)
        assertEquals(RecurringKind.TRANSFER, state.kind)
        assertEquals("영상 구독", state.name)
    }

    @Test
    fun amountIsRequiredBeforeChoosingType() = runTest {
        val vm = viewModel(null)
        vm.onEvent(RecurringEditUiEvent.TypeConfirmed(RecurringType.INCOME))
        assertEquals(setOf(RecurringField.AMOUNT), vm.uiState.value.missing)
        assertEquals(RecurringStep.AMOUNT, vm.uiState.value.step)
        assertEquals(RecurringType.EXPENSE, vm.uiState.value.type)
    }

    @Test
    fun detailStepNeedsNameAndCategoryBeforeMovingOn() = runTest {
        val vm = viewModel(null)
        vm.send(RecurringEditUiEvent.Digits("1000"), RecurringEditUiEvent.TypeConfirmed(RecurringType.EXPENSE))
        vm.next()
        val state = vm.uiState.value
        assertEquals(RecurringStep.DETAIL, state.step)
        assertEquals(setOf(RecurringField.CATEGORY), state.missing)
        assertEquals(listOf<RecurringRuleError>(RecurringRuleError.NameBlank), state.errors)
        assertTrue(recurring.rules.value.isEmpty())
    }

    @Test
    fun transferNeedsTwoDifferentAccountsAndSavesFromScheduleStep() = runTest {
        val vm = viewModel(null)
        vm.send(
            RecurringEditUiEvent.Digits("300000"),
            RecurringEditUiEvent.TypeConfirmed(RecurringType.TRANSFER),
            RecurringEditUiEvent.NameChanged("적금"),
        )
        vm.next()
        assertEquals(setOf(RecurringField.TO_ACCOUNT), vm.uiState.value.missing)
        vm.onEvent(RecurringEditUiEvent.ToAccountSelected("bank"))
        vm.next()
        assertEquals(
            listOf<RecurringRuleError>(RecurringRuleError.Target(TransactionValidationError.SameTransferAccounts)),
            vm.uiState.value.errors,
        )
        vm.onEvent(RecurringEditUiEvent.ToAccountSelected("savings"))
        vm.next()
        assertTrue(vm.uiState.value.isLastStep)
        vm.next()

        assertTrue(vm.uiState.value.isDone)
        assertEquals(RecurringTarget.Transfer("bank", "savings"), recurring.rules.value.values.single().target)
    }

    @Test
    fun incomeSavesFromScheduleStepAndRepeatsForeverByDefault() = runTest {
        val vm = viewModel(null)
        vm.send(
            RecurringEditUiEvent.QuickAdd(1_000_000),
            RecurringEditUiEvent.TypeConfirmed(RecurringType.INCOME),
            RecurringEditUiEvent.NameChanged("급여"),
            RecurringEditUiEvent.CategorySelected("salary"),
        )
        vm.next()
        vm.next()
        val rule = recurring.rules.value.values.single()
        assertEquals(RecurringTarget.Income("bank", "salary"), rule.target)
        assertEquals(null, rule.pattern.endDate)
        assertEquals(1, rule.pattern.interval)
        assertTrue(rule.autoConfirm)
    }

    @Test
    fun customIntervalStartsAtTwoAndFrequencyChipResetsIt() = runTest {
        val vm = viewModel(null)
        vm.onEvent(RecurringEditUiEvent.CustomIntervalSelected)
        assertEquals("2", vm.uiState.value.intervalText)
        vm.onEvent(RecurringEditUiEvent.IntervalStepped(1))
        assertEquals(
            listOf(LocalDate(2026, 12, 17), LocalDate(2027, 3, 17), LocalDate(2027, 6, 17)),
            vm.uiState.value.nextDates,
        )
        vm.send(RecurringEditUiEvent.UnitSelected(RecurrenceFrequency.WEEKLY), RecurringEditUiEvent.IntervalChanged("99"))
        vm.onEvent(RecurringEditUiEvent.IntervalStepped(1))
        assertEquals("99", vm.uiState.value.intervalText)
        assertTrue(vm.uiState.value.isCustomInterval)

        vm.onEvent(RecurringEditUiEvent.FrequencySelected(RecurrenceFrequency.MONTHLY))
        assertEquals("1", vm.uiState.value.intervalText)
        assertFalse(vm.uiState.value.isCustomInterval)
    }

    @Test
    fun scheduleStepStopsOnBadIntervalOrEndDate() = runTest {
        val vm = viewModel(null)
        subscription(vm)
        vm.send(RecurringEditUiEvent.StepBack, RecurringEditUiEvent.CustomIntervalSelected, RecurringEditUiEvent.IntervalChanged(""))
        vm.next()
        assertEquals(listOf<RecurringRuleError>(RecurringRuleError.Pattern(RecurrencePatternError.IntervalOutOfRange)), vm.uiState.value.errors)
        assertTrue(vm.uiState.value.nextDates.isEmpty())
        vm.send(RecurringEditUiEvent.IntervalChanged("3"), RecurringEditUiEvent.EndDateSelected(LocalDate(2026, 12, 19)))
        vm.next()
        assertEquals(listOf<RecurringRuleError>(RecurringRuleError.Pattern(RecurrencePatternError.EndBeforeStart)), vm.uiState.value.errors)
        assertEquals(RecurringStep.SCHEDULE, vm.uiState.value.step)
        vm.onEvent(RecurringEditUiEvent.EndDateSelected(null))
        vm.next()
        assertEquals(RecurringStep.PAYMENT, vm.uiState.value.step)
    }

    @Test
    fun backGoesThroughStepsAndKeepsInput() = runTest {
        val vm = viewModel(null)
        subscription(vm)
        val visited = mutableListOf<RecurringStep>()
        while (vm.uiState.value.canStepBack) {
            vm.onEvent(RecurringEditUiEvent.StepBack)
            visited += vm.uiState.value.step
        }
        assertEquals(listOf(RecurringStep.SCHEDULE, RecurringStep.DETAIL, RecurringStep.AMOUNT), visited)
        assertEquals("영상 구독", vm.uiState.value.name)
        assertTrue(vm.uiState.value.hasUnsavedChanges)
    }

    @Test
    fun newCategoryIsCreatedAndSelected() = runTest {
        val vm = viewModel(null)
        vm.send(
            RecurringEditUiEvent.Digits("1000"),
            RecurringEditUiEvent.TypeConfirmed(RecurringType.EXPENSE),
            RecurringEditUiEvent.AddCategoryClicked,
            RecurringEditUiEvent.NewCategoryNameChanged("렌탈"),
            RecurringEditUiEvent.NewCategorySave,
        )
        val state = vm.uiState.value
        assertEquals(null, state.newCategory)
        assertEquals("렌탈", state.categories.single { it.id == state.categoryId }.name)
    }

    @Test
    fun autoConfirmIsOnForNewRulesExceptVariableAmounts() = runTest {
        val vm = viewModel(null)
        assertTrue(vm.uiState.value.confirmsAutomatically)
        vm.onEvent(RecurringEditUiEvent.VariableAmountChanged(true))
        assertFalse(vm.uiState.value.confirmsAutomatically)
        subscription(vm)
        vm.next()
        assertFalse(recurring.rules.value.values.single().autoConfirm)

        val fixed = viewModel(null)
        fixed.send(RecurringEditUiEvent.VariableAmountChanged(true), RecurringEditUiEvent.VariableAmountChanged(false))
        assertTrue(fixed.uiState.value.confirmsAutomatically)
    }

    @Test
    fun turnedOffAutoConfirmStaysOffWhenEditing() = runTest {
        val create = viewModel(null)
        subscription(create)
        create.onEvent(RecurringEditUiEvent.AutoConfirmChanged(false))
        create.next()
        val edit = viewModel(recurring.rules.value.keys.single())
        assertFalse(edit.uiState.value.confirmsAutomatically)
        edit.next()
        assertFalse(recurring.rules.value.values.single().autoConfirm)
    }

    @Test
    fun editLoadsRuleShowsSplitNoticeAndChangesStatus() = runTest {
        val create = viewModel(null)
        subscription(create)
        create.next()
        val ruleId = recurring.rules.value.keys.single()

        val vm = viewModel(ruleId)
        val loaded = vm.uiState.value
        assertEquals("영상 구독", loaded.name)
        assertEquals("13900", loaded.amountText)
        assertEquals(RecurringStep.SUMMARY, loaded.step)
        assertEquals("ott", loaded.categoryId)
        assertFalse(loaded.willSplit)
        vm.onEvent(RecurringEditUiEvent.StepOpened(RecurringStep.SCHEDULE))
        vm.onEvent(RecurringEditUiEvent.FrequencySelected(RecurrenceFrequency.YEARLY))
        vm.next()
        assertEquals(RecurringStep.SUMMARY, vm.uiState.value.step)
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

    /** 오늘(12-17) 또는 지난 날짜로 등록한 일정의 기록된 날짜들. */
    private suspend fun recordedAfterSaving(startDate: LocalDate, autoConfirm: Boolean = true): List<LocalDate> {
        val vm = viewModel(null)
        vm.send(
            RecurringEditUiEvent.Digits("650000"),
            RecurringEditUiEvent.TypeConfirmed(RecurringType.EXPENSE),
            RecurringEditUiEvent.NameChanged("월세"),
            RecurringEditUiEvent.CategorySelected("rent"),
        )
        vm.next()
        vm.send(RecurringEditUiEvent.StartDateSelected(startDate), RecurringEditUiEvent.AutoConfirmChanged(autoConfirm))
        vm.next()
        vm.next()
        assertTrue(vm.uiState.value.isDone)
        return transactions.observeAll().first().map { it.date }
    }

    @Test
    fun pastStartDateIsRecordedRightAfterSaving() = runTest {
        assertEquals(listOf(LocalDate(2026, 12, 5)), recordedAfterSaving(LocalDate(2026, 12, 5)))
        val schedules = recurring.schedules.value.values.sortedBy { it.date }
        assertEquals(ScheduleStatus.CONFIRMED, schedules.first().status)
        assertTrue(schedules.drop(1).all { it.status == ScheduleStatus.PENDING })
    }

    @Test
    fun todayStartDateIsRecordedRightAfterSaving() = runTest {
        assertEquals(listOf(LocalDate(2026, 12, 17)), recordedAfterSaving(LocalDate(2026, 12, 17)))
    }

    @Test
    fun futureStartDateIsNotRecordedYet() = runTest {
        assertEquals(emptyList(), recordedAfterSaving(LocalDate(2026, 12, 18)))
    }

    @Test
    fun pastStartDateWaitsForConfirmationWhenAutoRecordIsOff() = runTest {
        assertEquals(emptyList(), recordedAfterSaving(LocalDate(2026, 12, 5), autoConfirm = false))
    }

    @Test
    fun listViewModelGroupsRulesWithSubscriptionTotals() = runTest {
        val create = viewModel(null)
        subscription(create)
        create.next()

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

    @Test
    fun reopenedAmountIsReplacedByFirstDigit() = runTest {
        val vm = viewModel(null)
        vm.send(RecurringEditUiEvent.Digits("13900"), RecurringEditUiEvent.TypeConfirmed(RecurringType.EXPENSE))
        vm.onEvent(RecurringEditUiEvent.StepBack)
        assertTrue(vm.uiState.value.replacesAmount)
        vm.send(RecurringEditUiEvent.Digits("9"), RecurringEditUiEvent.Digits("900"))
        assertEquals("9900", vm.uiState.value.amountText)
        assertFalse(vm.uiState.value.replacesAmount)
    }
}
