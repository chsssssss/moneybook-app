package io.github.chsssssss.moneybook.feature.ledger.domain.service

import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.feature.ledger.domain.model.DefaultCategory
import io.github.chsssssss.moneybook.feature.ledger.domain.model.UnsupportedEntry

/**
 * 여러 줄 입력에서 알아듣는 말. 화면에 보이는 문구가 아니라 사용자가 적은 글과 비교하는 값이다.
 * 모두 소문자·공백 없는 모양으로 적는다([normalizeEntryText]).
 */
internal object EntryKeywords {
    private val CATEGORY_WORDS: Map<DefaultCategory, List<String>> = mapOf(
        DefaultCategory.EXPENSE_FOOD to listOf(
            "아침", "점심", "저녁", "야식", "식사", "밥값", "김밥", "국밥", "덮밥", "비빔밥", "도시락", "분식", "떡볶이", "라면", "국수",
            "냉면", "짜장면", "짬뽕", "치킨", "피자", "햄버거", "버거", "돈까스", "초밥", "삼겹살", "고기", "회식", "식당", "배달",
            "배달의민족", "배민", "요기요", "쿠팡이츠", "맥도날드", "롯데리아", "맘스터치", "써브웨이", "편의점", "gs25", "cu", "씨유",
            "세븐일레븐", "이마트24", "마트", "장보기", "이마트", "홈플러스", "롯데마트", "반찬", "과일",
        ),
        DefaultCategory.EXPENSE_CAFE to listOf(
            "커피", "카페", "아메리카노", "라떼", "스타벅스", "스벅", "투썸", "이디야", "메가커피", "컴포즈", "빽다방", "할리스",
            "공차", "디저트", "케이크", "빵집", "베이커리", "파리바게뜨", "뚜레쥬르", "아이스크림", "배스킨라빈스", "간식", "도넛",
        ),
        DefaultCategory.EXPENSE_TRANSPORT to listOf(
            "택시", "카카오t", "버스", "지하철", "전철", "교통카드", "교통비", "기차", "ktx", "srt", "주유", "기름값", "주차",
            "톨게이트", "통행료", "하이패스", "따릉이",
        ),
        DefaultCategory.EXPENSE_HOUSING to listOf("월세", "관리비", "전기세", "전기요금", "수도세", "수도요금", "가스비", "도시가스"),
        DefaultCategory.EXPENSE_TELECOM to listOf("통신비", "휴대폰요금", "핸드폰요금", "폰요금", "인터넷요금"),
        DefaultCategory.EXPENSE_LIVING to listOf("다이소", "생필품", "생활용품", "세제", "휴지", "세탁", "세탁소"),
        DefaultCategory.EXPENSE_SHOPPING to listOf("쿠팡", "무신사", "지그재그", "11번가", "지마켓", "옷", "신발", "올리브영", "화장품"),
        DefaultCategory.EXPENSE_HEALTH to listOf("병원", "약국", "약값", "치과", "안과", "내과", "피부과", "한의원", "헬스장", "필라테스"),
        DefaultCategory.EXPENSE_LEISURE to listOf("영화", "cgv", "메가박스", "롯데시네마", "넷플릭스", "유튜브", "공연", "콘서트", "전시", "노래방", "pc방", "게임", "여행", "숙소"),
        DefaultCategory.EXPENSE_EDUCATION to listOf("학원", "수강료", "강의", "교재", "책값", "도서", "등록금", "학원비"),
        DefaultCategory.EXPENSE_GIFT to listOf("축의금", "조의금", "부의금", "선물", "생일", "결혼식", "장례식"),
        DefaultCategory.EXPENSE_INSURANCE to listOf("보험", "보험료"),
        DefaultCategory.EXPENSE_TAX to listOf("세금", "자동차세", "재산세", "주민세", "과태료", "범칙금"),
        DefaultCategory.INCOME_SALARY to listOf("월급", "급여", "상여", "상여금", "보너스", "성과급"),
        DefaultCategory.INCOME_SIDE to listOf("부수입", "알바", "알바비"),
        DefaultCategory.INCOME_ALLOWANCE to listOf("용돈"),
        DefaultCategory.INCOME_INTEREST to listOf("이자", "배당", "배당금"),
    )

    /** 이 말이 따로 떨어져 있으면 수입으로 읽는다("월급날 회식"의 "월급날"은 아니다). */
    private val INCOME_WORDS: Set<String> =
        CATEGORY_WORDS.filterKeys { it.type == CategoryType.INCOME }.values.flatten().toSet() + setOf("입금", "수입")

    /** 이 말이 들어 있으면 수입 단어가 있어도 지출이다(대출 이자). */
    private const val LOAN = "대출"

    /** [tokens]: 띄어쓰기로 나눈 [normalizeEntryText] 결과. */
    fun isIncome(tokens: List<String>): Boolean = tokens.any { it in INCOME_WORDS } && tokens.none { LOAN in it }

    fun unsupported(tokens: List<String>): UnsupportedEntry? = when {
        tokens.any { it.endsWith("환불") } -> UnsupportedEntry.REFUND
        tokens.any { it in CARD_PAYMENT_WORDS } -> UnsupportedEntry.CARD_PAYMENT
        tokens.any { it in TRANSFER_WORDS } -> UnsupportedEntry.TRANSFER
        else -> null
    }

    /**
     * [tokens]에 맞는 기본 카테고리. 가장 긴 단어가 이긴다("쿠팡이츠" > "쿠팡").
     * 두 글자 이상 한글 단어는 말 가운데 있어도 찾고, 한 글자·영문 단어는 말의 처음만 본다.
     */
    fun categoryOf(tokens: List<String>, type: CategoryType): DefaultCategory? =
        CATEGORY_WORDS.asSequence()
            .filter { it.key.type == type }
            .flatMap { (category, words) -> words.asSequence().map { category to it } }
            .filter { (_, word) -> tokens.any { token -> matches(token, word) } }
            .maxByOrNull { (_, word) -> word.length }
            ?.first

    private fun matches(token: String, word: String): Boolean = when {
        word.length == 1 -> token == word
        word.first() in 'a'..'z' || word.first() in '0'..'9' -> token.startsWith(word)
        else -> word in token
    }

    private val CARD_PAYMENT_WORDS = setOf("카드값", "카드대금")
    private val TRANSFER_WORDS = setOf("이체", "적금", "예금", "저축")
}

/** 비교용 글자: 소문자, 공백 없음. */
internal fun normalizeEntryText(text: String): String = text.lowercase().filterNot { it.isWhitespace() }
