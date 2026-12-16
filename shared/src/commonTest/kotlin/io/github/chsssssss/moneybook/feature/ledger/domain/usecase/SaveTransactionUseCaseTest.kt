package io.github.chsssssss.moneybook.feature.ledger.domain.usecase

import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.card
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class SaveTransactionUseCaseTest {
    private val transactions = FakeTransactionRepository()
    private val runner = FakeTransactionRunner()
    private val save = SaveTransactionUseCase(
        transactions = transactions,
        accounts = FakeAccountRepository(listOf(account("bank"))),
        categories = FakeCategoryRepository(
            listOf(category("salary", CategoryType.INCOME), category("food", CategoryType.EXPENSE)),
        ),
        runner = runner,
        cards = { listOf(card("credit", CardKind.CREDIT)) },
    )

    @Test
    fun insertsThenUpdatesInsideTransaction() = runTest {
        val tx = income("bank", 1_000, id = "t1")
        assertEquals(SaveTransactionResult.Saved, save(tx))
        assertEquals(SaveTransactionResult.Saved, save(tx.copy(amount = 2_000)))
        assertEquals(2_000, transactions.findById("t1")?.amount)
        assertEquals(2, runner.calls)
    }

    @Test
    fun invalidIsNotSaved() = runTest {
        val result = save(income("bank", 0, id = "t1"))
        assertEquals(SaveTransactionResult.Invalid(listOf(TransactionValidationError.AmountNotPositive)), result)
        assertEquals(null, transactions.findById("t1"))
    }

    @Test
    fun refundLimitUsesStoredRefunds() = runTest {
        val original = expense(PaymentMethod.CreditCard("credit"), 50_000, id = "e1")
        save(original)
        assertEquals(SaveTransactionResult.Saved, save(refund(original, 30_000, id = "r1")))
        assertEquals(
            SaveTransactionResult.Invalid(listOf(TransactionValidationError.RefundExceedsOriginal(20_000))),
            save(refund(original, 20_001, id = "r2")),
        )
        // 기존 환불 r1을 수정할 때는 자기 금액을 빼고 한도를 계산한다.
        assertEquals(SaveTransactionResult.Saved, save(refund(original, 50_000, id = "r1")))
    }

    @Test
    fun refundedExpenseCannotShrinkBelowRefunds() = runTest {
        val original = expense(PaymentMethod.Account("bank"), 50_000, id = "e1")
        save(original)
        save(refund(original, 20_000, id = "r1"))
        assertEquals(
            SaveTransactionResult.Invalid(listOf(TransactionValidationError.AmountBelowRefunds(20_000))),
            save(original.copy(amount = 10_000)),
        )
    }
}
