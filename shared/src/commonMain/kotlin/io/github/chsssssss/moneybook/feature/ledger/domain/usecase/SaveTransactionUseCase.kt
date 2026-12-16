package io.github.chsssssss.moneybook.feature.ledger.domain.usecase

import io.github.chsssssss.moneybook.core.model.CardRef
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.TransactionValidationContext
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.model.TransactionValidationResult
import io.github.chsssssss.moneybook.core.model.TransactionValidator
import io.github.chsssssss.moneybook.core.util.TransactionRunner
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CategoryRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository

sealed interface SaveTransactionResult {
    data object Saved : SaveTransactionResult
    data class Invalid(val errors: List<TransactionValidationError>) : SaveTransactionResult
}

/**
 * 거래 1건을 검증하고 저장한다(새 거래면 추가, 같은 id가 있으면 수정).
 * 검증에 쓰는 조회와 쓰기를 하나의 DB 트랜잭션으로 묶어, 그 사이에 다른 쓰기가 끼어들어도
 * 환불 한도 같은 불변식이 깨지지 않게 한다.
 *
 * 카드 목록은 Phase 5에서 생긴다. 그 전에는 카드가 없으므로 카드 거래는 `CardNotFound`로 거절된다.
 */
class SaveTransactionUseCase(
    private val transactions: TransactionRepository,
    private val accounts: AccountRepository,
    private val categories: CategoryRepository,
    private val runner: TransactionRunner,
    private val cards: suspend () -> List<CardRef> = { emptyList() },
) {
    suspend operator fun invoke(transaction: Transaction): SaveTransactionResult = runner.inTransaction {
        val previous = transactions.findById(transaction.id)
        val original = (transaction as? Transaction.Refund)?.let { transactions.findById(it.originalTransactionId) }
        val context = TransactionValidationContext(
            accounts = accounts.getAccounts().associateBy { it.id },
            categories = categories.getCategories().associateBy { it.id },
            cards = cards().associateBy { it.id },
            previous = previous,
            original = original,
            otherRefundTotal = original?.let { transactions.refundTotal(it.id, excludeRefundId = transaction.id) } ?: 0,
            refundTotal = if (previous is Transaction.Expense) transactions.refundTotal(previous.id) else 0,
        )
        when (val result = TransactionValidator.validate(transaction, context)) {
            is TransactionValidationResult.Invalid -> SaveTransactionResult.Invalid(result.errors)
            TransactionValidationResult.Valid -> {
                if (previous == null) transactions.insert(transaction) else transactions.update(transaction)
                SaveTransactionResult.Saved
            }
        }
    }
}
