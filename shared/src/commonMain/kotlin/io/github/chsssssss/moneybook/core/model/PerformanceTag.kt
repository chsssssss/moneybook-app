package io.github.chsssssss.moneybook.core.model

/** 실적 제외 항목(명세 9.3). 어떤 항목을 제외할지는 카드 실적 정책이 정한다. */
enum class ExclusionType {
    GIFT_CARD,
    PREPAID_CARD,
    TAX,
    UTILITY_BILL,
    APARTMENT_FEE,
    ANNUAL_FEE,
    INTEREST_FREE_INSTALLMENT,
    DISCOUNTED_TRANSACTION,
    PUBLIC_TRANSPORT,
}

/** 거래별 실적 인정 설정(명세 9.4). */
enum class PerformanceOverride {
    /** 카드 실적 정책으로 판단한다. */
    AUTO,

    /** 사용자가 실적 포함으로 지정. 카드 지출에만 허용한다. */
    INCLUDE,

    /** 사용자가 실적 제외로 지정. */
    EXCLUDE,
}

/**
 * 거래(또는 예정 거래)에 붙은 카드 실적 정보. 태그가 없으면 일반 지출로 본다.
 * 카드 실적 엔진(feature/card)과 거래 저장(feature/ledger)이 함께 쓰는 공통 모델이다.
 */
data class PerformanceTag(
    val override: PerformanceOverride = PerformanceOverride.AUTO,
    val exclusions: Set<ExclusionType> = emptySet(),
) {
    companion object {
        val None = PerformanceTag()
    }
}

/** 카드로 결제한 지출인지. 실적 태그(수동 포함·제외 태그)는 이런 거래에만 의미가 있다(명세 9.4). */
val Transaction.isCardExpense: Boolean
    get() = this is Transaction.Expense && payment !is PaymentMethod.Account
