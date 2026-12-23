package io.github.chsssssss.moneybook.core.model

/**
 * 지출을 연말정산에서 어떻게 볼지(ACCOUNTING_RULES 6.5, ADR-0017). 이름은 DB에 저장하므로 바꾸지 않는다.
 */
enum class TaxTreatment {
    /** 카테고리 연결을 따르고, 연결이 없으면 카드 지출만 일반 사용액으로 본다. */
    AUTO,

    /** 일반 사용액. 카드면 그 카드 종류, 현금·계좌면 현금영수증을 받은 지출이다. */
    GENERAL,
    PUBLIC_TRANSPORT,
    CULTURE,
    TRADITIONAL_MARKET,

    /** 월세(세액공제). 카드 사용액에 넣지 않는다. */
    MONTHLY_RENT,

    /** 전세대출(주택임차차입금) 원리금 상환. 카드 사용액에 넣지 않는다. */
    LEASE_LOAN,

    /** 공제에서 뺀다. */
    EXCLUDE,
    ;

    /** 카드·현금영수증 사용액에 들어가는 종류인지. */
    val isCardUsage: Boolean
        get() = this == GENERAL || this == PUBLIC_TRANSPORT || this == CULTURE || this == TRADITIONAL_MARKET

    companion object {
        /** 카테고리에 연결할 수 있는 종류. 연결을 지우면 일반(자동)이다. */
        val CATEGORY_OPTIONS: List<TaxTreatment> =
            listOf(PUBLIC_TRANSPORT, CULTURE, TRADITIONAL_MARKET, MONTHLY_RENT, LEASE_LOAN, EXCLUDE)
    }
}

/**
 * 거래의 선택과 카테고리 연결로 실제 종류를 정한다.
 *
 * - 거래에서 직접 고른 값이 있으면 그 값이 우선이다. 현금·계좌 지출에서 직접 고르면 현금영수증을 받은 것으로 본다.
 * - 자동이면 카테고리 연결을 따른다. 사용액 종류(일반·대중교통·문화비·전통시장)는 카드 지출에만 적용한다.
 *
 * @return [TaxTreatment.AUTO]가 아닌 종류. 공제와 관계없는 지출(현금영수증 표시가 없는 현금·계좌 지출)이면 null.
 */
fun resolveTaxTreatment(own: TaxTreatment, categoryRule: TaxTreatment?, paidByCard: Boolean): TaxTreatment? {
    if (own != TaxTreatment.AUTO) return own
    val rule = categoryRule?.takeIf { it != TaxTreatment.AUTO } ?: TaxTreatment.GENERAL
    return if (rule.isCardUsage && !paidByCard) null else rule
}
