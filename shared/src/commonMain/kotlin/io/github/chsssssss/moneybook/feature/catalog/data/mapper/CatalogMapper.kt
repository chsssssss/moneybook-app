package io.github.chsssssss.moneybook.feature.catalog.data.mapper

import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.feature.catalog.data.local.CardProductEntity
import io.github.chsssssss.moneybook.feature.catalog.data.local.CardProductRevisionEntity
import io.github.chsssssss.moneybook.feature.catalog.data.local.CatalogMetadataEntity
import io.github.chsssssss.moneybook.feature.catalog.data.remote.AnnualFeeDto
import io.github.chsssssss.moneybook.feature.catalog.data.remote.BenefitDto
import io.github.chsssssss.moneybook.feature.catalog.data.remote.PerformanceDto
import io.github.chsssssss.moneybook.feature.catalog.data.remote.TierDto
import io.github.chsssssss.moneybook.feature.catalog.domain.model.AnnualFee
import io.github.chsssssss.moneybook.feature.catalog.domain.model.BenefitType
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogBenefit
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogCard
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogDateBasis
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogMetadata
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogPerformance
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogPerformancePeriod
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogProduct
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogSource
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogTier
import io.github.chsssssss.moneybook.feature.catalog.domain.model.ProductStatus
import io.github.chsssssss.moneybook.feature.catalog.domain.service.CatalogSearch
import kotlin.time.Instant
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val json = Json { ignoreUnknownKeys = true }
private const val ALIAS_SEPARATOR = "\n"

internal fun revisionId(productId: String, revision: Int) = "$productId@$revision"

/** 새 상품 행, 또는 [existing]을 갱신한 행. current_revision은 낮아지지 않는다. */
internal fun CatalogCard.toProductEntity(existing: CardProductEntity?, now: Instant) = CardProductEntity(
    id = id,
    issuerId = issuerId,
    issuerName = issuerName,
    name = name,
    aliases = aliases.joinToString(ALIAS_SEPARATOR),
    kind = kind.name,
    status = status.name,
    currentRevision = maxOf(revision, existing?.currentRevision ?: revision),
    searchKey = CatalogSearch.searchKey(this),
    updatedAt = now,
)

internal fun CatalogCard.toRevisionEntity(catalogVersion: Int, now: Instant) = CardProductRevisionEntity(
    id = revisionId(id, revision),
    productId = id,
    revision = revision,
    catalogVersion = catalogVersion,
    effectiveFrom = effectiveFrom,
    verifiedAt = verifiedAt,
    sourceUrl = sourceUrl,
    notes = notes,
    annualFees = json.encodeToString(ListSerializer(AnnualFeeDto.serializer()), annualFees.map { AnnualFeeDto(it.brand, it.amount) }),
    performance = performance?.let { p ->
        json.encodeToString(
            PerformanceDto.serializer(),
            PerformanceDto(p.period.name, p.dateBasis.name, p.tiers.map { TierDto(it.minimumAmount, it.totalBenefitLimit) }, p.exclusions),
        )
    },
    benefits = json.encodeToString(
        ListSerializer(BenefitDto.serializer()),
        benefits.map {
            BenefitDto(
                it.id, it.name, it.type.name, it.category, it.rateBasisPoints, it.minimumPayment,
                it.requiredPerformance, it.monthlyLimit, it.monthlyCountLimit,
            )
        },
    ),
    createdAt = now,
)

internal fun CardProductEntity.toProduct() = CatalogProduct(
    id = id,
    issuerName = issuerName,
    name = name,
    aliases = aliasList(),
    kind = CardKind.valueOf(kind),
    status = ProductStatus.valueOf(status),
    currentRevision = currentRevision,
)

/** 상품 행(현재 이름·상태)과 revision 행(정책)을 합친다. */
internal fun CardProductRevisionEntity.toCard(product: CardProductEntity) = CatalogCard(
    id = product.id,
    revision = revision,
    issuerId = product.issuerId,
    issuerName = product.issuerName,
    name = product.name,
    aliases = product.aliasList(),
    kind = CardKind.valueOf(product.kind),
    status = ProductStatus.valueOf(product.status),
    annualFees = json.decodeFromString(ListSerializer(AnnualFeeDto.serializer()), annualFees).map { AnnualFee(it.brand, it.amount) },
    performance = performance?.let { text ->
        val p = json.decodeFromString(PerformanceDto.serializer(), text)
        CatalogPerformance(
            period = CatalogPerformancePeriod.entries.firstOrNull { it.name == p.period } ?: CatalogPerformancePeriod.OTHER,
            dateBasis = CatalogDateBasis.entries.firstOrNull { it.name == p.dateBasis } ?: CatalogDateBasis.OTHER,
            tiers = p.tiers.map { CatalogTier(it.minimumAmount, it.totalBenefitLimit) },
            exclusions = p.exclusions,
        )
    },
    benefits = json.decodeFromString(ListSerializer(BenefitDto.serializer()), benefits).map {
        CatalogBenefit(
            id = it.id,
            name = it.name,
            type = BenefitType.entries.firstOrNull { type -> type.name == it.type } ?: BenefitType.OTHER,
            category = it.category,
            rateBasisPoints = it.rateBasisPoints,
            minimumPayment = it.minimumPayment,
            requiredPerformance = it.requiredPerformance,
            monthlyLimit = it.monthlyLimit,
            monthlyCountLimit = it.monthlyCountLimit,
        )
    },
    effectiveFrom = effectiveFrom,
    verifiedAt = verifiedAt,
    sourceUrl = sourceUrl,
    notes = notes,
)

private fun CardProductEntity.aliasList() = if (aliases.isEmpty()) emptyList() else aliases.split(ALIAS_SEPARATOR)

internal fun CatalogMetadataEntity.toDomain() = CatalogMetadata(
    schemaVersion = schemaVersion,
    catalogVersion = catalogVersion,
    publishedAt = publishedAt,
    source = CatalogSource.entries.firstOrNull { it.name == source } ?: CatalogSource.BUNDLED,
    lastCheckedAt = lastCheckedAt,
)

internal fun CatalogMetadata.toEntity(now: Instant) = CatalogMetadataEntity(
    schemaVersion = schemaVersion,
    catalogVersion = catalogVersion,
    publishedAt = publishedAt,
    source = source.name,
    lastCheckedAt = lastCheckedAt,
    updatedAt = now,
)
