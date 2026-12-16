package io.github.chsssssss.moneybook.core.model

/** 거래 1건이 자산·부채에 주는 효과. 잔액·부채는 이 효과의 합으로만 계산한다. */
sealed interface AssetEffect {
    /** 계좌 잔액 변화. [delta]가 음수면 감소. */
    data class AccountDelta(val accountId: String, val delta: Long) : AssetEffect

    /** 신용카드 부채 변화. [delta]가 양수면 부채 증가. */
    data class CardDebtDelta(val cardId: String, val delta: Long) : AssetEffect
}

/**
 * 거래 유형별 자산 효과(ACCOUNTING_RULES 3.1 표).
 *
 * - 입력: 검증을 통과한 확정 거래.
 * - 출력: 계좌·카드 부채 변화 목록. 통계 효과는 포함하지 않는다.
 * - 불변식: TRANSFER의 계좌 변화 합은 0. CARD_PAYMENT는 순자산을 바꾸지 않는다(계좌 −, 부채 −).
 */
fun assetEffectsOf(transaction: Transaction): List<AssetEffect> = when (transaction) {
    is Transaction.Income -> listOf(
        AssetEffect.AccountDelta(transaction.accountId, transaction.amount),
    )
    is Transaction.Expense -> listOf(spend(transaction.payment, transaction.amount))
    is Transaction.Refund -> listOf(spend(transaction.payment, -transaction.amount))
    is Transaction.Transfer -> listOf(
        AssetEffect.AccountDelta(transaction.fromAccountId, -transaction.amount),
        AssetEffect.AccountDelta(transaction.toAccountId, transaction.amount),
    )
    is Transaction.CardPayment -> listOf(
        AssetEffect.AccountDelta(transaction.accountId, -transaction.amount),
        AssetEffect.CardDebtDelta(transaction.cardId, -transaction.amount),
    )
    is Transaction.BalanceAdjustment -> listOf(
        AssetEffect.AccountDelta(
            transaction.accountId,
            when (transaction.direction) {
                AdjustmentDirection.INCREASE -> transaction.amount
                AdjustmentDirection.DECREASE -> -transaction.amount
            },
        ),
    )
}

/** 결제수단으로 [amount]만큼 쓴 효과. 음수면 환불(반대 효과). */
private fun spend(payment: PaymentMethod, amount: Long): AssetEffect = when (payment) {
    is PaymentMethod.Account -> AssetEffect.AccountDelta(payment.accountId, -amount)
    is PaymentMethod.CheckCard -> AssetEffect.AccountDelta(payment.accountId, -amount)
    is PaymentMethod.CreditCard -> AssetEffect.CardDebtDelta(payment.cardId, amount)
}
