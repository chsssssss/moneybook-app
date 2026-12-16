package io.github.chsssssss.moneybook.core.model

import kotlin.time.Instant

/** 자산 유형. 저축성 여부는 통계의 저축·저축 인출 분류에 쓴다(ACCOUNTING_RULES 2장·6장). */
enum class AccountType(val isSavings: Boolean) {
    CASH(isSavings = false),
    BANK(isSavings = false),
    FIXED_DEPOSIT(isSavings = true),
    INSTALLMENT_SAVINGS(isSavings = true),
    FLEXIBLE_SAVINGS(isSavings = true),
    OTHER(isSavings = false),
}

/**
 * 금융자산 계좌(현금 포함).
 *
 * - [initialBalance]는 거래가 아니라 계좌의 속성이다. 음수도 허용한다(마이너스 통장).
 * - 삭제하지 않고 [isActive] = false로 비활성화한다. 과거 거래와 잔액은 그대로 남는다.
 */
data class Account(
    val id: String,
    val name: String,
    val type: AccountType,
    val initialBalance: Long,
    val isActive: Boolean,
    val sortOrder: Int,
    val createdAt: Instant,
    val updatedAt: Instant,
)
