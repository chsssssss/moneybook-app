package io.github.chsssssss.moneybook.feature.savings.domain.model

import io.github.chsssssss.moneybook.core.model.AccountType
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** 예적금 상품 유형(명세 5.3). 각 유형은 같은 이름의 저축성 계좌 유형과 짝이다. */
enum class SavingsType(val accountType: AccountType) {
    /** 정기예금: 가입할 때 한 번 넣는다. 월 납입 없음. */
    FIXED_DEPOSIT(AccountType.FIXED_DEPOSIT),

    /** 정기적금: 매달 정해진 날 정해진 금액을 넣는다. */
    INSTALLMENT_SAVINGS(AccountType.INSTALLMENT_SAVINGS),

    /** 자유적금: 금액·날짜가 자유롭다. 월 납입액은 계획값(0이면 계획 없음). */
    FLEXIBLE_SAVINGS(AccountType.FLEXIBLE_SAVINGS),
}

/** 이자 계산 방식. */
enum class InterestMethod {
    /** 단리: 원금 × 연이율 × 예치 개월 ÷ 12. */
    SIMPLE,

    /** 월복리: 매달 이자를 원금에 더해 다음 달 이자를 계산한다. */
    MONTHLY_COMPOUND,
}

/** 과세 유형. 세율 근거는 [io.github.chsssssss.moneybook.feature.savings.domain.service.InterestTax]. */
enum class TaxType {
    /** 일반과세: 이자소득세 14% + 지방소득세(이자소득세의 10%). */
    GENERAL,

    /** 비과세. */
    TAX_FREE,
}

/** 예적금 조건 입력 오류. 화면에서 필드별 메시지로 보여 준다. 검사 순서대로 하나만 돌려준다. */
sealed interface SavingsTermsError {
    data object NegativeAmount : SavingsTermsError
    data object AmountTooLarge : SavingsTermsError
    data object InitialAmountRequired : SavingsTermsError
    data object MonthlyAmountRequired : SavingsTermsError
    data object MonthlyAmountNotAllowed : SavingsTermsError
    data object PaymentDayOutOfRange : SavingsTermsError
    data object MaturityNotAfterStart : SavingsTermsError
    data object TermTooLong : SavingsTermsError
    data object RateOutOfRange : SavingsTermsError
}

/**
 * 사용자가 입력한 예적금 조건(명세 5.4). 금리·세금은 사용자가 넣은 값만 쓴다.
 *
 * - [initialAmount]: 가입일([startDate])에 넣는 금액. 정기예금은 1원 이상.
 * - [monthlyAmount]: 매달 [paymentDay]일(없는 달은 말일)에 넣는 금액. 정기적금은 1원 이상, 정기예금은 0.
 * - 월 납입은 가입일 다음 날부터 만기일 전날 사이에만 생긴다(가입일 입금은 [initialAmount]).
 * - [annualRateBp]: 연이율, basis point(100bp = 1%).
 */
data class SavingsTerms(
    val type: SavingsType,
    val initialAmount: Long,
    val monthlyAmount: Long,
    val paymentDay: Int,
    val startDate: LocalDate,
    val maturityDate: LocalDate,
    val annualRateBp: Int,
    val interestMethod: InterestMethod,
    val taxType: TaxType,
)

/** 예정 입금 한 건. [index]는 0 = 가입일 입금(있을 때), 이후 월 납입 순서. */
data class SavingsDeposit(val index: Int, val date: LocalDate, val amount: Long)

/**
 * 예상 이자(참고용). 실제 금융기관 지급액과 다를 수 있다.
 *
 * 불변식: [netInterest] = [preTaxInterest] − [incomeTax] − [localIncomeTax],
 * [maturityAmount] = [principal] + [netInterest].
 */
data class InterestEstimate(
    val principal: Long,
    val preTaxInterest: Long,
    val incomeTax: Long,
    val localIncomeTax: Long,
) {
    val totalTax: Long get() = incomeTax + localIncomeTax
    val netInterest: Long get() = preTaxInterest - totalTax
    val maturityAmount: Long get() = principal + netInterest
}

/** [SavingsTerms]의 날짜 기준 진행 상황(계획 기준). 실제 잔액은 확정 거래로 계산한다. */
data class SavingsProgress(
    /** 기준일까지(당일 포함) 지난 예정 입금 횟수. */
    val paidCount: Int,
    /** 전체 예정 입금 횟수. */
    val totalCount: Int,
    /** 기준일까지 예정 입금 합계. */
    val plannedPrincipal: Long,
    /** 기준일 다음 날부터 만기 전까지의 첫 예정 입금일. 없으면 null. */
    val nextPaymentDate: LocalDate?,
)

/** 예적금 상태. 만기·해지 후에도 행은 남는다. */
enum class SavingsStatus { ACTIVE, MATURED, TERMINATED }

/**
 * 등록된 예적금 상품(명세 5.4). 상품명·잔액은 [accountId] 계좌의 이름과 확정 거래에서 가져온다.
 *
 * - [withdrawalAccountId]: 납입 출금 계좌. [maturityAccountId]: 만기 입금 계좌.
 * - [recurringRuleId]: 월 납입 반복 이체 규칙(없으면 null).
 */
data class SavingsProduct(
    val id: String,
    val accountId: String,
    val institution: String,
    val terms: SavingsTerms,
    val withdrawalAccountId: String?,
    val maturityAccountId: String?,
    val recurringRuleId: String?,
    val status: SavingsStatus,
    val createdAt: Instant,
    val updatedAt: Instant,
)
