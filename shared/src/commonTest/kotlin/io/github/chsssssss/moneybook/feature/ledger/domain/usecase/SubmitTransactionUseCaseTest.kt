package io.github.chsssssss.moneybook.feature.ledger.domain.usecase

import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionForm
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionFormField
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.DAY
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.test.runTest

class SubmitTransactionUseCaseTest {
    private val clock = FixedClock(T0)
    private val transactions = FakeTransactionRepository()
    private val accounts = FakeAccountRepository(listOf(account("bank"), account("cash")))
    private val categories = FakeCategoryRepository(
        listOf(category("salary", CategoryType.INCOME), category("food", CategoryType.EXPENSE)),
    )
    private var seq = 0
    private val submit = SubmitTransactionUseCase(
        transactions = transactions,
        save = SaveTransactionUseCase(transactions, accounts, categories, FakeTransactionRunner()),
        idGenerator = { "tx-${++seq}" },
        clock = clock,
    )

    @Test
    fun newExpenseIsSavedWithAccountPaymentTrimmedTextAndTimestamps() = runTest {
        val result = submit(null, TransactionForm.Expense(12_000, DAY, "bank", "food", " 점심 ", " 회사 근처 "))

        assertEquals(SubmitTransactionResult.Saved("tx-1"), result)
        val saved = transactions.findById("tx-1") as Transaction.Expense
        assertEquals(PaymentMethod.Account("bank"), saved.payment)
        assertEquals("점심", saved.description)
        assertEquals("회사 근처", saved.memo)
        assertEquals(T0, saved.createdAt)
        assertEquals(T0, saved.updatedAt)
    }

    @Test
    fun missingFieldsAreReportedWithoutSaving() = runTest {
        assertEquals(
            SubmitTransactionResult.Missing(setOf(TransactionFormField.AMOUNT, TransactionFormField.ACCOUNT, TransactionFormField.CATEGORY)),
            submit(null, TransactionForm.Expense(0, DAY, null, null)),
        )
        assertEquals(
            SubmitTransactionResult.Missing(setOf(TransactionFormField.TO_ACCOUNT)),
            submit(null, TransactionForm.Transfer(100, DAY, "bank", null)),
        )
        assertEquals(0, transactions.state.value.size)
    }

    @Test
    fun validatorErrorsArePassedThrough() = runTest {
        val result = submit(null, TransactionForm.Transfer(100, DAY, "bank", "bank"))
        assertEquals(SubmitTransactionResult.Invalid(listOf(TransactionValidationError.SameTransferAccounts)), result)
    }

    @Test
    fun editKeepsCreatedAtAndUpdatesUpdatedAt() = runTest {
        transactions.insert(income("bank", 1_000, id = "in-1"))
        clock.current = T0 + 3.hours

        val result = submit("in-1", TransactionForm.Income(2_000, DAY, "cash", "salary"))

        assertEquals(SubmitTransactionResult.Saved("in-1"), result)
        val saved = transactions.findById("in-1") as Transaction.Income
        assertEquals(2_000L, saved.amount)
        assertEquals("cash", saved.accountId)
        assertEquals(T0, saved.createdAt)
        assertEquals(T0 + 3.hours, saved.updatedAt)
    }

    @Test
    fun editingMissingTransactionReturnsNotFound() = runTest {
        assertEquals(SubmitTransactionResult.NotFound, submit("missing", TransactionForm.Income(1, DAY, "bank", "salary")))
    }

    @Test
    fun changingTypeOnEditIsValidatedAsNewType() = runTest {
        transactions.insert(income("bank", 1_000, id = "x"))
        val result = submit("x", TransactionForm.Expense(1_000, DAY, "bank", "food"))
        assertEquals(SubmitTransactionResult.Saved("x"), result)
        assertIs<Transaction.Expense>(transactions.findById("x"))
    }

    @Test
    fun refundCopiesPaymentAndCategoryFromOriginalAndRespectsLimit() = runTest {
        transactions.insert(expense(PaymentMethod.Account("cash"), 10_000, id = "ex-1", categoryId = "food"))

        assertEquals(SubmitTransactionResult.Saved("tx-1"), submit(null, TransactionForm.Refund(4_000, DAY, "ex-1")))
        val refund = transactions.findById("tx-1") as Transaction.Refund
        assertEquals(PaymentMethod.Account("cash"), refund.payment)
        assertEquals("food", refund.categoryId)
        assertEquals("ex-1", refund.originalTransactionId)

        assertEquals(
            SubmitTransactionResult.Invalid(listOf(TransactionValidationError.RefundExceedsOriginal(6_000))),
            submit(null, TransactionForm.Refund(6_001, DAY, "ex-1")),
        )
    }

    @Test
    fun refundOfNonExpenseOrMissingOriginalIsRejected() = runTest {
        transactions.insert(income("bank", 1_000, id = "in-1"))
        assertEquals(
            SubmitTransactionResult.Invalid(listOf(TransactionValidationError.RefundTargetNotExpense)),
            submit(null, TransactionForm.Refund(100, DAY, "in-1")),
        )
        assertEquals(SubmitTransactionResult.NotFound, submit(null, TransactionForm.Refund(100, DAY, "missing")))
    }

    @Test
    fun inactiveAccountRejectedForNewButKeptOnEdit() = runTest {
        transactions.insert(expense(PaymentMethod.Account("old"), 500, id = "ex-old", categoryId = "food"))
        accounts.insert(account("old", isActive = false))

        assertEquals(
            SubmitTransactionResult.Invalid(listOf(TransactionValidationError.AccountInactive("old"))),
            submit(null, TransactionForm.Expense(500, DAY, "old", "food")),
        )
        assertEquals(SubmitTransactionResult.Saved("ex-old"), submit("ex-old", TransactionForm.Expense(700, DAY, "old", "food")))
    }
}
