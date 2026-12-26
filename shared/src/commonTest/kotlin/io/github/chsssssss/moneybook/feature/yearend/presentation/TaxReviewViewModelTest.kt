package io.github.chsssssss.moneybook.feature.yearend.presentation

import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeGuess
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.ObserveTaxPurposeReaderUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.ObserveTaxReviewUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.SaveTaxReviewUseCase
import io.github.chsssssss.moneybook.feature.yearend.presentation.review.TaxReviewArgs
import io.github.chsssssss.moneybook.feature.yearend.presentation.review.TaxReviewUiEvent
import io.github.chsssssss.moneybook.feature.yearend.presentation.review.TaxReviewViewModel
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FakeYearEndTaxRepository
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class TaxReviewViewModelTest {
    private val card = PaymentMethod.CreditCard("visa")
    private val transactions = FakeTransactionRepository()
    private val yearEndTax = FakeYearEndTaxRepository(rules = mapOf("culture" to TaxTreatment.CULTURE))
    private val now = T0 + 1.hours

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun add(
        id: String,
        description: String,
        payment: PaymentMethod = card,
        day: Int = 1,
        year: Int = 2026,
        categoryId: String = "food",
        treatment: TaxTreatment = TaxTreatment.AUTO,
    ) = expense(payment, 1_000, LocalDate(year, 12, day), categoryId, id).copy(description = description, taxTreatment = treatment)
        .also { transactions.insert(it) }

    private fun viewModel() = TaxReviewViewModel(
        TaxReviewArgs(2026),
        ObserveTaxReviewUseCase(transactions, ObserveTaxPurposeReaderUseCase(transactions, yearEndTax)),
        FakeCategoryRepository(listOf(category("food", CategoryType.EXPENSE))),
        SaveTaxReviewUseCase(transactions, FakeTransactionRunner(), FixedClock(now)),
    )

    private suspend fun taxOf(id: String) = (transactions.findById(id) as Transaction.Expense).taxTreatment

    @Test
    fun onlyUndecidedCardExpensesOfTheYearAreListed() = runTest {
        add("market", "중앙시장", day = 3)
        add("book", "교보문고", day = 2)
        add("lunch", "점심")
        add("cash", "중앙시장", payment = PaymentMethod.Account("cash"))
        add("linked", "교보문고", categoryId = "culture")
        add("picked", "헬스장", treatment = TaxTreatment.GENERAL)
        add("old", "중앙시장", year = 2025)

        val rows = viewModel().uiState.value.rows
        assertEquals(listOf(listOf("market"), listOf("book")), rows.map { it.group.transactionIds })
        assertEquals(TaxPurposeGuess.Unsure(TaxTreatment.TRADITIONAL_MARKET), rows[0].group.guess)
        assertEquals(TaxTreatment.CULTURE, rows[1].selected)
    }

    @Test
    fun sameDescriptionIsOneGroupAndSavedTogetherWithRefunds() = runTest {
        val first = add("a", "중앙시장", day = 1)
        add("b", "중앙 시장", day = 5)
        transactions.insert(refund(first, 300, id = "r"))
        val vm = viewModel()
        val row = vm.uiState.value.rows.single()
        assertEquals(LocalDate(2026, 12, 5), row.group.latestDate)
        assertEquals(2_000L, row.group.totalAmount)
        assertEquals(2, vm.uiState.value.savableCount)

        vm.onEvent(TaxReviewUiEvent.Save)
        assertTrue(vm.uiState.value.isDone)
        assertEquals(TaxTreatment.TRADITIONAL_MARKET, taxOf("a"))
        assertEquals(TaxTreatment.TRADITIONAL_MARKET, taxOf("b"))
        assertEquals(TaxTreatment.TRADITIONAL_MARKET, (transactions.findById("r") as Transaction.Refund).taxTreatment)
        assertEquals(now, transactions.findById("a")?.updatedAt)
        assertTrue(viewModel().uiState.value.rows.isEmpty())
    }

    @Test
    fun generalAnswerIsNotAskedAgainAndLaterStays() = runTest {
        add("market", "중앙시장", day = 3)
        add("gym", "헬스장", day = 2)
        val vm = viewModel()
        vm.onEvent(TaxReviewUiEvent.Selected(0, TaxTreatment.GENERAL))
        vm.onEvent(TaxReviewUiEvent.Selected(1, null))
        assertEquals(1, vm.uiState.value.savableCount)
        vm.onEvent(TaxReviewUiEvent.Save)

        assertEquals(TaxTreatment.GENERAL, taxOf("market"))
        assertEquals(TaxTreatment.AUTO, taxOf("gym"))
        add("market2", "중앙시장", day = 9) // 다음에 적은 같은 내용도 묻지 않는다
        assertEquals(listOf(listOf("gym")), viewModel().uiState.value.rows.map { it.group.transactionIds })
    }

    @Test
    fun choicesSurviveListRefreshAndNothingSelectedCannotSave() = runTest {
        add("market", "중앙시장", day = 3)
        val vm = viewModel()
        vm.onEvent(TaxReviewUiEvent.Selected(0, null))
        add("gym", "헬스장", day = 9)
        assertEquals(listOf(TaxTreatment.GENERAL, null), vm.uiState.value.rows.map { it.selected })
        vm.onEvent(TaxReviewUiEvent.Selected(0, null))
        vm.onEvent(TaxReviewUiEvent.Save)
        assertEquals(false, vm.uiState.value.isDone)
    }
}
