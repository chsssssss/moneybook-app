package io.github.chsssssss.moneybook.feature.ledger.data.repository

import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.feature.ledger.data.local.CategoryDao
import io.github.chsssssss.moneybook.feature.ledger.data.mapper.toDomain
import io.github.chsssssss.moneybook.feature.ledger.data.mapper.toEntity
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CategoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomCategoryRepository(private val dao: CategoryDao) : CategoryRepository {
    override fun observeCategories(): Flow<List<Category>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getCategories(): List<Category> = dao.getAll().map { it.toDomain() }

    override suspend fun count(): Int = dao.count()

    override suspend fun insert(category: Category) = dao.insert(category.toEntity())

    override suspend fun insertIfAbsent(categories: List<Category>) =
        dao.insertIfAbsent(categories.map { it.toEntity() })

    override suspend fun update(category: Category) = dao.update(category.toEntity())
}
