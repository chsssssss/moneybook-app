package io.github.chsssssss.moneybook.feature.search.domain.service

import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.TransactionType
import io.github.chsssssss.moneybook.feature.search.domain.model.FilterError
import io.github.chsssssss.moneybook.feature.search.domain.model.TransactionFilter
import io.github.chsssssss.moneybook.testing.LedgerFixtures.adjustment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.cardPayment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import io.github.chsssssss.moneybook.testing.LedgerFixtures.transfer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class TransactionSearchTest {
    private fun d(day: Int) = LocalDate(2026, 12, day)
    private val dinner = expense(PaymentMethod.CreditCard("card"), 45_000, d(3), categoryId = "food", id = "dinner")
        .copy(description = "저녁 식사", memo = "팀 회식")
    private val coffee = expense(PaymentMethod.CheckCard("check", "bank"), 4_500, d(5), categoryId = "cafe", id = "coffee")
        .copy(description = "Coffee  Bean")
    private val salary = income("bank", 3_000_000, d(10), id = "salary").copy(description = "월급")
    private val move = transfer("bank", "saving", 500_000, d(5), id = "move")
    private val pay = cardPayment("bank", "card", 45_000, d(25), id = "pay")
    private val back = refund(dinner, 5_000, d(6), id = "back")
    private val fix = adjustment("cash", AdjustmentDirection.INCREASE, 1_000, d(7), id = "fix")
    private val all = listOf(dinner, coffee, salary, move, pay, back, fix)

    private fun ids(filter: TransactionFilter) = TransactionSearch.search(all, filter).map(Transaction::id)

    @Test
    fun emptyFilterFindsNothing() {
        assertTrue(TransactionFilter().isEmpty)
        assertEquals(emptyList(), ids(TransactionFilter(query = "   ")))
    }

    @Test
    fun queryMatchesDescriptionOrMemoIgnoringCaseAndSpaces() {
        assertEquals(listOf("dinner"), ids(TransactionFilter(query = "회식")))
        assertEquals(listOf("dinner"), ids(TransactionFilter(query = " 저녁 ")))
        assertEquals(listOf("coffee"), ids(TransactionFilter(query = "coffee bean")))
    }

    @Test
    fun resultsAreNewestFirst() {
        assertEquals(listOf("pay", "salary", "fix", "back", "coffee", "move", "dinner").size, ids(TransactionFilter(from = d(1))).size)
        val dates = TransactionSearch.search(all, TransactionFilter(from = d(1))).map { it.date }
        assertEquals(dates.sortedDescending(), dates)
    }

    @Test
    fun dateRangeIsInclusive() {
        assertEquals(setOf("coffee", "move", "back"), ids(TransactionFilter(from = d(5), to = d(6))).toSet())
    }

    @Test
    fun typesFilter() {
        assertEquals(setOf("dinner", "coffee"), ids(TransactionFilter(types = setOf(TransactionType.EXPENSE))).toSet())
        assertEquals(setOf("pay", "fix"), ids(TransactionFilter(types = setOf(TransactionType.CARD_PAYMENT, TransactionType.BALANCE_ADJUSTMENT))).toSet())
    }

    @Test
    fun categoryFilterIncludesRefundOfThatCategory() {
        assertEquals(setOf("dinner", "back"), ids(TransactionFilter(categoryId = "food")).toSet())
    }

    @Test
    fun accountFilterCoversAllSidesAndCheckCardSnapshot() {
        assertEquals(setOf("coffee", "salary", "move", "pay"), ids(TransactionFilter(accountId = "bank")).toSet())
        assertEquals(setOf("move"), ids(TransactionFilter(accountId = "saving")).toSet())
    }

    @Test
    fun cardFilterCoversPaymentsRefundsAndCardPayments() {
        assertEquals(setOf("dinner", "back", "pay"), ids(TransactionFilter(cardId = "card")).toSet())
        assertEquals(setOf("coffee"), ids(TransactionFilter(cardId = "check")).toSet())
    }

    @Test
    fun amountRangeIsInclusive() {
        assertEquals(setOf("dinner", "pay"), ids(TransactionFilter(minAmount = 45_000, maxAmount = 45_000)).toSet())
        assertEquals(setOf("salary"), ids(TransactionFilter(minAmount = 1_000_000)).toSet())
    }

    @Test
    fun conditionsCombine() {
        assertEquals(listOf("dinner"), ids(TransactionFilter(query = "저녁", cardId = "card", minAmount = 10_000)))
        assertEquals(emptyList(), ids(TransactionFilter(query = "저녁", accountId = "bank")))
    }

    @Test
    fun reversedRangesAreInvalid() {
        assertEquals(FilterError.DateRangeReversed, TransactionSearch.validate(TransactionFilter(from = d(10), to = d(9))))
        assertEquals(FilterError.AmountRangeReversed, TransactionSearch.validate(TransactionFilter(minAmount = 2, maxAmount = 1)))
        assertNull(TransactionSearch.validate(TransactionFilter(from = d(9), to = d(9), minAmount = 1, maxAmount = 1)))
        assertEquals(emptyList(), ids(TransactionFilter(query = "저녁", minAmount = 2, maxAmount = 1)))
    }

    @Test
    fun queryMatchesCategoryNameIncludingItsRefund() {
        val names = mapOf("food" to "식비", "cafe" to "카페 간식")
        fun found(query: String) = TransactionSearch.search(all, TransactionFilter(query = query), names).map(Transaction::id)
        assertEquals(setOf("dinner", "back"), found("식비").toSet())
        assertEquals(listOf("coffee"), found(" 카페 "))
        assertEquals(emptyList(), found("교통"))
        assertEquals(emptyList(), ids(TransactionFilter(query = "식비"))) // 이름을 안 주면 내용·메모만
    }
}
