package io.github.chsssssss.moneybook.feature.recurring.data.mapper

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.TransactionType
import io.github.chsssssss.moneybook.feature.ledger.data.mapper.PaymentMethodColumn
import io.github.chsssssss.moneybook.feature.recurring.data.local.RecurringRuleEntity
import io.github.chsssssss.moneybook.feature.recurring.data.local.ScheduledTransactionEntity
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrencePattern
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringRule
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringTarget
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RuleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduledTransaction

/** 저장된 행이 규칙 필수 필드를 갖추지 않았을 때. 앱이 쓴 데이터라면 생기지 않는다. */
class CorruptRecurringDataException(table: String, id: String, reason: String) :
    IllegalStateException("$table $id: $reason")

fun RecurringRule.toEntity(): RecurringRuleEntity {
    val base = RecurringRuleEntity(
        id = id,
        name = name,
        kind = kind.name,
        transactionType = "",
        amount = amount,
        isVariableAmount = isVariableAmount,
        frequency = pattern.frequency.name,
        repeatInterval = pattern.interval,
        startDate = pattern.startDate,
        endDate = pattern.endDate,
        paymentMethod = null,
        accountId = null,
        destinationAccountId = null,
        cardId = null,
        categoryId = null,
        autoConfirm = autoConfirm,
        status = status.name,
        trialEndDate = trialEndDate,
        previousRuleId = previousRuleId,
        memo = memo,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
    return when (val t = target) {
        is RecurringTarget.Income -> base.copy(
            transactionType = TransactionType.INCOME.name, accountId = t.accountId, categoryId = t.categoryId,
        )
        is RecurringTarget.Transfer -> base.copy(
            transactionType = TransactionType.TRANSFER.name, accountId = t.fromAccountId, destinationAccountId = t.toAccountId,
        )
        is RecurringTarget.Expense -> {
            val expense = base.copy(transactionType = TransactionType.EXPENSE.name, categoryId = t.categoryId)
            when (val p = t.payment) {
                is PaymentMethod.Account -> expense.copy(paymentMethod = PaymentMethodColumn.ACCOUNT, accountId = p.accountId)
                is PaymentMethod.CheckCard -> expense.copy(
                    paymentMethod = PaymentMethodColumn.CHECK_CARD, accountId = p.accountId, cardId = p.cardId,
                )
                is PaymentMethod.CreditCard -> expense.copy(paymentMethod = PaymentMethodColumn.CREDIT_CARD, cardId = p.cardId)
            }
        }
    }
}

/** @throws CorruptRecurringDataException 필수 열이 비었거나 값이 알 수 없을 때 */
fun RecurringRuleEntity.toDomain(): RecurringRule {
    fun <T : Any> need(value: T?, column: String): T =
        value ?: throw CorruptRecurringDataException("recurring_rule", id, "$column is null for $transactionType")

    fun corrupt(reason: String): Nothing = throw CorruptRecurringDataException("recurring_rule", id, reason)

    val target = when (transactionType) {
        TransactionType.INCOME.name -> RecurringTarget.Income(need(accountId, "account_id"), need(categoryId, "category_id"))
        TransactionType.TRANSFER.name ->
            RecurringTarget.Transfer(need(accountId, "account_id"), need(destinationAccountId, "destination_account_id"))
        TransactionType.EXPENSE.name -> {
            val payment = when (paymentMethod) {
                PaymentMethodColumn.ACCOUNT -> PaymentMethod.Account(need(accountId, "account_id"))
                PaymentMethodColumn.CHECK_CARD -> PaymentMethod.CheckCard(need(cardId, "card_id"), need(accountId, "account_id"))
                PaymentMethodColumn.CREDIT_CARD -> PaymentMethod.CreditCard(need(cardId, "card_id"))
                else -> corrupt("invalid payment_method $paymentMethod")
            }
            RecurringTarget.Expense(payment, need(categoryId, "category_id"))
        }
        else -> corrupt("unknown transaction_type $transactionType")
    }
    return RecurringRule(
        id = id,
        name = name,
        kind = RecurringKind.entries.firstOrNull { it.name == kind } ?: corrupt("unknown kind $kind"),
        target = target,
        amount = amount,
        isVariableAmount = isVariableAmount,
        pattern = RecurrencePattern(
            frequency = RecurrenceFrequency.entries.firstOrNull { it.name == frequency } ?: corrupt("unknown frequency $frequency"),
            interval = repeatInterval,
            startDate = startDate,
            endDate = endDate,
        ),
        autoConfirm = autoConfirm,
        status = RuleStatus.entries.firstOrNull { it.name == status } ?: corrupt("unknown status $status"),
        trialEndDate = trialEndDate,
        previousRuleId = previousRuleId,
        memo = memo,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}

fun ScheduledTransaction.toEntity(): ScheduledTransactionEntity = ScheduledTransactionEntity(
    id = id,
    ruleId = ruleId,
    occurrenceIndex = occurrenceIndex,
    date = date,
    amount = amount,
    status = status.name,
    isModified = isModified,
    transactionId = transactionId,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

/** @throws CorruptRecurringDataException 상태 값을 알 수 없을 때 */
fun ScheduledTransactionEntity.toDomain(): ScheduledTransaction = ScheduledTransaction(
    id = id,
    ruleId = ruleId,
    occurrenceIndex = occurrenceIndex,
    date = date,
    amount = amount,
    status = ScheduleStatus.entries.firstOrNull { it.name == status }
        ?: throw CorruptRecurringDataException("scheduled_transaction", id, "unknown status $status"),
    isModified = isModified,
    transactionId = transactionId,
    createdAt = createdAt,
    updatedAt = updatedAt,
)
