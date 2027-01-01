package io.github.chsssssss.moneybook.feature.catalog.domain.model

import io.github.chsssssss.moneybook.core.model.CardKind
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/**
 * 카드 카탈로그 manifest(명세 7.4). 앱은 이 파일로 새 버전이 있는지 보고 cards 파일의 해시를 확인한다.
 *
 * @property minAppVersion 이 카탈로그를 읽을 수 있는 최소 앱 버전(C13). 없으면 제한 없음.
 */
data class CatalogManifest(
    val schemaVersion: Int,
    val catalogVersion: Int,
    val publishedAt: Instant,
    val cardCount: Int,
    val cardsPath: String,
    val cardsSha256: String,
    val changelogPath: String? = null,
    val minAppVersion: Int? = null,
)

/** cards 파일 한 개(명세 7.5). */
data class CardCatalog(
    val schemaVersion: Int,
    val catalogVersion: Int,
    val cards: List<CatalogCard>,
)

enum class ProductStatus { ACTIVE, DISCONTINUED }

/**
 * 카드 상품 한 revision. 금액은 원, 비율은 bp. 혜택은 표시만 하고 계산하지 않는다(PLAN MVP).
 * 실적 제외 항목은 이름 그대로 둔다. 앱이 모르는 이름은 카드 등록 때 건너뛴다(이후 스키마에서 추가된 값).
 */
data class CatalogCard(
    val id: String,
    val revision: Int,
    val issuerId: String,
    val issuerName: String,
    val name: String,
    val aliases: List<String>,
    val kind: CardKind,
    val status: ProductStatus,
    val annualFees: List<AnnualFee>,
    val performance: CatalogPerformance?,
    val benefits: List<CatalogBenefit>,
    val effectiveFrom: LocalDate,
    val verifiedAt: LocalDate,
    val sourceUrl: String?,
    val notes: String,
)

data class AnnualFee(val brand: String, val amount: Long)

enum class CatalogPerformancePeriod { PREVIOUS_CALENDAR_MONTH, OTHER }

enum class CatalogDateBasis { APPROVAL_DATE, PURCHASE_DATE, OTHER }

/** @property tiers 최소 실적 금액 오름차순. [CatalogTier.totalBenefitLimit]은 구간별 통합 할인 한도(없으면 null). */
data class CatalogPerformance(
    val period: CatalogPerformancePeriod,
    val dateBasis: CatalogDateBasis,
    val tiers: List<CatalogTier>,
    val exclusions: List<String>,
)

data class CatalogTier(val minimumAmount: Long, val totalBenefitLimit: Long?)

enum class BenefitType { DISCOUNT, POINT, OTHER }

data class CatalogBenefit(
    val id: String,
    val name: String,
    val type: BenefitType,
    val category: String?,
    val rateBasisPoints: Int?,
    val minimumPayment: Long?,
    val requiredPerformance: Long?,
    val monthlyLimit: Long?,
    val monthlyCountLimit: Int?,
)

enum class CatalogSource { BUNDLED, REMOTE }

/** 지금 저장된 카탈로그 버전과 마지막 manifest 확인 시각. */
data class CatalogMetadata(
    val schemaVersion: Int,
    val catalogVersion: Int,
    val publishedAt: Instant?,
    val source: CatalogSource,
    val lastCheckedAt: Instant?,
)

/** 검색 목록에 보이는 상품 요약(최신 revision 기준). */
data class CatalogProduct(
    val id: String,
    val issuerName: String,
    val name: String,
    val aliases: List<String>,
    val kind: CardKind,
    val status: ProductStatus,
    val currentRevision: Int,
) {
    /** 실제 카드가 아닌 가상 예시 상품(ADR-0007의 `sample-` ID). 사용자에게 보여 주지 않는다. */
    val isSample: Boolean get() = id.startsWith("sample-")
}
