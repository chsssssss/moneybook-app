package io.github.chsssssss.moneybook.feature.ledger.domain.usecase

import io.github.chsssssss.moneybook.core.model.CategoryIcon
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.feature.ledger.domain.model.DefaultCategory
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class DeleteAndSeedUseCaseTest {
    @Test
    fun deleteBlockedWhileRefundsExist() = runTest {
        val original = expense(PaymentMethod.Account("bank"), 50_000, id = "e1")
        val r = refund(original, 10_000, id = "r1")
        val repo = FakeTransactionRepository(listOf(original, r))
        val delete = DeleteTransactionUseCase(repo, FakeTransactionRunner())
        assertEquals(DeleteTransactionResult.HasRefunds(10_000), delete("e1"))
        assertEquals(DeleteTransactionResult.Deleted, delete("r1"))
        assertEquals(DeleteTransactionResult.Deleted, delete("e1"))
        assertEquals(DeleteTransactionResult.NotFound, delete("e1"))
    }

    @Test
    fun seedsDefaultsOnceWithSortOrderPerType() = runTest {
        val repo = FakeCategoryRepository()
        val seed = EnsureDefaultCategoriesUseCase(repo, { "name-${it.name}" }, FixedClock(T0))
        assertTrue(seed())
        assertFalse(seed())
        val all = repo.getCategories()
        assertEquals(DefaultCategory.entries.size, all.size)
        val food = all.single { it.id == DefaultCategory.EXPENSE_FOOD.id }
        assertEquals("name-EXPENSE_FOOD", food.name)
        assertEquals(0, food.sortOrder)
        assertEquals(CategoryIcon.RESTAURANT, food.icon)
        assertTrue(all.all { it.icon != null }) // 기본 카테고리는 모두 아이콘이 있다
        assertEquals(0, all.single { it.id == DefaultCategory.INCOME_SALARY.id }.sortOrder)
        assertEquals(DefaultCategory.entries.map { it.id }.toSet().size, DefaultCategory.entries.size)
    }

    @Test
    fun noSeedWhenUserHasCategories() = runTest {
        val repo = FakeCategoryRepository(listOf(category("mine", CategoryType.EXPENSE, isActive = false)))
        val seed = EnsureDefaultCategoriesUseCase(repo, { it.name }, FixedClock(T0))
        assertFalse(seed())
        assertEquals(1, repo.count())
    }
}
