package io.github.chsssssss.moneybook.feature.catalog.domain.service

import io.github.chsssssss.moneybook.feature.catalog.domain.model.CardCatalog
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogCard
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogManifest

/** 카탈로그 검증 오류(명세 7.7, 17.4). 하나라도 있으면 그 카탈로그는 반영하지 않는다. */
sealed interface CatalogError {
    data class UnsupportedSchema(val schemaVersion: Int?) : CatalogError
    data class AppTooOld(val minAppVersion: Int) : CatalogError
    data class Malformed(val message: String) : CatalogError
    data object HashMismatch : CatalogError

    /** manifest와 cards 파일의 버전·상품 수가 다르다. */
    data object ManifestMismatch : CatalogError

    /** 지금 가진 버전보다 낮다(다운그레이드 금지). 같은 버전은 [CatalogDecision.UpToDate]로 따로 다룬다. */
    data class Downgrade(val current: Int, val offered: Int) : CatalogError
    data class DuplicateId(val id: String) : CatalogError
    data class BlankField(val id: String, val field: String) : CatalogError
    data class InvalidRevision(val id: String) : CatalogError
    data class NegativeAmount(val id: String, val field: String) : CatalogError
    data class TiersNotAscending(val id: String) : CatalogError

    /** 이미 가진 상품의 revision이 줄었다(과거 revision을 바꿔 쓰지 않는다, 명세 7.8). */
    data class RevisionDecreased(val id: String, val stored: Int, val offered: Int) : CatalogError
}

/**
 * 카탈로그 내용 검증(UI·DB 없는 순수 함수).
 *
 * 입력: 해석된 카탈로그, 앱이 지원하는 schemaVersion, 이미 저장된 상품별 최신 revision.
 * 출력: 오류 목록(비면 통과). 상품 ID 중복, 필수 문자열, revision ≥ 1, 금액 ≥ 0,
 * 실적 구간 오름차순(같은 금액 금지), 저장된 revision보다 작지 않은지 본다.
 * 지금 카탈로그에 없는 기존 상품은 오류가 아니다(단종 상품 데이터 유지, 명세 7.8).
 */
object CatalogValidator {
    const val SUPPORTED_SCHEMA_VERSION = 1

    fun validate(
        catalog: CardCatalog,
        storedRevisions: Map<String, Int> = emptyMap(),
        supportedSchemaVersion: Int = SUPPORTED_SCHEMA_VERSION,
    ): List<CatalogError> = buildList {
        if (catalog.schemaVersion != supportedSchemaVersion) {
            add(CatalogError.UnsupportedSchema(catalog.schemaVersion))
            return@buildList
        }
        catalog.cards.groupBy { it.id }.filterValues { it.size > 1 }.keys.forEach { add(CatalogError.DuplicateId(it)) }
        catalog.cards.forEach { card ->
            addAll(cardErrors(card))
            val stored = storedRevisions[card.id]
            if (stored != null && card.revision < stored) add(CatalogError.RevisionDecreased(card.id, stored, card.revision))
        }
    }

    /** manifest와 cards 파일이 같은 배포본인지. */
    fun matches(manifest: CatalogManifest, catalog: CardCatalog): Boolean =
        manifest.schemaVersion == catalog.schemaVersion &&
            manifest.catalogVersion == catalog.catalogVersion &&
            manifest.cardCount == catalog.cards.size

    private fun cardErrors(card: CatalogCard): List<CatalogError> = buildList {
        val id = card.id
        if (id.isBlank()) add(CatalogError.BlankField(id, "id"))
        if (card.issuerId.isBlank()) add(CatalogError.BlankField(id, "issuerId"))
        if (card.issuerName.isBlank()) add(CatalogError.BlankField(id, "issuerName"))
        if (card.name.isBlank()) add(CatalogError.BlankField(id, "name"))
        if (card.revision < 1) add(CatalogError.InvalidRevision(id))
        if (card.annualFees.any { it.amount < 0 }) add(CatalogError.NegativeAmount(id, "annualFees"))
        card.performance?.let { performance ->
            val amounts = performance.tiers.map { it.minimumAmount }
            if (amounts.any { it < 0 } || performance.tiers.any { (it.totalBenefitLimit ?: 0) < 0 }) {
                add(CatalogError.NegativeAmount(id, "performance.tiers"))
            }
            if (amounts.zipWithNext().any { (a, b) -> b <= a }) add(CatalogError.TiersNotAscending(id))
        }
        card.benefits.forEach { benefit ->
            if (benefit.id.isBlank()) add(CatalogError.BlankField(id, "benefits.id"))
            val numbers = listOfNotNull(
                benefit.rateBasisPoints?.toLong(),
                benefit.minimumPayment,
                benefit.requiredPerformance,
                benefit.monthlyLimit,
                benefit.monthlyCountLimit?.toLong(),
            )
            if (numbers.any { it < 0 }) add(CatalogError.NegativeAmount(id, "benefits.${benefit.id}"))
        }
    }
}
