package io.github.chsssssss.moneybook.feature.asset.presentation

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.AdjustBalanceUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.ObserveAccountDetailUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.ObserveMonthlyFlowUseCase
import io.github.chsssssss.moneybook.feature.asset.presentation.detail.AccountDetailArgs
import io.github.chsssssss.moneybook.feature.asset.presentation.detail.AccountDetailUiEvent
import io.github.chsssssss.moneybook.feature.asset.presentation.detail.AccountDetailViewModel
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveTransactionUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.model.InterestMethod
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsProduct
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsStatus
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsTerms
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsType
import io.github.chsssssss.moneybook.feature.savings.domain.model.TaxType
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.ObserveSavingsProductsUseCase
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakeSavingsRepository
import io.github.chsssssss.moneybook.testing.FakeSettingsRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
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

@OptIn(ExperimentalCoroutinesApi::class)
class AccountDetailViewModelTest {
    private val clock = FixedClock(T0)
    private val accounts = FakeAccountRepository(listOf(account("bank", initialBalance = 10_000)))
    private val transactions = FakeTransactionRepository()
    private val categories = FakeCategoryRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val savings = FakeSavingsRepository()

    private fun TestScope.viewModel(id: String = "bank", openAdjust: Boolean = false) = AccountDetailViewModel(
        AccountDetailArgs(id, openAdjust),
        ObserveAccountDetailUseCase(accounts, transactions, clock, TimeZone.UTC),
        ObserveLedgerReferenceDataUseCase(accounts, categories, transactions),
        AdjustBalanceUseCase(
            accounts,
            transactions,
            SaveTransactionUseCase(transactions, accounts, categories, FakeTransactionRunner()),
            { "adj" },
            clock,
        ),
        ObserveSavingsProductsUseCase(savings),
        ObserveMonthlyFlowUseCase(accounts, transactions, FakeSettingsRepository(), clock, TimeZone.UTC),
    ).also { vm -> backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} } }

    @Test
    fun savingsAccountLinksToProduct() = runTest {
        savings.insert(
            SavingsProduct(
                id = "p1",
                accountId = "bank",
                institution = "가상은행",
                terms = SavingsTerms(
                    type = SavingsType.FIXED_DEPOSIT,
                    initialAmount = 1_000_000,
                    monthlyAmount = 0,
                    paymentDay = 1,
                    startDate = LocalDate(2026, 1, 1),
                    maturityDate = LocalDate(2027, 1, 1),
                    annualRateBp = 300,
                    interestMethod = InterestMethod.SIMPLE,
                    taxType = TaxType.GENERAL,
                ),
                withdrawalAccountId = null,
                maturityAccountId = null,
                recurringRuleId = null,
                status = SavingsStatus.ACTIVE,
                createdAt = T0,
                updatedAt = T0,
            ),
        )
        assertEquals("p1", viewModel("bank").uiState.value.savingsProductId)
    }

    @Test
    fun openAdjustStartsWithDialogAndClosesAfterSaving() = runTest {
        assertNull(viewModel().uiState.value.editor)

        val vm = viewModel(openAdjust = true)
        assertEquals("", vm.uiState.value.editor?.actualText)
        vm.onEvent(AccountDetailUiEvent.ActualChanged("50000"))
        vm.onEvent(AccountDetailUiEvent.AdjustConfirmed)

        assertNull(vm.uiState.value.editor)
        assertEquals(50_000L, vm.uiState.value.detail?.balance)
    }

    @Test
    fun adjustmentPreviewsDifferenceAndSaves() = runTest {
        val vm = viewModel()
        assertEquals(10_000L, vm.uiState.value.detail!!.balance)

        vm.onEvent(AccountDetailUiEvent.AdjustClicked)
        assertNull(vm.uiState.value.editor!!.delta)
        vm.onEvent(AccountDetailUiEvent.ActualChanged("12,500"))
        assertEquals(2_500L, vm.uiState.value.editor!!.delta)
        vm.onEvent(AccountDetailUiEvent.NegativeChanged(true))
        assertEquals(-22_500L, vm.uiState.value.editor!!.delta)

        vm.onEvent(AccountDetailUiEvent.AdjustConfirmed)
        assertNull(vm.uiState.value.editor)
        assertIs<Transaction.BalanceAdjustment>(transactions.findById("adj"))
        assertEquals(-12_500L, vm.uiState.value.detail!!.balance)
    }

    @Test
    fun zeroActualBalanceIsAllowed() = runTest {
        val vm = viewModel()
        vm.onEvent(AccountDetailUiEvent.AdjustClicked)
        vm.onEvent(AccountDetailUiEvent.ActualChanged("0"))
        assertEquals(-10_000L, vm.uiState.value.editor!!.delta)
        vm.onEvent(AccountDetailUiEvent.AdjustConfirmed)
        assertEquals(0L, vm.uiState.value.detail!!.balance)
    }

    @Test
    fun sameBalanceShowsNoChangeMessage() = runTest {
        val vm = viewModel()
        vm.onEvent(AccountDetailUiEvent.AdjustClicked)
        vm.onEvent(AccountDetailUiEvent.ActualChanged("10000"))
        vm.onEvent(AccountDetailUiEvent.AdjustConfirmed)
        assertTrue(vm.uiState.value.showNoChange)
        assertEquals(0, transactions.state.value.size)
    }

    @Test
    fun showsThisMonthIncomeAndExpenseOfTheAccount() = runTest {
        transactions.insert(income("bank", 3_000, date = LocalDate(2026, 12, 1)))
        transactions.insert(expense(PaymentMethod.Account("bank"), 700, date = LocalDate(2026, 12, 16)))
        transactions.insert(expense(PaymentMethod.Account("bank"), 9_000, date = LocalDate(2026, 11, 30)))
        val state = viewModel().uiState.value

        assertEquals(12, state.month)
        assertEquals(LedgerTotals(income = 3_000, expense = 700), state.monthly)
    }

    @Test
    fun missingAccountShowsNotFound() = runTest {
        assertTrue(viewModel("missing").uiState.value.notFound)
    }
}
