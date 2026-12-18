package io.github.chsssssss.moneybook.feature.statistics.domain.service

import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.util.LongMath
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.feature.statistics.domain.model.AmountShare
import io.github.chsssssss.moneybook.feature.statistics.domain.model.Change
import io.github.chsssssss.moneybook.feature.statistics.domain.model.ExpenseOrigin
import io.github.chsssssss.moneybook.feature.statistics.domain.model.ExpenseOriginTotals
import io.github.chsssssss.moneybook.feature.statistics.domain.model.MonthTotals
import io.github.chsssssss.moneybook.feature.statistics.domain.model.MonthlyStatistics
import io.github.chsssssss.moneybook.feature.statistics.domain.model.PaymentKey
import io.github.chsssssss.moneybook.feature.statistics.domain.model.YearlyStatistics
import kotlinx.datetime.YearMonth
import kotlin.math.abs

/**
 * 월간·연간 통계(명세 11장, ACCOUNTING_RULES 6장). UI·DB 없는 순수 함수다.
 *
 * 공통 규칙
 * - 거래가 속하는 기간은 거래 날짜로 정한다. 환불은 **환불일** 기간에 원거래 카테고리·결제수단·출처에서 뺀다.
 * - 수입·지출·저축 합계는 [LedgerTotals.of]를 그대로 쓴다(이체·카드 대금·잔액 보정 제외).
 * - 실제 통계는 확정 거래만, 예정 거래는 `planned`로 따로 받아 따로 합산한다.
 * - '수입·지출에서 제외' 거래([Transaction.excludedFromStats])는 모든 합계·비중에서 뺀다.
 */
object StatisticsEngine {

    /**
     * 가계부 월 [period]의 통계.
     *
     * @param transactions 확정 거래. [period]와 전월 밖의 거래가 섞여 있어도 된다(날짜로 거른다).
     * @param accounts 저축성 판단용 계좌. 없는 계좌는 저축성이 아닌 것으로 본다.
     * @param origins 지출 ID(예정 거래는 그 의사 ID) → 출처. 없으면 [ExpenseOrigin.IRREGULAR].
     *   환불은 `originalTransactionId`의 출처를 따른다.
     * @param planned 대기 중 예정 거래를 거래 모양으로 바꾼 것. [period] 밖은 거른다.
     */
    fun monthly(
        period: LedgerPeriod,
        transactions: List<Transaction>,
        accounts: Map<String, Account>,
        origins: Map<String, ExpenseOrigin> = emptyMap(),
        planned: List<Transaction> = emptyList(),
    ): MonthlyStatistics {
        val current = transactions.filter { it.date in period }
        val previousPeriod = period.previous()
        val previous = LedgerTotals.of(transactions.filter { it.date in previousPeriod }, accounts)
        val actual = LedgerTotals.of(current, accounts)
        return MonthlyStatistics(
            period = period,
            actual = actual,
            planned = LedgerTotals.of(planned.filter { it.date in period }, accounts),
            expenseRateBp = ratioBp(actual.expense, actual.income),
            savingRateBp = ratioBp(actual.saving, actual.income),
            expenseByCategory = expenseByCategory(current),
            expenseByPayment = expenseByPayment(current),
            origins = originTotals(current, origins),
            previous = previous,
            incomeChange = change(actual.income, previous.income),
            expenseChange = change(actual.expense, previous.expense),
        )
    }

    /**
     * [year]년 이름을 가진 가계부 월 12개의 통계. 월 시작일은 [startDay](1~28).
     *
     * @param transactions 확정 거래(다른 해가 섞여 있어도 된다).
     * @param planned 대기 중 예정 거래. 구독 예정 합계에만 쓴다.
     */
    fun yearly(
        year: Int,
        startDay: Int,
        transactions: List<Transaction>,
        accounts: Map<String, Account>,
        origins: Map<String, ExpenseOrigin> = emptyMap(),
        planned: List<Transaction> = emptyList(),
    ): YearlyStatistics {
        val periods = (1..12).map { LedgerPeriod(YearMonth(year, it), startDay) }
        val first = periods.first().start
        val last = periods.last().endInclusive
        val inYear = transactions.filter { it.date in first..last }
        val months = periods.map { period -> MonthTotals(period, LedgerTotals.of(inYear.filter { it.date in period }, accounts)) }
        return YearlyStatistics(
            year = year,
            months = months,
            total = months.fold(LedgerTotals()) { sum, month -> sum + month.totals },
            expenseByCategory = expenseByCategory(inYear),
            subscription = originTotals(inYear, origins).subscription,
            plannedSubscription = originTotals(planned.filter { it.date in first..last }, origins).subscription,
        )
    }

    /** 카테고리별 지출(지출 − 환불), 금액 큰 순. 0원이 된 카테고리는 뺀다. */
    fun expenseByCategory(transactions: Iterable<Transaction>): List<AmountShare<String>> =
        sumBy(transactions) { transaction ->
            when (transaction) {
                is Transaction.Expense -> transaction.categoryId to transaction.amount
                is Transaction.Refund -> transaction.categoryId to -transaction.amount
                else -> null
            }
        }

    /** 결제수단별 지출(지출 − 환불), 금액 큰 순. 0원이 된 묶음은 뺀다. */
    fun expenseByPayment(transactions: Iterable<Transaction>): List<AmountShare<PaymentKey>> =
        sumBy(transactions) { transaction ->
            when (transaction) {
                is Transaction.Expense -> keyOf(transaction.payment) to transaction.amount
                is Transaction.Refund -> keyOf(transaction.payment) to -transaction.amount
                else -> null
            }
        }

    /** 정기·구독·비정기 지출. 환불은 원거래의 출처에서 뺀다. */
    fun originTotals(transactions: Iterable<Transaction>, origins: Map<String, ExpenseOrigin>): ExpenseOriginTotals {
        var regular = 0L
        var subscription = 0L
        var irregular = 0L
        for (transaction in transactions) {
            if (transaction.excludedFromStats) continue
            val (origin, amount) = when (transaction) {
                is Transaction.Expense -> origins[transaction.id] to transaction.amount
                is Transaction.Refund -> origins[transaction.originalTransactionId] to -transaction.amount
                else -> continue
            }
            when (origin ?: ExpenseOrigin.IRREGULAR) {
                ExpenseOrigin.IRREGULAR -> irregular += amount
                ExpenseOrigin.REGULAR -> regular += amount
                ExpenseOrigin.SUBSCRIPTION -> {
                    regular += amount
                    subscription += amount
                }
            }
        }
        return ExpenseOriginTotals(regular, subscription, irregular)
    }

    /** [part] ÷ [whole]을 basis point로, 0 쪽으로 버림. [whole] ≤ 0이거나 Int 범위를 넘으면 null. */
    fun ratioBp(part: Long, whole: Long): Int? {
        if (whole <= 0) return null
        val magnitude = try {
            LongMath.mulDiv(abs(part), BP, whole)
        } catch (_: ArithmeticException) {
            return null
        }
        if (magnitude > Int.MAX_VALUE) return null
        return if (part < 0) -magnitude.toInt() else magnitude.toInt()
    }

    /** 전월 대비. 증감률은 전월이 0 이하이면 null(ACCOUNTING_RULES 6.1). */
    fun change(current: Long, previous: Long): Change {
        val difference = current - previous
        return Change(difference, ratioBp(difference, previous))
    }

    private fun keyOf(payment: PaymentMethod): PaymentKey = when (payment) {
        is PaymentMethod.Account -> PaymentKey.Account(payment.accountId)
        is PaymentMethod.CheckCard -> PaymentKey.Card(payment.cardId)
        is PaymentMethod.CreditCard -> PaymentKey.Card(payment.cardId)
    }

    private inline fun <K> sumBy(
        transactions: Iterable<Transaction>,
        entry: (Transaction) -> Pair<K, Long>?,
    ): List<AmountShare<K>> {
        val sums = LinkedHashMap<K, Long>()
        for (transaction in transactions) {
            if (transaction.excludedFromStats) continue
            val (key, amount) = entry(transaction) ?: continue
            sums[key] = (sums[key] ?: 0L) + amount
        }
        val sorted = sums.entries.filter { it.value != 0L }.sortedByDescending { it.value }
        val positiveTotal = sorted.sumOf { maxOf(it.value, 0L) }
        return sorted.map { AmountShare(it.key, it.value, if (it.value > 0) ratioBp(it.value, positiveTotal) else null) }
    }

    private const val BP = 10_000L
}
