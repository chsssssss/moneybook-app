package io.github.chsssssss.moneybook.feature.card.presentation

import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.ExclusionType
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
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformancePolicy
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceBasis
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceTier
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CardCatalog
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogCard
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogDateBasis
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogMetadata
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogPerformance
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogPerformancePeriod
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogSource
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogTier
import io.github.chsssssss.moneybook.feature.catalog.domain.model.ProductStatus
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.GetCatalogCardUseCase
import io.github.chsssssss.moneybook.testing.FakeCatalogRepository
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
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
import kotlinx.datetime.TimeZone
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
    private val save = SaveCardUseCase(cards, accounts, FakeTransactionRunner(), IdGenerator { "card-${++seq}" }, clock, TimeZone.UTC)

    private val catalog = FakeCatalogRepository()

    private fun viewModel(cardId: String? = null, catalogProductId: String? = null) = CardEditViewModel(
        CardEditArgs(cardId, catalogProductId),
        GetCardUseCase(cards),
        ObserveCardAccountsUseCase(accounts),
        save,
        SetCardActiveUseCase(cards, clock, TimeZone.UTC),
        GetCatalogCardUseCase(catalog),
    )

    private fun save() = CardEditUiEvent.Save { "구간 $it" }

    private val product = CatalogCard(
        id = "sample-card-001",
        revision = 1,
        issuerId = "sample",
        issuerName = "샘플카드",
        name = "샘플 생활카드",
        aliases = emptyList(),
        kind = CardKind.CREDIT,
        status = ProductStatus.ACTIVE,
        annualFees = emptyList(),
        performance = CatalogPerformance(
            CatalogPerformancePeriod.PREVIOUS_CALENDAR_MONTH,
            CatalogDateBasis.APPROVAL_DATE,
            listOf(CatalogTier(300_000, null), CatalogTier(600_000, null)),
            listOf("TAX", "FUTURE_TAG"),
        ),
        benefits = emptyList(),
        effectiveFrom = LocalDate(2026, 11, 15),
        verifiedAt = LocalDate(2026, 12, 16),
        sourceUrl = null,
        notes = "가상 상품",
    )

    private suspend fun storeCatalog(vararg cards: CatalogCard) =
        catalog.saveCatalog(CardCatalog(1, 1, cards.toList()), CatalogMetadata(1, 1, null, CatalogSource.BUNDLED, null))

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
        vm.onEvent(save())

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
        vm.onEvent(save())

        assertEquals(listOf(CardInputError.LinkedAccountRequired), vm.uiState.value.errors)
        vm.onEvent(CardEditUiEvent.AccountSelected("bank"))
        assertEquals(emptyList(), vm.uiState.value.errors)
        vm.onEvent(save())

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

    @Test
    fun catalogProductPrefillsAndSavesPolicyWithCard() = runTest {
        storeCatalog(product, product.copy(id = "sample-check", kind = CardKind.CHECK, performance = null))
        val vm = viewModel(catalogProductId = product.id)
        assertEquals("샘플 생활카드", vm.uiState.value.name)
        assertFalse(vm.uiState.value.canChangeKind)
        vm.onEvent(CardEditUiEvent.KindSelected(CardKind.CHECK))
        assertEquals(CardKind.CREDIT, vm.uiState.value.kind)

        vm.onEvent(CardEditUiEvent.NameChanged("내 생활카드"))
        vm.onEvent(save())

        assertTrue(vm.uiState.value.isDone)
        val card = cards.getCards().single()
        assertEquals("내 생활카드", card.name)
        assertEquals(product.id, card.catalogCardId)
        assertEquals(
            listOf(
                CardPerformancePolicy(
                    effectiveFrom = YearMonth(2026, 11),
                    basis = PerformanceBasis.APPROVAL_DATE_CALENDAR_MONTH,
                    tiers = listOf(PerformanceTier(300_000, "구간 1"), PerformanceTier(600_000, "구간 2")),
                    excludedTypes = setOf(ExclusionType.TAX), // 모르는 이름은 건너뜀
                ),
            ),
            cards.policiesOf(card.id),
        )
    }

    @Test
    fun catalogProductWithoutPerformanceRegistersWithoutPolicy() = runTest {
        storeCatalog(product.copy(id = "sample-check", kind = CardKind.CHECK, performance = null))
        val vm = viewModel(catalogProductId = "sample-check")
        vm.onEvent(CardEditUiEvent.AccountSelected("bank"))
        vm.onEvent(save())

        val card = cards.getCards().single()
        assertEquals(CardKind.CHECK, card.kind)
        assertEquals(emptyList(), cards.policiesOf(card.id))
    }

    @Test
    fun missingCatalogProductShowsNotFound() = runTest {
        assertTrue(viewModel(catalogProductId = "ghost").uiState.value.notFound)
    }

    @Test
    fun autoPaymentNeedsAccountAndBothDays() = runTest {
        val vm = viewModel()
        vm.onEvent(CardEditUiEvent.NameChanged("가상 카드"))
        assertTrue(vm.uiState.value.autoPayment)
        assertFalse(vm.uiState.value.canAutoPay)

        vm.onEvent(CardEditUiEvent.AccountSelected("bank"))
        vm.onEvent(CardEditUiEvent.BillingStartChanged("1"))
        assertFalse(vm.uiState.value.canAutoPay)
        vm.onEvent(CardEditUiEvent.PaymentDayChanged("14"))
        assertTrue(vm.uiState.value.canAutoPay)

        vm.onEvent(CardEditUiEvent.KindSelected(CardKind.CHECK))
        assertFalse(vm.uiState.value.canAutoPay)
    }

    @Test
    fun savesAndReloadsAutoPaymentSwitch() = runTest {
        val vm = viewModel()
        vm.onEvent(CardEditUiEvent.NameChanged("가상 카드"))
        vm.onEvent(CardEditUiEvent.AccountSelected("bank"))
        vm.onEvent(CardEditUiEvent.BillingStartChanged("1"))
        vm.onEvent(CardEditUiEvent.PaymentDayChanged("14"))
        vm.onEvent(CardEditUiEvent.AutoPaymentToggled(false))
        vm.onEvent(save())

        val card = cards.getCards().single()
        assertFalse(card.autoPayment)
        assertNull(card.autoPaidThrough)
        assertFalse(viewModel(card.id).uiState.value.autoPayment)
    }
}
