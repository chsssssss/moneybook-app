package io.github.chsssssss.moneybook.feature.yearend.domain.service

import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.feature.ledger.domain.model.DefaultCategory
import io.github.chsssssss.moneybook.feature.ledger.domain.service.EntryKeywords

/**
 * 연말정산 종류를 짐작하는 말. 화면 문구가 아니라 사용자가 적은 글과 비교하는 값이다(소문자·공백 없음).
 *
 * 공제액을 부풀리는 실수가 더 나쁘므로, 확실한 말만 찾고 나머지는 짐작하지 않는다.
 * 그래서 '버스'·'책' 같은 짧은 말은 낱말 전체가 맞을 때만 찾는다('메타버스', '책상', '강서점'은 아니다).
 */
internal object TaxPurposeKeywords {
    /**
     * [tokens]에서 찾은 종류와 그 말. 없으면 null.
     *
     * @param tokens 소문자로 바꿔 글자·숫자가 아닌 곳에서 나눈 낱말
     */
    fun find(tokens: List<String>): Pair<TaxTreatment, String>? {
        if (isRent(tokens)) return (if (tokens.any { specialOf(it) != null }) TaxTreatment.GENERAL else TaxTreatment.MONTHLY_RENT) to "월세"
        val hit = tokens.indices.firstNotNullOfOrNull { index -> specialOf(tokens[index])?.let { index to it } }
            ?: splitWordOf(tokens)
            ?: return null
        val (index, found) = hit
        // "콘서트 보러 기차"처럼 두 종류가 섞이면 어느 쪽인지 알 수 없다.
        val other = tokens.firstNotNullOfOrNull { token -> specialOf(token)?.takeIf { it.first != found.first } }
        if (other != null) return TaxTreatment.GENERAL to other.second
        val blocker = tokens.firstNotNullOfOrNull(::blockerOf)
            ?: tokens.drop(index + 1).firstOrNull { it in LATER_WORDS }
            // "저녁 영화"의 저녁은 시간이다. "투썸플레이스 CGV점"처럼 가게 이름이 앞에 오면 그 가게에서 쓴 돈이다.
            ?: tokens.filterIndexed { i, token -> i != index && token !in MEAL_WORDS && isFood(token) }.firstOrNull()
        return if (blocker != null) TaxTreatment.GENERAL to blocker else found
    }

    /** 카테고리가 [rule]에 연결돼 있어도 일반 지출인 말('교통' 카테고리의 택시, '문화·여가' 카테고리의 노래방). */
    fun exceptionTo(rule: TaxTreatment, tokens: List<String>): String? {
        val words = when (rule) {
            TaxTreatment.PUBLIC_TRANSPORT -> NOT_TRANSPORT
            TaxTreatment.CULTURE -> NOT_CULTURE
            else -> return null
        }
        return words.firstOrNull { word -> tokens.any { word in it } }
    }

    /** 살 집의 월세를 낸 말. '월세 보증금'·'사무실 월세'처럼 월세가 아니거나 내 집이 아닌 것은 아니다. */
    fun isRent(tokens: List<String>): Boolean = tokens.any { RENT.matches(it) && !it.contains("전월세") } &&
        tokens.none { token -> token in RENT_BLOCKER_EXACT || RENT_BLOCKERS.any { it in token } }

    fun isTraditionalMarket(tokens: List<String>): Boolean {
        val index = tokens.indexOfFirst { token -> token.removeSuffix("에서").endsWith("시장") && token !in NOT_MARKET }
        return index >= 0 && tokens.none { token -> MARKET_BLOCKERS.any { it in token } } &&
            tokens.drop(index + 1).none { it in PLACE_WORDS }
    }

    fun isGym(tokens: List<String>): Boolean = tokens.any { token ->
        val base = strippedStages(token).last()
        base == "헬스" || GYM_NAMES.any { it in token } || GYM_ENDINGS.any { base.endsWith(it) }
    } && tokens.none { it in GYM_BLOCKERS || blockerOf(it) != null }

    /** 살 때마다 무엇을 사는지 달라지는 쇼핑몰·간편결제. 특별 공제로 고른 것을 다음에 따라가지 않는다. */
    fun isGeneralShop(tokens: List<String>): Boolean = tokens.any { token -> GENERAL_SHOPS.any { token.startsWith(it) } }

    private fun isFood(token: String): Boolean =
        when (EntryKeywords.categoryOf(listOf(token), CategoryType.EXPENSE)) {
            DefaultCategory.EXPENSE_FOOD, DefaultCategory.EXPENSE_CAFE -> true
            else -> false
        }

    /** 띄어 쓴 말("공항 철도", "공항 리무진"). 우연히 이어지는 일을 줄이려고 낱말 전체가 같은 것만 본다. */
    private fun splitWordOf(tokens: List<String>): Pair<Int, Pair<TaxTreatment, String>>? =
        tokens.zipWithNext().withIndex().firstNotNullOfOrNull { (index, pair) ->
            val joined = pair.first + pair.second
            SPECIAL.entries.firstOrNull { joined in it.value.exact }?.let { index + 1 to (it.key to joined) }
        }

    private fun specialOf(token: String): Pair<TaxTreatment, String>? {
        val stages = strippedStages(token)
        val base = stages.last()
        for ((treatment, words) in SPECIAL) {
            words.stores.firstOrNull { it in token && token !in NOT_STORES }?.let { return treatment to it }
            words.exact.firstOrNull { it in stages }?.let { return treatment to it }
            words.endings.firstOrNull { base.endsWith(it) && base != "공책" && NOT_ENDINGS.none(base::endsWith) }?.let { return treatment to it }
            words.latin.firstOrNull { token.startsWith(it) && token.getOrNull(it.length)?.let { next -> next in 'a'..'z' } != true }
                ?.let { return treatment to it }
        }
        if (NUMBERED_BUS.matches(base)) return TaxTreatment.PUBLIC_TRANSPORT to "버스"
        if (SUBWAY_LINE.matches(base)) return TaxTreatment.PUBLIC_TRANSPORT to "호선"
        return null
    }

    private fun blockerOf(token: String): String? =
        BLOCKER_PARTS.firstOrNull { it in token } ?: BLOCKER_EXACT.firstOrNull { it == token } ?: BLOCKER_ENDINGS.firstOrNull { token.endsWith(it) }

    /** 꼬리를 하나씩 뗀 모양: "교통카드충전" → "교통카드충전", "교통카드", "교통". 떼면 빈 글이 되는 꼬리는 두고 멈춘다. */
    private fun strippedStages(token: String): List<String> =
        generateSequence(token) { base ->
            TAILS.firstOrNull { base.length > it.length && base.endsWith(it) }?.let(base::removeSuffix)
        }.toList()

    /**
     * @property stores 낱말 안에 있으면 찾는 가게 이름
     * @property exact 꼬리([TAILS])를 뗀 낱말 전체가 같아야 하는 말
     * @property endings 낱말 끝에 있으면 찾는 말
     * @property latin 낱말 처음에 있고 뒤에 영문이 붙지 않아야 하는 말
     */
    private class Words(
        val stores: List<String> = emptyList(),
        val exact: List<String> = emptyList(),
        val endings: List<String> = emptyList(),
        val latin: List<String> = emptyList(),
    )

    private val SPECIAL: Map<TaxTreatment, Words> = mapOf(
        TaxTreatment.PUBLIC_TRANSPORT to Words(
            stores = listOf("한국철도공사", "서울교통공사", "후불교통", "기후동행카드"),
            exact = listOf(
                "버스", "시내버스", "시외버스", "마을버스", "광역버스", "프리미엄버스", "n버스", "공항리무진", "리무진버스", "리무진", "심야버스", "좌석버스",
                "출근버스", "퇴근버스", "출퇴근버스", "농어촌버스",
                "교통카드", "대중교통", "기차", "코레일", "코레일톡", "무궁화호", "새마을호", "누리로", "에스알티", "케이티엑스",
                "공항철도", "경전철", "신분당선", "분당선", "수인분당선", "경의중앙선", "김포골드라인",
            ),
            endings = listOf("지하철", "전철", "고속버스", "공항버스", "고속철도"),
            latin = listOf("ktx", "srt", "itx", "gtx"),
        ),
        TaxTreatment.CULTURE to Words(
            stores = listOf("교보문고", "영풍문고", "알라딘", "yes24", "예스24", "cgv", "씨지브이", "메가박스", "롯데시네마", "씨네q", "씨네큐브", "책방", "북스리브로"),
            exact = listOf(
                "도서", "인터파크도서", "소설", "자기계발서", "멜론티켓",
                "영화", "조조영화", "심야영화", "저녁영화", "주말영화", "롯데시네마", "씨지비", "메박", "롯시", "아이맥스", "오페라", "종이신문", "신문구독",
            ),
            endings = listOf(
                "책", "서적", "서점", "북스", "문고", "시네마", "영화관", "영화제", "공연", "연극", "연주회", "독주회", "콘서트", "뮤지컬", "박물관",
                "미술관",
            ),
        ),
    )

    private val NUMBERED_BUS = Regex("[a-z]?\\d+(-\\d+)?번?버스|버스\\d+번?")

    /** "월세", "원룸월세", "월세이체", "12월세", "월세12월분". '월세금'·'월세일'처럼 다른 말이 붙으면 아니다. */
    private val RENT = Regex(".*월세(비|값|이체|자동이체|송금|납부|입금|결제|카드결제|지출|냄|냈음|나감)?(\\d{1,2}월(분|치)?)?")

    private val RENT_BLOCKERS = listOf(
        "보증금", "계약", "중개", "복비", "수수료", "대출", "지원", "환급", "환불", "반환", "연체료", "이자", "세금", "신고", "빌려", "빌린",
        "관리비", "공과금", "전기", "가스", "수도", "인터넷", "청소", "도배", "이사", "주차", "보험", "렌탈", "렌트", "광고",
        "사무실", "상가", "가게", "매장", "점포", "창고", "공장", "작업실", "연습실", "숙소",
        "부모", "엄마", "아빠", "동생", "친구", "누나", "언니", "오빠", "아들",
    )
    private val RENT_BLOCKER_EXACT = setOf("오피스", "딸", "형")

    private val SUBWAY_LINE = Regex("\\d호선")

    /** 뜻을 바꾸지 않는 꼬리말. */
    private val TAILS = listOf(
        "월회비", "회원권", "등록",
        "입장권", "입장료", "관람료", "관람권", "관람", "이용료", "정기권", "승차권", "티켓", "예매", "예약", "충전", "결제", "구매", "구입", "주문",
        "타고", "탔음", "타기", "보기", "봄", "샀음", "샀다", "사기", "요금", "카드", "비용", "표", "값", "비",
    )

    /** 공제 대상과 함께 적으면 다른 것을 산 말. 낱말 안에 있으면 찾는다. */
    private val BLOCKER_PARTS = listOf(
        "택시", "카카오t", "관광", "시티투어", "전세버스", "유치원", "어린이집", "렌트", "대절", "택배", "특송", "주차", "과태료", "벌금", "연체", "대여", "광고",
        "팝콘", "매점", "콜라", "음료", "간식", "커피", "카페", "편의점", "식당", "레스토랑", "휴게소", "상가", "액세서리", "만년필", "콤보", "슬로건",
        "대관", "연습실", "보험", "배우", "제본", "약국", "오락실", "분식", "스낵", "떡볶이", "도시락", "치킨", "치맥", "맥주", "자판기", "포장마차",
        "숙소", "숙박", "호텔", "터미널", "꽃집", "굿즈", "기념품", "씨네샵", "머그컵", "모형", "소품", "엽서", "스티커", "필통", "지갑", "우산",
        "신발", "화장품", "포장", "매거진", "사료", "응원봉", "포스터", "핫트랙스", "올리브영", "다이소", "던킨", "문구", "볼펜", "다이어리", "잡지",
        "상품권", "기프트카드", "보관함", "장난감", "케이스",
        "학원", "레슨", "수업", "강의", "강좌", "회비", "뒤풀이", "의상", "스트리밍", "다운로드", "넷플릭스", "유튜브", "코레일유통",
    )
    private val BLOCKER_EXACT = listOf("펜", "노트", "빵", "술", "꽃", "꽃다발", "옷", "md", "ost", "ott", "vod", "음반")
    private val BLOCKER_ENDINGS = listOf("김밥", "국밥", "비빔밥", "덮밥")

    /** 뒤에 오면 식사("영화 저녁"), 앞에 오면 시간("저녁 영화")인 말. */
    private val MEAL_WORDS = setOf("아침", "점심", "저녁", "야식", "밥", "식사", "회식", "토스트")

    /** 뒤에 오면 그 장소가 아니라 근처에서 쓴 돈인 말("영화관 옆 식당"). "학교 앞 서점"처럼 앞에 오면 상관없다. */
    private val PLACE_WORDS = setOf("옆", "앞", "근처", "건너편")

    /** 뒤에 오면 그 일의 앞뒤로 쓴 돈인 말("영화 보고 초밥"). */
    private val SEQUENCE_WORDS = setOf("보고", "보러", "끝나고", "후", "기다리며", "놓쳐서")
    private val LATER_WORDS = MEAL_WORDS + PLACE_WORDS + SEQUENCE_WORDS

    /** [Words.endings]와 끝이 같지만 다른 말. '강서점'처럼 '서'로 끝나는 동네의 지점 이름도 있다. */
    private val NOT_ENDINGS = listOf(
        "산책", "정책", "대책", "질책", "신문고", "광화문고", "리디북스", "노트북스",
        "강서점", "화서점", "달서점", "수서점", "성서점", "동서점", "남서점", "북서점",
    )

    /** [Words.stores]가 들어 있지만 책을 빌리는 곳. */
    private val NOT_STORES = setOf("만화책방")

    private val NOT_TRANSPORT = listOf(
        "택시", "카카오t", "우버", "대리운전", "비행기", "항공", "주유", "기름값", "주차", "톨게이트", "톨비", "통행료", "하이패스",
        "렌터카", "렌트카", "쏘카", "킥보드", "전기차", "세차", "정비", "관광버스", "전세버스",
    )
    private val NOT_CULTURE = listOf(
        "노래방", "pc방", "피시방", "넷플릭스", "유튜브", "디즈니", "티빙", "왓챠", "웨이브", "멜론", "게임", "스팀", "볼링", "당구", "찜질방",
        "여행", "숙소", "호텔", "펜션", "캠핑", "놀이공원", "에버랜드", "롯데월드", "골프", "팝콘", "굿즈", "잡지",
    )
    private val NOT_MARKET = setOf("벼룩시장", "꽃시장", "주식시장", "중고시장", "서울시장")
    private val MARKET_BLOCKERS = listOf("상품권", "주차", "택시")
    private val GYM_NAMES = listOf("피트니스", "휘트니스", "스포애니")
    private val GYM_BLOCKERS = setOf("보충제", "단백질", "운동화", "운동복", "장갑")
    private val GYM_ENDINGS = listOf("헬스장", "수영장", "체육센터")
    private val GENERAL_SHOPS = listOf(
        "쿠팡", "네이버", "카카오페이", "토스페이", "11번가", "지마켓", "g마켓", "옥션", "ssg", "인터파크", "티몬", "위메프", "당근", "알리", "테무",
    )
}
