package io.github.chsssssss.moneybook.feature.recurring.domain.usecase

import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.DeleteTransactionResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.DeleteTransactionUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrencePatternError
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringTarget
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RuleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduleStatus
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakeRecurringRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn

/** 명세 17.2 반복 거래 시나리오(일정 계산은 RecurrenceEngineTest). 오늘 = 2026-12-17. */
class RecurringUseCasesTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate(y, m, day)
    private fun at(date: LocalDate) = date.atStartOfDayIn(TimeZone.UTC)

    private val clock = FixedClock(at(d(2026, 12, 17)))
    private val tz = TimeZone.UTC
    private var seq = 0
    private val ids = IdGenerator { "id-${++seq}" }
    private val accounts = FakeAccountRepository(
        listOf(account("bank", AccountType.BANK), account("savings", AccountType.INSTALLMENT_SAVINGS)),
    )
    private val categories = FakeCategoryRepository(
        listOf(category("rent", CategoryType.EXPENSE), category("salary", CategoryType.INCOME)),
    )
    private val transactions = FakeTransactionRepository()
    private val recurring = FakeRecurringRepository()
    private val runner = FakeTransactionRunner()

    private val save = SaveRecurringRuleUseCase(recurring, accounts, categories, runner, ids, clock, tz)
    private val setStatus = SetRuleStatusUseCase(recurring, runner, ids, clock, tz)
    private val confirm = ConfirmScheduledUseCase(recurring, transactions, accounts, categories, runner, ids, clock)
    private val skip = SkipScheduledUseCase(recurring, runner, clock)
    private val editOccurrence = EditOccurrenceUseCase(recurring, runner, clock)
    private val catchUp = CatchUpSchedulesUseCase(recurring, transactions, accounts, categories, runner, ids, clock, tz)
    private val delete = DeleteTransactionUseCase(transactions, runner, recurring)

    private fun rentInput(
        start: LocalDate = d(2026, 12, 25),
        end: LocalDate? = null,
        amount: Long = 500_000,
        frequency: RecurrenceFrequency = RecurrenceFrequency.MONTHLY,
        interval: Int = 1,
        autoConfirm: Boolean = false,
        variable: Boolean = false,
    ) = RecurringRuleInput(
        name = "월세",
        kind = RecurringKind.FIXED_EXPENSE,
        target = RecurringTarget.Expense(PaymentMethod.Account("bank"), "rent"),
        amount = amount,
        isVariableAmount = variable,
        frequency = frequency,
        interval = interval,
        startDate = start,
        endDate = end,
        autoConfirm = autoConfirm,
    )

    private suspend fun create(input: RecurringRuleInput = rentInput()): String =
        assertIs<SaveRecurringRuleResult.Saved>(save(null, input)).ruleId

    private fun schedule(ruleId: String, date: LocalDate) = recurring.byRule(ruleId).single { it.date == date }

    @Test
    fun newRuleCreatesThisMonthThroughTwelveMonthsAhead() = runTest {
        val ruleId = create()
        val all = recurring.byRule(ruleId)
        assertEquals(13, all.size)
        assertEquals(d(2026, 12, 25), all.first().date)
        assertEquals(d(2027, 12, 25), all.last().date)
        assertTrue(all.all { it.status == ScheduleStatus.PENDING && it.amount == 500_000L })
        assertEquals((0..12).toList(), all.map { it.occurrenceIndex })
    }

    @Test
    fun pastStartDateCreatesFromThisMonthOnly() = runTest {
        val ruleId = create(rentInput(start = d(2026, 6, 10)))
        val first = recurring.byRule(ruleId).first()
        assertEquals(6, first.occurrenceIndex)
        assertEquals(d(2026, 12, 10), first.date)
        assertTrue(first.isOverdue(d(2026, 12, 17)))
    }

    @Test
    fun catchUpIsIdempotent() = runTest {
        val ruleId = create()
        assertEquals(CatchUpResult(0, 0, 0), catchUp())
        assertEquals(CatchUpResult(0, 0, 0), catchUp())
        assertEquals(13, recurring.byRule(ruleId).size)
    }

    @Test
    fun catchUpAfterMonthsAwayFillsMissedOccurrences() = runTest {
        val ruleId = create()
        clock.current = at(d(2027, 4, 2))
        assertEquals(4, catchUp().created) // 생성 기간 끝이 2028-04-30으로 늘어남
        val all = recurring.byRule(ruleId)
        assertEquals((0..16).toList(), all.map { it.occurrenceIndex })
        assertEquals(d(2028, 4, 25), all.last().date)
    }

    @Test
    fun confirmCreatesTransactionOnceAndRejectsDuplicate() = runTest {
        val ruleId = create()
        val target = schedule(ruleId, d(2026, 12, 25))
        val confirmed = assertIs<ConfirmScheduledResult.Confirmed>(confirm(target.id))

        val txn = assertIs<Transaction.Expense>(transactions.findById(confirmed.transactionId))
        assertEquals(500_000L, txn.amount)
        assertEquals(d(2026, 12, 25), txn.date)
        assertEquals("월세", txn.description)
        assertEquals(PaymentMethod.Account("bank"), txn.payment)
        val linked = recurring.findScheduled(target.id)!!
        assertEquals(ScheduleStatus.CONFIRMED, linked.status)
        assertEquals(txn.id, linked.transactionId)

        assertEquals(ConfirmScheduledResult.AlreadySettled(ScheduleStatus.CONFIRMED), confirm(target.id))
        assertEquals(1, transactions.state.value.size)
    }

    @Test
    fun variableAmountConfirmsWithActualAmountAndDate() = runTest {
        val ruleId = create(rentInput(amount = 80_000, variable = true))
        val target = schedule(ruleId, d(2026, 12, 25))
        val confirmed = assertIs<ConfirmScheduledResult.Confirmed>(confirm(target.id, amount = 83_450, date = d(2026, 12, 26)))
        val txn = transactions.findById(confirmed.transactionId)!!
        assertEquals(83_450L, txn.amount)
        assertEquals(d(2026, 12, 26), txn.date)
    }

    @Test
    fun skipLeavesNoTransactionAndBlocksConfirm() = runTest {
        val ruleId = create()
        val target = schedule(ruleId, d(2026, 12, 25))
        assertEquals(ScheduleChangeResult.Done, skip(target.id))
        assertEquals(ScheduleStatus.SKIPPED, recurring.findScheduled(target.id)?.status)
        assertEquals(ConfirmScheduledResult.AlreadySettled(ScheduleStatus.SKIPPED), confirm(target.id))
        assertTrue(transactions.state.value.isEmpty())
    }

    @Test
    fun editedOccurrenceSurvivesRuleAmountChangeAndConfirmedStaysUnchanged() = runTest {
        val ruleId = create()
        val first = schedule(ruleId, d(2026, 12, 25))
        val confirmed = assertIs<ConfirmScheduledResult.Confirmed>(confirm(first.id))
        val feb = schedule(ruleId, d(2027, 2, 25))
        assertEquals(ScheduleChangeResult.Done, editOccurrence(feb.id, 450_000, d(2027, 2, 27)))

        assertIs<SaveRecurringRuleResult.Saved>(save(ruleId, rentInput(amount = 550_000)))

        assertEquals(500_000L, transactions.findById(confirmed.transactionId)?.amount)
        assertEquals(500_000L, recurring.findScheduled(first.id)?.amount)
        val editedAfter = recurring.findScheduled(feb.id)!!
        assertEquals(450_000L, editedAfter.amount)
        assertEquals(d(2027, 2, 27), editedAfter.date)
        assertEquals(550_000L, schedule(ruleId, d(2027, 1, 25)).amount)
        assertEquals(ScheduleChangeResult.AmountNotPositive, editOccurrence(feb.id, 0, d(2027, 2, 27)))
        assertEquals(ScheduleChangeResult.AlreadySettled(ScheduleStatus.CONFIRMED), editOccurrence(first.id, 1, d(2027, 1, 1)))
    }

    @Test
    fun pauseCancelsFuturePendingAndResumeRevivesThem() = runTest {
        val ruleId = create(rentInput(start = d(2026, 12, 10)))
        val overdue = schedule(ruleId, d(2026, 12, 10))
        assertEquals(SetRuleStatusResult.Done, setStatus(ruleId, RuleStatusAction.PAUSE))

        assertEquals(ScheduleStatus.PENDING, recurring.findScheduled(overdue.id)?.status)
        assertTrue(recurring.byRule(ruleId).filter { it.date > d(2026, 12, 17) }.all { it.status == ScheduleStatus.CANCELED })
        clock.current = at(d(2027, 3, 1))
        assertEquals(0, catchUp().created)

        assertEquals(SetRuleStatusResult.Done, setStatus(ruleId, RuleStatusAction.RESUME))
        val all = recurring.byRule(ruleId)
        // 정지 동안 지난 회차는 취소된 채, 오늘 이후는 되살아나고 빠진 회차도 생긴다
        assertEquals(ScheduleStatus.CANCELED, schedule(ruleId, d(2027, 2, 10)).status)
        assertEquals(ScheduleStatus.PENDING, schedule(ruleId, d(2027, 3, 10)).status)
        assertEquals(d(2028, 3, 10), all.last().date)
        assertEquals(SetRuleStatusResult.NotAllowed(RuleStatus.ACTIVE), setStatus(ruleId, RuleStatusAction.RESUME))
    }

    @Test
    fun endCancelsFuturePendingAndStopsCreation() = runTest {
        val ruleId = create()
        val confirmed = assertIs<ConfirmScheduledResult.Confirmed>(confirm(schedule(ruleId, d(2026, 12, 25)).id))
        clock.current = at(d(2027, 1, 30))
        assertEquals(SetRuleStatusResult.Done, setStatus(ruleId, RuleStatusAction.END))

        assertEquals(ScheduleStatus.PENDING, schedule(ruleId, d(2027, 1, 25)).status) // 기한 지난 회차는 확인 필요로 남음
        assertTrue(recurring.byRule(ruleId).filter { it.date >= d(2027, 1, 30) }.all { it.status == ScheduleStatus.CANCELED })
        assertEquals(500_000L, transactions.findById(confirmed.transactionId)?.amount)
        clock.current = at(d(2027, 6, 1))
        assertEquals(0, catchUp().created)
        assertEquals(SetRuleStatusResult.NotAllowed(RuleStatus.ENDED), setStatus(ruleId, RuleStatusAction.RESUME))
        assertEquals(SaveRecurringRuleResult.Invalid(listOf(RecurringRuleError.RuleEnded)), save(ruleId, rentInput()))
    }

    @Test
    fun scheduleChangeSplitsRuleAndKeepsConfirmedHistory() = runTest {
        val oldId = create()
        val confirmed = assertIs<ConfirmScheduledResult.Confirmed>(confirm(schedule(oldId, d(2026, 12, 25)).id))

        // 매월 25일 → 2027-03-01부터 매월 1일
        val newId = assertIs<SaveRecurringRuleResult.Saved>(save(oldId, rentInput(start = d(2027, 3, 1)))).ruleId

        val old = recurring.findRule(oldId)!!
        assertEquals(d(2027, 2, 28), old.pattern.endDate)
        assertEquals(RuleStatus.ACTIVE, old.status)
        assertTrue(recurring.byRule(oldId).filter { it.date >= d(2027, 3, 1) }.all { it.status == ScheduleStatus.CANCELED })
        assertEquals(ScheduleStatus.PENDING, schedule(oldId, d(2027, 2, 25)).status)
        assertEquals(500_000L, transactions.findById(confirmed.transactionId)?.amount)

        val new = recurring.findRule(newId)!!
        assertEquals(oldId, new.previousRuleId)
        assertEquals(d(2027, 3, 1), recurring.byRule(newId).first().date)

        // 다시 만들어도 기존 규칙은 더 만들지 않는다(종료일 이후)
        clock.current = at(d(2027, 5, 1))
        catchUp()
        assertTrue(recurring.byRule(oldId).none { it.status == ScheduleStatus.PENDING && it.date >= d(2027, 3, 1) })
    }

    @Test
    fun scheduleChangeBeforeSettledOccurrenceIsRejected() = runTest {
        val ruleId = create()
        val jan = schedule(ruleId, d(2027, 1, 25))
        skip(jan.id)
        val result = save(ruleId, rentInput(start = d(2027, 1, 20)))
        assertEquals(SaveRecurringRuleResult.Invalid(listOf(RecurringRuleError.ChangeBeforeSettled(d(2027, 1, 25)))), result)
    }

    @Test
    fun splitAtOrBeforeStartEndsOldRule() = runTest {
        val oldId = create(rentInput(start = d(2027, 2, 1)))
        val newId = assertIs<SaveRecurringRuleResult.Saved>(save(oldId, rentInput(start = d(2027, 1, 15)))).ruleId
        assertEquals(RuleStatus.ENDED, recurring.findRule(oldId)?.status)
        assertTrue(recurring.byRule(oldId).all { it.status == ScheduleStatus.CANCELED })
        assertEquals(d(2027, 1, 15), recurring.byRule(newId).first().date)
    }

    @Test
    fun endDateShortenedCancelsAndExtendedRevives() = runTest {
        val ruleId = create()
        save(ruleId, rentInput(end = d(2027, 3, 31)))
        assertEquals(4, recurring.byRule(ruleId).count { it.status == ScheduleStatus.PENDING })

        save(ruleId, rentInput(end = d(2027, 6, 30)))
        assertEquals(7, recurring.byRule(ruleId).count { it.status == ScheduleStatus.PENDING })
        assertEquals(ScheduleStatus.PENDING, schedule(ruleId, d(2027, 6, 25)).status)
    }

    @Test
    fun autoConfirmOnlyForOptedInFixedAmountDueOccurrences() = runTest {
        val auto = create(rentInput(start = d(2026, 12, 10), autoConfirm = true))
        val variable = create(rentInput(start = d(2026, 12, 10), autoConfirm = true, variable = true))
        val manual = create(rentInput(start = d(2026, 12, 10)))

        assertEquals(CatchUpResult(created = 0, autoConfirmed = 1, autoConfirmFailed = 0), catchUp())
        assertEquals(ScheduleStatus.CONFIRMED, schedule(auto, d(2026, 12, 10)).status)
        assertEquals(ScheduleStatus.PENDING, schedule(auto, d(2027, 1, 10)).status)
        assertEquals(ScheduleStatus.PENDING, schedule(variable, d(2026, 12, 10)).status)
        assertEquals(ScheduleStatus.PENDING, schedule(manual, d(2026, 12, 10)).status)

        assertEquals(0, catchUp().autoConfirmed) // 다시 불러도 중복 확정 없음
        assertEquals(1, transactions.state.value.size)
    }

    @Test
    fun autoConfirmFailureLeavesOccurrencePending() = runTest {
        val ruleId = create(rentInput(start = d(2026, 12, 10), autoConfirm = true))
        accounts.update(account("bank", AccountType.BANK, isActive = false))
        assertEquals(CatchUpResult(0, 0, 1), catchUp())
        assertEquals(ScheduleStatus.PENDING, schedule(ruleId, d(2026, 12, 10)).status)
        assertTrue(transactions.state.value.isEmpty())
    }

    @Test
    fun invalidInputIsRejectedWithoutSaving() = runTest {
        val result = save(
            null,
            rentInput(interval = 0).copy(
                name = "  ",
                target = RecurringTarget.Expense(PaymentMethod.Account("ghost"), "salary"),
            ),
        )
        val errors = assertIs<SaveRecurringRuleResult.Invalid>(result).errors
        assertTrue(RecurringRuleError.NameBlank in errors)
        assertTrue(RecurringRuleError.Pattern(RecurrencePatternError.IntervalOutOfRange) in errors)
        assertTrue(RecurringRuleError.Target(TransactionValidationError.AccountNotFound("ghost")) in errors)
        assertTrue(
            RecurringRuleError.Target(TransactionValidationError.CategoryTypeMismatch("salary", CategoryType.EXPENSE)) in errors,
        )
        assertTrue(recurring.rules.value.isEmpty())
        assertEquals(
            SaveRecurringRuleResult.Invalid(listOf(RecurringRuleError.Pattern(RecurrencePatternError.EndBeforeStart))),
            save(null, rentInput(end = d(2026, 12, 1))),
        )
    }

    @Test
    fun transferRuleConfirmsAsTransfer() = runTest {
        val ruleId = create(
            rentInput().copy(
                name = "적금 자동이체",
                kind = RecurringKind.TRANSFER,
                target = RecurringTarget.Transfer("bank", "savings"),
            ),
        )
        val confirmed = assertIs<ConfirmScheduledResult.Confirmed>(confirm(schedule(ruleId, d(2026, 12, 25)).id))
        val txn = assertIs<Transaction.Transfer>(transactions.findById(confirmed.transactionId))
        assertEquals("savings", txn.toAccountId)
    }

    @Test
    fun deletingConfirmedTransactionReturnsOccurrenceToPending() = runTest {
        val ruleId = create()
        val target = schedule(ruleId, d(2026, 12, 25))
        val confirmed = assertIs<ConfirmScheduledResult.Confirmed>(confirm(target.id))
        assertEquals(DeleteTransactionResult.Deleted, delete(confirmed.transactionId))
        val released = recurring.findScheduled(target.id)!!
        assertEquals(ScheduleStatus.PENDING, released.status)
        assertNull(released.transactionId)
        assertIs<ConfirmScheduledResult.Confirmed>(confirm(target.id))
    }
}
