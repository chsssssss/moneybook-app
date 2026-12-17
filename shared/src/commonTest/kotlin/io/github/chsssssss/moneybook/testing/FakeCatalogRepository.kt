package io.github.chsssssss.moneybook.testing

import io.github.chsssssss.moneybook.feature.catalog.domain.model.CardCatalog
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogCard
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogMetadata
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogProduct
import io.github.chsssssss.moneybook.feature.catalog.domain.repository.BundledCatalogSource
import io.github.chsssssss.moneybook.feature.catalog.domain.repository.CatalogRemoteSource
import io.github.chsssssss.moneybook.feature.catalog.domain.repository.CatalogRepository
import io.github.chsssssss.moneybook.feature.catalog.domain.service.CatalogSearch
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** 메모리 카탈로그 저장소. 저장 규칙(revision 추가만, 빠진 상품 유지)은 Room 구현과 같다. */
class FakeCatalogRepository : CatalogRepository {
    val metadata = MutableStateFlow<CatalogMetadata?>(null)

    /** 상품 ID → (revision → 카드). */
    val revisions = MutableStateFlow<Map<String, Map<Int, CatalogCard>>>(emptyMap())
    var saveCount = 0

    override suspend fun metadata(): CatalogMetadata? = metadata.value
    override fun observeMetadata(): Flow<CatalogMetadata?> = metadata
    override suspend fun storedRevisions(): Map<String, Int> = revisions.value.mapValues { it.value.keys.max() }

    override suspend fun saveCatalog(catalog: CardCatalog, metadata: CatalogMetadata) {
        saveCount++
        var next = revisions.value
        catalog.cards.forEach { card ->
            val existing = next[card.id].orEmpty()
            next = next + (card.id to (if (card.revision in existing) existing else existing + (card.revision to card)))
        }
        revisions.value = next
        this.metadata.value = metadata
    }

    override suspend fun markChecked(at: Instant) {
        metadata.value = metadata.value?.copy(lastCheckedAt = at)
    }

    override fun search(query: String): Flow<List<CatalogProduct>> = revisions.map { all ->
        all.values.map { it.getValue(it.keys.max()) }
            .filter { CatalogSearch.matches(CatalogSearch.searchKey(it), query) }
            .map { CatalogProduct(it.id, it.issuerName, it.name, it.aliases, it.kind, it.status, it.revision) }
    }

    override suspend fun findCard(productId: String): CatalogCard? =
        revisions.value[productId]?.let { it.getValue(it.keys.max()) }

    override suspend fun findRevision(productId: String, revision: Int): CatalogCard? = revisions.value[productId]?.get(revision)
}

class FakeBundledCatalogSource(var text: String) : BundledCatalogSource {
    override suspend fun readCards(): String = text
}

/** 경로 → 내용. 없는 경로나 [offline]이면 실패. */
class FakeCatalogRemoteSource(
    override val isConfigured: Boolean = true,
    var manifest: String? = null,
    val files: MutableMap<String, ByteArray> = mutableMapOf(),
) : CatalogRemoteSource {
    var offline = false
    var manifestRequests = 0

    override suspend fun fetchManifest(): Result<String> {
        manifestRequests++
        val text = manifest
        return if (offline || text == null) Result.failure(IllegalStateException("offline")) else Result.success(text)
    }

    override suspend fun fetchFile(path: String): Result<ByteArray> {
        val bytes = files[path]
        return if (offline || bytes == null) Result.failure(IllegalStateException("missing $path")) else Result.success(bytes)
    }
}
