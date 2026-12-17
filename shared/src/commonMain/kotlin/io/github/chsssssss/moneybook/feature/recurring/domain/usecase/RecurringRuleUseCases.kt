package io.github.chsssssss.moneybook.feature.recurring.domain.usecase

import io.github.chsssssss.moneybook.feature.ledger.domain.repository.PaymentCardSource
import io.github.chsssssss.moneybook.core.model.TransactionValidationContext
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.model.TransactionValidationResult
import io.github.chsssssss.moneybook.core.model.TransactionValidator
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.core.util.TransactionRunner
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CategoryRepository
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrencePattern
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrencePatternError
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringRule
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringTarget
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RuleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.repository.RecurringRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** 규칙 등록·수정 화면의 입력. */
data class RecurringRuleInput(
    val name: String,
    val kind: RecurringKind,
    val target: RecurringTarget,
    val amount: Long,
    val isVariableAmount: Boolean,
    val frequency: RecurrenceFrequency,
    val interval: Int,
    val startDate: LocalDate,
    val endDate: LocalDate?,
    val autoConfirm: Boolean,
    val trialEndDate: LocalDate? = null,
    val memo: String = "",
)

sealed interface RecurringRuleError {
    data object NameBlank : RecurringRuleError
    data object NameTooLong : RecurringRuleError
    data class Pattern(val error: RecurrencePatternError) : RecurringRuleError
    data class Target(val error: TransactionValidationError) : RecurringRuleError

    /** 종료된 규칙은 바꿀 수 없다. */
    data object RuleEnded : RecurringRuleError

    /** 일정을 바꾸는 날짜가 이미 확정·건너뛴 회차([lastSettledDate]) 이전이다. */
    data class ChangeBeforeSettled(val lastSettledDate: LocalDate) : RecurringRuleError
}

sealed interface SaveRecurringRuleResult {
    /** [ruleId]: 저장된 규칙. 일정이 바뀌어 규칙을 나눴으면 새 규칙. */
    data class Saved(val ruleId: String) : SaveRecurringRuleResult
    data class Invalid(val errors: List<RecurringRuleError>) : SaveRecurringRuleResult
    data object NotFound : SaveRecurringRuleResult
}

class ObserveRecurringRulesUseCase(private val recurring: RecurringRepository) {
    operator fun invoke(): Flow<List<RecurringRule>> = recurring.observeRules()
}

/**
 * 규칙을 검증하고 저장한 뒤 예정 거래를 만든다. 전부 하나의 DB 트랜잭션.
 *
 * 수정(C8):
 * - 주기·간격·시작일이 같으면 그 규칙을 고친다. 개별 수정하지 않은 PENDING 회차의 금액을 새 금액으로 바꾸고,
 *   종료일이 당겨졌으면 그 뒤 PENDING 회차를 취소, 늘어났으면 취소된 회차를 되살리고 더 만든다.
 * - 주기·간격·시작일이 바뀌면 규칙을 나눈다. 새 시작일 전날로 기존 규칙을 끝내고(시작일 이전이면 종료),
 *   새 시작일 이후의 기존 PENDING 회차는 취소, `previousRuleId`로 이어진 새 규칙을 만든다.
 * - 어느 쪽이든 확정된 거래는 바꾸지 않는다.
 */
class SaveRecurringRuleUseCase(
    private val recurring: RecurringRepository,
    private val accounts: AccountRepository,
    private val categories: CategoryRepository,
    private val runner: TransactionRunner,
    private val ids: IdGenerator,
    private val clock: Clock,
    private val timeZone: TimeZone,
    private val cards: PaymentCardSource = PaymentCardSource.None,
) {
    suspend operator fun invoke(ruleId: String?, input: RecurringRuleInput): SaveRecurringRuleResult = runner.inTransaction {
        val existing = ruleId?.let { recurring.findRule(it) ?: return@inTransaction SaveRecurringRuleResult.NotFound }
        val errors = validate(input)
        if (existing?.status == RuleStatus.ENDED) errors.add(0, RecurringRuleError.RuleEnded)
        if (errors.isNotEmpty()) return@inTransaction SaveRecurringRuleResult.Invalid(errors)

        val now = clock.now()
        val today = clock.todayIn(timeZone)
        val pattern = RecurrencePattern(input.frequency, input.interval, input.startDate, input.endDate)
        when {
            existing == null -> {
                val rule = input.toRule(ids.newId(), pattern, RuleStatus.ACTIVE, previousRuleId = null, createdAt = now)
                recurring.insertRule(rule)
                materialize(recurring, rule, today, ids, clock)
                SaveRecurringRuleResult.Saved(rule.id)
            }
            existing.pattern.copy(endDate = null) == pattern.copy(endDate = null) -> {
                val updated = input.toRule(existing.id, pattern, existing.status, existing.previousRuleId, existing.createdAt)
                    .copy(updatedAt = now)
                recurring.updateRule(updated)
                updatePendingInPlace(existing, updated, today)
                materialize(recurring, updated, today, ids, clock)
                SaveRecurringRuleResult.Saved(updated.id)
            }
            else -> split(existing, input, pattern, today)
        }
    }

    private suspend fun updatePendingInPlace(old: RecurringRule, new: RecurringRule, today: LocalDate) {
        val now = clock.now()
        val oldEnd = old.pattern.endDate
        val newEnd = new.pattern.endDate
        for (schedule in recurring.findScheduledByRule(new.id)) {
            val beyondEnd = newEnd != null && schedule.date > newEnd
            val revived = schedule.status == ScheduleStatus.CANCELED && schedule.transactionId == null &&
                new.status == RuleStatus.ACTIVE && !beyondEnd && schedule.date >= today &&
                oldEnd != null && schedule.date > oldEnd
            val changed = when {
                schedule.status == ScheduleStatus.PENDING && beyondEnd -> schedule.copy(status = ScheduleStatus.CANCELED)
                schedule.status == ScheduleStatus.PENDING && !schedule.isModified && schedule.amount != new.amount ->
                    schedule.copy(amount = new.amount)
                revived -> schedule.copy(status = ScheduleStatus.PENDING, amount = if (schedule.isModified) schedule.amount else new.amount)
                else -> null
            }
            if (changed != null) recurring.updateScheduled(changed.copy(updatedAt = now))
        }
    }

    private suspend fun split(
        old: RecurringRule,
        input: RecurringRuleInput,
        pattern: RecurrencePattern,
        today: LocalDate,
    ): SaveRecurringRuleResult {
        val splitDate = pattern.startDate
        val schedules = recurring.findScheduledByRule(old.id)
        val lastSettled = schedules
            .filter { it.status == ScheduleStatus.CONFIRMED || it.status == ScheduleStatus.SKIPPED }
            .maxOfOrNull { it.date }
        if (lastSettled != null && splitDate <= lastSettled) {
            return SaveRecurringRuleResult.Invalid(listOf(RecurringRuleError.ChangeBeforeSettled(lastSettled)))
        }
        val now = clock.now()
        schedules.filter { it.status == ScheduleStatus.PENDING && it.date >= splitDate }
            .forEach { recurring.updateScheduled(it.copy(status = ScheduleStatus.CANCELED, updatedAt = now)) }

        val dayBefore = splitDate.minus(DatePeriod(days = 1))
        val closed = if (dayBefore >= old.pattern.startDate) {
            val end = old.pattern.endDate?.let { minOf(it, dayBefore) } ?: dayBefore
            old.copy(pattern = old.pattern.copy(endDate = end), updatedAt = now)
        } else {
            old.copy(status = RuleStatus.ENDED, updatedAt = now)
        }
        recurring.updateRule(closed)

        val status = if (old.status == RuleStatus.PAUSED) RuleStatus.PAUSED else RuleStatus.ACTIVE
        val rule = input.toRule(ids.newId(), pattern, status, previousRuleId = old.id, createdAt = now)
        recurring.insertRule(rule)
        materialize(recurring, rule, today, ids, clock)
        return SaveRecurringRuleResult.Saved(rule.id)
    }

    private suspend fun validate(input: RecurringRuleInput): MutableList<RecurringRuleError> {
        val errors = mutableListOf<RecurringRuleError>()
        val name = input.name.trim()
        if (name.isEmpty()) errors += RecurringRuleError.NameBlank
        if (name.length > MAX_NAME_LENGTH) errors += RecurringRuleError.NameTooLong
        RecurrencePattern.validate(input.interval, input.startDate, input.endDate)?.let { errors += RecurringRuleError.Pattern(it) }

        // 확정할 거래와 같은 규칙으로 대상·금액을 검사한다(비활성 계좌·카테고리 유형 등).
        val sample = input.toRule("", RecurrencePattern(input.frequency, 1, input.startDate), RuleStatus.ACTIVE, null, clock.now())
            .toTransaction(id = "", amount = input.amount, date = input.startDate, now = clock.now())
        val context = TransactionValidationContext(
            accounts = accounts.getAccounts().associateBy { it.id },
            categories = categories.getCategories().associateBy { it.id },
            cards = cards.cardRefs(),
        )
        val result = TransactionValidator.validate(sample, context)
        if (result is TransactionValidationResult.Invalid) errors += result.errors.map { RecurringRuleError.Target(it) }
        return errors
    }

    private fun RecurringRuleInput.toRule(
        id: String,
        pattern: RecurrencePattern,
        status: RuleStatus,
        previousRuleId: String?,
        createdAt: kotlin.time.Instant,
    ) = RecurringRule(
        id = id,
        name = name.trim(),
        kind = kind,
        target = target,
        amount = amount,
        isVariableAmount = isVariableAmount,
        pattern = pattern,
        autoConfirm = autoConfirm,
        status = status,
        trialEndDate = trialEndDate,
        previousRuleId = previousRuleId,
        memo = memo.trim(),
        createdAt = createdAt,
        updatedAt = clock.now(),
    )

    companion object {
        const val MAX_NAME_LENGTH = 30
    }
}

enum class RuleStatusAction { PAUSE, RESUME, END }

sealed interface SetRuleStatusResult {
    data object Done : SetRuleStatusResult
    data object NotFound : SetRuleStatusResult

    /** 지금 상태에서 할 수 없는 동작(예: 종료된 규칙 재개). */
    data class NotAllowed(val status: RuleStatus) : SetRuleStatusResult
}

/**
 * 일시정지·재개·종료(해지). 하나의 DB 트랜잭션.
 *
 * - 일시정지: 오늘 이후 PENDING 회차를 취소하고 새 회차를 만들지 않는다.
 * - 재개: 오늘 이후 취소된 회차를 되살리고 빠진 회차를 만든다. 정지 기간의 지난 회차는 취소된 채로 둔다.
 * - 종료: 오늘 이후 PENDING 회차를 취소한다(명세 6.8). 기한 지난 PENDING은 "확인 필요"로 남긴다.
 */
class SetRuleStatusUseCase(
    private val recurring: RecurringRepository,
    private val runner: TransactionRunner,
    private val ids: IdGenerator,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    suspend operator fun invoke(ruleId: String, action: RuleStatusAction): SetRuleStatusResult = runner.inTransaction {
        val rule = recurring.findRule(ruleId) ?: return@inTransaction SetRuleStatusResult.NotFound
        val allowed = when (action) {
            RuleStatusAction.PAUSE -> rule.status == RuleStatus.ACTIVE
            RuleStatusAction.RESUME -> rule.status == RuleStatus.PAUSED
            RuleStatusAction.END -> rule.status != RuleStatus.ENDED
        }
        if (!allowed) return@inTransaction SetRuleStatusResult.NotAllowed(rule.status)

        val now = clock.now()
        val today = clock.todayIn(timeZone)
        val schedules = recurring.findScheduledByRule(rule.id)
        when (action) {
            RuleStatusAction.PAUSE, RuleStatusAction.END -> schedules
                .filter { it.status == ScheduleStatus.PENDING && it.date >= today }
                .forEach { recurring.updateScheduled(it.copy(status = ScheduleStatus.CANCELED, updatedAt = now)) }
            RuleStatusAction.RESUME -> {
                val end = rule.pattern.endDate
                schedules
                    .filter {
                        it.status == ScheduleStatus.CANCELED && it.transactionId == null && it.date >= today &&
                            (end == null || it.date <= end)
                    }
                    .forEach { recurring.updateScheduled(it.copy(status = ScheduleStatus.PENDING, updatedAt = now)) }
            }
        }
        val status = when (action) {
            RuleStatusAction.PAUSE -> RuleStatus.PAUSED
            RuleStatusAction.RESUME -> RuleStatus.ACTIVE
            RuleStatusAction.END -> RuleStatus.ENDED
        }
        val updated = rule.copy(status = status, updatedAt = now)
        recurring.updateRule(updated)
        if (status == RuleStatus.ACTIVE) materialize(recurring, updated, today, ids, clock)
        SetRuleStatusResult.Done
    }
}
