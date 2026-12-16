package io.github.chsssssss.moneybook.feature.recurring.data

import io.github.chsssssss.moneybook.core.database.AppDatabase
import io.github.chsssssss.moneybook.core.database.RoomTransactionRunner
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.asset.data.repository.RoomAccountRepository
import io.github.chsssssss.moneybook.feature.ledger.data.repository.RoomCategoryRepository
import io.github.chsssssss.moneybook.feature.ledger.data.repository.RoomTransactionRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.DeleteTransactionResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.DeleteTransactionUseCase
import io.github.chsssssss.moneybook.feature.recurring.data.repository.RoomRecurringRepository
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringTarget
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.CatchUpSchedulesUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ConfirmScheduledResult
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ConfirmScheduledUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.RecurringRuleInput
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SaveRecurringRuleResult
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SaveRecurringRuleUseCase
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.createTestDatabase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/** 실제 DB(인메모리)에서 규칙 저장·따라잡기·확정·삭제가 함께 동작하는지 확인한다. 오늘 = 2026-12-17(UTC). */
class RoomRecurringTest {
    private lateinit var db: AppDatabase
    private lateinit var recurring: RoomRecurringRepository
    private lateinit var transactions: RoomTransactionRepository
    private lateinit var save: SaveRecurringRuleUseCase
    private lateinit var confirm: ConfirmScheduledUseCase
    private lateinit var catchUp: CatchUpSchedulesUseCase
    private lateinit var delete: DeleteTransactionUseCase

    @BeforeTest
    fun setUp() = runTest {
        db = createTestDatabase()
        val clock = FixedClock(T0)
        var seq = 0
        val ids = IdGenerator { "id-${++seq}" }
        val runner = RoomTransactionRunner(db)
        val accounts = RoomAccountRepository(db.accountDao())
        val categories = RoomCategoryRepository(db.categoryDao())
        transactions = RoomTransactionRepository(db.ledgerTransactionDao())
        recurring = RoomRecurringRepository(db.recurringRuleDao(), db.scheduledTransactionDao(), clock)
        save = SaveRecurringRuleUseCase(recurring, accounts, categories, runner, ids, clock, TimeZone.UTC)
        confirm = ConfirmScheduledUseCase(recurring, transactions, accounts, categories, runner, ids, clock)
        catchUp = CatchUpSchedulesUseCase(recurring, transactions, accounts, categories, runner, ids, clock, TimeZone.UTC)
        delete = DeleteTransactionUseCase(transactions, runner, recurring)
        accounts.insert(account("bank", AccountType.BANK))
        categories.insert(category("rent", CategoryType.EXPENSE))
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun saveCatchUpConfirmAndDeleteRoundTrip() = runTest {
        val input = RecurringRuleInput(
            name = "월세",
            kind = RecurringKind.FIXED_EXPENSE,
            target = RecurringTarget.Expense(PaymentMethod.Account("bank"), "rent"),
            amount = 500_000,
            isVariableAmount = false,
            frequency = RecurrenceFrequency.MONTHLY,
            interval = 1,
            startDate = LocalDate(2027, 1, 31),
            endDate = null,
            autoConfirm = false,
        )
        val ruleId = assertIs<SaveRecurringRuleResult.Saved>(save(null, input)).ruleId
        assertEquals(input.target, recurring.findRule(ruleId)?.target)
        val schedules = recurring.findScheduledByRule(ruleId)
        assertEquals(12, schedules.size)
        assertEquals(LocalDate(2027, 2, 28), schedules[1].date)
        assertEquals(0, catchUp().created)

        val confirmed = assertIs<ConfirmScheduledResult.Confirmed>(confirm(schedules[0].id))
        assertEquals(listOf(confirmed.transactionId), transactions.observeAll().first().map { it.id })
        assertEquals(ConfirmScheduledResult.AlreadySettled(ScheduleStatus.CONFIRMED), confirm(schedules[0].id))
        assertEquals(1, recurring.observeScheduledBetween(LocalDate(2027, 1, 1), LocalDate(2027, 1, 31)).first().size)

        assertEquals(DeleteTransactionResult.Deleted, delete(confirmed.transactionId))
        assertEquals(ScheduleStatus.PENDING, recurring.findScheduled(schedules[0].id)?.status)
        assertEquals(emptyList(), transactions.observeAll().first())
    }
}
