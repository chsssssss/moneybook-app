package io.github.chsssssss.moneybook.feature.ledger.domain.service

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction

/**
 * 최근 사용한 카테고리·계좌 ID. 각 목록은 최근 것이 앞이고 중복이 없다.
 *
 * @property accountIds 지출(현금·계좌 결제)·수입 계좌, 이체 출금 계좌.
 */
data class RecentSelections(
    val expenseCategoryIds: List<String> = emptyList(),
    val incomeCategoryIds: List<String> = emptyList(),
    val accountIds: List<String> = emptyList(),
) {
    companion object {
        const val DEFAULT_LIMIT = 5

        /**
         * 입력한 순서(createdAt, 같으면 id) 기준 최근 [limit]개씩 고른다. 거래 날짜가 아니라 입력 시각을 본다
         * (지난달 거래를 오늘 입력했어도 방금 쓴 항목이 앞에 와야 한다).
         * 환불·카드 대금 상환·잔액 보정은 사용자가 고른 항목이 아니므로 세지 않는다.
         */
        fun from(transactions: Iterable<Transaction>, limit: Int = DEFAULT_LIMIT): RecentSelections {
            val ordered = transactions.sortedWith(compareByDescending<Transaction> { it.createdAt }.thenByDescending { it.id })
            val expense = LinkedHashSet<String>()
            val income = LinkedHashSet<String>()
            val accounts = LinkedHashSet<String>()
            for (transaction in ordered) {
                when (transaction) {
                    is Transaction.Expense -> {
                        expense += transaction.categoryId
                        (transaction.payment as? PaymentMethod.Account)?.let { accounts += it.accountId }
                    }
                    is Transaction.Income -> {
                        income += transaction.categoryId
                        accounts += transaction.accountId
                    }
                    is Transaction.Transfer -> accounts += transaction.fromAccountId
                    is Transaction.Refund, is Transaction.CardPayment, is Transaction.BalanceAdjustment -> Unit
                }
            }
            return RecentSelections(expense.take(limit), income.take(limit), accounts.take(limit))
        }
    }
}
