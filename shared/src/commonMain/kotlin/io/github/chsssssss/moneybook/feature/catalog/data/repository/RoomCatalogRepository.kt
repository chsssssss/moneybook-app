package io.github.chsssssss.moneybook.feature.catalog.data.repository

import io.github.chsssssss.moneybook.feature.catalog.data.local.CatalogDao
import io.github.chsssssss.moneybook.feature.catalog.data.mapper.toCard
import io.github.chsssssss.moneybook.feature.catalog.data.mapper.toDomain
import io.github.chsssssss.moneybook.feature.catalog.data.mapper.toEntity
import io.github.chsssssss.moneybook.feature.catalog.data.mapper.toProduct
import io.github.chsssssss.moneybook.feature.catalog.data.mapper.toProductEntity
import io.github.chsssssss.moneybook.feature.catalog.data.mapper.toRevisionEntity
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CardCatalog
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogCard
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogMetadata
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogProduct
import io.github.chsssssss.moneybook.feature.catalog.domain.repository.CatalogRepository
import io.github.chsssssss.moneybook.feature.catalog.domain.service.CatalogSearch
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomCatalogRepository(
    private val dao: CatalogDao,
    private val clock: Clock,
) : CatalogRepository {
    override suspend fun metadata(): CatalogMetadata? = dao.findMetadata()?.toDomain()

    override fun observeMetadata(): Flow<CatalogMetadata?> = dao.observeMetadata().map { it?.toDomain() }

    override suspend fun storedRevisions(): Map<String, Int> = dao.currentRevisions().associate { it.id to it.currentRevision }

    override suspend fun saveCatalog(catalog: CardCatalog, metadata: CatalogMetadata) {
        val now = clock.now()
        catalog.cards.forEach { card ->
            val existing = dao.findProduct(card.id)
            if (existing == null) {
                dao.insertProduct(card.toProductEntity(null, now))
            } else {
                dao.updateProduct(card.toProductEntity(existing, now))
            }
            dao.insertRevision(card.toRevisionEntity(catalog.catalogVersion, now))
        }
        dao.saveMetadata(metadata.toEntity(now))
    }

    override suspend fun markChecked(at: Instant) = dao.markChecked(at)

    override fun search(query: String): Flow<List<CatalogProduct>> =
        dao.search(likePattern(CatalogSearch.normalize(query))).map { list -> list.map { it.toProduct() } }

    override suspend fun findCard(productId: String): CatalogCard? {
        val product = dao.findProduct(productId) ?: return null
        return dao.findRevision(productId, product.currentRevision)?.toCard(product)
    }

    override suspend fun findRevision(productId: String, revision: Int): CatalogCard? {
        val product = dao.findProduct(productId) ?: return null
        return dao.findRevision(productId, revision)?.toCard(product)
    }

    private fun likePattern(normalized: String): String {
        val escaped = normalized.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        return "%$escaped%"
    }
}
