package io.github.chsssssss.moneybook.feature.savings.domain.service

import io.github.chsssssss.moneybook.feature.savings.domain.model.InterestMethod
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsDeposit
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsTerms
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsTermsError
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsType
import io.github.chsssssss.moneybook.feature.savings.domain.model.TaxType
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** 금리 값은 계산 확인용 임의 값이다(실제 상품 금리 아님). */
class SavingsEngineTest {

    private val installment = SavingsTerms(
        type = SavingsType.INSTALLMENT_SAVINGS,
        initialAmount = 500_000,
        monthlyAmount = 500_000,
        paymentDay = 5,
        startDate = LocalDate(2026, 1, 5),
        maturityDate = LocalDate(2027, 1, 5),
        annualRateBp = 300,
        interestMethod = InterestMethod.SIMPLE,
        taxType = TaxType.GENERAL,
    )

    private val deposit = installment.copy(
        type = SavingsType.FIXED_DEPOSIT,
        initialAmount = 10_000_000,
        monthlyAmount = 0,
        annualRateBp = 350,
    )

    @Test
    fun installmentHasTwelvePaymentsIncludingJoinDay() {
        val deposits = SavingsEngine.plannedDeposits(installment)
        assertEquals(12, deposits.size)
        assertEquals(SavingsDeposit(0, LocalDate(2026, 1, 5), 500_000), deposits.first())
        assertEquals(SavingsDeposit(11, LocalDate(2026, 12, 5), 500_000), deposits.last())
    }

    @Test
    fun monthlyPaymentDayClampsToMonthEnd() {
        val terms = installment.copy(
            initialAmount = 0,
            monthlyAmount = 100_000,
            paymentDay = 31,
            startDate = LocalDate(2027, 1, 10),
            maturityDate = LocalDate(2027, 5, 10),
        )
        assertEquals(
            listOf(LocalDate(2027, 1, 31), LocalDate(2027, 2, 28), LocalDate(2027, 3, 31), LocalDate(2027, 4, 30)),
            SavingsEngine.plannedDeposits(terms).map { it.date },
        )
    }

    @Test
    fun leapYearPaymentOnFebruary29() {
        val terms = installment.copy(
            initialAmount = 0,
            paymentDay = 30,
            startDate = LocalDate(2028, 2, 1),
            maturityDate = LocalDate(2028, 3, 1),
        )
        assertEquals(listOf(LocalDate(2028, 2, 29)), SavingsEngine.plannedDeposits(terms).map { it.date })
    }

    @Test
    fun monthlyPaymentStartsAfterJoinDayAndStopsBeforeMaturity() {
        val terms = installment.copy(initialAmount = 0, maturityDate = LocalDate(2026, 4, 5))
        assertEquals(
            listOf(LocalDate(2026, 2, 5), LocalDate(2026, 3, 5)),
            SavingsEngine.plannedDeposits(terms).map { it.date },
        )
    }

    @Test
    fun fixedDepositHasSingleDeposit() {
        assertEquals(
            listOf(SavingsDeposit(0, LocalDate(2026, 1, 5), 10_000_000)),
            SavingsEngine.plannedDeposits(deposit),
        )
    }

    @Test
    fun progressCountsPaymentsUpToToday() {
        val mid = SavingsEngine.progress(installment, LocalDate(2026, 3, 5))
        assertEquals(3, mid.paidCount)
        assertEquals(12, mid.totalCount)
        assertEquals(1_500_000, mid.plannedPrincipal)
        assertEquals(LocalDate(2026, 4, 5), mid.nextPaymentDate)

        val before = SavingsEngine.progress(installment, LocalDate(2026, 1, 4))
        assertEquals(0, before.paidCount)
        assertEquals(LocalDate(2026, 1, 5), before.nextPaymentDate)

        val done = SavingsEngine.progress(installment, LocalDate(2027, 1, 5))
        assertEquals(12, done.paidCount)
        assertEquals(6_000_000, done.plannedPrincipal)
        assertNull(done.nextPaymentDate)
    }

    @Test
    fun simpleInstallmentInterestMatchesTriangularFormula() {
        // 500,000 × 3% × (12+11+…+1 = 78) ÷ 12 = 97,500
        val estimate = assertNotNull(SavingsEngine.estimateAtMaturity(installment))
        assertEquals(6_000_000, estimate.principal)
        assertEquals(97_500, estimate.preTaxInterest)
        assertEquals(13_650, estimate.incomeTax)
        assertEquals(1_360, estimate.localIncomeTax)
        assertEquals(82_490, estimate.netInterest)
        assertEquals(6_082_490, estimate.maturityAmount)
    }

    @Test
    fun simpleFixedDepositInterest() {
        val estimate = assertNotNull(SavingsEngine.estimateAtMaturity(deposit))
        assertEquals(350_000, estimate.preTaxInterest)
        assertEquals(49_000, estimate.incomeTax)
        assertEquals(4_900, estimate.localIncomeTax)
        assertEquals(10_296_100, estimate.maturityAmount)
    }

    @Test
    fun monthlyCompoundInterest() {
        // 1,000,000 × (1.01^12 − 1) = 126,825.03…
        val terms = deposit.copy(initialAmount = 1_000_000, annualRateBp = 1_200, interestMethod = InterestMethod.MONTHLY_COMPOUND)
        assertEquals(126_825, SavingsEngine.estimateAtMaturity(terms)?.preTaxInterest)
    }

    @Test
    fun taxFreeKeepsWholeInterest() {
        val estimate = assertNotNull(SavingsEngine.estimateAtMaturity(installment.copy(taxType = TaxType.TAX_FREE)))
        assertEquals(0, estimate.totalTax)
        assertEquals(97_500, estimate.netInterest)
    }

    @Test
    fun zeroRateGivesNoInterest() {
        val estimate = assertNotNull(SavingsEngine.estimateAtMaturity(installment.copy(annualRateBp = 0)))
        assertEquals(0, estimate.preTaxInterest)
        assertEquals(6_000_000, estimate.maturityAmount)
    }

    @Test
    fun estimateIgnoresDepositsAfterUntil() {
        val deposits = SavingsEngine.plannedDeposits(installment)
        val estimate = assertNotNull(
            SavingsEngine.estimate(deposits, LocalDate(2026, 3, 5), 300, InterestMethod.SIMPLE, TaxType.GENERAL),
        )
        // 1/5(2개월) + 2/5(1개월) + 3/5(0개월) = 500,000 × 3% × 3 ÷ 12
        assertEquals(1_500_000, estimate.principal)
        assertEquals(3_750, estimate.preTaxInterest)
    }

    @Test
    fun hugeCompoundReturnsNull() {
        val terms = deposit.copy(
            initialAmount = SavingsEngine.MAX_AMOUNT,
            annualRateBp = SavingsEngine.MAX_RATE_BP,
            maturityDate = LocalDate(2076, 1, 5),
            interestMethod = InterestMethod.MONTHLY_COMPOUND,
        )
        assertNull(SavingsEngine.estimateAtMaturity(terms))
    }

    @Test
    fun maxSimpleCaseFitsInLong() {
        val terms = deposit.copy(
            initialAmount = SavingsEngine.MAX_AMOUNT,
            annualRateBp = SavingsEngine.MAX_RATE_BP,
            maturityDate = LocalDate(2076, 1, 5),
        )
        assertEquals(50 * SavingsEngine.MAX_AMOUNT, SavingsEngine.estimateAtMaturity(terms)?.preTaxInterest)
    }

    @Test
    fun wholeMonthsBetweenHandlesMonthEnds() {
        assertEquals(1, SavingsEngine.wholeMonthsBetween(LocalDate(2027, 1, 31), LocalDate(2027, 2, 28)))
        assertEquals(0, SavingsEngine.wholeMonthsBetween(LocalDate(2027, 1, 31), LocalDate(2027, 2, 27)))
        assertEquals(1, SavingsEngine.wholeMonthsBetween(LocalDate(2028, 1, 31), LocalDate(2028, 2, 29)))
        assertEquals(0, SavingsEngine.wholeMonthsBetween(LocalDate(2028, 1, 31), LocalDate(2028, 2, 28)))
        assertEquals(1, SavingsEngine.wholeMonthsBetween(LocalDate(2026, 1, 15), LocalDate(2026, 3, 14)))
        assertEquals(2, SavingsEngine.wholeMonthsBetween(LocalDate(2026, 1, 15), LocalDate(2026, 3, 15)))
        assertEquals(12, SavingsEngine.wholeMonthsBetween(LocalDate(2026, 2, 28), LocalDate(2027, 2, 28)))
        assertEquals(0, SavingsEngine.wholeMonthsBetween(LocalDate(2026, 3, 1), LocalDate(2026, 2, 1)))
    }

    @Test
    fun validateReportsFirstProblem() {
        assertNull(SavingsEngine.validate(installment))
        assertEquals(SavingsTermsError.NegativeAmount, SavingsEngine.validate(installment.copy(initialAmount = -1)))
        assertEquals(
            SavingsTermsError.AmountTooLarge,
            SavingsEngine.validate(installment.copy(monthlyAmount = SavingsEngine.MAX_AMOUNT + 1)),
        )
        assertEquals(SavingsTermsError.InitialAmountRequired, SavingsEngine.validate(deposit.copy(initialAmount = 0)))
        assertEquals(SavingsTermsError.MonthlyAmountRequired, SavingsEngine.validate(installment.copy(monthlyAmount = 0)))
        assertEquals(SavingsTermsError.MonthlyAmountNotAllowed, SavingsEngine.validate(deposit.copy(monthlyAmount = 1)))
        assertEquals(SavingsTermsError.PaymentDayOutOfRange, SavingsEngine.validate(installment.copy(paymentDay = 32)))
        assertEquals(
            SavingsTermsError.MaturityNotAfterStart,
            SavingsEngine.validate(installment.copy(maturityDate = installment.startDate)),
        )
        assertEquals(
            SavingsTermsError.TermTooLong,
            SavingsEngine.validate(installment.copy(maturityDate = LocalDate(2076, 2, 5))),
        )
        assertEquals(SavingsTermsError.RateOutOfRange, SavingsEngine.validate(installment.copy(annualRateBp = 10_001)))
        assertFailsWith<IllegalArgumentException> { SavingsEngine.plannedDeposits(installment.copy(annualRateBp = -1)) }
    }

    @Test
    fun flexibleSavingsWithoutPlanHasOnlyInitialDeposit() {
        val terms = installment.copy(type = SavingsType.FLEXIBLE_SAVINGS, monthlyAmount = 0, paymentDay = 0)
        assertNull(SavingsEngine.validate(terms))
        assertEquals(1, SavingsEngine.plannedDeposits(terms).size)
    }
}
