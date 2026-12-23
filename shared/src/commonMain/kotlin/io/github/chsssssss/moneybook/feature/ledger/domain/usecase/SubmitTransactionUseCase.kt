package io.github.chsssssss.moneybook.feature.ledger.domain.usecase

import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionForm
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionFormField
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.PaymentCardSource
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
 * - 환불은 원거래(지출)의 결제수단·카테고리·'수입·지출에서 제외' 표시·연말정산 종류를 복사한다(ACCOUNTING_RULES 3.2, 6.4, 6.5). 원거래가 지출이 아니면 검증기가 거절한다.
 * - 지출의 카드 결제: 신용카드는 카드만, 체크카드는 카드의 지금 연결 계좌를 거래에 복사한다(C6).
 *   같은 체크카드로 결제한 기존 지출을 고칠 때는 저장돼 있던 계좌를 그대로 둔다(나중에 연결 계좌를 바꿔도 과거 잔액 불변).
 *   카드 지출이면 실적 태그도 함께 저장한다.
 * - 빠진 항목은 [SubmitTransactionResult.Missing]으로, 규칙 위반은 [SubmitTransactionResult.Invalid]로 돌려준다.
 */
class SubmitTransactionUseCase(
    private val transactions: TransactionRepository,
    private val save: SaveTransactionUseCase,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
    private val cards: PaymentCardSource = PaymentCardSource.None,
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
        val payment = (form as? TransactionForm.Expense)?.let { expense ->
            paymentOf(expense, previous)
                ?: return SubmitTransactionResult.Invalid(listOf(TransactionValidationError.CardNotFound(checkNotNull(expense.cardId))))
        }
        val now = clock.now()
        val id = existingId ?: idGenerator.newId()
        val transaction = build(form, id, createdAt = previous?.createdAt ?: now, updatedAt = now, payment, original)
        val tag = (form as? TransactionForm.Expense)?.tag
        return when (val result = save(transaction, tag)) {
            SaveTransactionResult.Saved -> SubmitTransactionResult.Saved(id)
            is SaveTransactionResult.Invalid -> SubmitTransactionResult.Invalid(result.errors)
        }
    }

    private fun build(
        form: TransactionForm,
        id: String,
        createdAt: Instant,
        updatedAt: Instant,
        payment: PaymentMethod?,
        original: Transaction.Expense?,
    ): Transaction {
        val description = form.description.trim()
        val memo = form.memo.trim()
        return when (form) {
            is TransactionForm.Expense -> Transaction.Expense(
                id = id,
                amount = form.amount,
                date = form.date,
                payment = checkNotNull(payment),
                categoryId = checkNotNull(form.categoryId),
                description = description,
                memo = memo,
                createdAt = createdAt,
                updatedAt = updatedAt,
                excludedFromStats = form.excludedFromStats,
                taxTreatment = form.taxTreatment,
            )
            is TransactionForm.Income -> Transaction.Income(
                id, form.amount, form.date, checkNotNull(form.accountId), checkNotNull(form.categoryId),
                description, memo, createdAt, updatedAt, form.excludedFromStats,
            )
            is TransactionForm.Transfer -> Transaction.Transfer(
                id, form.amount, form.date, checkNotNull(form.fromAccountId), checkNotNull(form.toAccountId),
                description, memo, createdAt, updatedAt,
            )
            is TransactionForm.CardPayment -> Transaction.CardPayment(
                id, form.amount, form.date, checkNotNull(form.accountId), form.cardId, description, memo, createdAt, updatedAt,
            )
            is TransactionForm.Refund -> {
                val expense = checkNotNull(original)
                Transaction.Refund(
                    id, form.amount, form.date, expense.id, expense.payment, expense.categoryId,
                    description, memo, createdAt, updatedAt, expense.excludedFromStats, expense.taxTreatment,
                )
            }
        }
    }

    /** 지출의 결제수단. 카드를 찾을 수 없거나 체크카드에 연결 계좌가 없으면 null. */
    private suspend fun paymentOf(form: TransactionForm.Expense, previous: Transaction?): PaymentMethod? {
        val cardId = form.cardId ?: return PaymentMethod.Account(checkNotNull(form.accountId))
        val previousPayment = (previous as? Transaction.Expense)?.payment
        if (previousPayment is PaymentMethod.CheckCard && previousPayment.cardId == cardId) return previousPayment
        if (previousPayment is PaymentMethod.CreditCard && previousPayment.cardId == cardId) return previousPayment
        val card = cards.findCard(cardId) ?: return null
        return when (card.kind) {
            CardKind.CREDIT -> PaymentMethod.CreditCard(card.id)
            CardKind.CHECK -> card.linkedAccountId?.let { PaymentMethod.CheckCard(card.id, it) }
        }
    }

    private fun missingFields(form: TransactionForm): Set<TransactionFormField> = buildSet {
        if (form.amount <= 0) add(TransactionFormField.AMOUNT)
        when (form) {
            is TransactionForm.Expense -> {
                if (form.accountId == null && form.cardId == null) add(TransactionFormField.ACCOUNT)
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
            is TransactionForm.CardPayment -> if (form.accountId == null) add(TransactionFormField.ACCOUNT)
            is TransactionForm.Refund -> Unit
        }
    }
}
