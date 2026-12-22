package io.github.chsssssss.moneybook.feature.yearend.domain

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.yearend.domain.model.TaxClassification
import io.github.chsssssss.moneybook.feature.yearend.domain.model.TaxUsage
import io.github.chsssssss.moneybook.feature.yearend.domain.model.YearEndTaxSetting
import io.github.chsssssss.moneybook.feature.yearend.domain.service.YearEndTaxEngine
import io.github.chsssssss.moneybook.testing.LedgerFixtures.cardPayment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import io.github.chsssssss.moneybook.testing.LedgerFixtures.transfer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

/** 비율과 한도는 계산 확인용 임의 값이다. */
class YearEndTaxEngineTest {
    private val credit = PaymentMethod.CreditCard("visa")
    private val check = PaymentMethod.CheckCard("debit", "bank")
    private val cash = PaymentMethod.Account("cash")

    private val setting = YearEndTaxSetting(
        year = 2026,
        totalSalary = 40_000_000,
        minimumRateBp = 2_500,
        creditRateBp = 1_000,
        debitRateBp = 2_000,
        transportRateBp = 5_000,
        cultureRateBp = 2_000,
        marketRateBp = 5_000,
        baseLimit = 1_000_000,
        extraLimit = 500_000,
        subscriptionRateBp = 4_000,
        subscriptionPaymentLimit = 3_000_000,
        rentRateBp = 1_500,
        rentPaymentLimit = 10_000_000,
        leaseLoanRateBp = 4_000,
        housingLimit = 4_000_000,
    )
    private val rules = TaxClassification(
        categoryRules = mapOf(
            "bus" to TaxTreatment.PUBLIC_TRANSPORT,
            "movie" to TaxTreatment.CULTURE,
            "rent" to TaxTreatment.MONTHLY_RENT,
            "loan" to TaxTreatment.LEASE_LOAN,
            "insurance" to TaxTreatment.EXCLUDE,
        ),
        subscriptionAccountIds = setOf("housing"),
    )

    private fun usage(vararg transactions: Transaction, setting: YearEndTaxSetting = this.setting) =
        YearEndTaxEngine.usageOf(setting, transactions.toList(), rules)

    private fun summary(vararg transactions: Transaction, setting: YearEndTaxSetting = this.setting) =
        YearEndTaxEngine.summarize(setting, transactions.toList(), rules)

    @Test
    fun autoFollowsPaymentMethodAndCategoryRule() {
        val usage = usage(
            expense(credit, 100),
            expense(check, 200),
            expense(cash, 400),
            expense(credit, 800, categoryId = "bus"),
            expense(cash, 1_600, categoryId = "bus"),
            expense(cash, 3_200, categoryId = "rent"),
            expense(check, 6_400, categoryId = "loan"),
            expense(credit, 12_800, categoryId = "insurance"),
        )
        assertEquals(
            TaxUsage(
                credit = 100, debit = 200, transport = 800, rent = 3_200, leaseLoan = 6_400,
                excluded = 12_800, uncounted = 400 + 1_600,
            ),
            usage,
        )
        assertEquals(1_100, usage.cardTotal)
    }

    @Test
    fun ownChoiceBeatsCategoryRule() {
        assertEquals(
            TaxUsage(credit = 100, cashReceipt = 200, market = 400, excluded = 800),
            usage(
                expense(credit, 100, categoryId = "bus").copy(taxTreatment = TaxTreatment.GENERAL),
                expense(cash, 200).copy(taxTreatment = TaxTreatment.GENERAL),
                expense(cash, 400).copy(taxTreatment = TaxTreatment.TRADITIONAL_MARKET),
                expense(check, 800).copy(taxTreatment = TaxTreatment.EXCLUDE),
            ),
        )
    }

    @Test
    fun blankSpecialRateFallsBackToPaymentMethod() {
        val blank = setting.copy(transportRateBp = null, cultureRateBp = null)
        assertEquals(
            TaxUsage(credit = 100, debit = 200, cashReceipt = 400),
            usage(
                expense(credit, 100, categoryId = "bus"),
                expense(check, 200, categoryId = "movie"),
                expense(cash, 400).copy(taxTreatment = TaxTreatment.PUBLIC_TRANSPORT),
                setting = blank,
            ),
        )
    }

    @Test
    fun usesCalendarYearBoundaries() {
        val usage = usage(
            expense(credit, 1, LocalDate(2025, 12, 31)),
            expense(credit, 10, LocalDate(2026, 1, 1)),
            expense(credit, 100, LocalDate(2026, 12, 31)),
            expense(credit, 1_000, LocalDate(2027, 1, 1)),
        )
        assertEquals(110, usage.credit)
    }

    @Test
    fun refundIsSubtractedInItsOwnYearAndNeverBelowZero() {
        val lastYear = expense(credit, 5_000, LocalDate(2025, 12, 30))
        val thisYear = expense(check, 5_000, LocalDate(2026, 3, 1))
        val usage = usage(
            lastYear, refund(lastYear, 5_000, LocalDate(2026, 1, 3)),
            thisYear, refund(thisYear, 2_000, LocalDate(2026, 4, 1)),
        )
        assertEquals(0, usage.credit)
        assertEquals(3_000, usage.debit)
    }

    @Test
    fun excludedFromStatsStillCountsAndNonExpensesDoNot() {
        val usage = usage(
            expense(credit, 1_000).copy(excludedFromStats = true),
            income("bank", 9_000_000),
            cardPayment("bank", "visa", 1_000),
            transfer("bank", "cash", 5_000),
        )
        assertEquals(TaxUsage(credit = 1_000), usage)
    }

    @Test
    fun subscriptionCountsOnlyTransfersIntoChosenAccounts() {
        val both = rules.copy(subscriptionAccountIds = setOf("housing", "housing2"))
        val usage = YearEndTaxEngine.usageOf(
            setting,
            listOf(
                transfer("bank", "housing", 100_000),
                transfer("housing", "housing2", 100_000),
                transfer("housing", "bank", 30_000),
                transfer("bank", "savings", 500_000),
            ),
            both,
        )
        assertEquals(100_000, usage.subscription)
    }

    @Test
    fun belowOrAtMinimumGivesZero() {
        assertEquals(0, summary(expense(credit, 9_999_999)).card?.amount)
        val at = assertNotNull(summary(expense(check, 10_000_000)).card)
        assertEquals(0, at.amount)
        assertEquals(0, at.overMinimum)
        // 기준을 10원 넘으면 체크카드 20%
        assertEquals(2, summary(expense(check, 10_000_010)).card?.amount)
    }

    @Test
    fun minimumIsFilledFromCreditThenDebitThenTransport() {
        val card = assertNotNull(
            summary(
                expense(credit, 8_000_000),
                expense(check, 3_000_000),
                expense(credit, 200_000, categoryId = "bus"),
            ).card,
        )
        // 신용 800만 + 체크 200만으로 기준을 채우고, 체크 100만 × 20% + 교통 20만 × 50%
        assertEquals(1_200_000, card.overMinimum)
        assertEquals(300_000, card.amount)

        val transportOnly = assertNotNull(summary(expense(credit, 9_000_000), expense(credit, 1_400_000, categoryId = "bus")).card)
        assertEquals(200_000, transportOnly.amount)
    }

    @Test
    fun creditAboveMinimumUsesCreditRate() {
        assertEquals(200_000, summary(expense(credit, 12_000_000)).card?.amount)
    }

    @Test
    fun baseLimitCapsGeneralUsage() {
        val card = assertNotNull(summary(expense(credit, 10_000_000), expense(check, 8_000_000)).card)
        assertEquals(1_600_000, card.beforeLimit)
        assertEquals(1_000_000, card.amount)
    }

    @Test
    fun extraLimitAppliesOnlyUpToSpecialDeduction() {
        val base = arrayOf(expense(credit, 10_000_000), expense(check, 5_000_000))
        // 체크 100만(기본 한도 꽉 참) + 교통 60만 × 50% = 30만은 추가 한도 안
        assertEquals(1_300_000, summary(*base, expense(credit, 600_000, categoryId = "bus")).card?.amount)
        // 교통 200만 × 50% = 100만은 추가 한도 50만까지
        assertEquals(1_500_000, summary(*base, expense(credit, 2_000_000, categoryId = "bus")).card?.amount)
        // 추가 한도를 비우면 기본 한도까지만
        assertEquals(
            1_000_000,
            summary(*base, expense(credit, 600_000, categoryId = "bus"), setting = setting.copy(extraLimit = null)).card?.amount,
        )
    }

    @Test
    fun housingDeductionsShareOneLimit() {
        val summary = summary(
            transfer("bank", "housing", 3_600_000),
            expense(cash, 8_000_000, categoryId = "loan"),
        )
        assertEquals(1_200_000, summary.subscriptionDeduction) // 300만까지만 × 40%
        assertEquals(3_200_000, summary.leaseLoanDeduction)
        assertEquals(4_000_000, summary.housingDeduction)
        assertEquals(4_000_000, summary.incomeDeduction)
    }

    @Test
    fun rentCreditIsSeparateFromIncomeDeduction() {
        val summary = summary(expense(credit, 12_000_000, categoryId = "rent"))
        assertEquals(1_500_000, summary.rentCredit) // 1,000만까지만 × 15%
        assertEquals(0, summary.usage.cardTotal)
        assertEquals(0, summary.incomeDeduction)
    }

    @Test
    fun missingInputsAreNotGuessed() {
        val summary = summary(expense(credit, 20_000_000), setting = YearEndTaxSetting(2026))
        assertEquals(20_000_000, summary.usage.credit)
        assertNull(summary.minimumUsage)
        assertNull(summary.card)
        assertNull(summary.housingDeduction)
        assertNull(summary.rentCredit)
        assertNull(summary.incomeDeduction)
        assertNull(summary(expense(credit, 1), setting = setting.copy(baseLimit = null)).card)
        assertNull(summary(expense(credit, 1), setting = setting.copy(housingLimit = null)).leaseLoanDeduction)
    }
}
