package io.github.chsssssss.moneybook.feature.card.domain

import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.ExclusionType
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceBasis
import io.github.chsssssss.moneybook.feature.card.domain.service.CatalogPolicyMapper
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogCard
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogDateBasis
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogPerformance
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogPerformancePeriod
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogTier
import io.github.chsssssss.moneybook.feature.catalog.domain.model.ProductStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

/** 카탈로그 상품 실적 조건 → 사용자 실적 정책. 상품은 가상이다. */
class CatalogPolicyMapperTest {
    private fun card(performance: CatalogPerformance?) = CatalogCard(
        id = "sample", revision = 1, issuerId = "sample", issuerName = "샘플", name = "샘플", aliases = emptyList(),
        kind = CardKind.CREDIT, status = ProductStatus.ACTIVE, annualFees = emptyList(), performance = performance,
        benefits = emptyList(), effectiveFrom = LocalDate(2027, 2, 28), verifiedAt = LocalDate(2026, 12, 16),
        sourceUrl = null, notes = "",
    )

    private fun performance(
        basis: CatalogDateBasis = CatalogDateBasis.APPROVAL_DATE,
        period: CatalogPerformancePeriod = CatalogPerformancePeriod.PREVIOUS_CALENDAR_MONTH,
        tiers: List<Long> = listOf(300_000),
        exclusions: List<String> = emptyList(),
    ) = CatalogPerformance(period, basis, tiers.map { CatalogTier(it, null) }, exclusions)

    private fun map(performance: CatalogPerformance?) = CatalogPolicyMapper.policyOf(card(performance)) { "구간 $it" }

    @Test
    fun mapsBasisTiersAndKnownExclusions() {
        val policy = map(performance(tiers = listOf(300_000, 700_000), exclusions = listOf("GIFT_CARD", "PUBLIC_TRANSPORT", "NEW_TYPE")))!!
        assertEquals(YearMonth(2027, 2), policy.effectiveFrom)
        assertEquals(PerformanceBasis.APPROVAL_DATE_CALENDAR_MONTH, policy.basis)
        assertEquals(listOf("구간 1", "구간 2"), policy.tiers.map { it.name })
        assertEquals(setOf(ExclusionType.GIFT_CARD, ExclusionType.PUBLIC_TRANSPORT), policy.excludedTypes)
    }

    @Test
    fun unsupportedBasisIsKeptAsPurchaseOrOther() {
        assertEquals(PerformanceBasis.PURCHASE_DATE, map(performance(basis = CatalogDateBasis.PURCHASE_DATE))!!.basis)
        assertEquals(PerformanceBasis.OTHER, map(performance(period = CatalogPerformancePeriod.OTHER))!!.basis)
        assertEquals(PerformanceBasis.OTHER, map(performance(basis = CatalogDateBasis.OTHER))!!.basis)
    }

    @Test
    fun noPerformanceOrInvalidTiersGiveNoPolicy() {
        assertNull(map(null))
        assertNull(map(performance(tiers = emptyList())))
        assertNull(map(performance(tiers = listOf(0))))
    }
}
