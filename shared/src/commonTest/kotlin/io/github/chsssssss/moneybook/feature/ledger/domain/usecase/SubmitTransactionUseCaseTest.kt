package io.github.chsssssss.moneybook.feature.ledger.domain.usecase

import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.ExclusionType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.PerformanceOverride
import io.github.chsssssss.moneybook.core.model.PerformanceTag
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionForm
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionFormField
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakePaymentCardSource
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.DAY
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.test.runTest

class SubmitTransactionUseCaseTest {
    private val clock = FixedClock(T0)
    private val transactions = FakeTransactionRepository()
    private val accounts = FakeAccountRepository(listOf(account("bank"), account("cash")))
    private val categories = FakeCategoryRepository(
        listOf(category("salary", CategoryType.INCOME), category("food", CategoryType.EXPENSE)),
    )
    private val cards = FakePaymentCardSource(
        listOf(FakePaymentCardSource.credit("visa"), FakePaymentCardSource.check("debit", linkedAccountId = "bank")),
    )
    private var seq = 0
    private val submit = SubmitTransactionUseCase(
        transactions = transactions,
        save = SaveTransactionUseCase(transactions, accounts, categories, FakeTransactionRunner()) { cards.refs() },
        idGenerator = { "tx-${++seq}" },
        clock = clock,
        cards = cards,
    )
    private val tag = PerformanceTag(PerformanceOverride.AUTO, setOf(ExclusionType.TAX))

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
    fun excludedFlagIsSavedAndRefundsFollowTheirExpense() = runTest {
        assertEquals(
            SubmitTransactionResult.Saved("tx-1"),
            submit(null, TransactionForm.Expense(10_000, DAY, "bank", "food", excludedFromStats = true)),
        )
        assertTrue((transactions.findById("tx-1") as Transaction.Expense).excludedFromStats)

        // 새 환불은 원거래의 표시를 복사한다
        assertEquals(SubmitTransactionResult.Saved("tx-2"), submit(null, TransactionForm.Refund(3_000, DAY, "tx-1")))
        assertTrue((transactions.findById("tx-2") as Transaction.Refund).excludedFromStats)

        // 지출의 표시를 끄면 연결된 환불도 함께 꺼진다
        assertEquals(
            SubmitTransactionResult.Saved("tx-1"),
            submit("tx-1", TransactionForm.Expense(10_000, DAY, "bank", "food", excludedFromStats = false)),
        )
        assertFalse((transactions.findById("tx-1") as Transaction.Expense).excludedFromStats)
        assertFalse((transactions.findById("tx-2") as Transaction.Refund).excludedFromStats)

        assertEquals(
            SubmitTransactionResult.Saved("tx-3"),
            submit(null, TransactionForm.Income(5_000, DAY, "bank", "salary", excludedFromStats = true)),
        )
        assertTrue((transactions.findById("tx-3") as Transaction.Income).excludedFromStats)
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

    @Test
    fun creditCardExpenseSavesCardPaymentAndTag() = runTest {
        val result = submit(null, TransactionForm.Expense(30_000, DAY, accountId = null, categoryId = "food", cardId = "visa", tag = tag))

        assertEquals(SubmitTransactionResult.Saved("tx-1"), result)
        assertEquals(PaymentMethod.CreditCard("visa"), (transactions.findById("tx-1") as Transaction.Expense).payment)
        assertEquals(tag, transactions.findPerformanceTag("tx-1"))
    }

    @Test
    fun checkCardExpenseCopiesLinkedAccountAndKeepsItOnEdit() = runTest {
        submit(null, TransactionForm.Expense(5_000, DAY, accountId = "cash", categoryId = "food", cardId = "debit"))
        assertEquals(PaymentMethod.CheckCard("debit", "bank"), (transactions.findById("tx-1") as Transaction.Expense).payment)

        // 연결 계좌를 바꿔도 이미 저장한 거래의 계좌는 그대로(C6).
        cards.state.value = listOf(FakePaymentCardSource.check("debit", linkedAccountId = "cash"))
        submit("tx-1", TransactionForm.Expense(6_000, DAY, accountId = null, categoryId = "food", cardId = "debit"))
        assertEquals(PaymentMethod.CheckCard("debit", "bank"), (transactions.findById("tx-1") as Transaction.Expense).payment)
    }

    @Test
    fun switchingCardExpenseToAccountClearsTag() = runTest {
        submit(null, TransactionForm.Expense(5_000, DAY, accountId = null, categoryId = "food", cardId = "visa", tag = tag))
        submit("tx-1", TransactionForm.Expense(5_000, DAY, accountId = "cash", categoryId = "food"))

        assertEquals(PaymentMethod.Account("cash"), (transactions.findById("tx-1") as Transaction.Expense).payment)
        assertEquals(PerformanceTag.None, transactions.findPerformanceTag("tx-1"))
    }

    @Test
    fun unknownCardIsRejected() = runTest {
        assertEquals(
            SubmitTransactionResult.Invalid(listOf(TransactionValidationError.CardNotFound("nope"))),
            submit(null, TransactionForm.Expense(1_000, DAY, accountId = null, categoryId = "food", cardId = "nope")),
        )
        assertEquals(0, transactions.state.value.size)
    }

    @Test
    fun cardIdSatisfiesPaymentField() = runTest {
        assertEquals(
            SubmitTransactionResult.Missing(setOf(TransactionFormField.CATEGORY)),
            submit(null, TransactionForm.Expense(1_000, DAY, accountId = null, categoryId = null, cardId = "visa")),
        )
    }

    @Test
    fun cardPaymentIsSavedAndEditedKeepingCreatedAt() = runTest {
        assertEquals(SubmitTransactionResult.Saved("tx-1"), submit(null, TransactionForm.CardPayment(50_000, DAY, "bank", "visa", " 12월 ")))
        val saved = assertIs<Transaction.CardPayment>(transactions.findById("tx-1"))
        assertEquals("bank" to "visa", saved.accountId to saved.cardId)
        assertEquals("12월", saved.description)

        clock.current += 1.hours
        submit("tx-1", TransactionForm.CardPayment(40_000, DAY, "cash", "visa"))
        val edited = assertIs<Transaction.CardPayment>(transactions.findById("tx-1"))
        assertEquals(40_000L, edited.amount)
        assertEquals("cash", edited.accountId)
        assertEquals(T0, edited.createdAt)
        assertEquals(T0 + 1.hours, edited.updatedAt)
    }

    @Test
    fun cardPaymentNeedsAmountAccountAndCreditCard() = runTest {
        assertEquals(
            SubmitTransactionResult.Missing(setOf(TransactionFormField.AMOUNT, TransactionFormField.ACCOUNT)),
            submit(null, TransactionForm.CardPayment(0, DAY, null, "visa")),
        )
        val result = assertIs<SubmitTransactionResult.Invalid>(submit(null, TransactionForm.CardPayment(1_000, DAY, "bank", "debit")))
        assertIs<TransactionValidationError.CardKindMismatch>(result.errors.single())
        assertEquals(null, transactions.findById("tx-1"))
    }
}
