package io.github.chsssssss.moneybook.feature.savings.data.repository

import io.github.chsssssss.moneybook.feature.savings.data.local.SavingsProductDao
import io.github.chsssssss.moneybook.feature.savings.data.mapper.toDomain
import io.github.chsssssss.moneybook.feature.savings.data.mapper.toEntity
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsProduct
import io.github.chsssssss.moneybook.feature.savings.domain.repository.SavingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomSavingsRepository(private val dao: SavingsProductDao) : SavingsRepository {
    override fun observeAll(): Flow<List<SavingsProduct>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun findById(id: String): SavingsProduct? = dao.findById(id)?.toDomain()

    override suspend fun findByAccountId(accountId: String): SavingsProduct? = dao.findByAccountId(accountId)?.toDomain()

    override suspend fun insert(product: SavingsProduct) = dao.insert(product.toEntity())

    override suspend fun update(product: SavingsProduct) = dao.update(product.toEntity())
}
