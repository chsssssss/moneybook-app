package io.github.chsssssss.moneybook.feature.ledger.domain.service

import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import kotlinx.datetime.LocalDate

/**
 * 기간(또는 하루)의 수입·지출·저축 합계(ACCOUNTING_RULES 6장). 모두 원 단위.
 *
 * @property expense 지출 − 환불. 환불만 있는 날은 음수가 될 수 있다.
 * @property saving 저축성 아닌 계좌 → 저축성 계좌 이체.
 * @property savingWithdrawal 저축성 계좌 → 저축성 아닌 계좌 이체. 저축과 따로 센다.
 */
data class LedgerTotals(
    val income: Long = 0,
    val expense: Long = 0,
    val saving: Long = 0,
    val savingWithdrawal: Long = 0,
) {
    val isEmpty: Boolean get() = this == LedgerTotals()

    operator fun plus(other: LedgerTotals) = LedgerTotals(
        income + other.income,
        expense + other.expense,
        saving + other.saving,
        savingWithdrawal + other.savingWithdrawal,
    )

    companion object {
        /**
         * 확정 거래 목록의 합계. 기간 거르기는 호출하는 쪽이 한다.
         *
         * - 수입 = Σ INCOME, 지출 = Σ EXPENSE − Σ REFUND(환불 날짜 기준).
         * - 저축·저축 인출은 이체의 양쪽 계좌 유형([Account.type].isSavings)으로 나눈다. 저축성 ↔ 저축성, 일반 ↔ 일반은 세지 않는다.
         * - [accounts]에 없는 계좌는 저축성이 아닌 것으로 본다.
         * - 카드 대금 상환·잔액 보정은 세지 않는다.
         * - '수입·지출에서 제외'([Transaction.excludedFromStats]) 거래는 세지 않는다(잔액에는 반영, ACCOUNTING_RULES 6.4).
         */
        fun of(transactions: Iterable<Transaction>, accounts: Map<String, Account>): LedgerTotals {
            var income = 0L
            var expense = 0L
            var saving = 0L
            var withdrawal = 0L
            fun isSavings(id: String) = accounts[id]?.type?.isSavings == true
            for (transaction in transactions) {
                if (transaction.excludedFromStats) continue
                when (transaction) {
                    is Transaction.Income -> income += transaction.amount
                    is Transaction.Expense -> expense += transaction.amount
                    is Transaction.Refund -> expense -= transaction.amount
                    is Transaction.Transfer -> {
                        val from = isSavings(transaction.fromAccountId)
                        val to = isSavings(transaction.toAccountId)
                        if (to && !from) saving += transaction.amount
                        if (from && !to) withdrawal += transaction.amount
                    }
                    is Transaction.CardPayment, is Transaction.BalanceAdjustment -> Unit
                }
            }
            return LedgerTotals(income, expense, saving, withdrawal)
        }

        /**
         * 계좌별 수입·지출. 합계 규칙은 [of]와 같고 저축·저축 인출은 세지 않는다.
         *
         * - 수입은 입금 계좌, 지출·환불은 돈이 나간 계좌(계좌 결제 또는 체크카드 연결 계좌)에 넣는다.
         * - 신용카드 지출·환불, 이체, 카드 대금 상환, 잔액 보정은 어느 계좌에도 넣지 않는다.
         * - 해당 거래가 없는 계좌는 넣지 않는다.
         */
        fun byAccount(transactions: Iterable<Transaction>): Map<String, LedgerTotals> =
            transactions
                .mapNotNull { transaction -> transaction.flowAccountId()?.let { it to transaction } }
                .groupBy({ it.first }, { it.second })
                .mapValues { (_, list) -> of(list, emptyMap()) }

        private fun Transaction.flowAccountId(): String? = when (this) {
            is Transaction.Income -> accountId
            is Transaction.Expense -> payment.paidAccountId()
            is Transaction.Refund -> payment.paidAccountId()
            is Transaction.Transfer, is Transaction.CardPayment, is Transaction.BalanceAdjustment -> null
        }

        private fun PaymentMethod.paidAccountId(): String? = when (this) {
            is PaymentMethod.Account -> accountId
            is PaymentMethod.CheckCard -> accountId
            is PaymentMethod.CreditCard -> null
        }

        /** 날짜별 합계. 거래가 없는 날은 넣지 않는다. */
        fun byDate(transactions: Iterable<Transaction>, accounts: Map<String, Account>): Map<LocalDate, LedgerTotals> =
            transactions.groupBy { it.date }.mapValues { (_, list) -> of(list, accounts) }
    }
}
