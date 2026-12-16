package io.github.chsssssss.moneybook.feature.ledger.domain.model

import kotlinx.datetime.LocalDate

/**
 * 거래 입력 화면에서 넘어오는 값. 아직 고르지 않은 항목은 null이고, 금액 0은 "입력 안 함"이다.
 * 계좌·카테고리 존재 여부와 활성 여부 같은 규칙은 저장할 때 `TransactionValidator`가 검사한다.
 *
 * Phase 3에서는 현금·계좌 결제만 입력한다(카드 결제수단은 Phase 5).
 */
sealed interface TransactionForm {
    val amount: Long
    val date: LocalDate
    val description: String
    val memo: String

    data class Expense(
        override val amount: Long,
        override val date: LocalDate,
        val accountId: String?,
        val categoryId: String?,
        override val description: String = "",
        override val memo: String = "",
    ) : TransactionForm

    data class Income(
        override val amount: Long,
        override val date: LocalDate,
        val accountId: String?,
        val categoryId: String?,
        override val description: String = "",
        override val memo: String = "",
    ) : TransactionForm

    data class Transfer(
        override val amount: Long,
        override val date: LocalDate,
        val fromAccountId: String?,
        val toAccountId: String?,
        override val description: String = "",
        override val memo: String = "",
    ) : TransactionForm

    /** 지출 [originalTransactionId]의 환불. 결제수단·카테고리는 원거래에서 복사한다. */
    data class Refund(
        override val amount: Long,
        override val date: LocalDate,
        val originalTransactionId: String,
        override val description: String = "",
        override val memo: String = "",
    ) : TransactionForm
}

/** 입력 화면에서 비어 있으면 안 되는 항목. */
enum class TransactionFormField { AMOUNT, ACCOUNT, TO_ACCOUNT, CATEGORY }
