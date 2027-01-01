package io.github.chsssssss.moneybook.feature.card.domain

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformancePolicy
import io.github.chsssssss.moneybook.core.model.ExclusionType
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceAdjustment
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceBasis
import io.github.chsssssss.moneybook.core.model.PerformanceOverride
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformancePeriod
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformancePolicyError
import io.github.chsssssss.moneybook.core.model.PerformanceTag
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceTier
import io.github.chsssssss.moneybook.feature.card.domain.model.RefundMonthRule
import io.github.chsssssss.moneybook.feature.card.domain.service.CardPerformanceEngine
import io.github.chsssssss.moneybook.feature.card.domain.service.CardPerformanceInput
import io.github.chsssssss.moneybook.feature.card.domain.service.PlannedCardSpend
import io.github.chsssssss.moneybook.testing.LedgerFixtures.cardPayment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import io.github.chsssssss.moneybook.testing.LedgerFixtures.transfer
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 가상 정책(sample-). 실제 카드 상품 조건이 아니다. */
class CardPerformanceEngineTest {
    private val card = "sample-card"
    private val credit = PaymentMethod.CreditCard(card)
    private val dec = PerformancePeriod(YearMonth(2026, 12))
    private val nov = PerformancePeriod(YearMonth(2026, 11))
    private fun d(day: Int, month: Int = 12) = LocalDate(2026, month, day)

    private fun policy(
        vararg tiers: Long = longArrayOf(600_000),
        from: YearMonth = YearMonth(2026, 1),
        excluded: Set<ExclusionType> = setOf(ExclusionType.TAX, ExclusionType.APARTMENT_FEE),
        basis: PerformanceBasis = PerformanceBasis.APPROVAL_DATE_CALENDAR_MONTH,
        refundRule: RefundMonthRule = RefundMonthRule.ORIGINAL_MONTH,
    ) = CardPerformancePolicy(from, basis, tiers.mapIndexed { i, a -> PerformanceTier(a, "구간${i + 1}") }, excluded, refundRule)

    @Test
    fun reproducesSpecExampleNumbers() {
        val food = expense(credit, 425_000, d(5))
        val tax = expense(credit, 60_000, d(10))
        val input = CardPerformanceInput(
            cardId = card,
            transactions = listOf(food, tax),
            tags = mapOf(tax.id to PerformanceTag(exclusions = setOf(ExclusionType.TAX))),
            planned = listOf(PlannedCardSpend("s1", d(25), 78_000)),
            policies = listOf(policy()),
        )

        val p = CardPerformanceEngine.calculate(input, dec)

        assertEquals(600_000, p.targetAmount)
        assertEquals(485_000, p.totalAmount)
        assertEquals(60_000, p.excludedAmount)
        assertEquals(425_000, p.currentAmount)
        assertEquals(78_000, p.scheduledEligibleAmount)
        assertEquals(175_000, p.remainingAmount)
        assertEquals(503_000, p.expectedAmount)
        assertEquals(97_000, p.expectedRemainingAmount)
        assertFalse(p.isAchieved)
    }

    @Test
    fun ordinaryCardSpendCountsAndOtherCardsDoNot() {
        val input = CardPerformanceInput(
            card,
            listOf(
                expense(credit, 10_000, d(1)),
                expense(PaymentMethod.CheckCard(card, "bank"), 5_000, d(2)),
                expense(PaymentMethod.CreditCard("other"), 7_000, d(3)),
                expense(PaymentMethod.Account("bank"), 9_000, d(4)),
            ),
            policies = listOf(policy()),
        )

        val p = CardPerformanceEngine.calculate(input, dec)

        assertEquals(15_000, p.eligibleAmount)
        assertEquals(15_000, p.totalAmount)
    }

    @Test
    fun exclusionAppliesOnlyWhenPolicyListsIt() {
        val transit = expense(credit, 3_000, d(1))
        val tags = mapOf(transit.id to PerformanceTag(exclusions = setOf(ExclusionType.PUBLIC_TRANSPORT)))

        val notListed = CardPerformanceEngine.calculate(CardPerformanceInput(card, listOf(transit), tags, policies = listOf(policy())), dec)
        val listed = CardPerformanceEngine.calculate(
            CardPerformanceInput(card, listOf(transit), tags, policies = listOf(policy(excluded = setOf(ExclusionType.PUBLIC_TRANSPORT)))),
            dec,
        )

        assertEquals(3_000, notListed.eligibleAmount)
        assertEquals(3_000, listed.excludedAmount)
        assertEquals(0, listed.eligibleAmount)
    }

    @Test
    fun manualOverrideWinsOverPolicy() {
        val tax = expense(credit, 50_000, d(1))
        val food = expense(credit, 20_000, d(2))
        val tags = mapOf(
            tax.id to PerformanceTag(PerformanceOverride.INCLUDE, setOf(ExclusionType.TAX)),
            food.id to PerformanceTag(PerformanceOverride.EXCLUDE),
        )

        val p = CardPerformanceEngine.calculate(CardPerformanceInput(card, listOf(tax, food), tags, policies = listOf(policy())), dec)

        assertEquals(50_000, p.eligibleAmount)
        assertEquals(20_000, p.excludedAmount)
    }

    @Test
    fun missingOrUnsupportedPolicyMakesAutoSpendUnknown() {
        val spend = expense(credit, 30_000, d(1))
        val included = expense(credit, 4_000, d(2))
        val tags = mapOf(included.id to PerformanceTag(PerformanceOverride.INCLUDE))

        val none = CardPerformanceEngine.calculate(CardPerformanceInput(card, listOf(spend, included), tags), dec)
        val purchase = CardPerformanceEngine.calculate(
            CardPerformanceInput(card, listOf(spend, included), tags, policies = listOf(policy(basis = PerformanceBasis.PURCHASE_DATE))),
            dec,
        )

        listOf(none, purchase).forEach { p ->
            assertEquals(30_000, p.unknownAmount)
            assertEquals(4_000, p.eligibleAmount)
            assertTrue(p.isPolicyUnknown)
            assertEquals(0, p.targetAmount)
            assertFalse(p.isAchieved)
        }
    }

    @Test
    fun tierBoundaryCountsAsAchieved() {
        fun at(amount: Long) = CardPerformanceEngine.calculate(
            CardPerformanceInput(card, listOf(expense(credit, amount, d(1))), policies = listOf(policy(300_000, 600_000))),
            dec,
        )

        val below = at(299_999)
        assertNull(below.achievedTier)
        assertEquals(300_000, below.nextTier?.amount)
        assertEquals(1, below.remainingAmount)
        assertEquals(99, below.achievementPercent)

        val first = at(300_000)
        assertEquals(300_000, first.achievedTier?.amount)
        assertEquals(600_000, first.targetAmount)
        assertFalse(first.isAchieved)

        val top = at(600_000)
        assertEquals(600_000, top.achievedTier?.amount)
        assertNull(top.nextTier)
        assertEquals(600_000, top.targetAmount)
        assertTrue(top.isAchieved)
        assertEquals(0, top.remainingAmount)
        assertEquals(100, top.achievementPercent)
    }

    @Test
    fun previousAndCurrentMonthAreSeparate() {
        val input = CardPerformanceInput(
            card,
            listOf(expense(credit, 100_000, d(30, 11)), expense(credit, 40_000, d(1))),
            policies = listOf(policy()),
        )

        val both = CardPerformanceEngine.previousAndCurrent(input, d(17))

        assertEquals(nov, both.previous.period)
        assertEquals(100_000, both.previous.eligibleAmount)
        assertEquals(40_000, both.current.eligibleAmount)
    }

    @Test
    fun scheduledSpendStaysOutOfActualPerformance() {
        val input = CardPerformanceInput(
            card,
            listOf(expense(credit, 10_000, d(1))),
            planned = listOf(
                PlannedCardSpend("s1", d(20), 5_000),
                PlannedCardSpend("s2", d(21), 7_000, PerformanceTag(exclusions = setOf(ExclusionType.TAX))),
                PlannedCardSpend("s3", LocalDate(2027, 1, 2), 9_000),
            ),
            policies = listOf(policy()),
        )

        val p = CardPerformanceEngine.calculate(input, dec)

        assertEquals(10_000, p.eligibleAmount)
        assertEquals(10_000, p.currentAmount)
        assertEquals(5_000, p.scheduledEligibleAmount)
        assertEquals(15_000, p.expectedAmount)
    }

    @Test
    fun fullAndPartialRefundReduceOriginalClass() {
        val food = expense(credit, 30_000, d(3))
        val tax = expense(credit, 20_000, d(4))
        val input = CardPerformanceInput(
            card,
            listOf(food, tax, refund(food, 30_000, d(5)), refund(tax, 5_000, d(6))),
            tags = mapOf(tax.id to PerformanceTag(exclusions = setOf(ExclusionType.TAX))),
            policies = listOf(policy()),
        )

        val p = CardPerformanceEngine.calculate(input, dec)

        assertEquals(0, p.eligibleAmount)
        assertEquals(15_000, p.excludedAmount)
        assertEquals(15_000, p.totalAmount)
    }

    @Test
    fun refundTagIsIgnored() {
        val food = expense(credit, 30_000, d(3))
        val back = refund(food, 10_000, d(4))
        val input = CardPerformanceInput(
            card,
            listOf(food, back),
            tags = mapOf(back.id to PerformanceTag(PerformanceOverride.EXCLUDE)),
            policies = listOf(policy()),
        )

        assertEquals(20_000, CardPerformanceEngine.calculate(input, dec).eligibleAmount)
    }

    @Test
    fun crossMonthRefundFollowsOriginalMonthByDefault() {
        val novSpend = expense(credit, 50_000, d(28, 11))
        val input = CardPerformanceInput(
            card,
            listOf(novSpend, refund(novSpend, 20_000, d(2)), expense(credit, 10_000, d(3))),
            policies = listOf(policy()),
        )

        assertEquals(30_000, CardPerformanceEngine.calculate(input, nov).eligibleAmount)
        assertEquals(10_000, CardPerformanceEngine.calculate(input, dec).eligibleAmount)
    }

    @Test
    fun crossMonthRefundCanReduceRefundMonth() {
        val novSpend = expense(credit, 50_000, d(28, 11))
        val input = CardPerformanceInput(
            card,
            listOf(novSpend, refund(novSpend, 20_000, d(2)), expense(credit, 10_000, d(3))),
            policies = listOf(policy(refundRule = RefundMonthRule.REFUND_MONTH)),
        )

        assertEquals(50_000, CardPerformanceEngine.calculate(input, nov).eligibleAmount)
        assertEquals(-10_000, CardPerformanceEngine.calculate(input, dec).eligibleAmount)
    }

    @Test
    fun refundWithoutOriginalIsSkipped() {
        val missing = expense(credit, 10_000, d(1))
        val input = CardPerformanceInput(card, listOf(refund(missing, 10_000, d(2))), policies = listOf(policy()))

        assertEquals(0, CardPerformanceEngine.calculate(input, dec).totalAmount)
    }

    @Test
    fun monthlyAdjustmentAddsToCurrentAmount() {
        val input = CardPerformanceInput(
            card,
            listOf(expense(credit, 580_000, d(1))),
            policies = listOf(policy()),
            adjustments = listOf(
                PerformanceAdjustment(YearMonth(2026, 12), 30_000),
                PerformanceAdjustment(YearMonth(2026, 12), -5_000),
                PerformanceAdjustment(YearMonth(2026, 11), 99_000),
            ),
        )

        val p = CardPerformanceEngine.calculate(input, dec)

        assertEquals(580_000, p.eligibleAmount)
        assertEquals(25_000, p.adjustmentAmount)
        assertEquals(605_000, p.currentAmount)
        assertTrue(p.isAchieved)
    }

    @Test
    fun policyVersionIsChosenBySpendMonth() {
        val oldPolicy = policy(300_000, from = YearMonth(2026, 1), excluded = emptySet())
        val newPolicy = policy(500_000, from = YearMonth(2026, 12), excluded = setOf(ExclusionType.UTILITY_BILL))
        val novBill = expense(credit, 40_000, d(20, 11))
        val decBill = expense(credit, 40_000, d(20))
        val utility = PerformanceTag(exclusions = setOf(ExclusionType.UTILITY_BILL))
        val input = CardPerformanceInput(
            card,
            listOf(novBill, decBill),
            tags = mapOf(novBill.id to utility, decBill.id to utility),
            policies = listOf(newPolicy, oldPolicy),
        )

        val novP = CardPerformanceEngine.calculate(input, nov)
        val decP = CardPerformanceEngine.calculate(input, dec)

        assertEquals(40_000, novP.eligibleAmount)
        assertEquals(300_000, novP.targetAmount)
        assertEquals(40_000, decP.excludedAmount)
        assertEquals(500_000, decP.targetAmount)
    }

    @Test
    fun cardPaymentAndNonSpendTransactionsAreIgnored() {
        val input = CardPerformanceInput(
            card,
            listOf(
                cardPayment("bank", card, 300_000, d(14)),
                income("bank", 1_000_000, d(10)),
                transfer("bank", "save", 100_000, d(11)),
                expense(credit, 1_000, d(12)),
            ),
            policies = listOf(policy()),
        )

        val p = CardPerformanceEngine.calculate(input, dec)

        assertEquals(1_000, p.totalAmount)
        assertEquals(1_000, p.eligibleAmount)
    }

    @Test
    fun includeOverrideOnlyAllowedForCardSpend() {
        val spend = expense(credit, 1_000, d(1))
        assertTrue(CardPerformanceEngine.isOverrideAllowed(spend, PerformanceOverride.INCLUDE))
        assertFalse(CardPerformanceEngine.isOverrideAllowed(expense(PaymentMethod.Account("bank"), 1_000), PerformanceOverride.INCLUDE))
        assertFalse(CardPerformanceEngine.isOverrideAllowed(cardPayment("bank", card, 1_000), PerformanceOverride.INCLUDE))
        assertFalse(CardPerformanceEngine.isOverrideAllowed(income("bank", 1_000), PerformanceOverride.INCLUDE))
        assertFalse(CardPerformanceEngine.isOverrideAllowed(refund(spend, 500), PerformanceOverride.INCLUDE))
        assertTrue(CardPerformanceEngine.isOverrideAllowed(cardPayment("bank", card, 1_000), PerformanceOverride.AUTO))
    }

    @Test
    fun policyValidationRejectsBadTiers() {
        assertEquals(PerformancePolicyError.NoTiers, policy(*longArrayOf()).validate())
        assertEquals(PerformancePolicyError.TierAmountNotPositive, policy(0).validate())
        assertEquals(PerformancePolicyError.TierAmountsNotAscending, policy(300_000, 300_000).validate())
        assertNull(policy(300_000, 600_000).validate())
    }

    @Test
    fun spendingOnlyWithoutPolicyUnlessUserIncludesPerformance() {
        val spend = expense(credit, 12_000, d(3))
        fun performance(tags: Map<String, PerformanceTag> = emptyMap(), policies: List<CardPerformancePolicy> = emptyList()) =
            CardPerformanceEngine.calculate(CardPerformanceInput(card, listOf(spend), tags, policies = policies), dec)

        assertTrue(performance().isSpendingOnly)
        assertEquals(12_000, performance().totalAmount)
        assertFalse(performance(tags = mapOf(spend.id to PerformanceTag(PerformanceOverride.INCLUDE))).isSpendingOnly)
        assertFalse(performance(policies = listOf(policy(300_000))).isSpendingOnly)
    }
}
