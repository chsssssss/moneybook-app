package io.github.chsssssss.moneybook.feature.card.presentation

import io.github.chsssssss.moneybook.core.datetime.CurrentDate
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.ExclusionType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceBasis
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformancePolicyError
import io.github.chsssssss.moneybook.feature.card.domain.model.RefundMonthRule
import io.github.chsssssss.moneybook.feature.card.domain.usecase.AddPerformanceAdjustmentUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.CardInput
import io.github.chsssssss.moneybook.feature.card.domain.usecase.DeletePerformanceAdjustmentUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SetCardActiveUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.GetCardPoliciesUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.ObserveCardDetailUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardPolicyUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardResult
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardUseCase
import io.github.chsssssss.moneybook.feature.card.presentation.detail.CardDetailArgs
import io.github.chsssssss.moneybook.feature.card.presentation.detail.CardDetailUiEvent
import io.github.chsssssss.moneybook.feature.card.presentation.detail.CardDetailViewModel
import io.github.chsssssss.moneybook.feature.card.presentation.policy.CardPolicyArgs
import io.github.chsssssss.moneybook.feature.card.presentation.policy.CardPolicyUiEvent
import io.github.chsssssss.moneybook.feature.card.presentation.policy.CardPolicyViewModel
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveCategoriesUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ObserveScheduledPeriodUseCase
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCardRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakeRecurringRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.YearMonth

/** 카드 상세(월 이동·수동 보정)와 실적 정책 입력. 오늘 = 2026-12-16(UTC). 값은 가상이다. */
@OptIn(ExperimentalCoroutinesApi::class)
class CardDetailPolicyViewModelTest {
    private val clock = FixedClock(T0)
    private val tz = TimeZone.UTC
    private var seq = 0
    private val ids = IdGenerator { "id-${++seq}" }
    private val accounts = FakeAccountRepository(listOf(account("bank")))
    private val cards = FakeCardRepository()
    private val transactions = FakeTransactionRepository()
    private val runner = FakeTransactionRunner()
    private val today = GetTodayUseCase(clock, tz)
    private lateinit var cardId: String

    @BeforeTest
    fun setUp() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val save = SaveCardUseCase(cards, accounts, runner, ids, clock, TimeZone.UTC)
        cardId = assertIs<SaveCardResult.Saved>(save(CardInput(null, "가상 카드", CardKind.CREDIT, "bank", 1, 14))).cardId
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun policyViewModel() =
        CardPolicyViewModel(CardPolicyArgs(cardId), GetCardPoliciesUseCase(cards), today, SaveCardPolicyUseCase(cards, runner))

    @Test
    fun policySavesTiersWithDefaultNamesAndReloadsCurrentVersion() = runTest {
        val vm = policyViewModel()
        assertEquals(YearMonth(2026, 12), vm.uiState.value.effectiveFrom)
        vm.onEvent(CardPolicyUiEvent.TierAmountChanged(0, "300,000"))
        vm.onEvent(CardPolicyUiEvent.AddTier)
        vm.onEvent(CardPolicyUiEvent.TierAmountChanged(1, "600000"))
        vm.onEvent(CardPolicyUiEvent.TierNameChanged(1, " 최고 "))
        vm.onEvent(CardPolicyUiEvent.AddTier) // 빈 구간은 저장하지 않는다
        vm.onEvent(CardPolicyUiEvent.ExclusionToggled(ExclusionType.TAX))
        vm.onEvent(CardPolicyUiEvent.RefundRuleSelected(RefundMonthRule.REFUND_MONTH))
        vm.onEvent(CardPolicyUiEvent.Save { "구간 $it" })

        assertTrue(vm.uiState.value.isDone)
        val saved = cards.policiesOf(cardId).single()
        assertEquals(listOf(300_000L to "구간 1", 600_000L to "최고"), saved.tiers.map { it.amount to it.name })
        assertEquals(setOf(ExclusionType.TAX), saved.excludedTypes)
        assertEquals(RefundMonthRule.REFUND_MONTH, saved.refundMonthRule)

        val reloaded = policyViewModel().uiState.value
        assertEquals(listOf("300000", "600000"), reloaded.tiers.map { it.amountText })
        assertEquals(PerformanceBasis.APPROVAL_DATE_CALENDAR_MONTH, reloaded.basis)
    }

    @Test
    fun policyRejectsDescendingTiers() = runTest {
        val vm = policyViewModel()
        vm.onEvent(CardPolicyUiEvent.TierAmountChanged(0, "500000"))
        vm.onEvent(CardPolicyUiEvent.AddTier)
        vm.onEvent(CardPolicyUiEvent.TierAmountChanged(1, "300000"))
        vm.onEvent(CardPolicyUiEvent.Save { "구간 $it" })

        assertEquals(PerformancePolicyError.TierAmountsNotAscending, vm.uiState.value.error)
        assertEquals(emptyList(), cards.policiesOf(cardId))
    }

    @Test
    fun detailMovesMonthsAndAddsAdjustmentToShownMonth() = runTest {
        transactions.insert(expense(PaymentMethod.CreditCard(cardId), 40_000, LocalDate(2026, 11, 3)))
        val vm = CardDetailViewModel(
            CardDetailArgs(cardId),
            ObserveCardDetailUseCase(cards, transactions, ObserveScheduledPeriodUseCase(FakeRecurringRepository(), accounts), CurrentDate(clock) { tz }),
            today,
            AddPerformanceAdjustmentUseCase(cards, ids, clock),
            DeletePerformanceAdjustmentUseCase(cards),
            ObserveCategoriesUseCase(FakeCategoryRepository()),
            SetCardActiveUseCase(cards, clock, TimeZone.UTC),
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertEquals(YearMonth(2026, 12), vm.uiState.value.month)
        assertEquals(0, vm.uiState.value.detail!!.selected.totalAmount)
        vm.onEvent(CardDetailUiEvent.PreviousMonth)
        assertEquals(40_000, vm.uiState.value.detail!!.selected.totalAmount)

        vm.onEvent(CardDetailUiEvent.AddAdjustment)
        vm.onEvent(CardDetailUiEvent.AdjustmentConfirmed)
        assertTrue(vm.uiState.value.adjustmentDraft!!.isInvalid)
        vm.onEvent(CardDetailUiEvent.AdjustmentAmountChanged("5000"))
        vm.onEvent(CardDetailUiEvent.AdjustmentNegativeChanged(true))
        vm.onEvent(CardDetailUiEvent.AdjustmentConfirmed)

        assertNull(vm.uiState.value.adjustmentDraft)
        val adjustment = vm.uiState.value.detail!!.settings.adjustments.single()
        assertEquals(YearMonth(2026, 11), adjustment.month)
        assertEquals(-5_000, vm.uiState.value.detail!!.selected.adjustmentAmount)

        vm.onEvent(CardDetailUiEvent.DeleteAdjustment(adjustment.id))
        assertEquals(0, vm.uiState.value.detail!!.selected.adjustmentAmount)
    }

    @Test
    fun deactivateKeepsCardAndClosesScreen() = runTest {
        transactions.insert(expense(PaymentMethod.CreditCard(cardId), 40_000, LocalDate(2026, 12, 3)))
        val vm = CardDetailViewModel(
            CardDetailArgs(cardId),
            ObserveCardDetailUseCase(cards, transactions, ObserveScheduledPeriodUseCase(FakeRecurringRepository(), accounts), CurrentDate(clock) { tz }),
            today,
            AddPerformanceAdjustmentUseCase(cards, ids, clock),
            DeletePerformanceAdjustmentUseCase(cards),
            ObserveCategoriesUseCase(FakeCategoryRepository()),
            SetCardActiveUseCase(cards, clock, TimeZone.UTC),
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        vm.onEvent(CardDetailUiEvent.Deactivate)

        assertTrue(vm.uiState.value.isDone)
        val card = cards.findById(cardId)!!
        assertFalse(card.isActive) // 지우지 않고 사용 안 함
        assertEquals(40_000, vm.uiState.value.detail!!.selected.totalAmount) // 과거 거래 그대로
    }
}
