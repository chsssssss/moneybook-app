package io.github.chsssssss.moneybook.feature.card.domain

import io.github.chsssssss.moneybook.core.datetime.CurrentDate
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.ExclusionType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.PerformanceOverride
import io.github.chsssssss.moneybook.core.model.PerformanceTag
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformancePolicy
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceBasis
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformancePolicyError
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceTier
import io.github.chsssssss.moneybook.feature.card.domain.usecase.AddAdjustmentResult
import io.github.chsssssss.moneybook.feature.card.domain.usecase.AddPerformanceAdjustmentUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.CardInput
import io.github.chsssssss.moneybook.feature.card.domain.usecase.CardInputError
import io.github.chsssssss.moneybook.feature.card.domain.usecase.DeletePerformanceAdjustmentUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.ObserveCardDetailUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.ObserveCardOverviewUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardPolicyResult
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardPolicyUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardResult
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SetCardActiveUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveTransactionResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveTransactionUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrencePattern
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringRule
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringTarget
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RuleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduledTransaction
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ObserveScheduledPeriodUseCase
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCardRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakeRecurringRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.DAY
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.cardPayment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 카드 등록·정책·보정·목록 UseCase. 오늘 = 2026-12-16(UTC). 카드·정책은 가상 값이다. */
class CardUseCasesTest {
    private val clock = FixedClock(T0)
    private val tz = TimeZone.UTC
    private val currentDate = CurrentDate(clock) { tz }
    private var seq = 0
    private val ids = IdGenerator { "id-${++seq}" }
    private val accounts = FakeAccountRepository(listOf(account("bank"), account("old", isActive = false)))
    private val cards = FakeCardRepository()
    private val transactions = FakeTransactionRepository()
    private val recurring = FakeRecurringRepository()
    private val runner = FakeTransactionRunner()

    private val saveCard = SaveCardUseCase(cards, accounts, runner, ids, clock, TimeZone.UTC)
    private fun credit(name: String = "가상 신용카드", start: Int? = 1, payment: Int? = 14, id: String? = null) =
        CardInput(id, name, CardKind.CREDIT, "bank", start, payment)

    private suspend fun savedId(input: CardInput): String = assertIs<SaveCardResult.Saved>(saveCard(input)).cardId

    @Test
    fun savesNewCardWithNextSortOrder() = runTest {
        val first = savedId(credit())
        val second = savedId(CardInput(null, "  가상 체크카드 ", CardKind.CHECK, "bank"))

        val check = cards.findById(second)!!
        assertEquals("가상 체크카드", check.name)
        assertEquals(1, check.sortOrder)
        assertTrue(check.isActive)
        assertEquals(1, cards.findById(first)!!.billingCycle?.startDay)
        assertNull(check.billingCycle)
    }

    @Test
    fun rejectsInvalidCardInput() = runTest {
        fun errors(result: SaveCardResult) = assertIs<SaveCardResult.Invalid>(result).errors

        assertEquals(listOf(CardInputError.NameBlank), errors(saveCard(credit(name = " "))))
        assertEquals(listOf(CardInputError.NameTooLong), errors(saveCard(credit(name = "가".repeat(31)))))
        assertEquals(listOf(CardInputError.LinkedAccountRequired), errors(saveCard(CardInput(null, "체크", CardKind.CHECK, null))))
        assertEquals(listOf(CardInputError.AccountNotFound("ghost")), errors(saveCard(CardInput(null, "체크", CardKind.CHECK, "ghost"))))
        assertEquals(listOf(CardInputError.AccountInactive("old")), errors(saveCard(CardInput(null, "체크", CardKind.CHECK, "old"))))
        assertEquals(listOf(CardInputError.BillingIncomplete), errors(saveCard(credit(payment = null))))
        assertEquals(listOf(CardInputError.BillingDayOutOfRange), errors(saveCard(credit(start = 29))))
        assertEquals(listOf(CardInputError.BillingDayOutOfRange), errors(saveCard(credit(payment = 32))))
        assertEquals(listOf(CardInputError.BillingNotForCheckCard), errors(saveCard(CardInput(null, "체크", CardKind.CHECK, "bank", 1, 14))))
    }

    @Test
    fun creditCardMayOmitAccountAndBilling() = runTest {
        val id = savedId(CardInput(null, "가상 신용카드", CardKind.CREDIT, null))

        assertNull(cards.findById(id)!!.linkedAccountId)
        assertNull(cards.findById(id)!!.billingCycle)
    }

    @Test
    fun editKeepsKindAndAllowsCurrentInactiveAccount() = runTest {
        val id = savedId(CardInput(null, "가상 체크카드", CardKind.CHECK, "bank"))
        accounts.update(accounts.findById("bank")!!.copy(isActive = false))

        assertIs<SaveCardResult.Saved>(saveCard(CardInput(id, "새 이름", CardKind.CHECK, "bank")))
        assertEquals("새 이름", cards.findById(id)!!.name)
        assertEquals(
            listOf(CardInputError.KindChangeNotAllowed),
            assertIs<SaveCardResult.Invalid>(saveCard(CardInput(id, "새 이름", CardKind.CREDIT, "bank"))).errors,
        )
        assertEquals(SaveCardResult.NotFound, saveCard(CardInput("ghost", "x", CardKind.CHECK, "bank")))
    }

    @Test
    fun deactivatedCardIsKeptAndRejectedForNewTransactions() = runTest {
        val id = savedId(credit())
        val setActive = SetCardActiveUseCase(cards, clock, TimeZone.UTC)
        val save = SaveTransactionUseCase(
            transactions,
            accounts,
            FakeCategoryRepository(listOf(category("food", CategoryType.EXPENSE))),
            runner,
        ) { cards.getCards().map { it.toRef() } }

        assertEquals(SaveTransactionResult.Saved, save(expense(PaymentMethod.CreditCard(id), 1_000)))
        assertTrue(setActive(id, active = false))

        assertIs<SaveTransactionResult.Invalid>(save(expense(PaymentMethod.CreditCard(id), 2_000)))
        assertEquals(false, cards.findById(id)!!.isActive)
        assertEquals(false, setActive("ghost", active = true))
    }

    @Test
    fun savesPolicyVersionsAndRejectsInvalidTiers() = runTest {
        val id = savedId(credit())
        val save = SaveCardPolicyUseCase(cards, runner)
        fun policy(vararg tiers: Long) = CardPerformancePolicy(
            YearMonth(2026, 12),
            PerformanceBasis.APPROVAL_DATE_CALENDAR_MONTH,
            tiers.map { PerformanceTier(it, "구간") },
            emptySet(),
        )

        assertEquals(SaveCardPolicyResult.Saved, save(id, policy(300_000)))
        assertEquals(SaveCardPolicyResult.Saved, save(id, policy(500_000)))
        assertEquals(SaveCardPolicyResult.Invalid(PerformancePolicyError.TierAmountsNotAscending), save(id, policy(500_000, 400_000)))
        assertEquals(SaveCardPolicyResult.CardNotFound, save("ghost", policy(1)))
        assertEquals(listOf(500_000L), cards.policiesOf(id).single().tiers.map { it.amount })
    }

    @Test
    fun adjustmentsRejectZeroAndCanBeDeleted() = runTest {
        val id = savedId(credit())
        val add = AddPerformanceAdjustmentUseCase(cards, ids, clock)

        assertEquals(AddAdjustmentResult.AmountZero, add(id, YearMonth(2026, 12), 0, ""))
        assertEquals(AddAdjustmentResult.CardNotFound, add("ghost", YearMonth(2026, 12), 1, ""))
        val saved = assertIs<AddAdjustmentResult.Saved>(add(id, YearMonth(2026, 12), -5_000, " 캐시백 "))
        assertEquals("캐시백", cards.observePerformanceSettings().first()[id]!!.adjustments.single().memo)

        DeletePerformanceAdjustmentUseCase(cards)(saved.adjustmentId)
        assertEquals(emptyList<Any>(), cards.observePerformanceSettings().first()[id]?.adjustments.orEmpty())
    }

    @Test
    fun overviewCombinesPerformanceDebtAndNextStatement() = runTest {
        val id = savedId(credit(start = 1, payment = 14))
        val checkId = savedId(CardInput(null, "가상 체크카드", CardKind.CHECK, "bank"))
        SaveCardPolicyUseCase(cards, runner)(
            id,
            CardPerformancePolicy(YearMonth(2026, 1), PerformanceBasis.APPROVAL_DATE_CALENDAR_MONTH, listOf(PerformanceTier(300_000, "구간1")), emptySet()),
        )
        val credit = PaymentMethod.CreditCard(id)
        val nov = expense(credit, 200_000, LocalDate(2026, 11, 20))
        listOf(
            nov,
            expense(credit, 100_000, LocalDate(2026, 12, 3)),
            refund(nov, 20_000, LocalDate(2026, 12, 5)),
            cardPayment("bank", id, 150_000, LocalDate(2026, 12, 14)),
            expense(credit, 50_000, LocalDate(2026, 12, 20)), // 오늘 이후: 미상환에 넣지 않는다
            expense(PaymentMethod.CheckCard(checkId, "bank"), 9_000, DAY),
        ).forEach { transactions.insert(it) }
        val rule = RecurringRule(
            id = "sub", name = "가상 구독", kind = RecurringKind.SUBSCRIPTION,
            target = RecurringTarget.Expense(credit, "food"), amount = 13_900, isVariableAmount = false,
            pattern = RecurrencePattern(RecurrenceFrequency.MONTHLY, 1, LocalDate(2026, 12, 25)),
            autoConfirm = false, status = RuleStatus.ACTIVE, createdAt = T0, updatedAt = T0,
        )
        recurring.insertRule(rule)
        recurring.insertMissing(listOf(ScheduledTransaction("sub-0", "sub", 0, LocalDate(2026, 12, 25), 13_900, ScheduleStatus.PENDING, createdAt = T0, updatedAt = T0)))
        val scheduled = ObserveScheduledPeriodUseCase(recurring, accounts)

        val overview = ObserveCardOverviewUseCase(cards, transactions, scheduled, currentDate)().first()

        val status = overview.first { it.card.id == id }
        // 11월 실적: 원거래 달 차감 → 200,000 − 20,000
        assertEquals(180_000, status.performance.previous.eligibleAmount)
        assertEquals(150_000, status.performance.current.eligibleAmount)
        assertEquals(13_900, status.performance.current.scheduledEligibleAmount)
        assertEquals(300_000, status.performance.current.targetAmount)
        // 미상환: 200,000 + 100,000 − 20,000 − 150,000
        assertEquals(130_000, status.unpaidAmount)
        // 다음 결제(12/16 기준): 12월 이용분이 2027-01-14에 청구. 11월분은 12/14에 이미 결제일이 지났다.
        val statement = status.nextStatement!!
        assertEquals(LocalDate(2027, 1, 14), statement.period.paymentDate)
        assertEquals(130_000, statement.confirmedAmount)
        assertEquals(13_900, statement.scheduledAmount)
        // 12/14 상환은 11월 청구분이라 이번 예상액에서 빼지 않는다.
        assertEquals(0, statement.paidAmount)

        val check = overview.first { it.card.id == checkId }
        assertNull(check.unpaidAmount)
        assertNull(check.nextStatement)
        assertEquals(9_000, check.performance.current.unknownAmount)
        assertTrue(check.performance.current.isPolicyUnknown)

        val detail = ObserveCardDetailUseCase(cards, transactions, scheduled, currentDate)(id, YearMonth(2026, 11)).first()!!
        assertEquals(180_000, detail.selected.eligibleAmount)
        assertEquals(5, detail.transactions.size)
        assertEquals(LocalDate(2026, 12, 20), detail.transactions.first().date)
        assertEquals(listOf("sub-0"), detail.planned.map { it.schedule.id })
        assertNull(ObserveCardDetailUseCase(cards, transactions, scheduled, currentDate)("ghost", YearMonth(2026, 12)).first())
    }

    @Test
    fun overviewAppliesTransactionPerformanceTags() = runTest {
        val id = savedId(credit(start = 1, payment = 14))
        SaveCardPolicyUseCase(cards, runner)(
            id,
            CardPerformancePolicy(
                YearMonth(2026, 1),
                PerformanceBasis.APPROVAL_DATE_CALENDAR_MONTH,
                listOf(PerformanceTier(300_000, "구간1")),
                setOf(ExclusionType.TAX),
            ),
        )
        val credit = PaymentMethod.CreditCard(id)
        val kept = expense(credit, 100_000, LocalDate(2026, 12, 3))
        val excluded = expense(credit, 40_000, LocalDate(2026, 12, 4))
        val tax = expense(credit, 30_000, LocalDate(2026, 12, 5))
        listOf(kept, excluded, tax).forEach { transactions.insert(it) }
        transactions.setPerformanceTag(excluded.id, PerformanceTag(PerformanceOverride.EXCLUDE))
        transactions.setPerformanceTag(tax.id, PerformanceTag(exclusions = setOf(ExclusionType.TAX)))
        val scheduled = ObserveScheduledPeriodUseCase(recurring, accounts)

        val status = ObserveCardOverviewUseCase(cards, transactions, scheduled, currentDate)().first().single()

        assertEquals(100_000, status.performance.current.eligibleAmount)
    }

    @Test
    fun overviewFollowsNewMonth() = runTest {
        val id = savedId(credit(start = 1, payment = 14))
        transactions.insert(expense(PaymentMethod.CreditCard(id), 100_000, LocalDate(2026, 12, 3)))
        val observe = ObserveCardOverviewUseCase(cards, transactions, ObserveScheduledPeriodUseCase(recurring, accounts), currentDate)()
        assertEquals(LocalDate(2027, 1, 14), observe.first().single().nextStatement?.period?.paymentDate)

        clock.current += 31.days
        currentDate.refresh()

        assertEquals(LocalDate(2027, 2, 14), observe.first().single().nextStatement?.period?.paymentDate)
    }
}
