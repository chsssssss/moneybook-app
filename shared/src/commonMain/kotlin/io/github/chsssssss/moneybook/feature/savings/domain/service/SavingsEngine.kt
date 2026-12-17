package io.github.chsssssss.moneybook.feature.savings.domain.service

import io.github.chsssssss.moneybook.core.util.LongMath
import io.github.chsssssss.moneybook.feature.savings.domain.model.InterestEstimate
import io.github.chsssssss.moneybook.feature.savings.domain.model.InterestMethod
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsDeposit
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsProgress
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsTerms
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsTermsError
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsType
import io.github.chsssssss.moneybook.feature.savings.domain.model.TaxType
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus

/**
 * 예적금 계산 엔진. UI·DB 없이 동작하는 순수 함수다.
 *
 * 결과는 모두 참고용이다. 금융기관마다 이자 계산(일할 계산, 우대 금리, 중도 해지 이율 등)이 달라
 * 실제 지급액과 다를 수 있으므로, 만기·해지 때는 사용자가 확인한 실제 금액으로 거래를 확정한다.
 */
object SavingsEngine {

    /** 금액 상한(1조 원). 이자 계산의 중간값이 Long을 넘지 않게 한다. */
    const val MAX_AMOUNT = 1_000_000_000_000L

    /** 연이율 상한 100%(10,000bp). */
    const val MAX_RATE_BP = 10_000

    /** 기간 상한 50년. */
    const val MAX_TERM_MONTHS = 600

    /**
     * 납입일 1~28. 월 납입은 반복 이체 규칙(시작일의 일자를 매달 따름)으로 만들기 때문에, 모든 달에 있는 날만 받는다.
     * 29~31일을 받으면 첫 납입 달이 짧을 때 규칙의 기준일이 말일로 바뀌어 이후 납입일이 어긋난다. 카드 이용기간 시작일과 같은 제한.
     */
    const val MIN_PAYMENT_DAY = 1
    const val MAX_PAYMENT_DAY = 28

    /** 입력 검증. 문제가 없으면 null. 오류가 여럿이면 [SavingsTermsError]에 적힌 순서로 첫 번째만 돌려준다. */
    fun validate(terms: SavingsTerms): SavingsTermsError? = with(terms) {
        when {
            initialAmount < 0 || monthlyAmount < 0 -> SavingsTermsError.NegativeAmount
            initialAmount > MAX_AMOUNT || monthlyAmount > MAX_AMOUNT -> SavingsTermsError.AmountTooLarge
            type == SavingsType.FIXED_DEPOSIT && initialAmount == 0L -> SavingsTermsError.InitialAmountRequired
            type == SavingsType.INSTALLMENT_SAVINGS && monthlyAmount == 0L -> SavingsTermsError.MonthlyAmountRequired
            type == SavingsType.FIXED_DEPOSIT && monthlyAmount != 0L -> SavingsTermsError.MonthlyAmountNotAllowed
            monthlyAmount > 0 && paymentDay !in MIN_PAYMENT_DAY..MAX_PAYMENT_DAY ->
                SavingsTermsError.PaymentDayOutOfRange
            maturityDate <= startDate -> SavingsTermsError.MaturityNotAfterStart
            wholeMonthsBetween(startDate, maturityDate) > MAX_TERM_MONTHS -> SavingsTermsError.TermTooLong
            annualRateBp !in 0..MAX_RATE_BP -> SavingsTermsError.RateOutOfRange
            else -> null
        }
    }

    /**
     * 계획된 입금 목록(날짜 오름차순).
     *
     * - 가입일 입금: [SavingsTerms.initialAmount] > 0이면 가입일에 index 0으로 들어간다.
     * - 월 납입: [SavingsTerms.monthlyAmount] > 0이면 가입일 다음 날 ~ 만기일 전날 사이의
     *   매달 납입일(1~28)마다 들어간다.
     *
     * 예: 1/5 가입, 가입 금액 = 월 50만 원, 납입일 5일, 다음 해 1/5 만기 → 1/5(가입) + 2/5…12/5 = 12회.
     *
     * @throws IllegalArgumentException 조건이 [validate]를 통과하지 못할 때
     */
    fun plannedDeposits(terms: SavingsTerms): List<SavingsDeposit> {
        requireValid(terms)
        val result = mutableListOf<SavingsDeposit>()
        if (terms.initialAmount > 0) result += SavingsDeposit(0, terms.startDate, terms.initialAmount)
        if (terms.monthlyAmount > 0) {
            var key = monthKey(terms.startDate)
            while (true) {
                val date = clampedDate(key, terms.paymentDay) // 1~28이라 보정되지 않는다.
                if (date >= terms.maturityDate) break
                if (date > terms.startDate) result += SavingsDeposit(result.size, date, terms.monthlyAmount)
                key++
            }
        }
        return result
    }

    /** [today] 기준 진행 상황(계획 기준). */
    fun progress(terms: SavingsTerms, today: LocalDate): SavingsProgress {
        val deposits = plannedDeposits(terms)
        val past = deposits.filter { it.date <= today }
        return SavingsProgress(
            paidCount = past.size,
            totalCount = deposits.size,
            plannedPrincipal = past.sumOf { it.amount },
            nextPaymentDate = deposits.firstOrNull { it.date > today }?.date,
        )
    }

    /** 계획된 입금으로 만기 예상 이자를 계산한다. 값이 너무 커 계산할 수 없으면 null. */
    fun estimateAtMaturity(terms: SavingsTerms): InterestEstimate? =
        estimate(plannedDeposits(terms), terms.maturityDate, terms.annualRateBp, terms.interestMethod, terms.taxType)

    /**
     * 입금 목록의 [until]까지 예상 이자.
     *
     * - 예치 기간은 입금일부터 [until]까지 꽉 찬 개월 수다(일할 계산 없음). 날짜가 같은 달 수 뒤의 날짜에
     *   못 미치면 한 달을 빼되, 말일 보정(1/31 → 2/28)은 한 달로 센다. [until] 이후 입금은 넣지 않는다.
     * - 단리: 입금액 × 연이율 × 개월 ÷ 12를 입금마다 1원 미만 버림 후 더한다.
     * - 월복리: 입금액을 매달 (1 + 연이율 ÷ 12)씩 불린다. 백만분의 1원까지 계산하고 마지막에 1원 미만 버림.
     * - 세금은 [InterestTax]로 계산한다.
     * - 금액이 Long 범위를 넘으면(아주 높은 금리 × 아주 긴 기간) null.
     *
     * @param annualRateBp 0 ~ [MAX_RATE_BP]
     */
    fun estimate(
        deposits: List<SavingsDeposit>,
        until: LocalDate,
        annualRateBp: Int,
        method: InterestMethod,
        taxType: TaxType,
    ): InterestEstimate? {
        require(annualRateBp in 0..MAX_RATE_BP) { "연이율 범위: $annualRateBp" }
        require(deposits.all { it.amount in 0..MAX_AMOUNT }) { "입금액 범위를 벗어났다" }
        val counted = deposits.filter { it.date <= until }
        return try {
            var principal = 0L
            var interest = 0L
            for (deposit in counted) {
                val months = wholeMonthsBetween(deposit.date, until)
                val earned = when (method) {
                    InterestMethod.SIMPLE ->
                        LongMath.mulDiv(deposit.amount, annualRateBp.toLong() * months, BP_PER_UNIT * MONTHS_PER_YEAR)
                    InterestMethod.MONTHLY_COMPOUND -> compoundInterest(deposit.amount, annualRateBp, months)
                }
                principal = LongMath.addExact(principal, deposit.amount)
                interest = LongMath.addExact(interest, earned)
            }
            LongMath.addExact(principal, interest)
            val tax = InterestTax.of(interest, taxType)
            InterestEstimate(principal, interest, tax.incomeTax, tax.localIncomeTax)
        } catch (_: ArithmeticException) {
            null
        }
    }

    /**
     * [from]부터 [to]까지 꽉 찬 개월 수. [to] < [from]이면 0.
     * 말일 보정: 1/31 → 2/28(평년)은 1개월, 1/31 → 2/27은 0개월.
     */
    fun wholeMonthsBetween(from: LocalDate, to: LocalDate): Int {
        if (to <= from) return 0
        var months = (monthKey(to) - monthKey(from)).toInt()
        // 같은 달 수 뒤 날짜(말일 보정)에 못 미치면 한 달이 덜 찼다.
        if (clampedDate(monthKey(to), from.day) > to) months--
        return months
    }

    private fun compoundInterest(amount: Long, annualRateBp: Int, months: Int): Long {
        var balance = amount * MICRO
        repeat(months) {
            balance = LongMath.addExact(
                balance,
                LongMath.mulDiv(balance, annualRateBp.toLong(), BP_PER_UNIT * MONTHS_PER_YEAR),
            )
        }
        return balance / MICRO - amount
    }

    private fun requireValid(terms: SavingsTerms) {
        val error = validate(terms)
        require(error == null) { "잘못된 예적금 조건: $error" }
    }

    private const val BP_PER_UNIT = 10_000L
    private const val MONTHS_PER_YEAR = 12L

    /** 월복리 중간 계산 단위(백만분의 1원). [MAX_AMOUNT] × 10^6 = 10^18 < Long.MAX_VALUE. */
    private const val MICRO = 1_000_000L

    /** 0년 1월 = 0인 월 번호. */
    private fun monthKey(date: LocalDate): Long = date.year * MONTHS_PER_YEAR + (date.month.number - 1)

    /** [key] 달의 [day]일. 그 달에 없으면 말일. */
    private fun clampedDate(key: Long, day: Int): LocalDate {
        val first = LocalDate(key.floorDiv(MONTHS_PER_YEAR).toInt(), (key.mod(MONTHS_PER_YEAR) + 1).toInt(), 1)
        val lastDay = first.plus(DatePeriod(months = 1)).minus(DatePeriod(days = 1)).day
        return LocalDate(first.year, first.month.number, minOf(day, lastDay))
    }
}
