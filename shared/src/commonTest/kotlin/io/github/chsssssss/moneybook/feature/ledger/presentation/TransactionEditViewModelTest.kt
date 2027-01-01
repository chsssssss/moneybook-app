package io.github.chsssssss.moneybook.feature.ledger.presentation

import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.ExclusionType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.PerformanceOverride
import io.github.chsssssss.moneybook.core.model.PerformanceTag
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionFormField
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CardPaymentSuggestion
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.DeleteTransactionUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetPerformanceTagUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetRefundableAmountUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTransactionUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveCategoryUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveTransactionUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SubmitTransactionUseCase
import io.github.chsssssss.moneybook.feature.ledger.presentation.edit.EntryStep
import io.github.chsssssss.moneybook.feature.ledger.presentation.edit.EntryType
import io.github.chsssssss.moneybook.feature.ledger.presentation.edit.TransactionEditArgs
import io.github.chsssssss.moneybook.feature.ledger.presentation.edit.TransactionEditUiEvent
import io.github.chsssssss.moneybook.feature.ledger.presentation.edit.TransactionEditViewModel
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.ObserveTaxPurposeReaderUseCase
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakePaymentCardSource
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FakeYearEndTaxRepository
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.adjustment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.cardPayment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionEditViewModelTest {
    private val clock = FixedClock(T0)
    private val today = clock.todayIn(TimeZone.UTC)
    private val transactions = FakeTransactionRepository()
    private val accounts = FakeAccountRepository(
        listOf(account("bank").copy(sortOrder = 0), account("cash").copy(sortOrder = 1), account("old", isActive = false)),
    )
    private val categories = FakeCategoryRepository(
        listOf(
            category("food", CategoryType.EXPENSE),
            category("cafe", CategoryType.EXPENSE),
            category("gone", CategoryType.EXPENSE, isActive = false),
            category("salary", CategoryType.INCOME),
        ),
    )
    private val cards = FakePaymentCardSource(
        listOf(
            FakePaymentCardSource.credit("visa"),
            FakePaymentCardSource.check("debit", linkedAccountId = "bank"),
            FakePaymentCardSource.credit("closed", isActive = false),
        ),
    )
    private val yearEndTax = FakeYearEndTaxRepository(rules = mapOf("cafe" to TaxTreatment.CULTURE))
    private var seq = 0
    private var suggestion: CardPaymentSuggestion? = null

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(args: TransactionEditArgs = TransactionEditArgs()) = TransactionEditViewModel(
        args = args,
        getToday = GetTodayUseCase(clock, TimeZone.UTC),
        getTransaction = GetTransactionUseCase(transactions),
        getRefundableAmount = GetRefundableAmountUseCase(transactions),
        getPerformanceTag = GetPerformanceTagUseCase(transactions),
        observeReferenceData = ObserveLedgerReferenceDataUseCase(accounts, categories, transactions, cards),
        submitTransaction = SubmitTransactionUseCase(
            transactions,
            SaveTransactionUseCase(transactions, accounts, categories, FakeTransactionRunner()) { cards.refs() },
            { "tx-${++seq}" },
            clock,
            cards,
        ),
        deleteTransaction = DeleteTransactionUseCase(transactions, FakeTransactionRunner()),
        saveCategory = SaveCategoryUseCase(categories, { "cat-${++seq}" }, clock, FakeTransactionRunner()),
        taxPurposes = ObserveTaxPurposeReaderUseCase(transactions, yearEndTax),
        cardPaymentSuggestions = { suggestion },
    )

    @Test
    fun expenseInThreeStepsAmountCategorySave() = runTest {
        val vm = viewModel()
        val initial = vm.uiState.value
        assertEquals(EntryType.EXPENSE, initial.type)
        assertTrue(initial.keypadVisible)
        assertEquals(today, initial.date)
        assertEquals("bank", initial.accountId) // 최근 사용 계좌가 없으면 첫 활성 계좌
        assertEquals(listOf("food", "cafe"), initial.categories.map { it.id }) // 비활성 제외

        vm.onEvent(TransactionEditUiEvent.Digits("12"))
        vm.onEvent(TransactionEditUiEvent.Digits("00"))
        vm.onEvent(TransactionEditUiEvent.CategorySelected("food"))
        assertFalse(vm.uiState.value.keypadVisible)
        vm.onEvent(TransactionEditUiEvent.Save)

        assertTrue(vm.uiState.value.isDone)
        val saved = transactions.findById("tx-1") as Transaction.Expense
        assertEquals(1_200L, saved.amount)
        assertEquals(PaymentMethod.Account("bank"), saved.payment)
    }

    @Test
    fun expenseMovesFromAmountToDetailToPaymentThenSaves() = runTest {
        val vm = viewModel()
        assertEquals(EntryStep.AMOUNT, vm.uiState.value.step)
        assertFalse(vm.uiState.value.canStepBack)

        vm.onEvent(TransactionEditUiEvent.Digits("1200"))
        vm.onEvent(TransactionEditUiEvent.TypeConfirmed(EntryType.EXPENSE))
        assertEquals(EntryStep.DETAIL, vm.uiState.value.step)
        assertFalse(vm.uiState.value.isLastStep)

        vm.onEvent(TransactionEditUiEvent.CategorySelected("food"))
        vm.onEvent(TransactionEditUiEvent.StepConfirmed)
        assertEquals(EntryStep.PAYMENT, vm.uiState.value.step)
        assertTrue(vm.uiState.value.isLastStep)
        assertTrue(transactions.state.value.isEmpty())

        vm.onEvent(TransactionEditUiEvent.CardSelected("visa"))
        vm.onEvent(TransactionEditUiEvent.StepConfirmed)
        assertTrue(vm.uiState.value.isDone)
        val saved = transactions.findById("tx-1") as Transaction.Expense
        assertEquals(PaymentMethod.CreditCard("visa"), saved.payment)
        assertEquals(TaxTreatment.AUTO, saved.taxTreatment)
        assertFalse(saved.excludedFromStats)
        assertEquals(PerformanceTag.None, transactions.findPerformanceTag("tx-1"))
    }

    @Test
    fun incomeSavesFromDetailStep() = runTest {
        val vm = viewModel()
        vm.onEvent(TransactionEditUiEvent.Digits("5000"))
        vm.onEvent(TransactionEditUiEvent.TypeConfirmed(EntryType.INCOME))
        assertEquals(EntryStep.DETAIL, vm.uiState.value.step)
        assertTrue(vm.uiState.value.isLastStep)

        vm.onEvent(TransactionEditUiEvent.CategorySelected("salary"))
        vm.onEvent(TransactionEditUiEvent.StepConfirmed)
        assertEquals("bank", (transactions.findById("tx-1") as Transaction.Income).accountId)
    }

    @Test
    fun stepsNeedAmountThenCategory() = runTest {
        val vm = viewModel()
        vm.onEvent(TransactionEditUiEvent.TypeConfirmed(EntryType.EXPENSE))
        assertEquals(EntryStep.AMOUNT, vm.uiState.value.step)
        assertEquals(setOf(TransactionFormField.AMOUNT), vm.uiState.value.missing)
        assertFalse(vm.uiState.value.hasUnsavedChanges)

        vm.onEvent(TransactionEditUiEvent.Digits("1"))
        vm.onEvent(TransactionEditUiEvent.TypeConfirmed(EntryType.EXPENSE))
        vm.onEvent(TransactionEditUiEvent.StepConfirmed)
        assertEquals(EntryStep.DETAIL, vm.uiState.value.step)
        assertEquals(setOf(TransactionFormField.CATEGORY), vm.uiState.value.missing)
    }

    @Test
    fun stepBackKeepsInputAndOtherTypeClearsCategory() = runTest {
        val vm = viewModel()
        vm.onEvent(TransactionEditUiEvent.Digits("700"))
        vm.onEvent(TransactionEditUiEvent.TypeConfirmed(EntryType.EXPENSE))
        vm.onEvent(TransactionEditUiEvent.CategorySelected("food"))
        vm.onEvent(TransactionEditUiEvent.StepConfirmed)
        vm.onEvent(TransactionEditUiEvent.StepBack)
        assertEquals(EntryStep.DETAIL, vm.uiState.value.step)
        vm.onEvent(TransactionEditUiEvent.StepBack)
        assertEquals(EntryStep.AMOUNT, vm.uiState.value.step)
        assertEquals(700L, vm.uiState.value.amount)

        vm.onEvent(TransactionEditUiEvent.TypeConfirmed(EntryType.EXPENSE))
        assertEquals("food", vm.uiState.value.categoryId)
        vm.onEvent(TransactionEditUiEvent.StepBack)
        vm.onEvent(TransactionEditUiEvent.TypeConfirmed(EntryType.INCOME))
        assertNull(vm.uiState.value.categoryId)
        assertEquals(listOf("salary"), vm.uiState.value.categories.map { it.id })
    }

    @Test
    fun editAndCopyStartFromSummaryAndReturnToIt() = runTest {
        transactions.insert(expense(PaymentMethod.Account("bank"), 4_500, id = "ex-1", categoryId = "food"))
        assertEquals(EntryStep.SUMMARY, viewModel(TransactionEditArgs(copyFromId = "ex-1")).uiState.value.step)

        val vm = viewModel(TransactionEditArgs(transactionId = "ex-1"))
        assertEquals(EntryStep.SUMMARY, vm.uiState.value.step)
        assertFalse(vm.uiState.value.canStepBack)
        vm.onEvent(TransactionEditUiEvent.StepOpened(EntryStep.DETAIL))
        vm.onEvent(TransactionEditUiEvent.CategorySelected("cafe"))
        vm.onEvent(TransactionEditUiEvent.StepConfirmed)
        assertEquals(EntryStep.SUMMARY, vm.uiState.value.step)
        assertEquals("food", (transactions.findById("ex-1") as Transaction.Expense).categoryId) // 저장 전

        vm.onEvent(TransactionEditUiEvent.StepOpened(EntryStep.AMOUNT))
        repeat(4) { vm.onEvent(TransactionEditUiEvent.Backspace) }
        vm.onEvent(TransactionEditUiEvent.StepBack)
        vm.onEvent(TransactionEditUiEvent.StepConfirmed)
        assertEquals(EntryStep.AMOUNT, vm.uiState.value.step) // 빠진 값이 있는 단계를 연다
        vm.onEvent(TransactionEditUiEvent.Digits("9000"))
        vm.onEvent(TransactionEditUiEvent.StepConfirmed)
        vm.onEvent(TransactionEditUiEvent.StepConfirmed)

        val saved = transactions.findById("ex-1") as Transaction.Expense
        assertEquals(9_000L, saved.amount)
        assertEquals("cafe", saved.categoryId)
    }

    @Test
    fun otherTypesStayOnSingleForm() = runTest {
        assertEquals(EntryStep.FORM, viewModel(TransactionEditArgs(presetType = EntryType.TRANSFER)).uiState.value.step)
        val original = expense(PaymentMethod.Account("bank"), 10_000, id = "ex-1", categoryId = "food")
        transactions.insert(original)
        assertEquals(EntryStep.FORM, viewModel(TransactionEditArgs(refundOfId = "ex-1")).uiState.value.step)
    }

    @Test
    fun lastPaymentIsSuggestedUntilUserPicks() = runTest {
        transactions.insert(expense(PaymentMethod.CreditCard("visa"), 100, id = "ex-1").copy(createdAt = T0 + 1.minutes))
        val vm = viewModel()
        assertEquals("visa", vm.uiState.value.cardId)
        assertTrue(vm.uiState.value.isPaymentSuggested)
        assertFalse(vm.uiState.value.hasUnsavedChanges)

        vm.onEvent(TransactionEditUiEvent.AccountSelected("cash"))
        transactions.insert(expense(PaymentMethod.CreditCard("visa"), 100, id = "ex-2").copy(createdAt = T0 + 2.minutes))
        assertNull(vm.uiState.value.cardId)
        assertEquals("cash", vm.uiState.value.accountId)
        assertFalse(vm.uiState.value.isPaymentSuggested)
    }

    @Test
    fun inactiveLastCardFallsBackToAccount() = runTest {
        transactions.insert(expense(PaymentMethod.CreditCard("closed"), 100, id = "ex-1"))
        val state = viewModel().uiState.value
        assertNull(state.cardId)
        assertEquals("bank", state.accountId)
        assertFalse(state.isPaymentSuggested)
    }

    @Test
    fun extrasResetRestoresDefaults() = runTest {
        val vm = viewModel()
        vm.onEvent(TransactionEditUiEvent.TaxTreatmentSelected(TaxTreatment.EXCLUDE))
        vm.onEvent(TransactionEditUiEvent.OverrideSelected(PerformanceOverride.EXCLUDE))
        vm.onEvent(TransactionEditUiEvent.ExclusionToggled(ExclusionType.TAX))
        vm.onEvent(TransactionEditUiEvent.ExcludedFromStatsChanged(true))
        vm.onEvent(TransactionEditUiEvent.MemoChanged("메모"))
        vm.onEvent(TransactionEditUiEvent.ExtrasReset)
        val state = vm.uiState.value
        assertEquals(TaxTreatment.EXCLUDE, state.taxPurpose) // 연말정산은 기타 설정이 아니다
        assertEquals(PerformanceTag.None, state.performanceTag)
        assertFalse(state.excludedFromStats)
        assertEquals("", state.memo)
    }

    @Test
    fun newFormHasNoUnsavedChangesUntilUserEdits() = runTest {
        val vm = viewModel()
        assertFalse(vm.uiState.value.hasUnsavedChanges) // 기본 계좌·날짜 자동 선택은 입력이 아니다

        vm.onEvent(TransactionEditUiEvent.KeypadDone)
        vm.onEvent(TransactionEditUiEvent.AmountClicked)
        assertFalse(vm.uiState.value.hasUnsavedChanges)

        vm.onEvent(TransactionEditUiEvent.Digits("5"))
        assertTrue(vm.uiState.value.hasUnsavedChanges)
    }

    @Test
    fun editFormBecomesDirtyOnChangeAndCleanAfterSave() = runTest {
        transactions.insert(expense(PaymentMethod.Account("bank"), 5_000, id = "ex-7"))
        val vm = viewModel(TransactionEditArgs(transactionId = "ex-7"))
        assertFalse(vm.uiState.value.hasUnsavedChanges)

        vm.onEvent(TransactionEditUiEvent.MemoChanged("점심"))
        assertTrue(vm.uiState.value.hasUnsavedChanges)

        vm.onEvent(TransactionEditUiEvent.Save)
        assertTrue(vm.uiState.value.isDone)
        assertFalse(vm.uiState.value.hasUnsavedChanges)
    }

    @Test
    fun excludeFromStatsLoadsTogglesAndSaves() = runTest {
        transactions.insert(expense(PaymentMethod.Account("bank"), 5_000, id = "ex-9").copy(excludedFromStats = true))
        val vm = viewModel(TransactionEditArgs(transactionId = "ex-9"))
        assertTrue(vm.uiState.value.excludedFromStats)
        assertTrue(vm.uiState.value.canExcludeFromStats)

        vm.onEvent(TransactionEditUiEvent.ExcludedFromStatsChanged(false))
        vm.onEvent(TransactionEditUiEvent.Save)

        assertTrue(vm.uiState.value.isDone)
        assertFalse((transactions.findById("ex-9") as Transaction.Expense).excludedFromStats)
    }

    @Test
    fun quickAddButtonsAddToTypedAmount() = runTest {
        val vm = viewModel()
        vm.onEvent(TransactionEditUiEvent.Digits("2000"))
        vm.onEvent(TransactionEditUiEvent.QuickAdd(10_000))
        vm.onEvent(TransactionEditUiEvent.QuickAdd(50_000))
        assertEquals(62_000L, vm.uiState.value.amount)
    }

    @Test
    fun recentAccountComesFirst() = runTest {
        transactions.insert(expense(PaymentMethod.Account("cash"), 100, categoryId = "cafe").copy(createdAt = T0 + 1.minutes))
        val state = viewModel().uiState.value
        assertEquals("cash", state.accountId)
        assertEquals(listOf("cash", "bank"), state.accounts.map { it.id })
    }

    @Test
    fun saveWithoutAmountOrCategoryShowsMissing() = runTest {
        val vm = viewModel()
        vm.onEvent(TransactionEditUiEvent.KeypadDone)
        vm.onEvent(TransactionEditUiEvent.Save)
        assertEquals(setOf(TransactionFormField.AMOUNT, TransactionFormField.CATEGORY), vm.uiState.value.missing)
        assertTrue(vm.uiState.value.keypadVisible)
        assertFalse(vm.uiState.value.isDone)
    }

    @Test
    fun switchingTypeClearsCategoryAndShowsThatTypesCategories() = runTest {
        val vm = viewModel()
        vm.onEvent(TransactionEditUiEvent.CategorySelected("food"))
        vm.onEvent(TransactionEditUiEvent.TypeSelected(EntryType.INCOME))
        assertNull(vm.uiState.value.categoryId)
        assertEquals(listOf("salary"), vm.uiState.value.categories.map { it.id })

        vm.onEvent(TransactionEditUiEvent.TypeSelected(EntryType.TRANSFER))
        vm.onEvent(TransactionEditUiEvent.Digits("5000"))
        vm.onEvent(TransactionEditUiEvent.ToAccountSelected("cash"))
        vm.onEvent(TransactionEditUiEvent.Save)
        val saved = transactions.findById("tx-1") as Transaction.Transfer
        assertEquals("bank", saved.fromAccountId)
        assertEquals("cash", saved.toAccountId)
    }

    @Test
    fun editLoadsTransactionKeepsInactiveLinkedItemsAndLocksType() = runTest {
        transactions.insert(expense(PaymentMethod.Account("old"), 3_000, id = "ex-1", categoryId = "gone"))
        val vm = viewModel(TransactionEditArgs(transactionId = "ex-1"))
        val state = vm.uiState.value

        assertTrue(state.isEdit)
        assertFalse(state.keypadVisible)
        assertFalse(state.canChangeType)
        assertEquals("3000", state.amountText)
        assertEquals("old", state.accountId)
        assertTrue(state.accounts.any { it.id == "old" })
        assertTrue(state.categories.any { it.id == "gone" })

        vm.onEvent(TransactionEditUiEvent.TypeSelected(EntryType.INCOME))
        assertEquals(EntryType.EXPENSE, vm.uiState.value.type)
    }

    @Test
    fun copyCreatesNewTransactionDatedToday() = runTest {
        transactions.insert(expense(PaymentMethod.Account("bank"), 4_500, date = LocalDate(2026, 11, 1), id = "ex-1", categoryId = "cafe"))
        val vm = viewModel(TransactionEditArgs(copyFromId = "ex-1"))
        assertFalse(vm.uiState.value.isEdit)
        assertEquals(today, vm.uiState.value.date)

        vm.onEvent(TransactionEditUiEvent.Save)
        val copy = transactions.findById("tx-1") as Transaction.Expense
        assertEquals(4_500L, copy.amount)
        assertEquals("cafe", copy.categoryId)
        assertEquals(today, copy.date)
        assertEquals(2, transactions.state.value.size)
    }

    @Test
    fun refundStartsWithRemainingRefundableAmount() = runTest {
        val original = expense(PaymentMethod.Account("bank"), 10_000, id = "ex-1", categoryId = "food")
        transactions.insert(original)
        transactions.insert(refund(original, 3_000, id = "rf-1"))

        val vm = viewModel(TransactionEditArgs(refundOfId = "ex-1"))
        val state = vm.uiState.value
        assertEquals(EntryType.REFUND, state.type)
        assertEquals(7_000L, state.refundableAmount)
        assertEquals(7_000L, state.amount)

        vm.onEvent(TransactionEditUiEvent.Save)
        assertEquals(7_000L, (transactions.findById("tx-1") as Transaction.Refund).amount)
    }

    @Test
    fun deleteIsBlockedWhileRefundsExist() = runTest {
        val original = expense(PaymentMethod.Account("bank"), 10_000, id = "ex-1", categoryId = "food")
        transactions.insert(original)
        transactions.insert(refund(original, 3_000, id = "rf-1"))

        val vm = viewModel(TransactionEditArgs(transactionId = "ex-1"))
        vm.onEvent(TransactionEditUiEvent.Delete)
        assertEquals(3_000L, vm.uiState.value.deleteBlockedByRefunds)
        assertTrue(transactions.findById("ex-1") != null)

        val refundVm = viewModel(TransactionEditArgs(transactionId = "rf-1"))
        refundVm.onEvent(TransactionEditUiEvent.Delete)
        assertTrue(refundVm.uiState.value.isDone)
        assertNull(transactions.findById("rf-1"))
    }

    @Test
    fun missingTransactionShowsNotFound() = runTest {
        assertTrue(viewModel(TransactionEditArgs(transactionId = "nope")).uiState.value.notFound)
    }

    @Test
    fun presetTransferFromAccount() = runTest {
        val vm = viewModel(TransactionEditArgs(presetType = EntryType.TRANSFER, presetAccountId = "cash"))
        assertEquals(EntryType.TRANSFER, vm.uiState.value.type)
        assertEquals("cash", vm.uiState.value.accountId)
    }

    @Test
    fun balanceAdjustmentIsReadOnlyButDeletable() = runTest {
        transactions.insert(
            adjustment("bank", AdjustmentDirection.DECREASE, 700, id = "adj"),
        )
        val vm = viewModel(TransactionEditArgs(transactionId = "adj"))
        val state = vm.uiState.value
        assertEquals(EntryType.ADJUSTMENT, state.type)
        assertTrue(state.isReadOnly)
        assertFalse(state.canChangeType)

        vm.onEvent(TransactionEditUiEvent.Digits("9"))
        vm.onEvent(TransactionEditUiEvent.Save)
        assertEquals(700L, transactions.findById("adj")!!.amount)
        assertFalse(vm.uiState.value.isDone)

        vm.onEvent(TransactionEditUiEvent.Delete)
        assertTrue(vm.uiState.value.isDone)
        assertNull(transactions.findById("adj"))
    }

    @Test
    fun cardExpenseSavesCardAndPerformanceTag() = runTest {
        val vm = viewModel()
        assertEquals(listOf("visa", "debit"), vm.uiState.value.cards.map { it.id }) // 비활성 카드 제외

        vm.onEvent(TransactionEditUiEvent.Digits("30000"))
        vm.onEvent(TransactionEditUiEvent.CardSelected("visa"))
        vm.onEvent(TransactionEditUiEvent.ExclusionToggled(ExclusionType.TAX))
        vm.onEvent(TransactionEditUiEvent.CategorySelected("food"))
        assertTrue(vm.uiState.value.paidByCard)
        vm.onEvent(TransactionEditUiEvent.Save)

        assertTrue(vm.uiState.value.isDone)
        assertEquals(PaymentMethod.CreditCard("visa"), (transactions.findById("tx-1") as Transaction.Expense).payment)
        assertEquals(PerformanceTag(exclusions = setOf(ExclusionType.TAX)), transactions.findPerformanceTag("tx-1"))
    }

    @Test
    fun editCardExpenseLoadsCardAndTagAndAccountSelectionClearsCard() = runTest {
        transactions.insert(expense(PaymentMethod.CreditCard("closed"), 8_000, id = "ex-1"))
        transactions.setPerformanceTag("ex-1", PerformanceTag(PerformanceOverride.EXCLUDE))
        val vm = viewModel(TransactionEditArgs(transactionId = "ex-1"))
        val state = vm.uiState.value

        assertEquals("closed", state.cardId)
        assertTrue(state.cards.any { it.id == "closed" }) // 이미 연결된 비활성 카드는 남긴다
        assertEquals(PerformanceOverride.EXCLUDE, state.performanceOverride)

        vm.onEvent(TransactionEditUiEvent.AccountSelected("cash"))
        assertNull(vm.uiState.value.cardId)
        vm.onEvent(TransactionEditUiEvent.Save)

        assertEquals(PaymentMethod.Account("cash"), (transactions.findById("ex-1") as Transaction.Expense).payment)
        assertEquals(PerformanceTag.None, transactions.findPerformanceTag("ex-1"))
    }

    @Test
    fun taxPurposeStartsAutoAndFollowsCategoryRule() = runTest {
        val vm = viewModel()
        vm.onEvent(TransactionEditUiEvent.CategorySelected("cafe"))
        assertEquals(TaxTreatment.CULTURE, vm.uiState.value.taxPurpose)
        assertEquals(TaxTreatment.AUTO, vm.uiState.value.savedTaxTreatment) // 현금영수증을 받지 않은 계좌 지출
        vm.onEvent(TransactionEditUiEvent.CardSelected("visa"))
        assertEquals(TaxTreatment.AUTO, vm.uiState.value.savedTaxTreatment)
        vm.onEvent(TransactionEditUiEvent.CategorySelected("food"))
        assertEquals(TaxTreatment.GENERAL, vm.uiState.value.taxPurpose)
    }

    @Test
    fun choosingDefaultPurposeStaysAutoAndOtherOverridesRule() = runTest {
        val vm = viewModel()
        vm.onEvent(TransactionEditUiEvent.CardSelected("visa"))
        vm.onEvent(TransactionEditUiEvent.CategorySelected("food"))
        vm.onEvent(TransactionEditUiEvent.TaxTreatmentSelected(TaxTreatment.GENERAL))
        assertEquals(TaxTreatment.AUTO, vm.uiState.value.savedTaxTreatment)

        vm.onEvent(TransactionEditUiEvent.CategorySelected("cafe"))
        vm.onEvent(TransactionEditUiEvent.TaxTreatmentSelected(TaxTreatment.GENERAL))
        assertEquals(TaxTreatment.GENERAL, vm.uiState.value.savedTaxTreatment)
        vm.onEvent(TransactionEditUiEvent.TaxTreatmentSelected(TaxTreatment.CULTURE))
        assertEquals(TaxTreatment.AUTO, vm.uiState.value.savedTaxTreatment)
    }

    @Test
    fun cashReceiptIsSavedAndLoadedForEdit() = runTest {
        val vm = viewModel()
        vm.onEvent(TransactionEditUiEvent.Digits("5"))
        vm.onEvent(TransactionEditUiEvent.CategorySelected("food"))
        vm.onEvent(TransactionEditUiEvent.AccountSelected("cash"))
        vm.onEvent(TransactionEditUiEvent.CashReceiptChanged(true))
        vm.onEvent(TransactionEditUiEvent.Save)
        assertEquals(TaxTreatment.GENERAL, (transactions.findById("tx-1") as Transaction.Expense).taxTreatment)

        val edit = viewModel(TransactionEditArgs(transactionId = "tx-1"))
        assertTrue(edit.uiState.value.cashReceipt)
        edit.onEvent(TransactionEditUiEvent.CashReceiptChanged(false))
        edit.onEvent(TransactionEditUiEvent.Save)
        assertEquals(TaxTreatment.AUTO, (transactions.findById("tx-1") as Transaction.Expense).taxTreatment)
    }

    @Test
    fun purposeIsKeptAcrossPaymentsButCashNeedsReceipt() = runTest {
        val vm = viewModel()
        vm.onEvent(TransactionEditUiEvent.TaxTreatmentSelected(TaxTreatment.PUBLIC_TRANSPORT))
        vm.onEvent(TransactionEditUiEvent.CardSelected("visa"))
        assertEquals(TaxTreatment.PUBLIC_TRANSPORT, vm.uiState.value.savedTaxTreatment)
        vm.onEvent(TransactionEditUiEvent.AccountSelected("cash"))
        assertEquals(TaxTreatment.AUTO, vm.uiState.value.savedTaxTreatment)
        vm.onEvent(TransactionEditUiEvent.CashReceiptChanged(true))
        assertEquals(TaxTreatment.PUBLIC_TRANSPORT, vm.uiState.value.savedTaxTreatment)
        vm.onEvent(TransactionEditUiEvent.CashReceiptChanged(false))
        vm.onEvent(TransactionEditUiEvent.CardSelected("debit"))
        assertEquals(TaxTreatment.PUBLIC_TRANSPORT, vm.uiState.value.savedTaxTreatment)

        vm.onEvent(TransactionEditUiEvent.TaxTreatmentSelected(TaxTreatment.MONTHLY_RENT))
        vm.onEvent(TransactionEditUiEvent.AccountSelected("cash"))
        assertEquals(TaxTreatment.MONTHLY_RENT, vm.uiState.value.savedTaxTreatment) // 결제수단과 무관
    }

    @Test
    fun cashWithoutReceiptOverridingRentRuleIsExcluded() = runTest {
        yearEndTax.rules.value = mapOf("food" to TaxTreatment.MONTHLY_RENT)
        val vm = viewModel()
        vm.onEvent(TransactionEditUiEvent.CategorySelected("food"))
        vm.onEvent(TransactionEditUiEvent.AccountSelected("cash"))
        assertEquals(TaxTreatment.AUTO, vm.uiState.value.savedTaxTreatment)
        vm.onEvent(TransactionEditUiEvent.TaxTreatmentSelected(TaxTreatment.GENERAL))
        assertEquals(TaxTreatment.EXCLUDE, vm.uiState.value.savedTaxTreatment)
    }

    @Test
    fun pickingPurposeKeepsCategoryRules() = runTest {
        val vm = viewModel()
        vm.onEvent(TransactionEditUiEvent.Digits("5"))
        vm.onEvent(TransactionEditUiEvent.CategorySelected("cafe"))
        vm.onEvent(TransactionEditUiEvent.CardSelected("visa"))
        vm.onEvent(TransactionEditUiEvent.TaxTreatmentSelected(TaxTreatment.PUBLIC_TRANSPORT))
        vm.onEvent(TransactionEditUiEvent.Save)
        assertTrue(vm.uiState.value.isDone)
        assertEquals(mapOf("cafe" to TaxTreatment.CULTURE), yearEndTax.rules.value)
    }

    @Test
    fun changingTreatmentAlsoChangesLinkedRefund() = runTest {
        val original = Transaction.Expense("t", 5_000, today, PaymentMethod.Account("bank"), "food", createdAt = T0, updatedAt = T0)
        transactions.insert(original)
        transactions.insert(
            Transaction.Refund("r", 1_000, today, "t", original.payment, "food", createdAt = T0, updatedAt = T0),
        )
        val vm = viewModel(TransactionEditArgs(transactionId = "t"))
        vm.onEvent(TransactionEditUiEvent.TaxTreatmentSelected(TaxTreatment.EXCLUDE))
        vm.onEvent(TransactionEditUiEvent.Save)
        assertEquals(TaxTreatment.EXCLUDE, (transactions.findById("r") as Transaction.Refund).taxTreatment)
    }

    private fun expense(
        id: String,
        description: String,
        treatment: TaxTreatment = TaxTreatment.AUTO,
        payment: PaymentMethod = PaymentMethod.CreditCard("visa"),
        categoryId: String = "food",
    ) = Transaction.Expense(
        id, 5_000, today, payment, categoryId, description = description, createdAt = T0, updatedAt = T0, taxTreatment = treatment,
    )

    private fun TransactionEditViewModel.describe(text: String) = onEvent(TransactionEditUiEvent.DescriptionChanged(text))
    private fun TransactionEditViewModel.pickTax(treatment: TaxTreatment) = onEvent(TransactionEditUiEvent.TaxTreatmentSelected(treatment))
    private val TransactionEditViewModel.state get() = uiState.value
    private suspend fun savedTax(id: String) = (transactions.findById(id) as Transaction.Expense).taxTreatment

    private fun newCardExpense() = viewModel().also {
        it.onEvent(TransactionEditUiEvent.Digits("5000"))
        it.onEvent(TransactionEditUiEvent.CategorySelected("food"))
        it.onEvent(TransactionEditUiEvent.CardSelected("visa"))
    }

    @Test
    fun descriptionDecidesTaxPurposeWhileTyping() = runTest {
        val vm = newCardExpense()
        vm.describe("버스")
        assertEquals(TaxTreatment.PUBLIC_TRANSPORT, vm.state.taxPurpose)
        assertTrue(vm.state.isTaxAuto)
        vm.describe("버스킹")
        assertEquals(TaxTreatment.GENERAL, vm.state.taxPurpose)
        vm.describe("교보문고")
        assertEquals(TaxTreatment.CULTURE, vm.state.taxPurpose)
        vm.describe("")
        assertEquals(TaxTreatment.GENERAL, vm.state.taxPurpose)
        assertEquals(TaxTreatment.AUTO, vm.state.savedTaxTreatment)
        vm.describe("교보문고")
        vm.onEvent(TransactionEditUiEvent.Save)
        assertEquals(TaxTreatment.CULTURE, savedTax("tx-1"))
    }

    @Test
    fun ownPickSurvivesLaterChangesUntilReturnedToAuto() = runTest {
        val vm = newCardExpense()
        vm.describe("교보문고")
        vm.pickTax(TaxTreatment.GENERAL)
        assertEquals(TaxTreatment.GENERAL, vm.state.savedTaxTreatment)
        vm.describe("버스")
        vm.onEvent(TransactionEditUiEvent.CategorySelected("cafe"))
        assertEquals(TaxTreatment.GENERAL, vm.state.taxPurpose)
        assertFalse(vm.state.isTaxAuto)

        vm.onEvent(TransactionEditUiEvent.TaxAutoSelected)
        assertTrue(vm.state.isTaxAuto)
        assertEquals(TaxTreatment.PUBLIC_TRANSPORT, vm.state.taxPurpose)
    }

    /** 앱이 고른 것과 같은 것을 눌러도 그 뒤에 내용을 바꾸면 고른 값이 남아야 한다. */
    @Test
    fun pickingTheSuggestedPurposeAlsoCountsAsOwnPick() = runTest {
        val vm = newCardExpense()
        vm.describe("교보문고")
        vm.pickTax(TaxTreatment.CULTURE)
        vm.describe("모임")
        assertEquals(TaxTreatment.CULTURE, vm.state.taxPurpose)
        assertEquals(TaxTreatment.CULTURE, vm.state.savedTaxTreatment)
    }

    @Test
    fun correctionIsRememberedForTheSameDescription() = runTest {
        val first = newCardExpense()
        first.describe("교보문고")
        first.pickTax(TaxTreatment.GENERAL)
        first.onEvent(TransactionEditUiEvent.Save)

        val second = newCardExpense()
        second.describe("교보 문고")
        assertEquals(TaxTreatment.GENERAL, second.state.taxPurpose)
        second.describe("영풍문고")
        assertEquals(TaxTreatment.CULTURE, second.state.taxPurpose)
    }

    @Test
    fun mallPickIsSavedButNotFollowedNextTime() = runTest {
        val vm = newCardExpense()
        vm.describe("쿠팡")
        assertEquals(TaxTreatment.GENERAL, vm.state.taxPurpose)
        vm.pickTax(TaxTreatment.CULTURE)
        vm.onEvent(TransactionEditUiEvent.Save)
        assertEquals(TaxTreatment.CULTURE, savedTax("tx-1"))
        assertEquals(TaxTreatment.GENERAL, newCardExpense().also { it.describe("쿠팡") }.state.taxPurpose)
    }

    /** 월세는 계좌로 내도 현금영수증 없이 모은다. 일반으로 바꾸면 다음 달에도 다시 월세로 고르지 않는다. */
    @Test
    fun rentByTransferIsPickedAndCorrectionLastsNextMonth() = runTest {
        fun rent(description: String) = viewModel().also {
            it.onEvent(TransactionEditUiEvent.Digits("5"))
            it.onEvent(TransactionEditUiEvent.CategorySelected("food"))
            it.onEvent(TransactionEditUiEvent.AccountSelected("cash"))
            it.describe(description)
        }
        val first = rent("12월 월세")
        assertTrue(first.state.isTaxAuto)
        assertEquals(TaxTreatment.MONTHLY_RENT, first.state.savedTaxTreatment)
        first.pickTax(TaxTreatment.GENERAL)
        first.onEvent(TransactionEditUiEvent.Save)
        assertEquals(TaxTreatment.EXCLUDE, savedTax("tx-1"))
        assertEquals(TaxTreatment.EXCLUDE, rent("2027년 1월 월세").state.savedTaxTreatment)
        assertEquals(TaxTreatment.MONTHLY_RENT, rent("원룸 월세").state.savedTaxTreatment)
    }

    @Test
    fun unsureDescriptionIsSavedAsAutoUnlessPicked() = runTest {
        val vm = newCardExpense()
        vm.describe("중앙시장")
        assertTrue(vm.state.isTaxUnsure)
        assertEquals(TaxTreatment.GENERAL, vm.state.taxPurpose)
        assertEquals(TaxTreatment.AUTO, vm.state.savedTaxTreatment)
        vm.pickTax(TaxTreatment.GENERAL)
        assertFalse(vm.state.isTaxUnsure)
        assertEquals(TaxTreatment.GENERAL, vm.state.savedTaxTreatment) // 다시 묻지 않게 고른 값을 남긴다
        vm.onEvent(TransactionEditUiEvent.TaxAutoSelected)
        vm.onEvent(TransactionEditUiEvent.AccountSelected("cash"))
        vm.onEvent(TransactionEditUiEvent.StepOpened(EntryStep.PAYMENT))
        assertFalse(vm.state.isTaxUnsure) // 현금은 확인할 지출에 모으지 않는다
    }

    @Test
    fun guessedPurposeNeedsReceiptWhenPaidInCash() = runTest {
        val vm = viewModel()
        vm.onEvent(TransactionEditUiEvent.AccountSelected("cash"))
        vm.describe("영화")
        assertEquals(TaxTreatment.AUTO, vm.state.savedTaxTreatment)
        vm.onEvent(TransactionEditUiEvent.CashReceiptChanged(true))
        assertEquals(TaxTreatment.CULTURE, vm.state.savedTaxTreatment)
        vm.pickTax(TaxTreatment.GENERAL)
        assertEquals(TaxTreatment.GENERAL, vm.state.savedTaxTreatment)
    }

    @Test
    fun guessMatchingLinkedCategoryStaysAuto() = runTest {
        val vm = viewModel()
        vm.onEvent(TransactionEditUiEvent.CardSelected("visa"))
        vm.onEvent(TransactionEditUiEvent.CategorySelected("cafe"))
        vm.describe("교보문고")
        assertEquals(TaxTreatment.AUTO, vm.state.savedTaxTreatment)
        vm.describe("버스")
        assertEquals(TaxTreatment.PUBLIC_TRANSPORT, vm.state.savedTaxTreatment)
    }

    @Test
    fun editingOldAutoRecordKeepsItUntilContentChanges() = runTest {
        transactions.insert(expense("t", "교보문고"))
        val vm = viewModel(TransactionEditArgs(transactionId = "t"))
        assertEquals(TaxTreatment.GENERAL, vm.state.taxPurpose)
        assertFalse(vm.state.hasUnsavedChanges)
        vm.onEvent(TransactionEditUiEvent.MemoChanged("메모"))
        assertEquals(TaxTreatment.AUTO, vm.state.savedTaxTreatment)

        vm.describe("영풍문고")
        assertEquals(TaxTreatment.CULTURE, vm.state.savedTaxTreatment)
        vm.describe("교보문고")
        assertEquals(TaxTreatment.AUTO, vm.state.savedTaxTreatment)
        vm.pickTax(TaxTreatment.GENERAL)
        assertEquals(TaxTreatment.GENERAL, vm.state.savedTaxTreatment) // 직접 일반으로 고르면 확인할 지출에서 빠진다
    }

    @Test
    fun editingGuessedRecordFollowsNewDescriptionButOwnPickStays() = runTest {
        transactions.insert(expense("guessed", "교보문고", TaxTreatment.CULTURE))
        transactions.insert(expense("picked", "모임", TaxTreatment.CULTURE))

        val guessed = viewModel(TransactionEditArgs(transactionId = "guessed"))
        assertTrue(guessed.state.isTaxAuto)
        assertEquals(TaxTreatment.CULTURE, guessed.state.savedTaxTreatment)
        guessed.describe("버스")
        assertEquals(TaxTreatment.PUBLIC_TRANSPORT, guessed.state.savedTaxTreatment)

        val picked = viewModel(TransactionEditArgs(transactionId = "picked"))
        assertFalse(picked.state.isTaxAuto)
        picked.describe("버스")
        assertEquals(TaxTreatment.CULTURE, picked.state.savedTaxTreatment)
        picked.onEvent(TransactionEditUiEvent.TaxAutoSelected)
        assertEquals(TaxTreatment.PUBLIC_TRANSPORT, picked.state.savedTaxTreatment)
    }

    @Test
    fun copyIsTreatedAsNewRecord() = runTest {
        transactions.insert(expense("t", "교보문고"))
        transactions.insert(expense("p", "모임", TaxTreatment.CULTURE))
        assertEquals(TaxTreatment.CULTURE, viewModel(TransactionEditArgs(copyFromId = "t")).state.savedTaxTreatment)
        assertEquals(TaxTreatment.CULTURE, viewModel(TransactionEditArgs(copyFromId = "p")).state.savedTaxTreatment)
    }

    @Test
    fun switchingTypeDropsPickAndGuessesAgain() = runTest {
        val vm = viewModel()
        vm.describe("영화")
        vm.pickTax(TaxTreatment.GENERAL)
        vm.onEvent(TransactionEditUiEvent.TypeSelected(EntryType.INCOME))
        vm.onEvent(TransactionEditUiEvent.TypeSelected(EntryType.EXPENSE))
        assertTrue(vm.state.isTaxAuto)
        assertEquals(TaxTreatment.CULTURE, vm.state.taxPurpose)
    }

    @Test
    fun resettingExtrasKeepsTaxPick() = runTest {
        val vm = newCardExpense()
        vm.pickTax(TaxTreatment.CULTURE)
        vm.onEvent(TransactionEditUiEvent.MemoChanged("메모"))
        vm.onEvent(TransactionEditUiEvent.ExtrasReset)
        assertEquals("", vm.state.memo)
        assertEquals(TaxTreatment.CULTURE, vm.state.savedTaxTreatment)
    }

    private val paymentDay = LocalDate(2026, 12, 14)

    private fun suggested(amount: Long? = 50_000, accountId: String? = "cash", unpaid: Long = 80_000) =
        CardPaymentSuggestion(amount, null, paymentDay, accountId, unpaid)

    @Test
    fun cardPaymentStartsWithSuggestionAndSaves() = runTest {
        suggestion = suggested()
        val vm = viewModel(TransactionEditArgs(payCardId = "visa"))
        val state = vm.uiState.value

        assertEquals(EntryType.CARD_PAYMENT, state.type)
        assertEquals(50_000L, state.amount)
        assertEquals(paymentDay, state.date)
        assertEquals("cash", state.accountId)
        assertFalse(state.keypadVisible)
        assertFalse(state.canChangeType)
        assertFalse(state.hasUnsavedChanges)

        vm.onEvent(TransactionEditUiEvent.AccountSelected("bank")) // 계좌를 바꿔도 갚을 카드는 그대로
        vm.onEvent(TransactionEditUiEvent.Save)

        assertTrue(vm.uiState.value.isDone)
        val saved = transactions.findById("tx-1") as Transaction.CardPayment
        assertEquals("bank" to "visa", saved.accountId to saved.cardId)
        assertEquals(50_000L, saved.amount)
    }

    @Test
    fun cardPaymentFillsUnpaidAmount() = runTest {
        suggestion = suggested(amount = null)
        val vm = viewModel(TransactionEditArgs(payCardId = "visa"))
        assertEquals(0L, vm.uiState.value.amount)
        assertTrue(vm.uiState.value.keypadVisible)

        vm.onEvent(TransactionEditUiEvent.FillUnpaidAmount)

        assertEquals(80_000L, vm.uiState.value.amount)
        assertTrue(vm.uiState.value.hasUnsavedChanges)
    }

    @Test
    fun cardPaymentAsksForAccountWhenCardHasNoUsableOne() = runTest {
        for (accountId in listOf(null, "old")) { // 없음, 비활성 계좌
            suggestion = suggested(accountId = accountId)
            val vm = viewModel(TransactionEditArgs(payCardId = "visa"))
            assertNull(vm.uiState.value.accountId)

            vm.onEvent(TransactionEditUiEvent.Save)
            assertEquals(setOf(TransactionFormField.ACCOUNT), vm.uiState.value.missing)
        }
    }

    @Test
    fun cardPaymentForUnknownCardIsNotFound() = runTest {
        assertTrue(viewModel(TransactionEditArgs(payCardId = "ghost")).uiState.value.notFound)
    }

    @Test
    fun cardPaymentCanBeEditedAndDeleted() = runTest {
        transactions.insert(cardPayment("bank", "closed", 30_000, id = "cp-1"))
        val vm = viewModel(TransactionEditArgs(transactionId = "cp-1"))
        val state = vm.uiState.value
        assertFalse(state.notFound)
        assertEquals(EntryType.CARD_PAYMENT, state.type)
        assertTrue(state.cards.any { it.id == "closed" }) // 사용 안 함 카드도 이름을 보여준다

        vm.onEvent(TransactionEditUiEvent.Digits("0"))
        vm.onEvent(TransactionEditUiEvent.Save)
        assertEquals(300_000L, transactions.findById("cp-1")?.amount)

        viewModel(TransactionEditArgs(transactionId = "cp-1")).onEvent(TransactionEditUiEvent.Delete)
        assertNull(transactions.findById("cp-1"))
    }

    @Test
    fun editedAmountIsReplacedByFirstDigitThenAppends() = runTest {
        transactions.insert(expense(PaymentMethod.Account("bank"), 12_000, id = "ex-r"))
        val vm = viewModel(TransactionEditArgs(transactionId = "ex-r"))
        vm.onEvent(TransactionEditUiEvent.StepOpened(EntryStep.AMOUNT))
        vm.onEvent(TransactionEditUiEvent.Digits("9"))
        vm.onEvent(TransactionEditUiEvent.Digits("000"))
        assertEquals(9_000L, vm.uiState.value.amount)
    }

    @Test
    fun backspaceAndQuickAddKeepEditedAmount() = runTest {
        transactions.insert(expense(PaymentMethod.Account("bank"), 12_000, id = "ex-b"))
        val vm = viewModel(TransactionEditArgs(transactionId = "ex-b"))
        vm.onEvent(TransactionEditUiEvent.StepOpened(EntryStep.AMOUNT))
        vm.onEvent(TransactionEditUiEvent.Backspace)
        vm.onEvent(TransactionEditUiEvent.Digits("5"))
        assertEquals(12_005L, vm.uiState.value.amount)

        vm.onEvent(TransactionEditUiEvent.StepOpened(EntryStep.AMOUNT))
        vm.onEvent(TransactionEditUiEvent.QuickAdd(10_000))
        assertEquals(22_005L, vm.uiState.value.amount)
    }

    @Test
    fun amountClickReplacesOnlyWhenKeypadWasClosed() = runTest {
        val vm = viewModel(TransactionEditArgs(presetType = EntryType.TRANSFER))
        vm.onEvent(TransactionEditUiEvent.Digits("50"))
        vm.onEvent(TransactionEditUiEvent.AmountClicked)
        vm.onEvent(TransactionEditUiEvent.Digits("00"))
        assertEquals(5_000L, vm.uiState.value.amount)

        vm.onEvent(TransactionEditUiEvent.KeypadDone)
        vm.onEvent(TransactionEditUiEvent.AmountClicked)
        vm.onEvent(TransactionEditUiEvent.Digits("7"))
        assertEquals(7L, vm.uiState.value.amount)
    }

    @Test
    fun transferOpensFromAmountStepAndStepsBackKeepingAmount() = runTest {
        val vm = viewModel()
        vm.onEvent(TransactionEditUiEvent.Digits("5000"))
        vm.onEvent(TransactionEditUiEvent.TypeConfirmed(EntryType.TRANSFER))
        assertEquals(EntryType.TRANSFER, vm.uiState.value.type)
        assertEquals(EntryStep.FORM, vm.uiState.value.step)
        assertFalse(vm.uiState.value.keypadVisible)
        assertTrue(vm.uiState.value.canStepBack)

        vm.onEvent(TransactionEditUiEvent.StepBack)
        assertEquals(EntryType.EXPENSE, vm.uiState.value.type)
        assertEquals(EntryStep.AMOUNT, vm.uiState.value.step)
        assertEquals(5_000L, vm.uiState.value.amount)
        assertFalse(vm.uiState.value.canStepBack)
    }

    @Test
    fun presetTransferHasNoStepBack() = runTest {
        assertFalse(viewModel(TransactionEditArgs(presetType = EntryType.TRANSFER)).uiState.value.canStepBack)
    }

    @Test
    fun keypadSaveRevealsMissingAccountThenSaves() = runTest {
        val vm = viewModel()
        vm.onEvent(TransactionEditUiEvent.TypeConfirmed(EntryType.TRANSFER))
        assertTrue(vm.uiState.value.keypadVisible)
        vm.onEvent(TransactionEditUiEvent.Digits("5000"))
        vm.onEvent(TransactionEditUiEvent.StepConfirmed)
        assertEquals(setOf(TransactionFormField.TO_ACCOUNT), vm.uiState.value.missing)
        assertFalse(vm.uiState.value.keypadVisible)

        vm.onEvent(TransactionEditUiEvent.ToAccountSelected("cash"))
        vm.onEvent(TransactionEditUiEvent.AmountClicked)
        vm.onEvent(TransactionEditUiEvent.StepConfirmed)
        assertTrue(vm.uiState.value.isDone)
        assertEquals(5_000L, transactions.findById("tx-1")!!.amount)
    }
}
