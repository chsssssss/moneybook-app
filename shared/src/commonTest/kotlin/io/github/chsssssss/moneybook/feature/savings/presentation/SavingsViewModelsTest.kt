package io.github.chsssssss.moneybook.feature.savings.presentation

import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.ledger.domain.model.DefaultCategory
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.RecurringSavingsPaymentRules
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsStatus
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsType
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.CloseSavingsUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.EstimateSavingsUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.ObserveSavingsAccountOptionsUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.ObserveSavingsSummariesUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.ObserveSavingsSummaryUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.RegisterSavingsUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.SavingsCloseError
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.SavingsCloseKind
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.SavingsInputError
import io.github.chsssssss.moneybook.feature.savings.presentation.close.SavingsCloseArgs
import io.github.chsssssss.moneybook.feature.savings.presentation.close.SavingsCloseUiEvent
import io.github.chsssssss.moneybook.feature.savings.presentation.close.SavingsCloseViewModel
import io.github.chsssssss.moneybook.feature.savings.presentation.edit.SavingsEditUiEvent
import io.github.chsssssss.moneybook.feature.savings.presentation.edit.SavingsEditViewModel
import io.github.chsssssss.moneybook.feature.savings.presentation.edit.SavingsField
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakeRecurringRepository
import io.github.chsssssss.moneybook.testing.FakeSavingsRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 예적금 등록·만기 처리 화면 상태와 요약 계산. 금리는 계산 확인용 임의 값이다. */
@OptIn(ExperimentalCoroutinesApi::class)
class SavingsViewModelsTest {
    private val zone = TimeZone.UTC
    private val clock = FixedClock(LocalDate(2026, 1, 5).atStartOfDayIn(zone))
    private var seq = 0
    private val ids = IdGenerator { "id-${++seq}" }
    private val accounts = FakeAccountRepository(
        listOf(account("bank"), account("old", isActive = false), account("other-savings", AccountType.FIXED_DEPOSIT)),
    )
    private val categories = FakeCategoryRepository(listOf(category(DefaultCategory.INCOME_INTEREST.id, CategoryType.INCOME)))
    private val transactions = FakeTransactionRepository()
    private val recurring = FakeRecurringRepository()
    private val savings = FakeSavingsRepository()
    private val runner = FakeTransactionRunner()
    private val rules = RecurringSavingsPaymentRules(recurring, ids, clock, zone)
    private val register = RegisterSavingsUseCase(savings, accounts, transactions, rules, runner, ids, clock, zone)
    private val close = CloseSavingsUseCase(savings, accounts, categories, transactions, rules, runner, ids, clock)
    private val summaries = ObserveSavingsSummariesUseCase(savings, accounts, transactions, clock, zone)
    private val options = ObserveSavingsAccountOptionsUseCase(accounts)
    private val today = GetTodayUseCase(clock, zone)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun editViewModel() = SavingsEditViewModel(options, EstimateSavingsUseCase(), register, today)

    private fun SavingsEditViewModel.fillInstallment() {
        onEvent(SavingsEditUiEvent.NameChanged("가상 적금"))
        onEvent(SavingsEditUiEvent.MonthlyAmountChanged("500,000"))
        onEvent(SavingsEditUiEvent.RateChanged("3"))
    }

    @Test
    fun editDefaultsAndAccountOptions() {
        val vm = editViewModel()
        val state = vm.uiState.value
        assertEquals(LocalDate(2026, 1, 5), state.startDate)
        assertEquals(LocalDate(2027, 1, 5), state.maturityDate)
        assertEquals("5", state.paymentDayText)
        assertEquals(listOf("bank"), state.accounts.map { it.id })
        assertEquals("bank", state.withdrawalAccountId)
        assertTrue(state.needsPaymentAccount)
        assertFalse(state.hasInitialAmountField)
    }

    @Test
    fun installmentUsesMonthlyAmountAsFirstPaymentAndIgnoresInitialField() = runTest {
        val vm = editViewModel()
        vm.onEvent(SavingsEditUiEvent.InitialAmountChanged("9999"))
        vm.fillInstallment()
        vm.onEvent(SavingsEditUiEvent.Save)

        val product = savings.products.value.values.single()
        assertEquals(500_000, product.terms.initialAmount)
        assertEquals(500_000, product.terms.monthlyAmount)
        assertEquals("bank", product.withdrawalAccountId)
        assertNull(product.maturityAccountId)
    }

    @Test
    fun paymentDayFollowsStartDateAndCapsAt28() {
        val vm = editViewModel()
        vm.onEvent(SavingsEditUiEvent.StartDateSelected(LocalDate(2026, 1, 20)))
        assertEquals("20", vm.uiState.value.paymentDayText)
        vm.onEvent(SavingsEditUiEvent.StartDateSelected(LocalDate(2026, 1, 31)))
        assertEquals("28", vm.uiState.value.paymentDayText)
    }

    @Test
    fun fixedDepositNeedsPaymentAccountOnlyWhenRecordingTransfer() = runTest {
        val vm = editViewModel()
        vm.onEvent(SavingsEditUiEvent.TypeSelected(SavingsType.FIXED_DEPOSIT))
        assertTrue(vm.uiState.value.hasInitialAmountField)
        assertFalse(vm.uiState.value.needsPaymentAccount)
        vm.onEvent(SavingsEditUiEvent.NameChanged("가상 예금"))
        vm.onEvent(SavingsEditUiEvent.InitialAmountChanged("1000000"))
        vm.onEvent(SavingsEditUiEvent.RateChanged("3"))
        vm.onEvent(SavingsEditUiEvent.Save)

        assertNull(savings.products.value.values.single().withdrawalAccountId)
    }

    @Test
    fun editShowsEstimateWhenTermsComplete() {
        val vm = editViewModel()
        assertNull(vm.uiState.value.estimate)
        vm.fillInstallment()
        val estimate = assertNotNull(vm.uiState.value.estimate)
        assertEquals(97_500, estimate.preTaxInterest)
        assertEquals(6_082_490, estimate.maturityAmount)

        vm.onEvent(SavingsEditUiEvent.TermSelected(6))
        assertEquals(LocalDate(2026, 7, 5), vm.uiState.value.maturityDate)
    }

    @Test
    fun editSavesAndRegistersProduct() = runTest {
        val vm = editViewModel()
        vm.fillInstallment()
        vm.onEvent(SavingsEditUiEvent.Save)

        assertTrue(vm.uiState.value.isDone)
        val product = savings.products.value.values.single()
        assertEquals(SavingsType.INSTALLMENT_SAVINGS, product.terms.type)
        assertEquals(300, product.terms.annualRateBp)
        assertEquals(5, product.terms.paymentDay)
        assertNotNull(product.recurringRuleId)
    }

    @Test
    fun editReportsInvalidNumbersAndUseCaseErrors() {
        val vm = editViewModel()
        vm.onEvent(SavingsEditUiEvent.RateChanged("."))
        vm.onEvent(SavingsEditUiEvent.Save)
        assertEquals(setOf(SavingsField.RATE), vm.uiState.value.invalidFields)

        vm.onEvent(SavingsEditUiEvent.RateChanged("3"))
        assertTrue(vm.uiState.value.invalidFields.isEmpty())
        vm.onEvent(SavingsEditUiEvent.Save)
        assertTrue(SavingsInputError.NameBlank in vm.uiState.value.errors)
        assertTrue(savings.products.value.isEmpty())
    }

    @Test
    fun fixedDepositIgnoresMonthlyField() = runTest {
        val vm = editViewModel()
        vm.onEvent(SavingsEditUiEvent.TypeSelected(SavingsType.FIXED_DEPOSIT))
        vm.onEvent(SavingsEditUiEvent.NameChanged("가상 예금"))
        vm.onEvent(SavingsEditUiEvent.InitialAmountChanged("10000000"))
        vm.onEvent(SavingsEditUiEvent.MonthlyAmountChanged("1000"))
        vm.onEvent(SavingsEditUiEvent.RateChanged("3.5"))
        assertEquals(350_000, vm.uiState.value.estimate?.preTaxInterest)
        vm.onEvent(SavingsEditUiEvent.Save)
        assertTrue(vm.uiState.value.isDone)
        assertEquals(0, savings.products.value.values.single().terms.monthlyAmount)
    }

    private suspend fun registeredProductId(): String {
        val vm = editViewModel()
        vm.fillInstallment()
        vm.onEvent(SavingsEditUiEvent.RecordInitialTransferChanged(true))
        vm.onEvent(SavingsEditUiEvent.Save)
        return savings.products.value.keys.single()
    }

    @Test
    fun summaryUsesConfirmedBalanceAndPlan() = runTest {
        val id = registeredProductId()
        val summary = assertNotNull(ObserveSavingsSummaryUseCase(summaries)(id).first())
        assertEquals(500_000, summary.balance)
        assertEquals(1, summary.progress.paidCount)
        assertEquals(12, summary.progress.totalCount)
        assertEquals(LocalDate(2026, 2, 5), summary.progress.nextPaymentDate)
        assertEquals("가상 적금", summary.accountName)
        assertNull(ObserveSavingsSummaryUseCase(summaries)("ghost").first())
    }

    @Test
    fun maturityScreenPrefillsAndCloses() = runTest {
        val id = registeredProductId()
        val vm = SavingsCloseViewModel(
            SavingsCloseArgs(id, SavingsCloseKind.MATURITY),
            ObserveSavingsSummaryUseCase(summaries),
            options,
            close,
            today,
        )
        val state = vm.uiState.value
        assertEquals(LocalDate(2027, 1, 5), state.date)
        assertEquals("500000", state.principalText)
        assertEquals("82490", state.interestText)
        assertEquals("bank", state.toAccountId)

        vm.onEvent(SavingsCloseUiEvent.Confirm)
        assertTrue(vm.uiState.value.isDone)
        assertEquals(SavingsStatus.MATURED, savings.findById(id)?.status)
        val income = transactions.observeAll().first().filterIsInstance<Transaction.Income>().single()
        assertEquals(82_490, income.amount)
        assertEquals(DefaultCategory.INCOME_INTEREST.id, income.categoryId)
    }

    @Test
    fun terminationScreenStartsTodayWithEmptyInterestAndShowsErrors() = runTest {
        val id = registeredProductId()
        val vm = SavingsCloseViewModel(
            SavingsCloseArgs(id, SavingsCloseKind.EARLY_TERMINATION),
            ObserveSavingsSummaryUseCase(summaries),
            options,
            close,
            today,
        )
        assertEquals(LocalDate(2026, 1, 5), vm.uiState.value.date)
        assertEquals("", vm.uiState.value.interestText)

        vm.onEvent(SavingsCloseUiEvent.DateSelected(LocalDate(2027, 2, 1)))
        vm.onEvent(SavingsCloseUiEvent.Confirm)
        assertEquals(listOf(SavingsCloseError.TerminationOutOfTerm), vm.uiState.value.errors)

        vm.onEvent(SavingsCloseUiEvent.PrincipalChanged(""))
        vm.onEvent(SavingsCloseUiEvent.Confirm)
        assertTrue(vm.uiState.value.amountInvalid)
        assertEquals(SavingsStatus.ACTIVE, savings.findById(id)?.status)
    }

    @Test
    fun closeScreenForMissingProduct() {
        val vm = SavingsCloseViewModel(
            SavingsCloseArgs("ghost", SavingsCloseKind.MATURITY),
            ObserveSavingsSummaryUseCase(summaries),
            options,
            close,
            today,
        )
        assertTrue(vm.uiState.value.notFound)
    }
}
