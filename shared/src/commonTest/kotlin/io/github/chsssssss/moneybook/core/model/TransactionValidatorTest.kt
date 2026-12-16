package io.github.chsssssss.moneybook.core.model

import io.github.chsssssss.moneybook.core.model.TransactionValidationError.AccountInactive
import io.github.chsssssss.moneybook.core.model.TransactionValidationError.AccountNotFound
import io.github.chsssssss.moneybook.core.model.TransactionValidationError.AmountBelowRefunds
import io.github.chsssssss.moneybook.core.model.TransactionValidationError.AmountNotPositive
import io.github.chsssssss.moneybook.core.model.TransactionValidationError.CardKindMismatch
import io.github.chsssssss.moneybook.core.model.TransactionValidationError.CategoryInactive
import io.github.chsssssss.moneybook.core.model.TransactionValidationError.CategoryTypeMismatch
import io.github.chsssssss.moneybook.core.model.TransactionValidationError.ChangeBlockedByRefunds
import io.github.chsssssss.moneybook.core.model.TransactionValidationError.RefundBeforeOriginal
import io.github.chsssssss.moneybook.core.model.TransactionValidationError.RefundExceedsOriginal
import io.github.chsssssss.moneybook.core.model.TransactionValidationError.RefundMismatchWithOriginal
import io.github.chsssssss.moneybook.core.model.TransactionValidationError.RefundOriginalNotFound
import io.github.chsssssss.moneybook.core.model.TransactionValidationError.RefundTargetNotExpense
import io.github.chsssssss.moneybook.core.model.TransactionValidationError.SameTransferAccounts
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.card
import io.github.chsssssss.moneybook.testing.LedgerFixtures.cardPayment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import io.github.chsssssss.moneybook.testing.LedgerFixtures.transfer
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TransactionValidatorTest {
    private val context = TransactionValidationContext(
        accounts = listOf(account("bank"), account("cash"), account("closed", isActive = false)).associateBy { it.id },
        categories = listOf(
            category("salary", CategoryType.INCOME),
            category("food", CategoryType.EXPENSE),
            category("oldFood", CategoryType.EXPENSE, isActive = false),
        ).associateBy { it.id },
        cards = listOf(card("check", CardKind.CHECK), card("credit", CardKind.CREDIT)).associateBy { it.id },
    )

    private fun errorsOf(transaction: Transaction, ctx: TransactionValidationContext = context) =
        when (val result = TransactionValidator.validate(transaction, ctx)) {
            TransactionValidationResult.Valid -> emptyList()
            is TransactionValidationResult.Invalid -> result.errors
        }

    @Test
    fun validTransactionsPass() {
        assertEquals(emptyList(), errorsOf(income("bank", 1_000)))
        assertEquals(emptyList(), errorsOf(expense(PaymentMethod.CheckCard("check", "bank"), 1_000)))
        assertEquals(emptyList(), errorsOf(expense(PaymentMethod.CreditCard("credit"), 1_000)))
        assertEquals(emptyList(), errorsOf(transfer("bank", "cash", 1_000)))
        assertEquals(emptyList(), errorsOf(cardPayment("bank", "credit", 1_000)))
    }

    @Test
    fun amountMustBePositive() {
        assertEquals(listOf(AmountNotPositive), errorsOf(income("bank", 0)))
        assertEquals(listOf(AmountNotPositive), errorsOf(income("bank", -1)))
    }

    @Test
    fun missingReferences() {
        assertEquals(listOf(AccountNotFound("nope")), errorsOf(income("nope", 1_000)))
    }

    @Test
    fun categoryTypeMustMatch() {
        assertEquals(
            listOf(CategoryTypeMismatch("food", CategoryType.INCOME)),
            errorsOf(income("bank", 1_000, categoryId = "food")),
        )
        assertEquals(
            listOf(CategoryTypeMismatch("salary", CategoryType.EXPENSE)),
            errorsOf(expense(PaymentMethod.Account("bank"), 1_000, categoryId = "salary")),
        )
    }

    @Test
    fun transferNeedsDifferentAccounts() {
        assertEquals(listOf(SameTransferAccounts), errorsOf(transfer("bank", "bank", 1_000)))
    }

    @Test
    fun cardKindMustMatchPayment() {
        assertEquals(
            listOf(CardKindMismatch("credit", CardKind.CHECK)),
            errorsOf(expense(PaymentMethod.CheckCard("credit", "bank"), 1_000)),
        )
        assertEquals(
            listOf(CardKindMismatch("check", CardKind.CREDIT)),
            errorsOf(cardPayment("bank", "check", 1_000)),
        )
    }

    @Test
    fun inactiveReferencesRejectedForNewButKeptOnEdit() {
        val tx = expense(PaymentMethod.Account("closed"), 1_000, categoryId = "oldFood", id = "e1")
        assertEquals(listOf(AccountInactive("closed"), CategoryInactive("oldFood")), errorsOf(tx))
        assertEquals(emptyList(), errorsOf(tx.copy(amount = 2_000), context.copy(previous = tx)))
    }

    @Test
    fun refundWithinRemainingAmount() {
        val original = expense(PaymentMethod.CreditCard("credit"), 50_000)
        val ctx = context.copy(original = original, otherRefundTotal = 30_000)
        assertEquals(emptyList(), errorsOf(refund(original, 20_000), ctx))
        assertEquals(listOf(RefundExceedsOriginal(20_000)), errorsOf(refund(original, 20_001), ctx))
    }

    @Test
    fun refundRules() {
        val original = expense(PaymentMethod.Account("bank"), 50_000, date = LocalDate(2026, 12, 10))
        val ctx = context.copy(original = original)
        assertEquals(listOf(RefundOriginalNotFound), errorsOf(refund(original, 1_000), context))
        assertEquals(
            listOf(RefundBeforeOriginal),
            errorsOf(refund(original, 1_000, date = LocalDate(2026, 12, 9)), ctx),
        )
        assertEquals(
            listOf(RefundMismatchWithOriginal),
            errorsOf(refund(original, 1_000).copy(payment = PaymentMethod.Account("cash")), ctx),
        )
        val incomeOriginal = income("bank", 1_000, id = original.id)
        assertEquals(listOf(RefundTargetNotExpense), errorsOf(refund(original, 1_000), context.copy(original = incomeOriginal)))
    }

    @Test
    fun refundedExpenseEditLimits() {
        val original = expense(PaymentMethod.Account("bank"), 50_000, id = "e1")
        val ctx = context.copy(previous = original, refundTotal = 20_000)
        assertEquals(emptyList(), errorsOf(original.copy(amount = 20_000), ctx))
        assertEquals(listOf(AmountBelowRefunds(20_000)), errorsOf(original.copy(amount = 19_999), ctx))
        assertEquals(
            listOf(ChangeBlockedByRefunds),
            errorsOf(original.copy(payment = PaymentMethod.Account("cash")), ctx),
        )
        assertEquals(listOf(ChangeBlockedByRefunds), errorsOf(income("bank", 50_000, id = "e1"), ctx))
    }

    @Test
    fun cannotDeleteRefundedExpense() {
        assertTrue(TransactionValidator.canDelete(refundTotal = 0))
        assertTrue(!TransactionValidator.canDelete(refundTotal = 1))
    }
}
