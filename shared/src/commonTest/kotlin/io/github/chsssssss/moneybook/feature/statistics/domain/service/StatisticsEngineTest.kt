package io.github.chsssssss.moneybook.feature.statistics.domain.service

import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.feature.statistics.domain.model.AmountShare
import io.github.chsssssss.moneybook.feature.statistics.domain.model.Change
import io.github.chsssssss.moneybook.feature.statistics.domain.model.ExpenseOrigin
import io.github.chsssssss.moneybook.feature.statistics.domain.model.ExpenseOriginTotals
import io.github.chsssssss.moneybook.feature.statistics.domain.model.PaymentKey
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.adjustment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.cardPayment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import io.github.chsssssss.moneybook.testing.LedgerFixtures.transfer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

class StatisticsEngineTest {
    private val accounts = listOf(
        account("bank", AccountType.BANK),
        account("cash", AccountType.CASH),
        account("saving", AccountType.INSTALLMENT_SAVINGS),
    ).associateBy { it.id }
    private val december = LedgerPeriod(YearMonth(2026, 12), 1)
    private fun d(month: Int, day: Int, year: Int = 2026) = LocalDate(year, month, day)

    @Test
    fun monthlyTotalsAndRates() {
        val stats = StatisticsEngine.monthly(
            december,
            listOf(
                income("bank", 3_000_000, d(12, 10)),
                expense(PaymentMethod.Account("bank"), 1_000_000, d(12, 11)),
                transfer("bank", "saving", 500_000, d(12, 12)),
            ),
            accounts,
        )
        assertEquals(LedgerTotals(income = 3_000_000, expense = 1_000_000, saving = 500_000), stats.actual)
        assertEquals(3_333, stats.expenseRateBp)
        assertEquals(1_666, stats.savingRateBp)
    }

    @Test
    fun excludedTransactionsLeaveEveryTotal() {
        val dinner = expense(PaymentMethod.Account("bank"), 40_000, d(12, 5), categoryId = "food").copy(excludedFromStats = true)
        val stats = StatisticsEngine.monthly(
            december,
            listOf(
                income("bank", 1_000_000, d(12, 1)),
                income("bank", 200_000, d(12, 2)).copy(excludedFromStats = true),
                expense(PaymentMethod.Account("bank"), 10_000, d(12, 3), categoryId = "food"),
                dinner,
                refund(dinner, 10_000, d(12, 6)).copy(excludedFromStats = true),
            ),
            accounts,
        )
        assertEquals(LedgerTotals(income = 1_000_000, expense = 10_000), stats.actual)
        assertEquals(listOf("food" to 10_000L), stats.expenseByCategory.map { it.key to it.amount })
        assertEquals(10_000L, stats.expenseByPayment.sumOf { it.amount })
        assertEquals(10_000L, stats.origins.irregular)
    }

    @Test
    fun ratesHiddenWithoutIncome() {
        val stats = StatisticsEngine.monthly(december, listOf(expense(PaymentMethod.Account("bank"), 1_000, d(12, 1))), accounts)
        assertNull(stats.expenseRateBp)
        assertNull(stats.savingRateBp)
    }

    @Test
    fun transferCardPaymentAndAdjustmentAreNotSpending() {
        val stats = StatisticsEngine.monthly(
            december,
            listOf(
                expense(PaymentMethod.CreditCard("card"), 45_000, d(12, 3)),
                cardPayment("bank", "card", 45_000, d(12, 25)),
                transfer("bank", "cash", 100_000, d(12, 4)),
                adjustment("bank", AdjustmentDirection.DECREASE, 7_000, d(12, 5)),
            ),
            accounts,
        )
        assertEquals(LedgerTotals(expense = 45_000), stats.actual)
        assertEquals(listOf(AmountShare<PaymentKey>(PaymentKey.Card("card"), 45_000L, 10_000)), stats.expenseByPayment)
    }

    @Test
    fun customStartDayDecidesPeriod() {
        val period = LedgerPeriod(YearMonth(2026, 12), 25)
        val stats = StatisticsEngine.monthly(
            period,
            listOf(
                income("bank", 100, d(12, 24)),
                income("bank", 200, d(12, 25)),
                income("bank", 400, d(1, 24, 2027)),
                income("bank", 800, d(1, 25, 2027)),
            ),
            accounts,
        )
        assertEquals(600, stats.actual.income)
        assertEquals(100, stats.previous.income)
    }

    @Test
    fun refundInLaterMonthReducesThatMonthCategoryAndPayment() {
        val dinner = expense(PaymentMethod.CreditCard("card"), 50_000, d(11, 28), categoryId = "food")
        val stats = StatisticsEngine.monthly(
            december,
            listOf(
                dinner,
                refund(dinner, 20_000, d(12, 2)),
                expense(PaymentMethod.Account("bank"), 10_000, d(12, 3), categoryId = "transport"),
            ),
            accounts,
        )
        assertEquals(-10_000, stats.actual.expense)
        assertEquals(listOf(AmountShare("transport", 10_000L, 10_000), AmountShare("food", -20_000L, null)), stats.expenseByCategory)
        assertEquals(listOf<AmountShare<PaymentKey>>(AmountShare(PaymentKey.Account("bank"), 10_000L, 10_000), AmountShare(PaymentKey.Card("card"), -20_000L, null)), stats.expenseByPayment)
        assertEquals(50_000, stats.previous.expense)
    }

    @Test
    fun checkCardGroupsByCardNotAccount() {
        val stats = StatisticsEngine.monthly(
            december,
            listOf(
                expense(PaymentMethod.CheckCard("check", "bank"), 3_000, d(12, 1)),
                expense(PaymentMethod.Account("bank"), 1_000, d(12, 1)),
            ),
            accounts,
        )
        assertEquals(listOf<AmountShare<PaymentKey>>(AmountShare(PaymentKey.Card("check"), 3_000L, 7_500), AmountShare(PaymentKey.Account("bank"), 1_000L, 2_500)), stats.expenseByPayment)
    }

    @Test
    fun originsSplitRegularSubscriptionAndIrregular() {
        val netflix = expense(PaymentMethod.CreditCard("card"), 13_500, d(12, 20), id = "netflix")
        val rent = expense(PaymentMethod.Account("bank"), 500_000, d(12, 1), id = "rent")
        val lunch = expense(PaymentMethod.Account("bank"), 9_000, d(12, 2), id = "lunch")
        val stats = StatisticsEngine.monthly(
            december,
            listOf(netflix, rent, lunch, refund(netflix, 3_500, d(12, 21))),
            accounts,
            origins = mapOf("netflix" to ExpenseOrigin.SUBSCRIPTION, "rent" to ExpenseOrigin.REGULAR),
        )
        assertEquals(ExpenseOriginTotals(regular = 510_000, subscription = 10_000, irregular = 9_000), stats.origins)
        assertEquals(stats.actual.expense, stats.origins.regular + stats.origins.irregular)
    }

    @Test
    fun plannedIsSeparateFromActual() {
        val stats = StatisticsEngine.monthly(
            december,
            listOf(income("bank", 1_000_000, d(12, 1))),
            accounts,
            planned = listOf(
                income("bank", 3_000_000, d(12, 25)),
                transfer("bank", "saving", 500_000, d(12, 5)),
                expense(PaymentMethod.CreditCard("card"), 13_500, d(1, 20, 2027)),
            ),
        )
        assertEquals(LedgerTotals(income = 1_000_000), stats.actual)
        assertEquals(LedgerTotals(income = 3_000_000, saving = 500_000), stats.planned)
    }

    @Test
    fun changeAgainstPreviousMonth() {
        val stats = StatisticsEngine.monthly(
            december,
            listOf(
                expense(PaymentMethod.Account("bank"), 200_000, d(11, 5)),
                expense(PaymentMethod.Account("bank"), 150_000, d(12, 5)),
                income("bank", 1_000_000, d(12, 1)),
            ),
            accounts,
        )
        assertEquals(Change(-50_000, -2_500), stats.expenseChange)
        assertEquals(Change(1_000_000, null), stats.incomeChange)
    }

    @Test
    fun ratioTruncatesTowardZero() {
        assertEquals(3_333, StatisticsEngine.ratioBp(1, 3))
        assertEquals(-3_333, StatisticsEngine.ratioBp(-1, 3))
        assertEquals(10_000, StatisticsEngine.ratioBp(5, 5))
        assertNull(StatisticsEngine.ratioBp(1, 0))
        assertNull(StatisticsEngine.ratioBp(1, -5))
        assertNull(StatisticsEngine.ratioBp(Long.MAX_VALUE / 2, 1))
    }

    @Test
    fun yearlyUsesTwelveLedgerMonths() {
        val stats = StatisticsEngine.yearly(
            2026,
            25,
            listOf(
                income("bank", 1, d(1, 24)),
                income("bank", 10, d(1, 25)),
                income("bank", 100, d(6, 30)),
                income("bank", 1_000, d(1, 24, 2027)),
                income("bank", 10_000, d(1, 25, 2027)),
            ),
            accounts,
        )
        assertEquals(12, stats.months.size)
        assertEquals(d(1, 25), stats.months.first().period.start)
        assertEquals(d(1, 24, 2027), stats.months.last().period.endInclusive)
        assertEquals(1_110, stats.total.income)
        assertEquals(10, stats.months[0].totals.income)
        assertEquals(100, stats.months[5].totals.income)
        assertEquals(1_000, stats.months[11].totals.income)
    }

    @Test
    fun yearlyCategoriesAndSubscriptions() {
        val netflix = expense(PaymentMethod.CreditCard("card"), 13_500, d(3, 20), categoryId = "sub", id = "n1")
        val stats = StatisticsEngine.yearly(
            2026,
            1,
            listOf(
                netflix,
                expense(PaymentMethod.CreditCard("card"), 13_500, d(4, 20), categoryId = "sub", id = "n2"),
                expense(PaymentMethod.Account("bank"), 30_000, d(4, 1), categoryId = "food"),
                expense(PaymentMethod.Account("bank"), 99_000, d(12, 31, 2025), categoryId = "food"),
            ),
            accounts,
            origins = mapOf("n1" to ExpenseOrigin.SUBSCRIPTION, "n2" to ExpenseOrigin.SUBSCRIPTION, "p1" to ExpenseOrigin.SUBSCRIPTION),
            planned = listOf(expense(PaymentMethod.CreditCard("card"), 13_500, d(12, 20), id = "p1")),
        )
        assertEquals(listOf(AmountShare("food", 30_000L, 5_263), AmountShare("sub", 27_000L, 4_736)), stats.expenseByCategory)
        assertEquals(27_000, stats.subscription)
        assertEquals(13_500, stats.plannedSubscription)
        assertEquals(57_000, stats.total.expense)
    }
}
