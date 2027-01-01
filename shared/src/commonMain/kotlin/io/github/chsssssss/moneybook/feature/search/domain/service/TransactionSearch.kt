package io.github.chsssssss.moneybook.feature.search.domain.service

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.search.domain.model.FilterError
import io.github.chsssssss.moneybook.feature.search.domain.model.TransactionFilter

/** 거래 검색 규칙. UI·DB 없는 순수 함수다. */
object TransactionSearch {

    /** 조건 자체가 모순이면 오류. 시작일 > 종료일, 최소 금액 > 최대 금액. */
    fun validate(filter: TransactionFilter): FilterError? {
        val from = filter.from
        val to = filter.to
        val min = filter.minAmount
        val max = filter.maxAmount
        return when {
            from != null && to != null && from > to -> FilterError.DateRangeReversed
            min != null && max != null && min > max -> FilterError.AmountRangeReversed
            else -> null
        }
    }

    /**
     * [transactions] 중 [filter]에 맞는 거래. 순서는 날짜 내림차순, 같은 날은 입력 시각 내림차순.
     * 조건이 비었거나 모순이면 빈 목록. [categoryNames](카테고리 ID → 이름)를 주면 검색어를 카테고리 이름에서도 찾는다.
     */
    fun search(
        transactions: Iterable<Transaction>,
        filter: TransactionFilter,
        categoryNames: Map<String, String> = emptyMap(),
    ): List<Transaction> {
        if (filter.isEmpty || validate(filter) != null) return emptyList()
        val needle = normalize(filter.query)
        // 거래마다 이름을 다시 다듬지 않게, 이름이 맞는 카테고리를 먼저 추린다.
        val namedCategories = if (needle.isEmpty()) emptySet() else categoryNames.filterValues { normalize(it).contains(needle) }.keys
        return transactions
            .filter { matches(it, filter, needle, namedCategories) }
            .sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.createdAt })
    }

    /** 검색어 정규화: 앞뒤 공백 제거, 연속 공백은 하나로, 소문자. */
    fun normalize(text: String): String = text.trim().split(WHITESPACE).filter { it.isNotEmpty() }.joinToString(" ").lowercase()

    private fun matches(
        transaction: Transaction,
        filter: TransactionFilter,
        needle: String,
        namedCategories: Set<String>,
    ): Boolean {
        if (filter.from != null && transaction.date < filter.from) return false
        if (filter.to != null && transaction.date > filter.to) return false
        if (filter.types.isNotEmpty() && transaction.type !in filter.types) return false
        if (filter.minAmount != null && transaction.amount < filter.minAmount) return false
        if (filter.maxAmount != null && transaction.amount > filter.maxAmount) return false
        if (filter.categoryId != null && categoryOf(transaction) != filter.categoryId) return false
        if (filter.accountId != null && filter.accountId !in accountsOf(transaction)) return false
        if (filter.cardId != null && cardOf(transaction) != filter.cardId) return false
        if (needle.isNotEmpty()) {
            val inDescription = normalize(transaction.description).contains(needle)
            val inMemo = normalize(transaction.memo).contains(needle)
            if (!inDescription && !inMemo && categoryOf(transaction) !in namedCategories) return false
        }
        return true
    }

    private fun categoryOf(transaction: Transaction): String? = when (transaction) {
        is Transaction.Income -> transaction.categoryId
        is Transaction.Expense -> transaction.categoryId
        is Transaction.Refund -> transaction.categoryId
        is Transaction.Transfer, is Transaction.CardPayment, is Transaction.BalanceAdjustment -> null
    }

    private fun accountsOf(transaction: Transaction): Set<String> = when (transaction) {
        is Transaction.Income -> setOf(transaction.accountId)
        is Transaction.Expense -> setOfNotNull(accountOf(transaction.payment))
        is Transaction.Refund -> setOfNotNull(accountOf(transaction.payment))
        is Transaction.Transfer -> setOf(transaction.fromAccountId, transaction.toAccountId)
        is Transaction.CardPayment -> setOf(transaction.accountId)
        is Transaction.BalanceAdjustment -> setOf(transaction.accountId)
    }

    private fun accountOf(payment: PaymentMethod): String? = when (payment) {
        is PaymentMethod.Account -> payment.accountId
        is PaymentMethod.CheckCard -> payment.accountId
        is PaymentMethod.CreditCard -> null
    }

    private fun cardOf(transaction: Transaction): String? = when (transaction) {
        is Transaction.Expense -> cardOf(transaction.payment)
        is Transaction.Refund -> cardOf(transaction.payment)
        is Transaction.CardPayment -> transaction.cardId
        is Transaction.Income, is Transaction.Transfer, is Transaction.BalanceAdjustment -> null
    }

    private fun cardOf(payment: PaymentMethod): String? = when (payment) {
        is PaymentMethod.Account -> null
        is PaymentMethod.CheckCard -> payment.cardId
        is PaymentMethod.CreditCard -> payment.cardId
    }

    private val WHITESPACE = Regex("\\s+")
}
