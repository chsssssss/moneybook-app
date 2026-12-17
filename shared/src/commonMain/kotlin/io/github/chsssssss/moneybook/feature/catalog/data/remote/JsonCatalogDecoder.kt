package io.github.chsssssss.moneybook.feature.catalog.data.remote

import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.feature.catalog.domain.model.AnnualFee
import io.github.chsssssss.moneybook.feature.catalog.domain.model.BenefitType
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CardCatalog
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogBenefit
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogCard
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogDateBasis
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogManifest
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogPerformance
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogPerformancePeriod
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogTier
import io.github.chsssssss.moneybook.feature.catalog.domain.model.ProductStatus
import io.github.chsssssss.moneybook.feature.catalog.domain.repository.CatalogDecoder
import io.github.chsssssss.moneybook.feature.catalog.domain.repository.DecodeResult
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * kotlinx-serialization으로 카탈로그 JSON을 해석한다.
 * 형식 오류·필수 필드 누락·모르는 cardType/status·날짜 형식 오류는 모두 [DecodeResult.Failure]다.
 * period·dateBasis·benefit type의 모르는 값은 OTHER로 받는다(표시용이라 거절하지 않는다).
 */
class JsonCatalogDecoder : CatalogDecoder {
    private val json = Json { ignoreUnknownKeys = true }

    override fun schemaVersion(text: String): Int? =
        runCatching { json.decodeFromString<SchemaProbeDto>(text).schemaVersion }.getOrNull()

    override fun manifest(text: String): DecodeResult<CatalogManifest> = decode {
        val dto = json.decodeFromString<ManifestDto>(text)
        val sha = dto.files.cards.sha256?.takeIf { SHA256_HEX.matches(it.trim()) }
            ?: throw MappingException("files.cards.sha256 형식 오류")
        CatalogManifest(
            schemaVersion = dto.schemaVersion,
            catalogVersion = dto.catalogVersion,
            publishedAt = Instant.parse(dto.publishedAt),
            cardCount = dto.cardCount,
            cardsPath = dto.files.cards.path,
            cardsSha256 = sha.trim().lowercase(),
            changelogPath = dto.files.changelog?.path,
            minAppVersion = dto.minAppVersion,
        )
    }

    override fun catalog(text: String): DecodeResult<CardCatalog> = decode {
        val dto = json.decodeFromString<CardCatalogDto>(text)
        CardCatalog(dto.schemaVersion, dto.catalogVersion, dto.cards.map { it.toDomain() })
    }

    private fun CatalogCardDto.toDomain() = CatalogCard(
        id = id,
        revision = revision,
        issuerId = issuerId,
        issuerName = issuerName,
        name = name,
        aliases = aliases,
        kind = when (cardType) {
            "CREDIT" -> CardKind.CREDIT
            "CHECK" -> CardKind.CHECK
            else -> throw MappingException("$id: cardType $cardType")
        },
        status = ProductStatus.entries.firstOrNull { it.name == status } ?: throw MappingException("$id: status $status"),
        annualFees = annualFees.map { AnnualFee(it.brand, it.amount) },
        performance = performance?.let { p ->
            CatalogPerformance(
                period = CatalogPerformancePeriod.entries.firstOrNull { it.name == p.period } ?: CatalogPerformancePeriod.OTHER,
                dateBasis = CatalogDateBasis.entries.firstOrNull { it.name == p.dateBasis } ?: CatalogDateBasis.OTHER,
                tiers = p.tiers.map { CatalogTier(it.minimumAmount, it.totalBenefitLimit) },
                exclusions = p.exclusions,
            )
        },
        benefits = benefits.map { b ->
            CatalogBenefit(
                id = b.id,
                name = b.name,
                type = BenefitType.entries.firstOrNull { it.name == b.type } ?: BenefitType.OTHER,
                category = b.category,
                rateBasisPoints = b.rateBasisPoints,
                minimumPayment = b.minimumPayment,
                requiredPerformance = b.requiredPerformance,
                monthlyLimit = b.monthlyLimit,
                monthlyCountLimit = b.monthlyCountLimit,
            )
        },
        effectiveFrom = LocalDate.parse(effectiveFrom),
        verifiedAt = LocalDate.parse(verifiedAt),
        sourceUrl = sourceUrl,
        notes = notes.orEmpty(),
    )

    private inline fun <T> decode(block: () -> T): DecodeResult<T> = try {
        DecodeResult.Success(block())
    } catch (e: SerializationException) {
        DecodeResult.Failure(e.message ?: "serialization")
    } catch (e: IllegalArgumentException) {
        // 날짜·시각 형식 오류(kotlinx-datetime·Instant.parse)와 매핑 오류
        DecodeResult.Failure(e.message ?: "format")
    }

    private class MappingException(message: String) : IllegalArgumentException(message)

    private companion object {
        val SHA256_HEX = Regex("^[0-9a-fA-F]{64}$")
    }
}
