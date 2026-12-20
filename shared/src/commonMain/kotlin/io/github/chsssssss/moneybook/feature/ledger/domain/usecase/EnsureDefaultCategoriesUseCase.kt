package io.github.chsssssss.moneybook.feature.ledger.domain.usecase

import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.feature.ledger.domain.model.DefaultCategory
import io.github.chsssssss.moneybook.feature.ledger.domain.model.DefaultCategoryNames
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CategoryRepository
import kotlin.time.Clock

/**
 * 카테고리가 하나도 없을 때만 기본 카테고리를 넣는다. 여러 번 실행해도 결과가 같다(멱등).
 * 사용자가 카테고리를 하나라도 갖고 있으면(비활성 포함) 아무것도 하지 않는다.
 *
 * @return 기본 카테고리를 넣었으면 true
 */
class EnsureDefaultCategoriesUseCase(
    private val categories: CategoryRepository,
    private val names: DefaultCategoryNames,
    private val clock: Clock,
) {
    suspend operator fun invoke(): Boolean {
        if (categories.count() > 0) return false
        val now = clock.now()
        val seed = DefaultCategory.entries
            .groupBy { it.type }
            .flatMap { (_, inType) ->
                inType.mapIndexed { index, default ->
                    Category(
                        id = default.id,
                        name = names.nameOf(default),
                        type = default.type,
                        isActive = true,
                        sortOrder = index,
                        createdAt = now,
                        updatedAt = now,
                        icon = default.icon,
                    )
                }
            }
        categories.insertIfAbsent(seed)
        return true
    }
}
