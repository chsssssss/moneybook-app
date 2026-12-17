package io.github.chsssssss.moneybook.feature.card.domain.service

import io.github.chsssssss.moneybook.core.model.ExclusionType
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformancePolicy
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceBasis
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceTier
import io.github.chsssssss.moneybook.feature.card.domain.model.RefundMonthRule
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogCard
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogDateBasis
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogPerformancePeriod
import kotlinx.datetime.YearMonth

/**
 * 카드 상품(카탈로그)의 실적 조건을 사용자 카드의 첫 실적 정책 버전으로 옮긴다(PLAN 6.4).
 *
 * - 적용 시작 달 = 상품 정보 적용일의 달. 구간 = 상품의 최소 실적 금액(이름은 [tierName](1부터)).
 * - 기준: 전월 달력월 + 승인일 → 지원 기준, 매입일 → 매입일 기준(엔진이 "미확인"으로 표시), 그 밖 → 기타.
 * - 제외 항목: 앱이 아는 이름만 옮기고 모르는 이름은 건너뛴다.
 * - 환불 반영 달은 상품 정보에 없어 기본값(원거래 달)을 쓴다. 사용자가 카드 실적 정책 화면에서 바꿀 수 있다.
 *
 * 실적 조건이 없거나 사용자 정책 규칙(구간 금액 > 0, 오름차순)에 맞지 않으면 null(정책 없이 등록).
 * 등록 때 한 번만 쓰고, 이후 카탈로그가 바뀌어도 사용자 정책을 덮어쓰지 않는다.
 */
object CatalogPolicyMapper {
    fun policyOf(card: CatalogCard, tierName: (Int) -> String): CardPerformancePolicy? {
        val performance = card.performance ?: return null
        val basis = when {
            performance.dateBasis == CatalogDateBasis.PURCHASE_DATE -> PerformanceBasis.PURCHASE_DATE
            performance.dateBasis == CatalogDateBasis.APPROVAL_DATE &&
                performance.period == CatalogPerformancePeriod.PREVIOUS_CALENDAR_MONTH -> PerformanceBasis.APPROVAL_DATE_CALENDAR_MONTH
            else -> PerformanceBasis.OTHER
        }
        val policy = CardPerformancePolicy(
            effectiveFrom = YearMonth(card.effectiveFrom.year, card.effectiveFrom.month),
            basis = basis,
            tiers = performance.tiers.mapIndexed { index, tier -> PerformanceTier(tier.minimumAmount, tierName(index + 1)) },
            excludedTypes = performance.exclusions.mapNotNull { name -> ExclusionType.entries.firstOrNull { it.name == name } }.toSet(),
            refundMonthRule = RefundMonthRule.ORIGINAL_MONTH,
        )
        return policy.takeIf { it.validate() == null }
    }
}
