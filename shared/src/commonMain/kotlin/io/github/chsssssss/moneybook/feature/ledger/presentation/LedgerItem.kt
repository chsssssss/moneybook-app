package io.github.chsssssss.moneybook.feature.ledger.presentation

import io.github.chsssssss.moneybook.core.model.CategoryIcon
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.LedgerReferenceData

/** 목록 한 줄. 이름은 표시용으로 미리 찾아 둔다(없는 ID면 null). */
data class LedgerItem(
    val transaction: Transaction,
    val categoryName: String? = null,
    /** 계좌 이름. 이체는 출금 계좌, 체크카드는 저장 시점의 연결 계좌. 신용카드 결제는 null. */
    val accountName: String? = null,
    /** 이체의 입금 계좌 이름. */
    val toAccountName: String? = null,
    /** 카테고리 아이콘(지출·수입·환불). 없으면 첫 글자로 표시한다. */
    val categoryIcon: CategoryIcon? = null,
    /** 결제한 카드(지출·환불) 또는 대금을 갚은 카드(카드 대금 상환)의 이름. */
    val cardName: String? = null,
) {
    /**
     * 행의 보조 줄에 보여 줄 결제수단 이름. 카드로 결제했으면 카드 이름(못 찾으면 연결 계좌), 아니면 계좌 이름이다.
     * 카드 대금 상환은 카드와 출금 계좌를 함께, 이체는 제목에 계좌가 나오므로 비운다.
     */
    val paymentNames: List<String>
        get() = when (transaction) {
            is Transaction.Transfer -> emptyList()
            is Transaction.CardPayment -> listOfNotNull(cardName, accountName)
            is Transaction.Expense, is Transaction.Refund, is Transaction.Income, is Transaction.BalanceAdjustment ->
                listOfNotNull(cardName ?: accountName)
        }
}

/** 거래의 ID를 표시용 이름으로 바꾼다. 사용 안 함 항목도 과거 거래에 나오므로 이름을 찾는다. */
class LedgerItemFactory(reference: LedgerReferenceData) {
    private val accounts = reference.accounts.associate { it.id to it.name }
    private val categories = reference.categories.associateBy { it.id }
    private val cards = reference.cards.associate { it.id to it.name }

    fun create(transaction: Transaction): LedgerItem = when (transaction) {
        is Transaction.Expense -> LedgerItem(transaction).withCategory(transaction.categoryId).withPayment(transaction.payment)
        is Transaction.Refund -> LedgerItem(transaction).withCategory(transaction.categoryId).withPayment(transaction.payment)
        is Transaction.Income ->
            LedgerItem(transaction, accountName = accounts[transaction.accountId]).withCategory(transaction.categoryId)
        is Transaction.Transfer -> LedgerItem(
            transaction,
            accountName = accounts[transaction.fromAccountId],
            toAccountName = accounts[transaction.toAccountId],
        )
        is Transaction.CardPayment ->
            LedgerItem(transaction, accountName = accounts[transaction.accountId], cardName = cards[transaction.cardId])
        is Transaction.BalanceAdjustment -> LedgerItem(transaction, accountName = accounts[transaction.accountId])
    }

    private fun LedgerItem.withCategory(id: String): LedgerItem =
        copy(categoryName = categories[id]?.name, categoryIcon = categories[id]?.icon)

    private fun LedgerItem.withPayment(payment: PaymentMethod): LedgerItem = when (payment) {
        is PaymentMethod.Account -> copy(accountName = accounts[payment.accountId])
        is PaymentMethod.CheckCard -> copy(accountName = accounts[payment.accountId], cardName = cards[payment.cardId])
        is PaymentMethod.CreditCard -> copy(cardName = cards[payment.cardId])
    }
}
