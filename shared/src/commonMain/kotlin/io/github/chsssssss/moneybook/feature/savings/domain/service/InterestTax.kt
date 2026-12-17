package io.github.chsssssss.moneybook.feature.savings.domain.service

import io.github.chsssssss.moneybook.core.util.LongMath
import io.github.chsssssss.moneybook.feature.savings.domain.model.TaxType

/** 이자소득 원천징수 세액. */
data class WithholdingTax(val incomeTax: Long, val localIncomeTax: Long)

/**
 * 이자소득 원천징수 세액 계산(참고용).
 *
 * 근거(2026-12-17 확인)
 * - 이자소득세 14%: 소득세법 제129조 제1항(이자소득 원천징수세율 100분의 14).
 *   https://www.law.go.kr/lsLinkCommonInfo.do?lsJoLnkSeq=1017632265
 * - 지방소득세 = 이자소득세의 10%(합계 15.4%): 국세청 이자소득 원천징수 안내.
 *   https://www.nts.go.kr/nts/cm/cntnts/cntntsView.do?cntntsId=7703
 * - 끝수: 국고금 관리법 제47조 제1항(국고금의 10원 미만 끝수는 계산하지 않음), 제3항(지방자치단체 준용).
 *   두 세목에 각각 10원 미만을 버린다.
 *
 * 비영업대금 이익(25%)·세금우대·분리과세 특례 등은 다루지 않는다(사용자 승인 범위: 일반과세·비과세).
 */
object InterestTax {

    /** 이자소득세율 14% = 1,400bp. */
    const val INCOME_TAX_RATE_BP = 1_400

    /** 지방소득세 = 이자소득세의 10% = 1,000bp. */
    const val LOCAL_TAX_RATE_BP = 1_000

    /** [interest](세전 이자, 0 이상)에 대한 원천징수 세액. */
    fun of(interest: Long, taxType: TaxType): WithholdingTax {
        require(interest >= 0) { "이자는 0 이상: $interest" }
        return when (taxType) {
            TaxType.TAX_FREE -> WithholdingTax(0, 0)
            TaxType.GENERAL -> {
                val incomeTax = truncateTens(LongMath.mulDiv(interest, INCOME_TAX_RATE_BP.toLong(), BP_PER_UNIT))
                val localTax = truncateTens(LongMath.mulDiv(incomeTax, LOCAL_TAX_RATE_BP.toLong(), BP_PER_UNIT))
                WithholdingTax(incomeTax, localTax)
            }
        }
    }

    private fun truncateTens(amount: Long): Long = amount / TEN * TEN

    private const val BP_PER_UNIT = 10_000L
    private const val TEN = 10L
}
