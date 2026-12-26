package io.github.chsssssss.moneybook.feature.recurring.domain.usecase

import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringTarget
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduleStatus
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakePaymentCardSource
import io.github.chsssssss.moneybook.testing.FakeRecurringRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import io.github.chsssssss.moneybook.feature.yearend.domain.repository.TaxPurposeReaderSource
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeHistory
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeReader
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn

/** 카드로 결제하는 정기 지출(명세 15.1 구독). 오늘 = 2026-12-17. */
class RecurringCardPaymentTest {
    private val clock = FixedClock(LocalDate(2026, 12, 17).atStartOfDayIn(TimeZone.UTC))
    private val tz = TimeZone.UTC
    private var seq = 0
    private val ids = IdGenerator { "id-${++seq}" }
    private val accounts = FakeAccountRepository(listOf(account("bank", AccountType.BANK)))
    private val categories = FakeCategoryRepository(listOf(category("sub", CategoryType.EXPENSE)))
    private val cards = FakePaymentCardSource(
        listOf(FakePaymentCardSource.credit("credit"), FakePaymentCardSource.check("check", "bank"), FakePaymentCardSource.credit("old", isActive = false)),
    )
    private val transactions = FakeTransactionRepository()
    private val recurring = FakeRecurringRepository()
    private val runner = FakeTransactionRunner()

    private val save = SaveRecurringRuleUseCase(recurring, accounts, categories, runner, ids, clock, tz, cards)
    private val confirm = ConfirmScheduledUseCase(recurring, transactions, accounts, categories, runner, ids, clock, cards)
    private val catchUp = CatchUpSchedulesUseCase(recurring, transactions, accounts, categories, runner, ids, clock, tz, cards)

    private fun input(payment: PaymentMethod, autoConfirm: Boolean = false, start: LocalDate = LocalDate(2026, 12, 20)) =
        RecurringRuleInput(
            name = "구독",
            kind = RecurringKind.SUBSCRIPTION,
            target = RecurringTarget.Expense(payment, "sub"),
            amount = 13_500,
            isVariableAmount = false,
            frequency = RecurrenceFrequency.MONTHLY,
            interval = 1,
            startDate = start,
            endDate = null,
            autoConfirm = autoConfirm,
        )

    @Test
    fun creditCardRuleConfirmsIntoCreditCardExpense() = runTest {
        val ruleId = assertIs<SaveRecurringRuleResult.Saved>(save(null, input(PaymentMethod.CreditCard("credit")))).ruleId
        val first = recurring.byRule(ruleId).first()
        assertEquals(LocalDate(2026, 12, 20), first.date)

        val result = assertIs<ConfirmScheduledResult.Confirmed>(confirm(first.id))
        val expense = assertIs<Transaction.Expense>(transactions.findById(result.transactionId))
        assertEquals(PaymentMethod.CreditCard("credit"), expense.payment)
        assertEquals(13_500L, expense.amount)
        assertEquals(ScheduleStatus.CONFIRMED, recurring.findScheduled(first.id)?.status)
    }

    @Test
    fun confirmedExpenseGetsTaxPurposeFromName() = runTest {
        val source = TaxPurposeReaderSource {
            val past = Transaction.Expense(
                "past", 1_000, LocalDate(2026, 11, 1), PaymentMethod.CreditCard("credit"), "sub", description = "모임",
                createdAt = clock.now(), updatedAt = clock.now(), taxTreatment = TaxTreatment.CULTURE,
            )
            flowOf(TaxPurposeReader(emptyMap(), TaxPurposeHistory.from(listOf(past))))
        }
        val confirm = ConfirmScheduledUseCase(recurring, transactions, accounts, categories, runner, ids, clock, cards, source)
        suspend fun taxOf(name: String, payment: PaymentMethod): TaxTreatment {
            val ruleId = assertIs<SaveRecurringRuleResult.Saved>(save(null, input(payment).copy(name = name))).ruleId
            val result = assertIs<ConfirmScheduledResult.Confirmed>(confirm(recurring.byRule(ruleId).first().id))
            return assertIs<Transaction.Expense>(transactions.findById(result.transactionId)).taxTreatment
        }
        val credit = PaymentMethod.CreditCard("credit")
        assertEquals(TaxTreatment.PUBLIC_TRANSPORT, taxOf("지하철 정기권", credit))
        assertEquals(TaxTreatment.CULTURE, taxOf("모임", credit))
        assertEquals(TaxTreatment.AUTO, taxOf("넷플릭스", credit))
        assertEquals(TaxTreatment.AUTO, taxOf("지하철 정기권", PaymentMethod.Account("bank")))
    }

    @Test
    fun checkCardRuleKeepsLinkedAccountSnapshot() = runTest {
        val ruleId = assertIs<SaveRecurringRuleResult.Saved>(save(null, input(PaymentMethod.CheckCard("check", "bank")))).ruleId
        val result = assertIs<ConfirmScheduledResult.Confirmed>(confirm(recurring.byRule(ruleId).first().id))
        assertEquals(PaymentMethod.CheckCard("check", "bank"), (transactions.findById(result.transactionId) as Transaction.Expense).payment)
    }

    @Test
    fun unknownInactiveOrMismatchedCardIsRejected() = runTest {
        fun errorsOf(result: SaveRecurringRuleResult) =
            assertIs<SaveRecurringRuleResult.Invalid>(result).errors.filterIsInstance<RecurringRuleError.Target>().map { it.error }
        assertEquals(listOf(TransactionValidationError.CardNotFound("ghost")), errorsOf(save(null, input(PaymentMethod.CreditCard("ghost")))))
        assertEquals(listOf(TransactionValidationError.CardInactive("old")), errorsOf(save(null, input(PaymentMethod.CreditCard("old")))))
        assertTrue(errorsOf(save(null, input(PaymentMethod.CreditCard("check")))).single() is TransactionValidationError.CardKindMismatch)
    }

    @Test
    fun withoutCardSourceCardRuleIsRejected() = runTest {
        val noCards = SaveRecurringRuleUseCase(recurring, accounts, categories, runner, ids, clock, tz)
        assertIs<SaveRecurringRuleResult.Invalid>(noCards(null, input(PaymentMethod.CreditCard("credit"))))
    }

    @Test
    fun catchUpAutoConfirmsDueCardOccurrence() = runTest {
        val ruleId = assertIs<SaveRecurringRuleResult.Saved>(
            save(null, input(PaymentMethod.CreditCard("credit"), autoConfirm = true, start = LocalDate(2026, 12, 10))),
        ).ruleId
        val result = catchUp()
        assertEquals(1, result.autoConfirmed)
        assertEquals(0, result.autoConfirmFailed)
        assertEquals(ScheduleStatus.CONFIRMED, recurring.byRule(ruleId).first().status)
    }
}
