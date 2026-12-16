package io.github.chsssssss.moneybook.feature.ledger.domain.usecase

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionForm
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionFormField
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import kotlin.time.Clock
import kotlin.time.Instant

sealed interface SubmitTransactionResult {
    data class Saved(val transactionId: String) : SubmitTransactionResult

    /** 입력하지 않은 항목. 저장소는 건드리지 않는다. */
    data class Missing(val fields: Set<TransactionFormField>) : SubmitTransactionResult

    data class Invalid(val errors: List<TransactionValidationError>) : SubmitTransactionResult

    /** 수정할 거래(또는 환불의 원거래)가 없다. */
    data object NotFound : SubmitTransactionResult
}

/**
 * 입력 화면의 [TransactionForm]을 [Transaction]으로 만들어 [SaveTransactionUseCase]로 저장한다.
 *
 * - [existingId]가 null이면 새 ID와 createdAt = updatedAt = 지금. 있으면 createdAt은 유지하고 updatedAt만 갱신한다.
 * - 환불은 원거래(지출)의 결제수단·카테고리를 복사한다(ACCOUNTING_RULES 3.2). 원거래가 지출이 아니면 검증기가 거절한다.
 * - 지출을 수정할 때 원래 결제수단이 카드였다면 그대로 둔다(Phase 3 입력 화면은 카드를 고르지 않는다).
 * - 빠진 항목은 [SubmitTransactionResult.Missing]으로, 규칙 위반은 [SubmitTransactionResult.Invalid]로 돌려준다.
 */
class SubmitTransactionUseCase(
    private val transactions: TransactionRepository,
    private val save: SaveTransactionUseCase,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) {
    suspend operator fun invoke(existingId: String?, form: TransactionForm): SubmitTransactionResult {
        val missing = missingFields(form)
        if (missing.isNotEmpty()) return SubmitTransactionResult.Missing(missing)

        val previous = existingId?.let { transactions.findById(it) ?: return SubmitTransactionResult.NotFound }
        val original = (form as? TransactionForm.Refund)?.let {
            when (val found = transactions.findById(it.originalTransactionId)) {
                null -> return SubmitTransactionResult.NotFound
                is Transaction.Expense -> found
                else -> return SubmitTransactionResult.Invalid(listOf(TransactionValidationError.RefundTargetNotExpense))
            }
        }
        val now = clock.now()
        val id = existingId ?: idGenerator.newId()
        val transaction = build(form, id, createdAt = previous?.createdAt ?: now, updatedAt = now, previous, original)
        return when (val result = save(transaction)) {
            SaveTransactionResult.Saved -> SubmitTransactionResult.Saved(id)
            is SaveTransactionResult.Invalid -> SubmitTransactionResult.Invalid(result.errors)
        }
    }

    private fun build(
        form: TransactionForm,
        id: String,
        createdAt: Instant,
        updatedAt: Instant,
        previous: Transaction?,
        original: Transaction.Expense?,
    ): Transaction {
        val description = form.description.trim()
        val memo = form.memo.trim()
        return when (form) {
            is TransactionForm.Expense -> Transaction.Expense(
                id = id,
                amount = form.amount,
                date = form.date,
                payment = keptCardPayment(previous) ?: PaymentMethod.Account(checkNotNull(form.accountId)),
                categoryId = checkNotNull(form.categoryId),
                description = description,
                memo = memo,
                createdAt = createdAt,
                updatedAt = updatedAt,
            )
            is TransactionForm.Income -> Transaction.Income(
                id, form.amount, form.date, checkNotNull(form.accountId), checkNotNull(form.categoryId),
                description, memo, createdAt, updatedAt,
            )
            is TransactionForm.Transfer -> Transaction.Transfer(
                id, form.amount, form.date, checkNotNull(form.fromAccountId), checkNotNull(form.toAccountId),
                description, memo, createdAt, updatedAt,
            )
            is TransactionForm.Refund -> {
                val expense = checkNotNull(original)
                Transaction.Refund(
                    id, form.amount, form.date, expense.id, expense.payment, expense.categoryId,
                    description, memo, createdAt, updatedAt,
                )
            }
        }
    }

    /** 카드로 결제한 기존 지출은 결제수단을 그대로 둔다. 카드 선택 입력은 Phase 5에서 생긴다. */
    private fun keptCardPayment(previous: Transaction?): PaymentMethod? =
        (previous as? Transaction.Expense)?.payment?.takeIf { it !is PaymentMethod.Account }

    private fun missingFields(form: TransactionForm): Set<TransactionFormField> = buildSet {
        if (form.amount <= 0) add(TransactionFormField.AMOUNT)
        when (form) {
            is TransactionForm.Expense -> {
                if (form.accountId == null) add(TransactionFormField.ACCOUNT)
                if (form.categoryId == null) add(TransactionFormField.CATEGORY)
            }
            is TransactionForm.Income -> {
                if (form.accountId == null) add(TransactionFormField.ACCOUNT)
                if (form.categoryId == null) add(TransactionFormField.CATEGORY)
            }
            is TransactionForm.Transfer -> {
                if (form.fromAccountId == null) add(TransactionFormField.ACCOUNT)
                if (form.toAccountId == null) add(TransactionFormField.TO_ACCOUNT)
            }
            is TransactionForm.Refund -> Unit
        }
    }
}
