package io.github.chsssssss.moneybook.feature.catalog.data.remote

import kotlinx.serialization.Serializable

/*
 * 카탈로그 JSON DTO(명세 7.4·7.5, schemaVersion 1). 열거값은 문자열로 받아 mapper에서 검사한다.
 * 모르는 키는 무시한다(같은 schemaVersion 안에서 선택 필드가 늘어날 수 있다).
 */

@Serializable
internal data class SchemaProbeDto(val schemaVersion: Int? = null)

@Serializable
internal data class ManifestDto(
    val schemaVersion: Int,
    val catalogVersion: Int,
    val publishedAt: String,
    val cardCount: Int,
    val files: ManifestFilesDto,
    val minAppVersion: Int? = null,
)

@Serializable
internal data class ManifestFilesDto(
    val cards: ManifestFileDto,
    val changelog: ManifestFileDto? = null,
)

@Serializable
internal data class ManifestFileDto(val path: String, val sha256: String? = null)

@Serializable
internal data class CardCatalogDto(
    val schemaVersion: Int,
    val catalogVersion: Int,
    val cards: List<CatalogCardDto>,
)

@Serializable
internal data class CatalogCardDto(
    val id: String,
    val revision: Int,
    val issuerId: String,
    val issuerName: String,
    val name: String,
    val aliases: List<String> = emptyList(),
    val cardType: String,
    val status: String,
    val annualFees: List<AnnualFeeDto> = emptyList(),
    val performance: PerformanceDto? = null,
    val benefits: List<BenefitDto> = emptyList(),
    val effectiveFrom: String,
    val verifiedAt: String,
    val sourceUrl: String? = null,
    val notes: String? = null,
)

@Serializable
internal data class AnnualFeeDto(val brand: String, val amount: Long)

@Serializable
internal data class PerformanceDto(
    val period: String,
    val dateBasis: String,
    val tiers: List<TierDto> = emptyList(),
    val exclusions: List<String> = emptyList(),
)

@Serializable
internal data class TierDto(val minimumAmount: Long, val totalBenefitLimit: Long? = null)

@Serializable
internal data class BenefitDto(
    val id: String,
    val name: String,
    val type: String,
    val category: String? = null,
    val rateBasisPoints: Int? = null,
    val minimumPayment: Long? = null,
    val requiredPerformance: Long? = null,
    val monthlyLimit: Long? = null,
    val monthlyCountLimit: Int? = null,
)
