package io.github.chsssssss.moneybook.feature.yearend.domain.service

import io.github.chsssssss.moneybook.core.util.LongMath
import io.github.chsssssss.moneybook.feature.yearend.domain.model.TaxSavingResult
import io.github.chsssssss.moneybook.feature.yearend.domain.model.YearEndTaxSetting

/**
 * 공제 덕분에 줄어드는 세금(ACCOUNTING_RULES 6.6, ADR-0028). UI·DB 없는 순수 함수다.
 *
 * 세율과 근로소득세액공제는 법에 정해진 값을 쓴다(소득세법 제55조·제59조, 지방세법 제103조의13, 2026-12-26 확인).
 * 확실하지 않은 부분은 금액이 작게 나오는 쪽으로 계산한다.
 */
object TaxSavingEngine {
    /** 이 세율표가 시행된 첫 해. 그 전은 계산하지 않는다. */
    const val FIRST_YEAR = 2023

    /** 세율표를 법령과 대조한 마지막 해. 그 뒤는 같은 세율로 계산하고 화면에 알린다. */
    const val CHECKED_YEAR = 2026

    /**
     * 과세표준을 공제 전 금액으로 보고, 소득공제를 뺐을 때와의 세금 차이에 월세 세액공제를 더한다.
     * 결과는 0 이상이고 낼 세금(지방소득세 포함)을 넘지 않는다.
     *
     * @param cardDeduction 카드·현금영수증 소득공제. 계산하지 않았으면 null.
     * @param housingDeduction 청약·전세대출 소득공제. 계산하지 않았으면 null.
     * @param rentCredit 월세 세액공제. 계산하지 않았으면 null.
     */
    fun calculate(
        setting: YearEndTaxSetting,
        cardDeduction: Long?,
        housingDeduction: Long?,
        rentCredit: Long?,
    ): TaxSavingResult {
        if (setting.year < FIRST_YEAR) return TaxSavingResult.UnsupportedYear
        val salary = setting.totalSalary
        if (salary == null || (cardDeduction == null && housingDeduction == null && rentCredit == null)) {
            return TaxSavingResult.DeductionMissing
        }
        val base = setting.taxableBase ?: return TaxSavingResult.ReceiptMissing

        val deduction = (cardDeduction ?: 0L) + (housingDeduction ?: 0L)
        val before = taxAfterEarnedIncomeCredit(base, salary)
        val fromIncome = before - taxAfterEarnedIncomeCredit((base - deduction).coerceAtLeast(0), salary)
        val fromRent = rentCredit ?: 0L
        val payable = setting.determinedTax?.let { minOf(before, it + (setting.previousRentCredit ?: 0L)) } ?: before

        val income = minOf(fromIncome, payable)
        val rent = minOf(fromRent, payable - income)
        val rentTotal = withLocalTax(rent)
        val incomeTotal = withLocalTax(income + rent) - rentTotal
        val housing = if (deduction == 0L) 0L else LongMath.mulDiv(incomeTotal, housingDeduction ?: 0L, deduction)
        return TaxSavingResult.Ready(
            card = incomeTotal - housing,
            housing = housing,
            rent = rentTotal,
            isCapped = fromIncome + fromRent > payable,
        )
    }

    /** 산출세액 − 근로소득세액공제. [base]가 커지면 줄지 않는다. */
    internal fun taxAfterEarnedIncomeCredit(base: Long, salary: Long): Long {
        val tax = calculatedTax(base)
        return tax - earnedIncomeCredit(tax, salary)
    }

    /** 종합소득 산출세액(소득세법 제55조 제1항). 원 미만은 버린다. */
    internal fun calculatedTax(base: Long): Long {
        val bracket = BRACKETS.last { base >= it.from }
        return bracket.baseTax + percent(base - bracket.from, bracket.percent)
    }

    /** 근로소득세액공제(소득세법 제59조 제1항·제2항). */
    internal fun earnedIncomeCredit(tax: Long, salary: Long): Long {
        val credit = if (tax <= 1_300_000) percent(tax, 55) else 715_000 + percent(tax - 1_300_000, 30)
        val limit = when {
            salary <= 33_000_000 -> 740_000
            salary <= 70_000_000 -> maxOf(740_000 - LongMath.mulDiv(salary - 33_000_000, 8, 1_000), 660_000)
            salary <= 120_000_000 -> maxOf(660_000 - (salary - 70_000_000) / 2, 500_000)
            else -> maxOf(500_000 - (salary - 120_000_000) / 2, 200_000)
        }
        return minOf(credit, limit)
    }

    /** 지방소득세는 소득세의 10%(지방세법 제103조의13). */
    private fun withLocalTax(incomeTax: Long): Long = incomeTax + percent(incomeTax, 10)

    private fun percent(amount: Long, percent: Int): Long = LongMath.mulDiv(amount, percent.toLong(), 100)

    /** @property baseTax [from]까지의 세금. */
    private data class Bracket(val from: Long, val percent: Int, val baseTax: Long)

    private val BRACKETS = listOf(
        Bracket(0, 6, 0),
        Bracket(14_000_000, 15, 840_000),
        Bracket(50_000_000, 24, 6_240_000),
        Bracket(88_000_000, 35, 15_360_000),
        Bracket(150_000_000, 38, 37_060_000),
        Bracket(300_000_000, 40, 94_060_000),
        Bracket(500_000_000, 42, 174_060_000),
        Bracket(1_000_000_000, 45, 384_060_000),
    )
}
