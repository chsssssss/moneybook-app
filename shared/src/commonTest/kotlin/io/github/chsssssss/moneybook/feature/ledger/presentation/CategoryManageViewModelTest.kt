package io.github.chsssssss.moneybook.feature.ledger.presentation

import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.CategoryInputError
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.MoveCategoryUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveCategoriesUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveCategoryUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SetCategoryActiveUseCase
import io.github.chsssssss.moneybook.feature.ledger.presentation.category.CategoryManageUiEvent
import io.github.chsssssss.moneybook.feature.ledger.presentation.category.CategoryManageViewModel
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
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

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryManageViewModelTest {
    private val clock = FixedClock(T0)
    private val runner = FakeTransactionRunner()
    private val repository = FakeCategoryRepository(
        listOf(
            category("food", CategoryType.EXPENSE).copy(name = "식비", sortOrder = 0),
            category("salary", CategoryType.INCOME).copy(name = "급여", sortOrder = 0),
        ),
    )

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel() = CategoryManageViewModel(
        ObserveCategoriesUseCase(repository),
        SaveCategoryUseCase(repository, { "new" }, clock, runner),
        SetCategoryActiveUseCase(repository, clock, runner),
        MoveCategoryUseCase(repository, clock, runner),
    ).also { vm -> backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} } }

    @Test
    fun showsCategoriesOfSelectedType() = runTest {
        val vm = viewModel()
        assertEquals(listOf("food"), vm.uiState.value.categories.map { it.id })
        vm.onEvent(CategoryManageUiEvent.TypeSelected(CategoryType.INCOME))
        assertEquals(listOf("salary"), vm.uiState.value.categories.map { it.id })
    }

    @Test
    fun addCategoryThroughEditorForSelectedType() = runTest {
        val vm = viewModel()
        vm.onEvent(CategoryManageUiEvent.TypeSelected(CategoryType.INCOME))
        vm.onEvent(CategoryManageUiEvent.AddClicked)
        vm.onEvent(CategoryManageUiEvent.NameChanged("급여"))
        vm.onEvent(CategoryManageUiEvent.EditorSave)
        assertEquals(CategoryInputError.DuplicateName, vm.uiState.value.editor?.error)

        vm.onEvent(CategoryManageUiEvent.NameChanged("부수입"))
        vm.onEvent(CategoryManageUiEvent.EditorSave)
        assertNull(vm.uiState.value.editor)
        assertEquals(listOf("salary", "new"), vm.uiState.value.categories.map { it.id })
        assertEquals(CategoryType.INCOME, repository.getCategories().first { it.id == "new" }.type)
    }

    @Test
    fun turningOffLastActiveCategoryShowsMessage() = runTest {
        val vm = viewModel()
        vm.onEvent(CategoryManageUiEvent.ActiveToggled("food", false))
        assertTrue(vm.uiState.value.showLastActiveMessage)
        assertTrue(vm.uiState.value.categories.single().isActive)
        vm.onEvent(CategoryManageUiEvent.MessageDismissed)
        assertEquals(false, vm.uiState.value.showLastActiveMessage)
    }
}
