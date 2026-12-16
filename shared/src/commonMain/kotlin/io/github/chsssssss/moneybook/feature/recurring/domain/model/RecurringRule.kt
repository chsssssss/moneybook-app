package io.github.chsssssss.moneybook.feature.recurring.domain.model

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** 정기관리 탭의 분류(명세 6.1). 회계 효과는 [RecurringTarget]이 정한다. */
enum class RecurringKind { INCOME, FIXED_EXPENSE, SUBSCRIPTION, TRANSFER, OTHER }

/** 규칙 상태. 일시정지·종료된 규칙은 새 예정 거래를 만들지 않는다. */
enum class RuleStatus { ACTIVE, PAUSED, ENDED }

/** 예정 거래 상태(명세 6.7). */
enum class ScheduleStatus { PENDING, CONFIRMED, SKIPPED, CANCELED }

/** 회차를 확정할 때 만드는 거래의 종류와 대상. 잔액·통계 효과는 확정 거래의 규칙을 그대로 따른다. */
sealed interface RecurringTarget {
    data class Income(val accountId: String, val categoryId: String) : RecurringTarget
    data class Expense(val payment: PaymentMethod, val categoryId: String) : RecurringTarget
    data class Transfer(val fromAccountId: String, val toAccountId: String) : RecurringTarget
}

/**
 * 반복 거래 규칙(명세 6.4).
 *
 * - [amount]: 고정 금액, 또는 변동 금액이면 예상 금액. 항상 양수(원).
 * - [isVariableAmount]이면 자동 확정하지 않는다(명세 6.8).
 * - [previousRuleId]: 일정이 바뀌어 규칙을 나눴을 때 이전 규칙(C8).
 */
data class RecurringRule(
    val id: String,
    val name: String,
    val kind: RecurringKind,
    val target: RecurringTarget,
    val amount: Long,
    val isVariableAmount: Boolean,
    val pattern: RecurrencePattern,
    val autoConfirm: Boolean,
    val status: RuleStatus,
    val trialEndDate: LocalDate? = null,
    val previousRuleId: String? = null,
    val memo: String = "",
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    /** 자동 확정 대상인지: 사용자가 켰고 고정 금액일 때만. */
    val confirmsAutomatically: Boolean get() = autoConfirm && !isVariableAmount

    /** 이 규칙의 회차를 확정할 때 만드는 거래. 설명은 규칙 이름, 메모는 규칙 메모. */
    fun toTransaction(id: String, amount: Long, date: LocalDate, now: Instant): Transaction = when (target) {
        is RecurringTarget.Income -> Transaction.Income(
            id = id, amount = amount, date = date, accountId = target.accountId, categoryId = target.categoryId,
            description = name, memo = memo, createdAt = now, updatedAt = now,
        )
        is RecurringTarget.Expense -> Transaction.Expense(
            id = id, amount = amount, date = date, payment = target.payment, categoryId = target.categoryId,
            description = name, memo = memo, createdAt = now, updatedAt = now,
        )
        is RecurringTarget.Transfer -> Transaction.Transfer(
            id = id, amount = amount, date = date, fromAccountId = target.fromAccountId, toAccountId = target.toAccountId,
            description = name, memo = memo, createdAt = now, updatedAt = now,
        )
    }
}

/**
 * 규칙의 한 회차. 잔액·통계에는 들어가지 않고, 확정하면 [transactionId]의 거래가 생긴다.
 * [isModified]이면 이 회차만 날짜·금액을 바꾼 것이라 규칙을 바꿔도 덮어쓰지 않는다.
 */
data class ScheduledTransaction(
    val id: String,
    val ruleId: String,
    val occurrenceIndex: Int,
    val date: LocalDate,
    val amount: Long,
    val status: ScheduleStatus,
    val isModified: Boolean = false,
    val transactionId: String? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    /** 날짜가 지났는데 아직 확정·건너뛰기 하지 않은 회차("확인 필요"). */
    fun isOverdue(today: LocalDate): Boolean = status == ScheduleStatus.PENDING && date < today
}
