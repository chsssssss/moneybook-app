package io.github.chsssssss.moneybook.core.model

import kotlin.time.Instant

enum class CategoryType { INCOME, EXPENSE }

/** 수입·지출 카테고리. 삭제하지 않고 [isActive] = false로 비활성화한다. */
data class Category(
    val id: String,
    val name: String,
    val type: CategoryType,
    val isActive: Boolean,
    val sortOrder: Int,
    val createdAt: Instant,
    val updatedAt: Instant,
)
