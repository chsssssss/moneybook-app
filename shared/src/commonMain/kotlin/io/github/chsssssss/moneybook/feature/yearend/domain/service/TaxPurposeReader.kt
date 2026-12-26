package io.github.chsssssss.moneybook.feature.yearend.domain.service

import io.github.chsssssss.moneybook.core.model.TaxTreatment

/** 내용으로 정해진 종류. 짐작이 없거나 물어봐야 하는 내용이면 null. */
val TaxPurposeGuess?.decided: TaxTreatment? get() = takeUnless { it is TaxPurposeGuess.Unsure }?.treatment

/**
 * 직접 고른 종류를 거래에 저장할 값으로 바꾼다(ADR-0024).
 *
 * 현금·계좌 지출에 사용액 종류를 저장하면 현금영수증을 받은 것으로 계산하므로, 받았다고 한 것만 저장한다.
 * 받지 않았는데 카테고리가 월세처럼 결제수단과 무관한 종류에 연결돼 있으면 자동으로 두어도 그 종류로 계산되므로 뺀다.
 *
 * @param default 카테고리 연결에 따른 종류([TaxPurposeReader.defaultFor])
 */
fun TaxTreatment.storable(default: TaxTreatment, paidByCard: Boolean, cashReceipt: Boolean): TaxTreatment = when {
    paidByCard || cashReceipt || !isCardUsage -> this
    default.isCardUsage -> TaxTreatment.AUTO
    else -> TaxTreatment.EXCLUDE
}

/**
 * 앱이 정한 종류를 거래에 저장할 값으로 바꾼다. 카테고리 연결([default])과 같으면 [TaxTreatment.AUTO]로 두어
 * 나중에 바꾼 연결을 따르게 한다. 다만 현금영수증을 받은 지출은 자동으로 두면 계산에서 빠지므로 종류를 저장한다.
 */
fun autoTreatment(purpose: TaxTreatment, default: TaxTreatment, paidByCard: Boolean, cashReceipt: Boolean): TaxTreatment {
    val countsReceipt = !paidByCard && cashReceipt && purpose.isCardUsage
    return if (purpose == default && !countsReceipt) TaxTreatment.AUTO else purpose.storable(default, paidByCard, cashReceipt)
}

/**
 * 지출 내용과 카테고리로 연말정산 종류를 정한다. 새 기록, 여러 줄 입력, 고정 지출이 같은 규칙을 쓴다(ADR-0026).
 *
 * @property categoryRules 카테고리 ID → 연결한 종류
 */
class TaxPurposeReader(val categoryRules: Map<String, TaxTreatment>, private val history: TaxPurposeHistory) {
    fun guess(description: String, categoryId: String?): TaxPurposeGuess? =
        TaxPurposeSuggester.suggest(description, categoryRules[categoryId], history)

    /** 내용을 보지 않을 때의 종류: 카테고리 연결, 없으면 일반. */
    fun defaultFor(categoryId: String?): TaxTreatment =
        categoryRules[categoryId]?.takeIf { it != TaxTreatment.AUTO } ?: TaxTreatment.GENERAL

    /** 사용자가 고르지 않은 지출에 저장할 값. 물어봐야 하는 내용은 카테고리 연결을 따르고 '확인할 지출'에 모은다. */
    fun treatmentFor(description: String, categoryId: String?, paidByCard: Boolean, cashReceipt: Boolean = false): TaxTreatment {
        val default = defaultFor(categoryId)
        return autoTreatment(guess(description, categoryId).decided ?: default, default, paidByCard, cashReceipt)
    }

    companion object {
        val Empty = TaxPurposeReader(emptyMap(), TaxPurposeHistory.Empty)
    }
}
