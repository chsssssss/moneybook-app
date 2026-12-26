package io.github.chsssssss.moneybook.feature.yearend.domain.model

import io.github.chsssssss.moneybook.core.model.TaxTreatment

/**
 * 한 해의 연말정산 기준. 값은 모두 사용자가 넣는다(앱은 공제율·한도를 알지 못한다). 비율은 basis point, 금액은 원.
 * null은 입력하지 않은 칸이다.
 *
 * @property minimumRateBp 최저 사용 기준(총급여의 비율).
 * @property debitRateBp 체크카드·현금영수증 공제율.
 * @property transportRateBp null이면 대중교통을 결제수단별 일반 사용액으로 본다. 문화비·전통시장도 같다.
 * @property baseLimit 카드 공제 기본 한도.
 * @property extraLimit 대중교통·문화비·전통시장 추가 한도(합산).
 * @property subscriptionPaymentLimit 청약 납입액 인정 한도(공제율을 곱하기 전).
 * @property rentPaymentLimit 월세 인정 한도(공제율을 곱하기 전).
 * @property housingLimit 청약과 전세대출 공제액을 합친 한도.
 * @property taxableBase 지난해 원천징수영수증의 과세표준. 없으면 줄어드는 세금을 계산하지 않는다.
 * @property determinedTax 지난해 결정세액(소득세). 지방소득세는 넣지 않는다.
 * @property previousRentCredit 지난해 받은 월세 세액공제.
 */
data class YearEndTaxSetting(
    val year: Int,
    val totalSalary: Long? = null,
    val minimumRateBp: Int? = null,
    val creditRateBp: Int? = null,
    val debitRateBp: Int? = null,
    val transportRateBp: Int? = null,
    val cultureRateBp: Int? = null,
    val marketRateBp: Int? = null,
    val baseLimit: Long? = null,
    val extraLimit: Long? = null,
    val subscriptionRateBp: Int? = null,
    val subscriptionPaymentLimit: Long? = null,
    val rentRateBp: Int? = null,
    val rentPaymentLimit: Long? = null,
    val leaseLoanRateBp: Int? = null,
    val housingLimit: Long? = null,
    val taxableBase: Long? = null,
    val determinedTax: Long? = null,
    val previousRentCredit: Long? = null,
)

/**
 * 한 해 사용액(원, 환불 차감 후). 환불이 더 큰 묶음은 0으로 둔다.
 *
 * @property uncounted 현금영수증 표시가 없는 현금·계좌 지출. 공제 계산에 넣지 않는다.
 * @property excluded 사용자가 공제에서 뺀 지출.
 */
data class TaxUsage(
    val credit: Long = 0,
    val debit: Long = 0,
    val cashReceipt: Long = 0,
    val culture: Long = 0,
    val transport: Long = 0,
    val market: Long = 0,
    val rent: Long = 0,
    val leaseLoan: Long = 0,
    val subscription: Long = 0,
    val excluded: Long = 0,
    val uncounted: Long = 0,
) {
    /** 최저 사용 기준과 비교하는 카드·현금영수증 사용액 합계. */
    val cardTotal: Long get() = credit + debit + cashReceipt + culture + transport + market
}

/**
 * 카드·현금영수증 소득공제.
 *
 * @property minimumUsage 최저 사용 기준 금액.
 * @property overMinimum 기준을 넘은 사용액(0 이상).
 * @property beforeLimit 한도를 적용하기 전 공제액.
 * @property amount 기본 한도와 추가 한도를 적용한 공제액.
 */
data class CardDeduction(
    val minimumUsage: Long,
    val overMinimum: Long,
    val beforeLimit: Long,
    val amount: Long,
)

/**
 * 연말정산 요약. 공제 항목이 null이면 기준을 입력하지 않아 계산하지 않은 것이다.
 *
 * @property minimumUsage 총급여와 최저 사용 비율을 넣었을 때의 기준 금액.
 * @property subscriptionDeduction 청약 소득공제(합산 한도 적용 전).
 * @property leaseLoanDeduction 전세대출 소득공제(합산 한도 적용 전).
 * @property housingDeduction 청약 + 전세대출(합산 한도 적용 후).
 * @property rentCredit 월세 세액공제. 소득공제와 더하지 않는다.
 * @property taxSaving 공제 덕분에 줄어드는 세금([TaxSavingResult]).
 */
data class YearEndTaxSummary(
    val year: Int,
    val usage: TaxUsage,
    val minimumUsage: Long?,
    val card: CardDeduction?,
    val subscriptionDeduction: Long?,
    val leaseLoanDeduction: Long?,
    val housingDeduction: Long?,
    val rentCredit: Long?,
    val taxSaving: TaxSavingResult,
) {
    /** 소득공제 합계. 계산한 항목이 하나도 없으면 null. */
    val incomeDeduction: Long?
        get() = if (card == null && housingDeduction == null) null else (card?.amount ?: 0L) + (housingDeduction ?: 0L)
}

/** 공제 덕분에 줄어드는 세금. 환급금이 아니다. */
sealed interface TaxSavingResult {
    /** 세율표가 없는 해. */
    data object UnsupportedYear : TaxSavingResult

    /** 총급여나 공제 기준을 넣지 않아 공제액을 모른다. */
    data object DeductionMissing : TaxSavingResult

    /** 지난해 과세표준을 넣지 않았다. */
    data object ReceiptMissing : TaxSavingResult

    /**
     * 금액은 원, 모두 지방소득세를 넣은 값이다.
     *
     * @property card 카드·현금영수증 소득공제로 줄어드는 세금.
     * @property housing 청약·전세대출 소득공제로 줄어드는 세금.
     * @property rent 월세 세액공제로 줄어드는 세금.
     * @property isCapped 낼 세금보다 커서 줄인 금액이면 true.
     */
    data class Ready(val card: Long, val housing: Long, val rent: Long, val isCapped: Boolean) : TaxSavingResult {
        val total: Long get() = card + housing + rent
    }
}

/** 카테고리 연결과 청약통장으로 고른 계좌. */
data class TaxClassification(
    val categoryRules: Map<String, TaxTreatment> = emptyMap(),
    val subscriptionAccountIds: Set<String> = emptySet(),
)
