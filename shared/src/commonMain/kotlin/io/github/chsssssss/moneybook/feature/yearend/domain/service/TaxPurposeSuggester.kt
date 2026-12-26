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

/** 내용이 같은 지난 지출의 연말정산 종류(내용마다 가장 최근에 입력한 것). */
class TaxPurposeHistory private constructor(private val latest: Map<String, TaxTreatment>) {
    fun find(description: String): TaxTreatment? = latest[normalizeEntryText(description)]

    companion object {
        val Empty = TaxPurposeHistory(emptyMap())

        /**
         * 종류가 저장된 지출만 본다. 최근 기준은 거래 날짜가 아니라 입력 시각이다.
         *
         * 현금·계좌 지출의 '공제에서 빼기'는 현금영수증이 없다는 뜻으로 저장됐을 수 있어 세지 않는다(ADR-0024).
         */
        fun from(transactions: Iterable<Transaction>): TaxPurposeHistory {
            val latest = HashMap<String, TaxTreatment>()
            transactions.asSequence()
                .filterIsInstance<Transaction.Expense>()
                .filter { it.taxTreatment != TaxTreatment.AUTO }
                .filterNot { it.taxTreatment == TaxTreatment.EXCLUDE && it.payment is PaymentMethod.Account }
                .sortedWith(compareBy<Transaction.Expense> { it.createdAt }.thenBy { it.id })
                .forEach { expense ->
                    val name = normalizeEntryText(expense.description)
                    if (name.isNotEmpty()) latest[name] = expense.taxTreatment
                }
            return TaxPurposeHistory(latest)
        }
    }
}

/**
 * 지출 내용으로 연말정산 종류를 짐작하는 순수 함수. 결과는 참고용이며 실제 공제 대상인지는 알 수 없다.
 */
object TaxPurposeSuggester {
    /**
     * 순서: 같은 내용의 지난 선택 → 내용의 단어 → 물어볼 단어 → null.
     *
     * @param categoryRule 카테고리에 연결한 종류. 월세처럼 카드 사용액이 아닌 종류면 단어를 보지 않고,
     *   연결이 있으면 애매한 내용도 묻지 않는다.
     * @return 내용으로 알 수 있는 것이 없으면 null(카테고리 연결이나 일반을 따른다).
     */
    fun suggest(description: String, categoryRule: TaxTreatment?, history: TaxPurposeHistory): TaxPurposeGuess? {
        val tokens = description.split(WHITESPACE).map(::normalizeEntryText).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return null
        val rule = categoryRule?.takeIf { it != TaxTreatment.AUTO }
        val variesByPurchase = VARYING_WORDS.any { matches(tokens, it) }

        val remembered = history.find(description)
        // 살 때마다 다른 가게는 일반으로 답한 것만 기억한다. 특별 공제로 답한 것을 따라가면 공제액이 부풀 수 있다.
        if (remembered != null && (!variesByPurchase || remembered == TaxTreatment.GENERAL || wordOf(tokens) != null)) {
            return TaxPurposeGuess.Remembered(remembered)
        }
        if (rule != null && !rule.isCardUsage) return null
        wordOf(tokens)?.let { (treatment, word) -> return TaxPurposeGuess.ByWord(treatment, word) }
        if (rule != null) return null
        return when {
            variesByPurchase -> TaxPurposeGuess.Unsure(TaxTreatment.GENERAL)
            tokens.any { it.endsWith(MARKET) } -> TaxPurposeGuess.Unsure(TaxTreatment.TRADITIONAL_MARKET)
            else -> null
        }
    }

    /** 일반으로 못 박는 단어가 먼저다("영화 팝콘", "전기차 충전"). 그다음은 가장 긴 단어가 이긴다. */
    private fun wordOf(tokens: List<String>): Pair<TaxTreatment, String>? {
        GENERAL_WORDS.firstOrNull { matches(tokens, it) }?.let { return TaxTreatment.GENERAL to it }
        return SPECIAL_WORDS.asSequence()
            .flatMap { (treatment, words) -> words.asSequence().map { treatment to it } }
            .filter { (_, word) -> matches(tokens, word) }
            .maxByOrNull { (_, word) -> word.length }
    }

    /** 한 글자 단어는 따로 떨어져 있을 때만, 영문·숫자 단어는 말의 처음만, 나머지는 말 가운데 있어도 찾는다. */
    private fun matches(tokens: List<String>, word: String): Boolean = tokens.any { token ->
        when {
            word.length == 1 -> token == word
            word.first() in 'a'..'z' || word.first() in '0'..'9' -> token.startsWith(word)
            else -> word in token
        }
    }

    private val SPECIAL_WORDS: Map<TaxTreatment, List<String>> = mapOf(
        TaxTreatment.PUBLIC_TRANSPORT to listOf("버스", "지하철", "전철", "교통카드", "기차", "코레일", "ktx", "srt", "itx"),
        TaxTreatment.CULTURE to listOf(
            "책", "책값", "도서", "서점", "교보문고", "영풍문고", "알라딘", "yes24", "예스24",
            "영화", "cgv", "메가박스", "롯데시네마", "공연", "콘서트", "뮤지컬", "연극", "박물관", "미술관",
        ),
    )

    /** 위 단어와 겹치거나 헷갈리지만 대중교통·문화비가 아닌 것. */
    private val GENERAL_WORDS =
        listOf("택시", "카카오t", "쿠팡이츠", "항공", "전기차", "관광버스", "전세버스", "버스킹", "팝콘", "매점", "도서관")

    /** 살 때마다 무엇인지 달라지는 가게와 간편결제, 일부만 공제되는 시설. */
    private val VARYING_WORDS =
        listOf("쿠팡", "11번가", "지마켓", "g마켓", "옥션", "네이버페이", "카카오페이", "티머니", "헬스장", "수영장", "신문")

    private const val MARKET = "시장"
    private val WHITESPACE = Regex("\\s+")
}
