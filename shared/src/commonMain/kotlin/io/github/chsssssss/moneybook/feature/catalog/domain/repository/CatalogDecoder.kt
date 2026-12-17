package io.github.chsssssss.moneybook.feature.catalog.domain.repository

import io.github.chsssssss.moneybook.feature.catalog.domain.model.CardCatalog
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogManifest

/** JSON 해석 결과. 형식이 틀린 파일은 예외 대신 [Failure]로 돌려준다. */
sealed interface DecodeResult<out T> {
    data class Success<T>(val value: T) : DecodeResult<T>

    /** @property message 개발자용 설명(화면에 그대로 보이지 않는다). */
    data class Failure(val message: String) : DecodeResult<Nothing>
}

/** 카탈로그 JSON 해석기. data 계층이 구현한다(DTO는 data에만 둔다). */
interface CatalogDecoder {
    /** 파일의 schemaVersion만 먼저 읽는다. 지원하지 않는 구조를 전체 해석 전에 거르기 위해서다. */
    fun schemaVersion(text: String): Int?

    fun manifest(text: String): DecodeResult<CatalogManifest>

    fun catalog(text: String): DecodeResult<CardCatalog>
}
