package io.github.chsssssss.moneybook.core.model

import kotlinx.datetime.LocalDate
import kotlin.time.Instant

enum class TransactionType {
    INCOME,
    EXPENSE,
    TRANSFER,
    REFUND,
    CARD_PAYMENT,
    BALANCE_ADJUSTMENT,
}

/** 잔액 보정의 방향. 금액은 항상 양수이고 방향은 이 값이 정한다. */
enum class AdjustmentDirection { INCREASE, DECREASE }

/**
 * 지출(과 그 환불)의 결제수단. 거래에 함께 저장해서, 나중에 카드 설정이 바뀌어도
 * 과거 거래의 효과가 바뀌지 않게 한다(ACCOUNTING_RULES 3.2).
 */
sealed interface PaymentMethod {
    /** 현금 또는 계좌에서 바로 지출. */
    data class Account(val accountId: String) : PaymentMethod

    /** 체크카드. [accountId]는 저장 시점의 연결 계좌(스냅샷, C6). */
    data class CheckCard(val cardId: String, val accountId: String) : PaymentMethod

    /** 신용카드. 계좌가 아니라 카드 부채가 늘어난다. */
    data class CreditCard(val cardId: String) : PaymentMethod
}

/**
 * 확정 거래. 유형마다 필요한 필드만 가진다.
 *
 * 불변식: [amount] > 0 (원 단위). 방향은 유형이 정한다. 검증은 [TransactionValidator].
 */
sealed interface Transaction {
    val id: String
    val type: TransactionType
    val amount: Long
    val date: LocalDate
    val description: String
    val memo: String
    val createdAt: Instant
    val updatedAt: Instant

    /**
     * 사용자가 '수입·지출에서 제외'로 표시한 거래(지출·수입·환불만, v7). 계좌 잔액·카드 부채·카드 실적에는
     * 그대로 반영하고, 수입·지출·카테고리 합계와 통계에서만 뺀다(ACCOUNTING_RULES 6.4, ADR-0012).
     */
    val excludedFromStats: Boolean get() = false

    data class Income(
        override val id: String,
        override val amount: Long,
        override val date: LocalDate,
        val accountId: String,
        val categoryId: String,
        override val description: String = "",
        override val memo: String = "",
        override val createdAt: Instant,
        override val updatedAt: Instant,
        override val excludedFromStats: Boolean = false,
    ) : Transaction {
        override val type: TransactionType get() = TransactionType.INCOME
    }

    data class Expense(
        override val id: String,
        override val amount: Long,
        override val date: LocalDate,
        val payment: PaymentMethod,
        val categoryId: String,
        override val description: String = "",
        override val memo: String = "",
        override val createdAt: Instant,
        override val updatedAt: Instant,
        override val excludedFromStats: Boolean = false,
        /** 연말정산에서 볼 종류(v9, ACCOUNTING_RULES 6.5). */
        val taxTreatment: TaxTreatment = TaxTreatment.AUTO,
    ) : Transaction {
        override val type: TransactionType get() = TransactionType.EXPENSE
    }

    data class Transfer(
        override val id: String,
        override val amount: Long,
        override val date: LocalDate,
        val fromAccountId: String,
        val toAccountId: String,
        override val description: String = "",
        override val memo: String = "",
        override val createdAt: Instant,
        override val updatedAt: Instant,
    ) : Transaction {
        override val type: TransactionType get() = TransactionType.TRANSFER
    }

    /**
     * 지출의 전액·부분 환불. [payment]와 [categoryId]는 원거래 값을 복사한 것이다
     * (환불은 원거래 결제수단으로 돌아가고, 통계에서는 원거래 카테고리에서 뺀다).
     */
    data class Refund(
        override val id: String,
        override val amount: Long,
        override val date: LocalDate,
        val originalTransactionId: String,
        val payment: PaymentMethod,
        val categoryId: String,
        override val description: String = "",
        override val memo: String = "",
        override val createdAt: Instant,
        override val updatedAt: Instant,
        override val excludedFromStats: Boolean = false,
        /** 원거래 지출의 값을 따른다. */
        val taxTreatment: TaxTreatment = TaxTreatment.AUTO,
    ) : Transaction {
        override val type: TransactionType get() = TransactionType.REFUND
    }

    /** 신용카드 대금 상환: 계좌 감소 + 카드 부채 감소. 지출이 아니다. */
    data class CardPayment(
        override val id: String,
        override val amount: Long,
        override val date: LocalDate,
        val accountId: String,
        val cardId: String,
        override val description: String = "",
        override val memo: String = "",
        override val createdAt: Instant,
        override val updatedAt: Instant,
    ) : Transaction {
        override val type: TransactionType get() = TransactionType.CARD_PAYMENT
    }

    data class BalanceAdjustment(
        override val id: String,
        override val amount: Long,
        override val date: LocalDate,
        val accountId: String,
        val direction: AdjustmentDirection,
        override val description: String = "",
        override val memo: String = "",
        override val createdAt: Instant,
        override val updatedAt: Instant,
    ) : Transaction {
        override val type: TransactionType get() = TransactionType.BALANCE_ADJUSTMENT
    }
}
