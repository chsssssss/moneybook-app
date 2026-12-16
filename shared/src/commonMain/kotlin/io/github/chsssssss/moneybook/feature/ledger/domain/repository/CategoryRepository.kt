package io.github.chsssssss.moneybook.feature.ledger.domain.repository

import io.github.chsssssss.moneybook.core.model.Category
import kotlinx.coroutines.flow.Flow

interface CategoryRepository {
    /** 비활성 카테고리를 포함한 전체(유형·정렬 순서). */
    fun observeCategories(): Flow<List<Category>>

    suspend fun getCategories(): List<Category>

    suspend fun count(): Int

    suspend fun insert(category: Category)

    /** 같은 id가 이미 있으면 건너뛴다. */
    suspend fun insertIfAbsent(categories: List<Category>)

    suspend fun update(category: Category)
}
