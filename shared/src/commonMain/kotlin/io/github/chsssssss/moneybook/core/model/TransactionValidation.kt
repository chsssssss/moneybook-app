package io.github.chsssssss.moneybook.core.model

/** 거래 저장 전 검증 실패 사유(ACCOUNTING_RULES 3.2~3.4). */
sealed interface TransactionValidationError {
    data object AmountNotPositive : TransactionValidationError

    data class AccountNotFound(val accountId: String) : TransactionValidationError
    data class AccountInactive(val accountId: String) : TransactionValidationError
    data object SameTransferAccounts : TransactionValidationError

    data class CategoryNotFound(val categoryId: String) : TransactionValidationError
    data class CategoryInactive(val categoryId: String) : TransactionValidationError
    data class CategoryTypeMismatch(val categoryId: String, val expected: CategoryType) : TransactionValidationError

    data class CardNotFound(val cardId: String) : TransactionValidationError
    data class CardInactive(val cardId: String) : TransactionValidationError
    data class CardKindMismatch(val cardId: String, val expected: CardKind) : TransactionValidationError

    data object RefundOriginalNotFound : TransactionValidationError
    data object RefundTargetNotExpense : TransactionValidationError
    data object RefundBeforeOriginal : TransactionValidationError
    data object RefundMismatchWithOriginal : TransactionValidationError
    data class RefundExceedsOriginal(val refundableAmount: Long) : TransactionValidationError

    /** 환불이 연결된 지출을 환불 합계보다 작은 금액으로 바꾸려 함. */
    data class AmountBelowRefunds(val refundedAmount: Long) : TransactionValidationError

    /** 환불이 연결된 지출의 유형·결제수단·카테고리를 바꾸려 함. */
    data object ChangeBlockedByRefunds : TransactionValidationError
}

sealed interface TransactionValidationResult {
    data object Valid : TransactionValidationResult
    data class Invalid(val errors: List<TransactionValidationError>) : TransactionValidationResult
}

/**
 * 검증에 필요한 주변 데이터. 저장소에서 미리 읽어 넘긴다(검증기는 DB를 모른다).
 *
 * @property previous 수정 전 거래. 새 거래면 null. 수정 전에도 연결돼 있던 비활성 계좌·카테고리·카드는 허용한다.
 * @property original REFUND의 원거래.
 * @property otherRefundTotal REFUND 검증 시, 같은 원거래에 연결된 **다른** 환불의 금액 합계.
 * @property refundTotal 지출을 수정할 때, 그 지출에 연결된 환불 금액 합계.
 */
data class TransactionValidationContext(
    val accounts: Map<String, Account>,
    val categories: Map<String, Category>,
    val cards: Map<String, CardRef> = emptyMap(),
    val previous: Transaction? = null,
    val original: Transaction? = null,
    val otherRefundTotal: Long = 0,
    val refundTotal: Long = 0,
)

/** 거래 유형별 필수·허용 필드와 참조 무결성을 검사한다. 순수 함수. */
object TransactionValidator {

    /**
     * @return 모든 실패 사유를 모은 [TransactionValidationResult.Invalid], 없으면 [TransactionValidationResult.Valid].
     */
    fun validate(
        transaction: Transaction,
        context: TransactionValidationContext,
    ): TransactionValidationResult {
        val errors = mutableListOf<TransactionValidationError>()
        val checker = ReferenceChecker(context, errors)

        if (transaction.amount <= 0) errors += TransactionValidationError.AmountNotPositive

        when (transaction) {
            is Transaction.Income -> {
                checker.account(transaction.accountId)
                checker.category(transaction.categoryId, CategoryType.INCOME)
            }
            is Transaction.Expense -> {
                checker.payment(transaction.payment)
                checker.category(transaction.categoryId, CategoryType.EXPENSE)
                checkRefundedExpenseEdit(transaction, context, errors)
            }
            is Transaction.Transfer -> {
                checker.account(transaction.fromAccountId)
                checker.account(transaction.toAccountId)
                if (transaction.fromAccountId == transaction.toAccountId) {
                    errors += TransactionValidationError.SameTransferAccounts
                }
            }
            is Transaction.Refund -> checkRefund(transaction, context, errors)
            is Transaction.CardPayment -> {
                checker.account(transaction.accountId)
                checker.card(transaction.cardId, CardKind.CREDIT)
            }
            is Transaction.BalanceAdjustment -> checker.account(transaction.accountId)
        }

        if (transaction !is Transaction.Expense && context.previous is Transaction.Expense && context.refundTotal > 0) {
            errors += TransactionValidationError.ChangeBlockedByRefunds
        }

        return if (errors.isEmpty()) {
            TransactionValidationResult.Valid
        } else {
            TransactionValidationResult.Invalid(errors.distinct())
        }
    }

    /** 환불이 연결된 거래는 삭제할 수 없다(환불부터 삭제). */
    fun canDelete(refundTotal: Long): Boolean = refundTotal == 0L

    private fun checkRefundedExpenseEdit(
        expense: Transaction.Expense,
        context: TransactionValidationContext,
        errors: MutableList<TransactionValidationError>,
    ) {
        if (context.refundTotal <= 0) return
        if (expense.amount < context.refundTotal) {
            errors += TransactionValidationError.AmountBelowRefunds(context.refundTotal)
        }
        val previous = context.previous
        if (previous is Transaction.Expense &&
            (previous.payment != expense.payment || previous.categoryId != expense.categoryId)
        ) {
            errors += TransactionValidationError.ChangeBlockedByRefunds
        }
    }

    private fun checkRefund(
        refund: Transaction.Refund,
        context: TransactionValidationContext,
        errors: MutableList<TransactionValidationError>,
    ) {
        val original = context.original
        if (original == null || original.id != refund.originalTransactionId) {
            errors += TransactionValidationError.RefundOriginalNotFound
            return
        }
        if (original !is Transaction.Expense) {
            errors += TransactionValidationError.RefundTargetNotExpense
            return
        }
        if (refund.payment != original.payment || refund.categoryId != original.categoryId) {
            errors += TransactionValidationError.RefundMismatchWithOriginal
        }
        if (refund.date < original.date) {
            errors += TransactionValidationError.RefundBeforeOriginal
        }
        val refundable = original.amount - context.otherRefundTotal
        if (refund.amount > refundable) {
            errors += TransactionValidationError.RefundExceedsOriginal(refundable.coerceAtLeast(0))
        }
    }
}

/** 참조(계좌·카테고리·카드)의 존재·활성·종류를 검사한다. */
private class ReferenceChecker(
    private val context: TransactionValidationContext,
    private val errors: MutableList<TransactionValidationError>,
) {
    private val previousRefs: Set<String> = context.previous?.let(::referencedIds).orEmpty()

    fun account(id: String) {
        val account = context.accounts[id]
        when {
            account == null -> errors += TransactionValidationError.AccountNotFound(id)
            !account.isActive && id !in previousRefs -> errors += TransactionValidationError.AccountInactive(id)
        }
    }

    fun category(id: String, expected: CategoryType) {
        val category = context.categories[id]
        when {
            category == null -> errors += TransactionValidationError.CategoryNotFound(id)
            category.type != expected -> errors += TransactionValidationError.CategoryTypeMismatch(id, expected)
            !category.isActive && id !in previousRefs -> errors += TransactionValidationError.CategoryInactive(id)
        }
    }

    fun card(id: String, expected: CardKind) {
        val card = context.cards[id]
        when {
            card == null -> errors += TransactionValidationError.CardNotFound(id)
            card.kind != expected -> errors += TransactionValidationError.CardKindMismatch(id, expected)
            !card.isActive && id !in previousRefs -> errors += TransactionValidationError.CardInactive(id)
        }
    }

    fun payment(payment: PaymentMethod) {
        when (payment) {
            is PaymentMethod.Account -> account(payment.accountId)
            is PaymentMethod.CheckCard -> {
                card(payment.cardId, CardKind.CHECK)
                account(payment.accountId)
            }
            is PaymentMethod.CreditCard -> card(payment.cardId, CardKind.CREDIT)
        }
    }
}

private fun referencedIds(transaction: Transaction): Set<String> = when (transaction) {
    is Transaction.Income -> setOf(transaction.accountId, transaction.categoryId)
    is Transaction.Expense -> paymentIds(transaction.payment) + transaction.categoryId
    is Transaction.Refund -> paymentIds(transaction.payment) + transaction.categoryId
    is Transaction.Transfer -> setOf(transaction.fromAccountId, transaction.toAccountId)
    is Transaction.CardPayment -> setOf(transaction.accountId, transaction.cardId)
    is Transaction.BalanceAdjustment -> setOf(transaction.accountId)
}

private fun paymentIds(payment: PaymentMethod): Set<String> = when (payment) {
    is PaymentMethod.Account -> setOf(payment.accountId)
    is PaymentMethod.CheckCard -> setOf(payment.cardId, payment.accountId)
    is PaymentMethod.CreditCard -> setOf(payment.cardId)
}
