package io.github.chsssssss.moneybook.feature.catalog.domain.service

import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogCard

/** 로컬 카드 상품 검색 규칙(PLAN 6.3): 이름·별칭·카드사, 대소문자와 공백 무시. */
object CatalogSearch {
    private val whitespace = Regex("\\s+")

    /** 소문자로 바꾸고 모든 공백을 지운다. */
    fun normalize(text: String): String = text.lowercase().replace(whitespace, "")

    /** 저장용 검색 키: 정규화한 이름·별칭·카드사 이름을 줄바꿈으로 잇는다(검색어에 줄바꿈이 없어 필드를 넘어 맞지 않는다). */
    fun searchKey(card: CatalogCard): String =
        (listOf(card.name) + card.aliases + card.issuerName).map(::normalize).filter { it.isNotEmpty() }.joinToString("\n")

    fun matches(searchKey: String, query: String): Boolean = searchKey.contains(normalize(query))
}
