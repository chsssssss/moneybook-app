package io.github.chsssssss.moneybook.feature.ledger.data.mapper

import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.feature.ledger.data.local.CategoryEntity

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    name = name,
    type = CategoryType.valueOf(type),
    isActive = isActive,
    sortOrder = sortOrder,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun Category.toEntity(): CategoryEntity = CategoryEntity(
    id = id,
    name = name,
    type = type.name,
    isActive = isActive,
    sortOrder = sortOrder,
    createdAt = createdAt,
    updatedAt = updatedAt,
)
