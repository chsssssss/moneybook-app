package io.github.chsssssss.moneybook.feature.card.presentation

import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.card.domain.usecase.CardInput
import io.github.chsssssss.moneybook.feature.card.domain.usecase.CardInputError
import io.github.chsssssss.moneybook.feature.card.domain.usecase.GetCardUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.ObserveCardAccountsUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardResult
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SetCardActiveUseCase
import io.github.chsssssss.moneybook.feature.card.presentation.edit.CardEditArgs
import io.github.chsssssss.moneybook.feature.card.presentation.edit.CardEditUiEvent
import io.github.chsssssss.moneybook.feature.card.presentation.edit.CardEditViewModel
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCardRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CardEditViewModelTest {
    private val clock = FixedClock(T0)
    private var seq = 0
    private val accounts = FakeAccountRepository(listOf(account("bank"), account("old", isActive = false)))
    private val cards = FakeCardRepository()
    private val save = SaveCardUseCase(cards, accounts, FakeTransactionRunner(), IdGenerator { "card-${++seq}" }, clock)

    private fun viewModel(cardId: String? = null) = CardEditViewModel(
        CardEditArgs(cardId),
        GetCardUseCase(cards),
        ObserveCardAccountsUseCase(accounts),
        save,
        SetCardActiveUseCase(cards, clock),
    )

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun newCreditCardSavesBillingAndHidesInactiveAccounts() = runTest {
        val vm = viewModel()
        assertEquals(listOf("bank"), vm.uiState.value.accounts.map { it.id })

        vm.onEvent(CardEditUiEvent.NameChanged("가상 카드"))
        vm.onEvent(CardEditUiEvent.AccountSelected("bank"))
        vm.onEvent(CardEditUiEvent.BillingStartChanged("1a3"))
        vm.onEvent(CardEditUiEvent.PaymentDayChanged("125"))
        assertEquals("13", vm.uiState.value.billingStartText)
        assertEquals("12", vm.uiState.value.paymentDayText)
        vm.onEvent(CardEditUiEvent.Save)

        assertTrue(vm.uiState.value.isDone)
        val card = cards.getCards().single()
        assertEquals(CardKind.CREDIT, card.kind)
        assertEquals(13, card.billingCycle?.startDay)
        assertEquals(12, card.billingCycle?.paymentDay)
    }

    @Test
    fun checkCardDropsBillingInputAndRequiresAccount() = runTest {
        val vm = viewModel()
        vm.onEvent(CardEditUiEvent.NameChanged("가상 체크"))
        vm.onEvent(CardEditUiEvent.BillingStartChanged("1"))
        vm.onEvent(CardEditUiEvent.KindSelected(CardKind.CHECK))
        assertFalse(vm.uiState.value.showsBilling)
        vm.onEvent(CardEditUiEvent.Save)

        assertEquals(listOf(CardInputError.LinkedAccountRequired), vm.uiState.value.errors)
        vm.onEvent(CardEditUiEvent.AccountSelected("bank"))
        assertEquals(emptyList(), vm.uiState.value.errors)
        vm.onEvent(CardEditUiEvent.Save)

        assertTrue(vm.uiState.value.isDone)
        assertNull(cards.getCards().single().billingCycle)
    }

    @Test
    fun editLoadsCardLocksKindAndKeepsCurrentInactiveAccount() = runTest {
        val id = assertIs<SaveCardResult.Saved>(save(CardInput(null, "가상 체크", CardKind.CHECK, "bank"))).cardId
        accounts.update(accounts.findById("bank")!!.copy(isActive = false))

        val vm = viewModel(id)
        assertEquals("가상 체크", vm.uiState.value.name)
        assertEquals(listOf("bank"), vm.uiState.value.accounts.map { it.id })
        vm.onEvent(CardEditUiEvent.KindSelected(CardKind.CREDIT))
        assertEquals(CardKind.CHECK, vm.uiState.value.kind)

        vm.onEvent(CardEditUiEvent.Deactivate)
        assertFalse(vm.uiState.value.isActive)
        assertFalse(cards.findById(id)!!.isActive)
    }

    @Test
    fun missingCardShowsNotFound() = runTest {
        assertTrue(viewModel("ghost").uiState.value.notFound)
    }
}
