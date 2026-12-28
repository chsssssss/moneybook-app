package io.github.chsssssss.moneybook.feature.catalog

import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CardCatalog
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogCard
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogMetadata
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogSource
import io.github.chsssssss.moneybook.feature.catalog.domain.model.ProductStatus
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.ObserveCatalogSearchAvailableUseCase
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.SearchCatalogUseCase
import io.github.chsssssss.moneybook.feature.catalog.presentation.CatalogSearchUiEvent
import io.github.chsssssss.moneybook.feature.catalog.presentation.CatalogSearchViewModel
import io.github.chsssssss.moneybook.testing.FakeCatalogRepository
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogSearchViewModelTest {
    private val repository = FakeCatalogRepository()

    private fun card(id: String, name: String, aliases: List<String> = emptyList(), issuer: String = "샘플카드") = CatalogCard(
        id = id, revision = 1, issuerId = "sample", issuerName = issuer, name = name, aliases = aliases,
        kind = CardKind.CREDIT, status = ProductStatus.ACTIVE, annualFees = emptyList(), performance = null,
        benefits = emptyList(), effectiveFrom = LocalDate(2026, 12, 1), verifiedAt = LocalDate(2026, 12, 16),
        sourceUrl = null, notes = "가상 상품",
    )

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun searchFiltersByNameAliasAndIssuerIgnoringCaseAndSpaces() = runTest {
        repository.saveCatalog(
            CardCatalog(
                1,
                1,
                listOf(card("test-a", "샘플 생활카드", listOf("Sample Life")), card("test-b", "가상 여행카드", issuer = "가상은행")),
            ),
            CatalogMetadata(1, 1, null, CatalogSource.BUNDLED, null),
        )
        val vm = CatalogSearchViewModel(SearchCatalogUseCase(repository))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertEquals(listOf("test-a", "test-b"), vm.uiState.value.products.map { it.id })
        vm.onEvent(CatalogSearchUiEvent.QueryChanged("samplelife"))
        assertEquals(listOf("test-a"), vm.uiState.value.products.map { it.id })
        vm.onEvent(CatalogSearchUiEvent.QueryChanged("가상 은행"))
        assertEquals(listOf("test-b"), vm.uiState.value.products.map { it.id })
        vm.onEvent(CatalogSearchUiEvent.QueryChanged("없는카드"))
        assertEquals(emptyList(), vm.uiState.value.products)
        assertEquals("없는카드", vm.uiState.value.query)
    }

    @Test
    fun sampleProductsAreHiddenAndSearchIsUnavailableUntilRealProductExists() = runTest {
        val metadata = CatalogMetadata(1, 1, null, CatalogSource.BUNDLED, null)
        val search = SearchCatalogUseCase(repository)
        val available = ObserveCatalogSearchAvailableUseCase(search)
        assertEquals(false, available().first())

        repository.saveCatalog(CardCatalog(1, 1, listOf(card("sample-a", "샘플 생활카드"))), metadata)
        assertEquals(emptyList(), search("").first())
        assertEquals(false, available().first())

        repository.saveCatalog(CardCatalog(1, 2, listOf(card("sample-a", "샘플 생활카드"), card("test-b", "가상 여행카드"))), metadata)
        assertEquals(listOf("test-b"), search("").first().map { it.id })
        assertEquals(true, available().first())
    }
}
