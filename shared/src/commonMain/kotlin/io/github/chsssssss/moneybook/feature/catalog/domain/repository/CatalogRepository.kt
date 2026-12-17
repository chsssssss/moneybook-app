package io.github.chsssssss.moneybook.feature.catalog.domain.repository

import io.github.chsssssss.moneybook.feature.catalog.domain.model.CardCatalog
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogCard
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogMetadata
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogProduct
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

/** 저장된 카드 카탈로그. 사용자 금융 데이터는 건드리지 않는다. */
interface CatalogRepository {
    suspend fun metadata(): CatalogMetadata?

    fun observeMetadata(): Flow<CatalogMetadata?>

    /** 상품별 저장된 최신 revision(검증기의 revision 감소 검사용). */
    suspend fun storedRevisions(): Map<String, Int>

    /**
     * 검증을 통과한 카탈로그를 저장한다. 호출자가 하나의 DB 트랜잭션으로 감싼다.
     * 새 상품은 추가, 기존 상품은 이름·별칭·상태를 갱신하고 새 revision만 추가한다(기존 revision은 그대로).
     * 카탈로그에 없는 기존 상품은 지우지 않는다. 마지막에 [metadata]를 저장한다.
     */
    suspend fun saveCatalog(catalog: CardCatalog, metadata: CatalogMetadata)

    suspend fun markChecked(at: Instant)

    /** [query]는 사용자가 입력한 그대로. 정규화는 저장소가 한다. 빈 검색어는 전체. */
    fun search(query: String): Flow<List<CatalogProduct>>

    /** 상품의 최신 revision. */
    suspend fun findCard(productId: String): CatalogCard?

    suspend fun findRevision(productId: String, revision: Int): CatalogCard?
}
