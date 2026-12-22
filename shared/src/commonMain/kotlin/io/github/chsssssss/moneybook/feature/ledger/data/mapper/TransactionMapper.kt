package io.github.chsssssss.moneybook.feature.ledger.data.mapper

import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.model.ExclusionType
import io.github.chsssssss.moneybook.core.model.PerformanceOverride
import io.github.chsssssss.moneybook.core.model.PerformanceTag
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.TransactionType
import io.github.chsssssss.moneybook.feature.ledger.data.local.LedgerTransactionEntity

/** `ledger_transaction.payment_method` 값. 이름을 바꾸면 저장된 데이터를 못 읽으므로 바꾸지 않는다. */
internal object PaymentMethodColumn {
    const val ACCOUNT = "ACCOUNT"
    const val CHECK_CARD = "CHECK_CARD"
    const val CREDIT_CARD = "CREDIT_CARD"
}

/** `ledger_transaction`의 카드 실적 열 기본값(v4). 거래 입력에서 태그를 쓰기 전까지 모든 거래가 이 값이다. */
internal object PerformanceColumn {
    const val DEFAULT_OVERRIDE = "AUTO"
    const val NO_TAGS = ""
}

/** 실적 태그를 열 값으로. 제외 태그는 ExclusionType 이름을 쉼표로 잇는다. */
fun PerformanceTag.toColumns(): Pair<String, String> =
    override.name to exclusions.sortedBy { it.ordinal }.joinToString(",") { it.name }

/** 열 값을 실적 태그로. 모르는 이름은 건너뛴다(이후 버전에서 추가된 값). */
fun performanceTagOf(override: String, tags: String): PerformanceTag = PerformanceTag(
    override = PerformanceOverride.entries.firstOrNull { it.name == override } ?: PerformanceOverride.AUTO,
    exclusions = tags.split(",").mapNotNull { name -> ExclusionType.entries.firstOrNull { it.name == name } }.toSet(),
)

/** 저장된 행이 유형별 필수 필드를 갖추지 않았을 때. 앱이 쓴 데이터라면 생기지 않는다. */
class CorruptTransactionException(id: String, reason: String) :
    IllegalStateException("ledger_transaction $id: $reason")

fun Transaction.toEntity(): LedgerTransactionEntity {
    val base = LedgerTransactionEntity(
        id = id,
        type = type.name,
        amount = amount,
        date = date,
        paymentMethod = null,
        accountId = null,
        destinationAccountId = null,
        cardId = null,
        categoryId = null,
        originalTransactionId = null,
        direction = null,
        description = description,
        memo = memo,
        createdAt = createdAt,
        updatedAt = updatedAt,
        performanceOverride = PerformanceColumn.DEFAULT_OVERRIDE,
        exclusionTags = PerformanceColumn.NO_TAGS,
        excludedFromStats = excludedFromStats,
    )
    return when (this) {
        is Transaction.Income -> base.copy(accountId = accountId, categoryId = categoryId)
        is Transaction.Expense -> base.withPayment(payment).copy(categoryId = categoryId, taxTreatment = taxTreatment.name)
        is Transaction.Transfer -> base.copy(accountId = fromAccountId, destinationAccountId = toAccountId)
        is Transaction.Refund -> base.withPayment(payment)
            .copy(categoryId = categoryId, originalTransactionId = originalTransactionId, taxTreatment = taxTreatment.name)
        is Transaction.CardPayment -> base.copy(accountId = accountId, cardId = cardId)
        is Transaction.BalanceAdjustment -> base.copy(accountId = accountId, direction = direction.name)
    }
}

private fun LedgerTransactionEntity.withPayment(payment: PaymentMethod): LedgerTransactionEntity = when (payment) {
    is PaymentMethod.Account -> copy(paymentMethod = PaymentMethodColumn.ACCOUNT, accountId = payment.accountId)
    is PaymentMethod.CheckCard -> copy(
        paymentMethod = PaymentMethodColumn.CHECK_CARD,
        accountId = payment.accountId,
        cardId = payment.cardId,
    )
    is PaymentMethod.CreditCard -> copy(paymentMethod = PaymentMethodColumn.CREDIT_CARD, cardId = payment.cardId)
}

/** @throws CorruptTransactionException 유형에 필요한 열이 비어 있을 때 */
fun LedgerTransactionEntity.toDomain(): Transaction {
    fun <T : Any> require(value: T?, column: String): T =
        value ?: throw CorruptTransactionException(id, "$column is null for $type")

    val transactionType = TransactionType.entries.firstOrNull { it.name == type }
        ?: throw CorruptTransactionException(id, "unknown type $type")
    return when (transactionType) {
        TransactionType.INCOME -> Transaction.Income(
            id, amount, date, require(accountId, "account_id"), require(categoryId, "category_id"),
            description, memo, createdAt, updatedAt, excludedFromStats,
        )
        TransactionType.EXPENSE -> Transaction.Expense(
            id, amount, date, payment(), require(categoryId, "category_id"),
            description, memo, createdAt, updatedAt, excludedFromStats, taxTreatmentOf(taxTreatment),
        )
        TransactionType.TRANSFER -> Transaction.Transfer(
            id, amount, date, require(accountId, "account_id"), require(destinationAccountId, "destination_account_id"),
            description, memo, createdAt, updatedAt,
        )
        TransactionType.REFUND -> Transaction.Refund(
            id, amount, date, require(originalTransactionId, "original_transaction_id"), payment(),
            require(categoryId, "category_id"), description, memo, createdAt, updatedAt, excludedFromStats, taxTreatmentOf(taxTreatment),
        )
        TransactionType.CARD_PAYMENT -> Transaction.CardPayment(
            id, amount, date, require(accountId, "account_id"), require(cardId, "card_id"),
            description, memo, createdAt, updatedAt,
        )
        TransactionType.BALANCE_ADJUSTMENT -> Transaction.BalanceAdjustment(
            id, amount, date, require(accountId, "account_id"),
            AdjustmentDirection.entries.firstOrNull { it.name == direction }
                ?: throw CorruptTransactionException(id, "invalid direction $direction"),
            description, memo, createdAt, updatedAt,
        )
    }
}

/** 모르는 이름(이후 버전에서 추가된 값)은 자동으로 본다. */
private fun taxTreatmentOf(name: String): TaxTreatment =
    TaxTreatment.entries.firstOrNull { it.name == name } ?: TaxTreatment.AUTO

private fun LedgerTransactionEntity.payment(): PaymentMethod = when (paymentMethod) {
    PaymentMethodColumn.ACCOUNT -> PaymentMethod.Account(
        accountId ?: throw CorruptTransactionException(id, "account_id is null"),
    )
    PaymentMethodColumn.CHECK_CARD -> PaymentMethod.CheckCard(
        cardId = cardId ?: throw CorruptTransactionException(id, "card_id is null"),
        accountId = accountId ?: throw CorruptTransactionException(id, "account_id is null"),
    )
    PaymentMethodColumn.CREDIT_CARD -> PaymentMethod.CreditCard(
        cardId ?: throw CorruptTransactionException(id, "card_id is null"),
    )
    else -> throw CorruptTransactionException(id, "invalid payment_method $paymentMethod")
}
