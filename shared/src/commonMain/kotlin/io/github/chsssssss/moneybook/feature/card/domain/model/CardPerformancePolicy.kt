package io.github.chsssssss.moneybook.feature.card.domain.model

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus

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

/** 거래(또는 예정 거래)에 붙은 실적 정보. 태그가 없으면 일반 지출로 본다. */
data class PerformanceTag(
    val override: PerformanceOverride = PerformanceOverride.AUTO,
    val exclusions: Set<ExclusionType> = emptySet(),
) {
    companion object {
        val None = PerformanceTag()
    }
}

/** 실적을 어느 날짜로 어느 기간에 묶는지(ACCOUNTING_RULES 5.2). */
enum class PerformanceBasis {
    /** 승인일(거래 날짜) 기준 달력월. MVP에서 계산하는 유일한 방식. */
    APPROVAL_DATE_CALENDAR_MONTH,

    /** 매입일 기준. 앱이 매입일을 모르므로 미확인으로 둔다. */
    PURCHASE_DATE,

    /** 그 밖의 방식. 미확인으로 둔다. */
    OTHER,
    ;

    val isSupported: Boolean get() = this == APPROVAL_DATE_CALENDAR_MONTH
}

/** 이전 달 거래를 이번 달에 환불했을 때 어느 달 실적에서 뺄지(ACCOUNTING_RULES 5.4). */
enum class RefundMonthRule {
    /** 원거래 달의 실적에서 뺀다(지난달 실적이 다시 계산된다). 기본값. */
    ORIGINAL_MONTH,

    /** 환불한 달의 실적에서 뺀다. */
    REFUND_MONTH,
}

/** 실적 구간. [amount] 이상이면 달성이다. */
data class PerformanceTier(val amount: Long, val name: String)

sealed interface PerformancePolicyError {
    data object NoTiers : PerformancePolicyError
    data object TierAmountNotPositive : PerformancePolicyError
    data object TierAmountsNotAscending : PerformancePolicyError
}

/**
 * 사용자가 입력한 카드 실적 정책의 한 버전. 정책이 바뀌면 새 버전을 [effectiveFrom] 달부터 적용한다.
 * 혜택·실적 조건은 앱이 만들지 않고 사용자가 입력한 값만 쓴다.
 */
data class CardPerformancePolicy(
    val effectiveFrom: YearMonth,
    val basis: PerformanceBasis,
    val tiers: List<PerformanceTier>,
    val excludedTypes: Set<ExclusionType>,
    val refundMonthRule: RefundMonthRule = RefundMonthRule.ORIGINAL_MONTH,
) {
    /** 구간은 1개 이상, 금액은 양수이고 엄격히 오름차순이어야 한다. */
    fun validate(): PerformancePolicyError? = when {
        tiers.isEmpty() -> PerformancePolicyError.NoTiers
        tiers.any { it.amount <= 0 } -> PerformancePolicyError.TierAmountNotPositive
        tiers.zipWithNext().any { (a, b) -> a.amount >= b.amount } -> PerformancePolicyError.TierAmountsNotAscending
        else -> null
    }

    companion object {
        /** [month]에 적용할 버전: 시작 달이 [month] 이하인 버전 중 가장 늦은 것. 없으면 null. */
        fun effectiveAt(versions: List<CardPerformancePolicy>, month: YearMonth): CardPerformancePolicy? =
            versions.filter { it.effectiveFrom <= month }.maxByOrNull { it.effectiveFrom }
    }
}

/** 월별 수동 실적 보정(명세 9.8). [amount]는 부호가 있다(음수 = 차감). */
data class PerformanceAdjustment(val month: YearMonth, val amount: Long)

/**
 * 카드 실적 기간(ACCOUNTING_RULES 5.2). 승인일 기준 달력월이다.
 * 가계부 월([io.github.chsssssss.moneybook.core.model.LedgerPeriod])·이용기간([BillingPeriod])과 섞지 않는다.
 */
data class PerformancePeriod(val month: YearMonth) {
    val start: LocalDate get() = LocalDate(month.year, month.month.number, 1)
    val endInclusive: LocalDate get() = next().start.minus(DatePeriod(days = 1))

    operator fun contains(date: LocalDate): Boolean = date in start..endInclusive

    fun next(): PerformancePeriod = PerformancePeriod(month.shift(1))
    fun previous(): PerformancePeriod = PerformancePeriod(month.shift(-1))

    companion object {
        fun containing(date: LocalDate): PerformancePeriod = PerformancePeriod(YearMonth(date.year, date.month))
    }
}

private const val MONTHS_PER_YEAR = 12

internal fun YearMonth.shift(months: Int): YearMonth {
    val key = year * MONTHS_PER_YEAR + (month.number - 1) + months
    return YearMonth(key.floorDiv(MONTHS_PER_YEAR), key.mod(MONTHS_PER_YEAR) + 1)
}

/** 실적 계산 결과(명세 9.5). 금액은 모두 원 단위. */
data class CardPerformance(
    val cardId: String,
    val period: PerformancePeriod,
    /** 이 달 카드 지출에서 환불을 뺀 합계 = 인정 + 제외 + 미확인. */
    val totalAmount: Long,
    val eligibleAmount: Long,
    val excludedAmount: Long,
    val unknownAmount: Long,
    /** 아직 확정하지 않은 예정 거래 중 인정될 금액. 실제 실적과 따로 둔다. */
    val scheduledEligibleAmount: Long,
    val adjustmentAmount: Long,
    /** 다음 구간 금액. 모든 구간을 달성했으면 최고 구간 금액, 정책이 없으면 0. */
    val targetAmount: Long,
    val achievedTier: PerformanceTier?,
    val nextTier: PerformanceTier?,
    /** 정책이 없거나 지원하지 않는 방식이라 자동 판단을 못 했으면 true. */
    val isPolicyUnknown: Boolean,
) {
    val currentAmount: Long get() = eligibleAmount + adjustmentAmount
    val remainingAmount: Long get() = (targetAmount - currentAmount).coerceAtLeast(0L)
    val expectedAmount: Long get() = currentAmount + scheduledEligibleAmount
    val expectedRemainingAmount: Long get() = (targetAmount - expectedAmount).coerceAtLeast(0L)
    val isAchieved: Boolean get() = targetAmount > 0 && currentAmount >= targetAmount

    /** 목표 대비 현재 실적 비율(%, 내림, 0~100). 목표가 없으면 0. */
    val achievementPercent: Int
        get() = if (targetAmount <= 0) 0 else (currentAmount.coerceIn(0, targetAmount) * PERCENT / targetAmount).toInt()

    private companion object {
        const val PERCENT = 100L
    }
}
