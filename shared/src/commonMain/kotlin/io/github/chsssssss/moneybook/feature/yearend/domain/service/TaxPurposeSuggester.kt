package io.github.chsssssss.moneybook.feature.yearend.domain.service

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.ledger.domain.service.normalizeEntryText

/** 거래 내용으로 짐작한 연말정산 종류. [treatment]는 [TaxTreatment.AUTO]가 아니다. */
sealed interface TaxPurposeGuess {
    val treatment: TaxTreatment

    /** 같은 내용의 지난 지출에서 고른 값. */
    data class Remembered(override val treatment: TaxTreatment) : TaxPurposeGuess

    /** 내용에 있는 [word]로 정한 값. */
    data class ByWord(override val treatment: TaxTreatment, val word: String) : TaxPurposeGuess

    /** 내용만으로 정할 수 없어 사용자에게 물어볼 지출. [treatment]는 확인 화면에서 미리 고를 값일 뿐이다. */
    data class Unsure(override val treatment: TaxTreatment) : TaxPurposeGuess
}

/** 내용이 같은 지난 지출의 연말정산 종류(내용마다 가장 최근에 저장한 것). '12월 월세'와 '1월 월세'는 같은 내용으로 본다. */
class TaxPurposeHistory private constructor(private val latest: Map<String, TaxTreatment>) {
    fun find(description: String): TaxTreatment? = latest[contentKey(description)]

    companion object {
        val Empty = TaxPurposeHistory(emptyMap())

        /**
         * 종류가 저장된 지출만 본다. 예전 기록을 고쳐도 그 값을 따르도록 최근 기준은 마지막으로 저장한 시각이다.
         *
         * 현금·계좌 지출의 '연말정산에 넣지 않기'는 현금영수증이 없다는 뜻으로 저장됐을 수 있어 세지 않는다(ADR-0024).
         * 다만 월세처럼 현금영수증과 관계없는 내용이면 사용자가 뺀 것이므로 따른다.
         */
        fun from(transactions: Iterable<Transaction>): TaxPurposeHistory {
            val latest = HashMap<String, TaxTreatment>()
            transactions.asSequence()
                .filterIsInstance<Transaction.Expense>()
                .filter { it.taxTreatment != TaxTreatment.AUTO }
                .sortedWith(compareBy<Transaction.Expense> { it.updatedAt }.thenBy { it.createdAt }.thenBy { it.id })
                .forEach { expense ->
                    val key = contentKey(expense.description)
                    val meansNoReceipt = expense.taxTreatment == TaxTreatment.EXCLUDE && expense.payment is PaymentMethod.Account &&
                        latest[key]?.isCardUsage != false && !TaxPurposeKeywords.isRent(tokensOf(expense.description))
                    if (key.isNotEmpty() && !meansNoReceipt) latest[key] = expense.taxTreatment
                }
            return TaxPurposeHistory(latest)
        }

        /** 대소문자·띄어쓰기와 달 이름("2027년 1월", "12월분")을 뺀 내용. 달 이름뿐이면 그대로 둔다. */
        private fun contentKey(description: String): String {
            val withoutMonth = MONTH.replace(description) { it.groupValues[1] }
            return normalizeEntryText(withoutMonth).ifEmpty { normalizeEntryText(description) }
        }

        /** '3월드컵'·'12월세'처럼 달 이름이 아닌 것은 뺀다. */
        private val MONTH = Regex("(^|[^0-9])(?:(?:20)?\\d{2}년\\s*)?(?:1[0-2]|0?[1-9])월(?![세드])(?:[분치](?=\\s|$))?")
    }
}

/**
 * 지출 내용으로 연말정산 종류를 짐작하는 순수 함수. 결과는 참고용이며 실제 공제 대상인지는 알 수 없다.
 */
object TaxPurposeSuggester {
    /**
     * 순서: 같은 내용의 지난 선택 → 내용의 단어([TaxPurposeKeywords]) → 물어볼 말(시장·헬스장) → null.
     *
     * @param categoryRule 카테고리에 연결한 종류. 월세처럼 카드 사용액이 아닌 종류면 단어를 보지 않고,
     *   연결이 있으면 애매한 내용도 묻지 않는다.
     * @return 내용으로 알 수 있는 것이 없으면 null(카테고리 연결이나 일반을 따른다). '쿠팡' 같은 종합 쇼핑몰도 null이다.
     */
    fun suggest(description: String, categoryRule: TaxTreatment?, history: TaxPurposeHistory): TaxPurposeGuess? {
        val tokens = tokensOf(description)
        if (tokens.isEmpty()) return null
        val rule = categoryRule?.takeIf { it != TaxTreatment.AUTO }
        val remembered = history.find(description)
        if (remembered != null && canRemember(remembered, tokens)) return TaxPurposeGuess.Remembered(remembered)
        if (rule != null && !rule.isCardUsage) return null
        TaxPurposeKeywords.find(tokens)?.let { (treatment, word) -> return TaxPurposeGuess.ByWord(treatment, word) }
        if (rule != null) {
            return TaxPurposeKeywords.exceptionTo(rule, tokens)?.let { TaxPurposeGuess.ByWord(TaxTreatment.GENERAL, it) }
        }
        return when {
            TaxPurposeKeywords.isTraditionalMarket(tokens) -> TaxPurposeGuess.Unsure(TaxTreatment.TRADITIONAL_MARKET)
            TaxPurposeKeywords.isGym(tokens) -> TaxPurposeGuess.Unsure(TaxTreatment.GENERAL)
            else -> null
        }
    }

    /** 종합 쇼핑몰에서 한 번 책을 샀다고 다음 구매까지 문화비로 보면 공제액이 부푼다. 일반으로 고른 것만 기억한다. */
    private fun canRemember(treatment: TaxTreatment, tokens: List<String>): Boolean =
        treatment == TaxTreatment.GENERAL || !TaxPurposeKeywords.isGeneralShop(tokens) || TaxPurposeKeywords.find(tokens) != null
}

private fun tokensOf(description: String): List<String> = description.lowercase().split(SEPARATOR).filter { it.isNotEmpty() }

private val SEPARATOR = Regex("[^0-9a-z가-힣]+")
