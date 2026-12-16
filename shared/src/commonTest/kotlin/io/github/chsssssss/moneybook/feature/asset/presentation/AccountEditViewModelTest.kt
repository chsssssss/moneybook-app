package io.github.chsssssss.moneybook.feature.asset.presentation

import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.AccountInputError
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.GetAccountUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.ObserveAccountOverviewUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.SaveAccountUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.SetAccountActiveUseCase
import io.github.chsssssss.moneybook.feature.asset.presentation.edit.AccountEditUiEvent
import io.github.chsssssss.moneybook.feature.asset.presentation.edit.AccountEditViewModel
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class AccountEditViewModelTest {
    private val accounts = FakeAccountRepository()
    private val clock = FixedClock(T0)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(accountId: String?) = AccountEditViewModel(
        accountId = accountId,
        getAccount = GetAccountUseCase(accounts),
        observeAccountOverview = ObserveAccountOverviewUseCase(accounts, FakeTransactionRepository(), clock, TimeZone.UTC),
        saveAccount = SaveAccountUseCase(accounts, { "new-id" }, clock),
        setAccountActive = SetAccountActiveUseCase(accounts, clock),
    )

    @Test
    fun savesNegativeInitialBalance() = runTest {
        val vm = viewModel(null)
        vm.onEvent(AccountEditUiEvent.NameChanged("마이너스 통장"))
        vm.onEvent(AccountEditUiEvent.TypeSelected(AccountType.BANK))
        vm.onEvent(AccountEditUiEvent.BalanceChanged("1,000,000"))
        vm.onEvent(AccountEditUiEvent.NegativeChanged(true))
        vm.onEvent(AccountEditUiEvent.Save)

        assertTrue(vm.uiState.value.isDone)
        assertEquals(-1_000_000L, accounts.findById("new-id")!!.initialBalance)
    }

    @Test
    fun emptyBalanceMeansZeroAndBlankNameShowsError() = runTest {
        val vm = viewModel(null)
        vm.onEvent(AccountEditUiEvent.Save)
        assertEquals(listOf(AccountInputError.NameBlank), vm.uiState.value.errors)
        assertFalse(vm.uiState.value.isDone)

        vm.onEvent(AccountEditUiEvent.NameChanged("현금"))
        vm.onEvent(AccountEditUiEvent.Save)
        assertEquals(0L, accounts.findById("new-id")!!.initialBalance)
    }

    @Test
    fun loadsExistingAccount() = runTest {
        accounts.insert(account("a", AccountType.CASH, initialBalance = -3_000))
        val state = viewModel("a").uiState.value

        assertFalse(state.isLoading)
        assertEquals("a", state.name)
        assertEquals("3000", state.balanceText)
        assertTrue(state.isNegative)
        assertEquals(-3_000L, state.currentBalance)
    }

    @Test
    fun deactivatingAccountWithBalanceAsksForConfirmation() = runTest {
        accounts.insert(account("a", initialBalance = 500))
        val vm = viewModel("a")

        vm.onEvent(AccountEditUiEvent.Deactivate)
        assertTrue(vm.uiState.value.confirmDeactivate)
        assertTrue(accounts.findById("a")!!.isActive)

        vm.onEvent(AccountEditUiEvent.DeactivateConfirmed)
        assertFalse(vm.uiState.value.confirmDeactivate)
        assertFalse(accounts.findById("a")!!.isActive)
        assertFalse(vm.uiState.value.isActive)
    }

    @Test
    fun deactivatingZeroBalanceAccountSkipsConfirmation() = runTest {
        accounts.insert(account("a"))
        val vm = viewModel("a")

        vm.onEvent(AccountEditUiEvent.Deactivate)
        assertFalse(vm.uiState.value.confirmDeactivate)
        assertFalse(accounts.findById("a")!!.isActive)
    }

    @Test
    fun missingAccountShowsNotFound() = runTest {
        assertTrue(viewModel("missing").uiState.value.notFound)
    }
}
