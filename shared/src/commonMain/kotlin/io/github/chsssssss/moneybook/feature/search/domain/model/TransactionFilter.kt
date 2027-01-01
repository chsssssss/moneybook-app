package io.github.chsssssss.moneybook.feature.search.domain.model

import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.core.model.TransactionType
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

/**
 * 거래 검색 조건(명세 5.1 "거래 검색 및 필터링"). 비어 있는 조건은 거르지 않는다.
 *
 * @property query 내용·메모·카테고리 이름에서 찾을 글자. 앞뒤 공백은 무시하고, 대소문자를 구분하지 않는다.
 * @property from 시작일(포함). null이면 처음부터.
 * @property to 종료일(포함). null이면 끝까지.
 * @property types 비어 있으면 모든 유형.
 * @property accountId 이 계좌가 들어간 거래(출금·입금·결제 계좌, 체크카드 연결 계좌 스냅샷).
 * @property cardId 이 카드로 결제했거나 이 카드 대금을 갚은 거래.
 * @property minAmount 최소 금액(포함, 원).
 * @property maxAmount 최대 금액(포함, 원).
 */
data class TransactionFilter(
    val query: String = "",
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    val types: Set<TransactionType> = emptySet(),
    val categoryId: String? = null,
    val accountId: String? = null,
    val cardId: String? = null,
    val minAmount: Long? = null,
    val maxAmount: Long? = null,
) {
    /** 아무 조건도 없으면 true. 이때는 검색하지 않는다(전체 내역은 가계부 탭에 있다). */
    val isEmpty: Boolean
        get() = query.isBlank() && from == null && to == null && types.isEmpty() && categoryId == null &&
            accountId == null && cardId == null && minAmount == null && maxAmount == null
}

/** 검색 조건 오류. */
enum class FilterError { DateRangeReversed, AmountRangeReversed }

/** 검색 기간 바로가기. 가계부 월(월 시작일 설정)을 따른다. */
enum class SearchPeriod {
    ALL,
    THIS_MONTH,
    LAST_3_MONTHS,
    THIS_YEAR,
    ;

    /** [today]가 속한 기간 기준의 날짜 범위. [ALL]이면 null. */
    fun range(today: LocalDate, startDay: Int): ClosedRange<LocalDate>? {
        val current = LedgerPeriod.containing(today, startDay)
        return when (this) {
            ALL -> null
            THIS_MONTH -> current.start..current.endInclusive
            LAST_3_MONTHS -> current.previous().previous().start..current.endInclusive
            THIS_YEAR -> LedgerPeriod(YearMonth(current.name.year, 1), startDay).start..
                LedgerPeriod(YearMonth(current.name.year, 12), startDay).endInclusive
        }
    }
}
