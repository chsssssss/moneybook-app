package io.github.chsssssss.moneybook.feature.recurring.domain.usecase

import io.github.chsssssss.moneybook.core.model.CardRef
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.PaymentCardSource
import kotlinx.coroutines.flow.first
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.TransactionValidationContext
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.model.TransactionValidationResult
import io.github.chsssssss.moneybook.core.model.TransactionValidator
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.core.util.TransactionRunner
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CategoryRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringRule
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduledTransaction
import io.github.chsssssss.moneybook.feature.recurring.domain.repository.RecurringRepository
import io.github.chsssssss.moneybook.feature.recurring.domain.service.RecurringScheduler
import io.github.chsssssss.moneybook.feature.yearend.domain.repository.TaxPurposeReaderSource
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

sealed interface ConfirmScheduledResult {
    data class Confirmed(val transactionId: String) : ConfirmScheduledResult
    data object NotFound : ConfirmScheduledResult

    /** 이미 확정·건너뛰기·취소된 회차(중복 확정 방지). */
    data class AlreadySettled(val status: ScheduleStatus) : ConfirmScheduledResult
    data class Invalid(val errors: List<TransactionValidationError>) : ConfirmScheduledResult
}

sealed interface ScheduleChangeResult {
    data object Done : ScheduleChangeResult
    data object NotFound : ScheduleChangeResult
    data class AlreadySettled(val status: ScheduleStatus) : ScheduleChangeResult
    data object AmountNotPositive : ScheduleChangeResult
}

/** 따라잡기 결과. [autoConfirmFailed]는 검증 실패(비활성 계좌 등)로 PENDING에 남은 자동 확정 대상 수. */
data class CatchUpResult(val created: Int, val autoConfirmed: Int, val autoConfirmFailed: Int)

/** 결제 카드 목록을 검증용 참조로 바꾼다(비활성 카드 포함). */
internal suspend fun PaymentCardSource.cardRefs(): Map<String, CardRef> =
    observeCards().first().associate { it.id to CardRef(it.id, it.kind, it.isActive) }

/**
 * 회차 1건을 확정한다: 거래 생성 + 회차 CONFIRMED + 거래 ID 연결.
 * 호출하는 쪽이 하나의 DB 트랜잭션 안에서 부른다(원자성).
 */
internal class ScheduleConfirmer(
    private val recurring: RecurringRepository,
    private val transactions: TransactionRepository,
    private val accounts: AccountRepository,
    private val categories: CategoryRepository,
    private val ids: IdGenerator,
    private val clock: Clock,
    private val cards: PaymentCardSource,
    private val taxPurposes: TaxPurposeReaderSource,
) {
    suspend fun confirm(
        schedule: ScheduledTransaction,
        rule: RecurringRule,
        amount: Long,
        date: LocalDate,
    ): ConfirmScheduledResult {
        if (schedule.status != ScheduleStatus.PENDING) return ConfirmScheduledResult.AlreadySettled(schedule.status)
        val now = clock.now()
        val transaction = rule.toTransaction(ids.newId(), amount, date, now).withTaxPurpose()
        val context = TransactionValidationContext(
            accounts = accounts.getAccounts().associateBy { it.id },
            categories = categories.getCategories().associateBy { it.id },
            cards = cards.cardRefs(),
        )
        return when (val result = TransactionValidator.validate(transaction, context)) {
            is TransactionValidationResult.Invalid -> ConfirmScheduledResult.Invalid(result.errors)
            TransactionValidationResult.Valid -> {
                transactions.insert(transaction)
                recurring.updateScheduled(
                    schedule.copy(status = ScheduleStatus.CONFIRMED, transactionId = transaction.id, updatedAt = now),
                )
                ConfirmScheduledResult.Confirmed(transaction.id)
            }
        }
    }

    /** 지출이면 새 기록과 같은 규칙으로 연말정산 종류를 정한다. 고르는 화면이 없어 현금영수증은 받지 않은 것으로 본다. */
    private suspend fun Transaction.withTaxPurpose(): Transaction {
        if (this !is Transaction.Expense) return this
        val paidByCard = payment !is PaymentMethod.Account
        return copy(taxTreatment = taxPurposes.observe(null).first().treatmentFor(description, categoryId, paidByCard))
    }
}

/**
 * 회차를 확정한다. 변동 금액 회차는 [amount]로 실제 금액을, [date]로 실제 날짜를 줄 수 있다
 * (없으면 회차의 금액·날짜). 확정 거래는 잔액·통계에 반영된다.
 */
class ConfirmScheduledUseCase(
    private val recurring: RecurringRepository,
    transactions: TransactionRepository,
    accounts: AccountRepository,
    categories: CategoryRepository,
    private val runner: TransactionRunner,
    ids: IdGenerator,
    clock: Clock,
    cards: PaymentCardSource = PaymentCardSource.None,
    taxPurposes: TaxPurposeReaderSource = TaxPurposeReaderSource.WordsOnly,
) {
    private val confirmer = ScheduleConfirmer(recurring, transactions, accounts, categories, ids, clock, cards, taxPurposes)

    suspend operator fun invoke(scheduleId: String, amount: Long? = null, date: LocalDate? = null): ConfirmScheduledResult =
        runner.inTransaction {
            val schedule = recurring.findScheduled(scheduleId) ?: return@inTransaction ConfirmScheduledResult.NotFound
            val rule = recurring.findRule(schedule.ruleId) ?: return@inTransaction ConfirmScheduledResult.NotFound
            confirmer.confirm(schedule, rule, amount ?: schedule.amount, date ?: schedule.date)
        }
}

/** 이번 회차만 건너뛴다(PENDING → SKIPPED). 거래는 만들지 않는다. */
class SkipScheduledUseCase(
    private val recurring: RecurringRepository,
    private val runner: TransactionRunner,
    private val clock: Clock,
) {
    suspend operator fun invoke(scheduleId: String): ScheduleChangeResult = runner.inTransaction {
        val schedule = recurring.findScheduled(scheduleId) ?: return@inTransaction ScheduleChangeResult.NotFound
        if (schedule.status != ScheduleStatus.PENDING) return@inTransaction ScheduleChangeResult.AlreadySettled(schedule.status)
        recurring.updateScheduled(schedule.copy(status = ScheduleStatus.SKIPPED, updatedAt = clock.now()))
        ScheduleChangeResult.Done
    }
}

/** 이 회차만 날짜·금액을 바꾼다. 이후 규칙을 바꿔도 이 회차는 덮어쓰지 않는다. */
class EditOccurrenceUseCase(
    private val recurring: RecurringRepository,
    private val runner: TransactionRunner,
    private val clock: Clock,
) {
    suspend operator fun invoke(scheduleId: String, amount: Long, date: LocalDate): ScheduleChangeResult = runner.inTransaction {
        val schedule = recurring.findScheduled(scheduleId) ?: return@inTransaction ScheduleChangeResult.NotFound
        if (schedule.status != ScheduleStatus.PENDING) return@inTransaction ScheduleChangeResult.AlreadySettled(schedule.status)
        if (amount <= 0) return@inTransaction ScheduleChangeResult.AmountNotPositive
        recurring.updateScheduled(schedule.copy(amount = amount, date = date, isModified = true, updatedAt = clock.now()))
        ScheduleChangeResult.Done
    }
}

/**
 * 앱 시작·포그라운드 복귀 때 부른다(멱등). ADR-0005 초안의 따라잡기 순서:
 * ① 활성 규칙마다 생성 기간(이번 달 ~ 12개월 뒤)까지 빠진 회차 생성
 * ② 자동 확정 대상(옵트인 + 고정 금액 + 날짜 도래) 확정
 * ③ 나머지 기한 지난 PENDING은 그대로 두어 "확인 필요"로 표시된다.
 * 규칙마다 하나의 DB 트랜잭션으로 처리한다.
 */
class CatchUpSchedulesUseCase(
    private val recurring: RecurringRepository,
    transactions: TransactionRepository,
    accounts: AccountRepository,
    categories: CategoryRepository,
    private val runner: TransactionRunner,
    private val ids: IdGenerator,
    private val clock: Clock,
    private val timeZone: TimeZone,
    cards: PaymentCardSource = PaymentCardSource.None,
    taxPurposes: TaxPurposeReaderSource = TaxPurposeReaderSource.WordsOnly,
) {
    private val confirmer = ScheduleConfirmer(recurring, transactions, accounts, categories, ids, clock, cards, taxPurposes)

    suspend operator fun invoke(): CatchUpResult {
        val today = clock.todayIn(timeZone)
        var created = 0
        var confirmed = 0
        var failed = 0
        for (rule in recurring.findActiveRules()) {
            runner.inTransaction {
                created += materialize(recurring, rule, today, ids, clock)
                val schedules = recurring.findScheduledByRule(rule.id)
                for (due in RecurringScheduler.dueForAutoConfirm(rule, schedules, today)) {
                    when (confirmer.confirm(due, rule, due.amount, due.date)) {
                        is ConfirmScheduledResult.Confirmed -> confirmed++
                        else -> failed++
                    }
                }
            }
        }
        return CatchUpResult(created, confirmed, failed)
    }
}

/** [rule]의 빠진 회차를 만든다. 트랜잭션 안에서 부른다. @return 새로 만든 개수 */
internal suspend fun materialize(
    recurring: RecurringRepository,
    rule: RecurringRule,
    today: LocalDate,
    ids: IdGenerator,
    clock: Clock,
): Int {
    val existing = recurring.findScheduledByRule(rule.id)
    val occurrences = RecurringScheduler.occurrencesToCreate(rule, existing, today)
    if (occurrences.isEmpty()) return 0
    val now = clock.now()
    return recurring.insertMissing(
        occurrences.map {
            ScheduledTransaction(
                id = ids.newId(),
                ruleId = rule.id,
                occurrenceIndex = it.index,
                date = it.date,
                amount = rule.amount,
                status = ScheduleStatus.PENDING,
                createdAt = now,
                updatedAt = now,
            )
        },
    )
}
