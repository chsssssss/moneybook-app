package io.github.chsssssss.moneybook.feature.asset.domain.usecase

import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.test.runTest

class AccountUseCasesTest {
    private val clock = FixedClock(T0)
    private var seq = 0
    private val repository = FakeAccountRepository()
    private val save = SaveAccountUseCase(repository, { "acc-${++seq}" }, clock)
    private val setActive = SetAccountActiveUseCase(repository, clock)

    @Test
    fun newAccountGetsIdTrimmedNameNextSortOrderAndTimestamps() = runTest {
        repository.insert(account("existing").copy(sortOrder = 4))

        val result = save(AccountInput(id = null, name = "  생활비 통장 ", type = AccountType.BANK, initialBalance = -50_000))

        assertEquals(SaveAccountResult.Saved("acc-1"), result)
        val saved = repository.findById("acc-1")!!
        assertEquals("생활비 통장", saved.name)
        assertEquals(-50_000L, saved.initialBalance)
        assertEquals(5, saved.sortOrder)
        assertTrue(saved.isActive)
        assertEquals(T0, saved.createdAt)
        assertEquals(T0, saved.updatedAt)
    }

    @Test
    fun firstAccountStartsAtSortOrderZero() = runTest {
        save(AccountInput(null, "현금", AccountType.CASH, 0))
        assertEquals(0, repository.findById("acc-1")!!.sortOrder)
    }

    @Test
    fun blankOrTooLongNameIsRejected() = runTest {
        assertEquals(
            SaveAccountResult.Invalid(listOf(AccountInputError.NameBlank)),
            save(AccountInput(null, "   ", AccountType.CASH, 0)),
        )
        val tooLong = "가".repeat(AccountInputValidator.MAX_NAME_LENGTH + 1)
        assertEquals(
            SaveAccountResult.Invalid(listOf(AccountInputError.NameTooLong)),
            save(AccountInput(null, tooLong, AccountType.CASH, 0)),
        )
        assertIs<SaveAccountResult.Saved>(
            save(AccountInput(null, "가".repeat(AccountInputValidator.MAX_NAME_LENGTH), AccountType.CASH, 0)),
        )
        assertEquals(1, repository.getAccounts().size)
    }

    @Test
    fun editKeepsActiveSortOrderAndCreatedAt() = runTest {
        repository.insert(account("a", AccountType.BANK, initialBalance = 100, isActive = false).copy(sortOrder = 3))
        clock.current = T0 + 1.hours

        val result = save(AccountInput("a", "새 이름", AccountType.CASH, 200))

        assertEquals(SaveAccountResult.Saved("a"), result)
        val edited = repository.findById("a")!!
        assertEquals("새 이름", edited.name)
        assertEquals(AccountType.CASH, edited.type)
        assertEquals(200L, edited.initialBalance)
        assertFalse(edited.isActive)
        assertEquals(3, edited.sortOrder)
        assertEquals(T0, edited.createdAt)
        assertEquals(T0 + 1.hours, edited.updatedAt)
    }

    @Test
    fun editingMissingAccountReturnsNotFound() = runTest {
        assertEquals(SaveAccountResult.NotFound, save(AccountInput("missing", "x", AccountType.CASH, 0)))
    }

    @Test
    fun deactivateAndReactivateWithoutDeleting() = runTest {
        repository.insert(account("a"))
        clock.current = T0 + 2.hours

        assertTrue(setActive("a", active = false))
        assertFalse(repository.findById("a")!!.isActive)
        assertEquals(T0 + 2.hours, repository.findById("a")!!.updatedAt)

        assertTrue(setActive("a", active = true))
        assertTrue(repository.findById("a")!!.isActive)
        assertFalse(setActive("missing", active = false))
    }
}
