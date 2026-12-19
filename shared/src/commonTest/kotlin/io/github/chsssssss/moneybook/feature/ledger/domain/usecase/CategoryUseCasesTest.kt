package io.github.chsssssss.moneybook.feature.ledger.domain.usecase

import io.github.chsssssss.moneybook.core.model.CategoryIcon
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class CategoryUseCasesTest {
    private val clock = FixedClock(T0)
    private val runner = FakeTransactionRunner()
    private val repository = FakeCategoryRepository(
        listOf(
            category("food", CategoryType.EXPENSE).copy(name = "식비", sortOrder = 0),
            category("cafe", CategoryType.EXPENSE).copy(name = "카페", sortOrder = 1),
            category("shop", CategoryType.EXPENSE).copy(name = "쇼핑", sortOrder = 2),
            category("salary", CategoryType.INCOME).copy(name = "급여", sortOrder = 0),
        ),
    )
    private var seq = 0
    private val save = SaveCategoryUseCase(repository, { "cat-${++seq}" }, clock, runner)
    private val setActive = SetCategoryActiveUseCase(repository, clock, runner)
    private val move = MoveCategoryUseCase(repository, clock, runner)
    private val observe = ObserveCategoriesUseCase(repository)

    private suspend fun expenseOrder() = observe().first().filter { it.type == CategoryType.EXPENSE }.map { it.id }

    @Test
    fun addAppendsToEndOfItsTypeWithTrimmedName() = runTest {
        assertEquals(SaveCategoryResult.Saved("cat-1"), save(CategoryInput(null, "  구독 ", CategoryType.EXPENSE)))
        val added = repository.findOrNull("cat-1")
        assertEquals("구독", added.name)
        assertEquals(3, added.sortOrder)
        assertTrue(added.isActive)

        save(CategoryInput(null, "부업", CategoryType.INCOME))
        assertEquals(1, repository.findOrNull("cat-2").sortOrder)
    }

    @Test
    fun invalidNamesAreRejected() = runTest {
        assertEquals(SaveCategoryResult.Invalid(CategoryInputError.NameBlank), save(CategoryInput(null, " ", CategoryType.EXPENSE)))
        assertEquals(
            SaveCategoryResult.Invalid(CategoryInputError.NameTooLong),
            save(CategoryInput(null, "가".repeat(SaveCategoryUseCase.MAX_NAME_LENGTH + 1), CategoryType.EXPENSE)),
        )
        assertEquals(
            SaveCategoryResult.Invalid(CategoryInputError.DuplicateName),
            save(CategoryInput(null, " 식비", CategoryType.EXPENSE)),
        )
        // 다른 유형에는 같은 이름을 쓸 수 있다.
        assertEquals(SaveCategoryResult.Saved("cat-1"), save(CategoryInput(null, "식비", CategoryType.INCOME)))
    }

    @Test
    fun renameKeepsTypeAndAllowsSameName() = runTest {
        clock.current = T0 + 1.hours
        assertEquals(SaveCategoryResult.Saved("food"), save(CategoryInput("food", "밥", CategoryType.INCOME)))
        val renamed = repository.findOrNull("food")
        assertEquals("밥", renamed.name)
        assertEquals(CategoryType.EXPENSE, renamed.type)
        assertEquals(T0 + 1.hours, renamed.updatedAt)

        assertEquals(SaveCategoryResult.Saved("cafe"), save(CategoryInput("cafe", "카페", CategoryType.EXPENSE)))
        assertEquals(SaveCategoryResult.NotFound, save(CategoryInput("missing", "x", CategoryType.EXPENSE)))
    }

    @Test
    fun iconIsSavedOnAddAndChangedOnEdit() = runTest {
        save(CategoryInput(null, "반려동물", CategoryType.EXPENSE, CategoryIcon.PET))
        assertEquals(CategoryIcon.PET, repository.findOrNull("cat-1").icon)

        clock.current = T0 + 1.hours
        // 이름은 그대로 두고 아이콘만 바꿔도 저장된다
        assertEquals(SaveCategoryResult.Saved("food"), save(CategoryInput("food", "식비", CategoryType.EXPENSE, CategoryIcon.RESTAURANT)))
        val food = repository.findOrNull("food")
        assertEquals(CategoryIcon.RESTAURANT, food.icon)
        assertEquals(T0 + 1.hours, food.updatedAt)
    }

    @Test
    fun deactivateKeepsRowAndBlocksLastActiveOfType() = runTest {
        assertEquals(SetCategoryActiveResult.Updated, setActive("food", false))
        assertFalse(repository.findOrNull("food").isActive)
        assertEquals(4, repository.getCategories().size)

        assertEquals(SetCategoryActiveResult.LastActive, setActive("salary", false))
        assertTrue(repository.findOrNull("salary").isActive)

        assertEquals(SetCategoryActiveResult.Updated, setActive("food", true))
        assertEquals(SetCategoryActiveResult.NotFound, setActive("missing", false))
    }

    @Test
    fun moveSwapsWithinTypeAndRenumbersInOneTransaction() = runTest {
        assertTrue(move("shop", MoveDirection.UP))
        assertEquals(listOf("food", "shop", "cafe"), expenseOrder())
        assertEquals(1, runner.calls)

        assertTrue(move("food", MoveDirection.DOWN))
        assertEquals(listOf("shop", "food", "cafe"), expenseOrder())

        assertFalse(move("shop", MoveDirection.UP))
        assertFalse(move("cafe", MoveDirection.DOWN))
        assertFalse(move("salary", MoveDirection.UP))
        assertEquals(listOf(0, 1, 2), observe().first().filter { it.type == CategoryType.EXPENSE }.map { it.sortOrder })
    }

    @Test
    fun moveRepairsDuplicateSortOrders() = runTest {
        val dup = FakeCategoryRepository(
            listOf(
                category("a", CategoryType.EXPENSE).copy(sortOrder = 0, createdAt = T0),
                category("b", CategoryType.EXPENSE).copy(sortOrder = 0, createdAt = T0 + 1.hours),
            ),
        )
        assertTrue(MoveCategoryUseCase(dup, clock, runner)("b", MoveDirection.UP))
        assertEquals(listOf("b", "a"), ObserveCategoriesUseCase(dup)().first().map { it.id })
    }

    private suspend fun FakeCategoryRepository.findOrNull(id: String) = getCategories().first { it.id == id }
}
