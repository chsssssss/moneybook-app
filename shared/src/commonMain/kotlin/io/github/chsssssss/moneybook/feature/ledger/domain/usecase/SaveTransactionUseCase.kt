package io.github.chsssssss.moneybook.feature.ledger.domain.usecase

import io.github.chsssssss.moneybook.core.model.CardRef
import io.github.chsssssss.moneybook.core.model.PerformanceTag
import io.github.chsssssss.moneybook.core.model.isCardExpense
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
 * [tag]: 카드 지출이면 같은 트랜잭션에서 실적 태그를 저장한다(null이면 기존 태그 유지).
 * 지출의 '수입·지출에서 제외'나 연말정산 종류가 바뀌면 연결된 환불의 표시도 함께 바꾼다.
 * 카드가 아닌 지출로 바뀌면 남은 태그를 지운다. 수동 포함은 카드 지출에만 허용한다(명세 9.4).
 */
class SaveTransactionUseCase(
    private val transactions: TransactionRepository,
    private val accounts: AccountRepository,
    private val categories: CategoryRepository,
    private val runner: TransactionRunner,
    private val cards: suspend () -> List<CardRef> = { emptyList() },
) {
    suspend operator fun invoke(transaction: Transaction, tag: PerformanceTag? = null): SaveTransactionResult = runner.inTransaction {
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
                // 지출의 '수입·지출에서 제외'를 바꾸면 그 환불도 같은 트랜잭션에서 맞춘다(ACCOUNTING_RULES 6.4).
                if (transaction is Transaction.Expense && previous is Transaction.Expense &&
                    previous.excludedFromStats != transaction.excludedFromStats
                ) {
                    transactions.setRefundsExcluded(transaction.id, transaction.excludedFromStats)
                }
                // 연말정산 종류도 원거래를 따른다(ACCOUNTING_RULES 6.5).
                if (transaction is Transaction.Expense && previous is Transaction.Expense &&
                    previous.taxTreatment != transaction.taxTreatment
                ) {
                    transactions.setRefundsTaxTreatment(transaction.id, transaction.taxTreatment)
                }
                when {
                    transaction.isCardExpense -> tag?.let { transactions.setPerformanceTag(transaction.id, it) }
                    previous?.isCardExpense == true -> transactions.setPerformanceTag(transaction.id, PerformanceTag.None)
                }
                SaveTransactionResult.Saved
            }
        }
    }
}
