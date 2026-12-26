package io.github.chsssssss.moneybook.feature.yearend.domain

import io.github.chsssssss.moneybook.feature.yearend.domain.model.TaxSavingResult
import io.github.chsssssss.moneybook.feature.yearend.domain.model.YearEndTaxSetting
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxSavingEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** 세율표는 국세청 기본세율표(2026년 귀속)의 누진공제 식과 대조한다. */
class TaxSavingEngineTest {
    private fun setting(base: Long?, tax: Long? = null, rent: Long? = null, salary: Long? = 40_000_000, year: Int = 2026) =
        YearEndTaxSetting(year, totalSalary = salary, taxableBase = base, determinedTax = tax, previousRentCredit = rent)

    private fun saving(setting: YearEndTaxSetting, card: Long? = 1_260_000, housing: Long? = 960_000, rent: Long? = 1_020_000) =
        assertIs<TaxSavingResult.Ready>(TaxSavingEngine.calculate(setting, card, housing, rent))

    @Test
    fun bracketsMatchOfficialProgressiveDeductionTable() {
        val table = listOf(
            Triple(14_000_000L, 6, 0L), Triple(50_000_000L, 15, 1_260_000L), Triple(88_000_000L, 24, 5_760_000L),
            Triple(150_000_000L, 35, 15_440_000L), Triple(300_000_000L, 38, 19_940_000L), Triple(500_000_000L, 40, 25_940_000L),
            Triple(1_000_000_000L, 42, 35_940_000L), Triple(2_000_000_000L, 45, 65_940_000L),
        )
        var previous = 0L
        table.forEach { (upTo, percent, deduction) ->
            // 100원 단위라 나머지가 없다. 구간의 시작 바로 위, 가운데, 끝을 본다.
            listOf(previous + 100, (previous + upTo) / 2, upTo).forEach { base ->
                assertEquals(base * percent / 100 - deduction, TaxSavingEngine.calculatedTax(base), "과세표준 $base")
            }
            previous = upTo
        }
        assertEquals(0, TaxSavingEngine.calculatedTax(0))
    }

    @Test
    fun earnedIncomeCreditFollowsRateAndSalaryLimits() {
        assertEquals(550_000, TaxSavingEngine.earnedIncomeCredit(1_000_000, 30_000_000))
        assertEquals(715_000, TaxSavingEngine.earnedIncomeCredit(1_300_000, 30_000_000))
        assertEquals(718_000, TaxSavingEngine.earnedIncomeCredit(1_310_000, 30_000_000))
        val limits = mapOf(
            33_000_000L to 740_000L, 40_000_000L to 684_000L, 43_000_000L to 660_000L, 70_000_000L to 660_000L,
            70_200_000L to 560_000L, 120_000_000L to 500_000L, 120_200_000L to 400_000L, 200_000_000L to 200_000L,
        )
        limits.forEach { (salary, limit) -> assertEquals(limit, TaxSavingEngine.earnedIncomeCredit(100_000_000, salary), "총급여 $salary") }
    }

    @Test
    fun savingWithinOneBracket() {
        val result = saving(setting(24_000_000, tax = 636_000, rent = 1_020_000))
        assertEquals(TaxSavingResult.Ready(card = 207_900, housing = 158_400, rent = 1_122_000, isCapped = false), result)
        assertEquals(1_488_300, result.total)
    }

    @Test
    fun crossingBracketAndLowTaxDoesNotInflate() {
        val result = saving(setting(15_000_000, tax = 445_500))
        assertEquals(490_050, result.total)
        assertEquals(379_566, result.rent)
        assertEquals(110_484, result.card + result.housing)
        assertTrue(result.isCapped)
    }

    @Test
    fun determinedTaxAndPreviousRentCreditSetTheCap() {
        assertEquals(TaxSavingResult.Ready(0, 0, 0, isCapped = true), saving(setting(24_000_000, tax = 0)))
        assertEquals(110_000, saving(setting(24_000_000, tax = 100_000)).total)
        assertEquals(330_000, saving(setting(24_000_000, tax = 100_000, rent = 200_000)).total)
        // 결정세액을 비우면 과세표준으로 계산한 세금(1,656,000원)까지다.
        assertEquals(1_821_600, saving(setting(24_000_000), rent = 9_000_000).total)
    }

    @Test
    fun deductionLargerThanBaseStopsAtZeroTax() {
        val result = saving(setting(1_000_000), rent = null)
        assertEquals(29_700, result.total)
        assertEquals(TaxSavingResult.Ready(0, 0, 0, isCapped = false), saving(setting(0), rent = null))
    }

    @Test
    fun onlyRentOrOnlyHousing() {
        assertEquals(TaxSavingResult.Ready(0, 0, 1_122_000, false), saving(setting(24_000_000), card = null, housing = null))
        assertEquals(TaxSavingResult.Ready(0, 158_400, 0, false), saving(setting(24_000_000), card = null, rent = null))
        assertEquals(TaxSavingResult.Ready(0, 0, 0, false), saving(setting(24_000_000), card = 0, housing = 0, rent = 0))
    }

    @Test
    fun neverNegativeAndNeverAboveTheTax() {
        for (salary in listOf(20_000_000L, 40_000_000L, 90_000_000L, 150_000_000L)) {
            for (base in 0L..200_000_000L step 370_001) {
                val result = saving(setting(base, salary = salary), rent = 1_700_000)
                val tax = TaxSavingEngine.taxAfterEarnedIncomeCredit(base, salary)
                assertTrue(result.card >= 0 && result.housing >= 0 && result.rent >= 0, "$salary/$base $result")
                assertTrue(result.total <= tax + tax / 10, "$salary/$base $result")
            }
        }
    }

    @Test
    fun missingInputsAreReported() {
        assertEquals(TaxSavingResult.DeductionMissing, TaxSavingEngine.calculate(setting(1, salary = null), 1, 1, 1))
        assertEquals(TaxSavingResult.DeductionMissing, TaxSavingEngine.calculate(setting(1), null, null, null))
        assertEquals(TaxSavingResult.ReceiptMissing, TaxSavingEngine.calculate(setting(null), 1, 1, 1))
        assertEquals(TaxSavingResult.UnsupportedYear, TaxSavingEngine.calculate(setting(1, year = 2022), 1, 1, 1))
    }

    @Test
    fun largestInputDoesNotOverflow() {
        val huge = 999_999_999_999_999
        assertTrue(saving(setting(huge, tax = huge, rent = huge, salary = huge), card = huge, housing = huge, rent = huge).total > 0)
    }
}
