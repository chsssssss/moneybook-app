package io.github.chsssssss.moneybook.feature.catalog.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/**
 * 카드 상품(카탈로그 데이터, ADR-0007). 사용자 금융 데이터와 분리되어 있고 user_card와 FK를 걸지 않는다.
 *
 * - aliases: 검색용 별칭을 줄바꿈으로 이은 값.
 * - kind: CardKind, status: ProductStatus.
 * - current_revision: 저장된 revision 중 가장 큰 값. 낮아지지 않는다.
 * - search_key: 이름·별칭·카드사를 정규화(소문자, 공백 제거)해 줄바꿈으로 이은 값(`CatalogSearch`).
 */
@Entity(tableName = "card_product")
data class CardProductEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "issuer_id")
    val issuerId: String,
    @ColumnInfo(name = "issuer_name")
    val issuerName: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "aliases")
    val aliases: String,
    @ColumnInfo(name = "kind")
    val kind: String,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "current_revision")
    val currentRevision: Int,
    @ColumnInfo(name = "search_key")
    val searchKey: String,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Instant,
)

/**
 * 상품의 한 revision. 한 번 저장한 revision은 바꾸지 않는다(과거 실적 계산용 보존, 명세 7.8).
 * 실적·혜택·연회비는 조회 조건으로 쓰지 않아 카탈로그 파일과 같은 모양의 JSON 텍스트로 둔다.
 *
 * - id: `{product_id}@{revision}`.
 * - performance: 실적 정보 JSON(없으면 null). benefits·annual_fees: JSON 배열.
 */
@Entity(
    tableName = "card_product_revision",
    foreignKeys = [
        ForeignKey(
            entity = CardProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["product_id", "revision"], unique = true),
    ],
)
data class CardProductRevisionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "product_id")
    val productId: String,
    @ColumnInfo(name = "revision")
    val revision: Int,
    @ColumnInfo(name = "catalog_version")
    val catalogVersion: Int,
    @ColumnInfo(name = "effective_from")
    val effectiveFrom: LocalDate,
    @ColumnInfo(name = "verified_at")
    val verifiedAt: LocalDate,
    @ColumnInfo(name = "source_url")
    val sourceUrl: String?,
    @ColumnInfo(name = "notes")
    val notes: String,
    @ColumnInfo(name = "annual_fees")
    val annualFees: String,
    @ColumnInfo(name = "performance")
    val performance: String?,
    @ColumnInfo(name = "benefits")
    val benefits: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Instant,
)

/**
 * 지금 가진 카탈로그 버전(한 행, id = 1). 상품 데이터와 같은 DB 트랜잭션에서 갱신한다(명세 7.7).
 *
 * - source: CatalogSource(BUNDLED 앱 내장, REMOTE 다운로드).
 * - last_checked_at: manifest를 마지막으로 확인한 시각(24시간 주기 판단용).
 */
@Entity(tableName = "catalog_metadata")
data class CatalogMetadataEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Int = SINGLE_ROW_ID,
    @ColumnInfo(name = "schema_version")
    val schemaVersion: Int,
    @ColumnInfo(name = "catalog_version")
    val catalogVersion: Int,
    @ColumnInfo(name = "published_at")
    val publishedAt: Instant?,
    @ColumnInfo(name = "source")
    val source: String,
    @ColumnInfo(name = "last_checked_at")
    val lastCheckedAt: Instant?,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Instant,
) {
    companion object {
        const val SINGLE_ROW_ID = 1
    }
}
