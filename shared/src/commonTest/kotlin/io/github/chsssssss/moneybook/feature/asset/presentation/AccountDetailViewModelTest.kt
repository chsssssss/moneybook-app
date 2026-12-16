package io.github.chsssssss.moneybook.feature.asset.presentation

import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.AdjustBalanceUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.ObserveAccountDetailUseCase
import io.github.chsssssss.moneybook.feature.asset.presentation.detail.AccountDetailUiEvent
import io.github.chsssssss.moneybook.feature.asset.presentation.detail.AccountDetailViewModel
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveTransactionUseCase
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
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

    private fun TestScope.viewModel(id: String = "bank") = AccountDetailViewModel(
        id,
        ObserveAccountDetailUseCase(accounts, transactions, clock, TimeZone.UTC),
        ObserveLedgerReferenceDataUseCase(accounts, categories, transactions),
        AdjustBalanceUseCase(
            accounts,
            transactions,
            SaveTransactionUseCase(transactions, accounts, categories, FakeTransactionRunner()),
            { "adj" },
            clock,
        ),
    ).also { vm -> backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} } }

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
    fun missingAccountShowsNotFound() = runTest {
        assertTrue(viewModel("missing").uiState.value.notFound)
    }
}
