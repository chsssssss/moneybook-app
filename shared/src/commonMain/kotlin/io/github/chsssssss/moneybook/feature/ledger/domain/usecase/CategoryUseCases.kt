package io.github.chsssssss.moneybook.feature.ledger.domain.usecase

import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.core.model.CategoryIcon
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.core.util.TransactionRunner
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CategoryRepository
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 카테고리 정렬 순서: 유형 → sortOrder → createdAt. */
internal val categoryOrder: Comparator<Category> =
    compareBy<Category> { it.type }.thenBy { it.sortOrder }.thenBy { it.createdAt }

/** 비활성 포함 전체 카테고리(정렬 순서). */
class ObserveCategoriesUseCase(private val categories: CategoryRepository) {
    operator fun invoke(): Flow<List<Category>> = categories.observeCategories().map { it.sortedWith(categoryOrder) }
}

/**
 * 카테고리 추가([id] = null)·이름·아이콘 변경. 유형은 추가할 때만 정한다(연결된 거래와 어긋나지 않게).
 * [icon]이 null이면 아이콘 없음(첫 글자 표시).
 */
data class CategoryInput(val id: String?, val name: String, val type: CategoryType, val icon: CategoryIcon? = null)

sealed interface CategoryInputError {
    data object NameBlank : CategoryInputError
    data object NameTooLong : CategoryInputError

    /** 같은 유형에 같은 이름(앞뒤 공백 무시)이 이미 있다. 비활성 카테고리도 포함한다. */
    data object DuplicateName : CategoryInputError
}

sealed interface SaveCategoryResult {
    data class Saved(val categoryId: String) : SaveCategoryResult
    data class Invalid(val error: CategoryInputError) : SaveCategoryResult
    data object NotFound : SaveCategoryResult
}

class SaveCategoryUseCase(
    private val categories: CategoryRepository,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
    private val runner: TransactionRunner,
) {
    suspend operator fun invoke(input: CategoryInput): SaveCategoryResult = runner.inTransaction {
        val name = input.name.trim()
        when {
            name.isEmpty() -> return@inTransaction SaveCategoryResult.Invalid(CategoryInputError.NameBlank)
            name.length > MAX_NAME_LENGTH -> return@inTransaction SaveCategoryResult.Invalid(CategoryInputError.NameTooLong)
        }
        val all = categories.getCategories()
        val existing = input.id?.let { id -> all.firstOrNull { it.id == id } ?: return@inTransaction SaveCategoryResult.NotFound }
        val type = existing?.type ?: input.type
        if (all.any { it.type == type && it.id != input.id && it.name.trim() == name }) {
            return@inTransaction SaveCategoryResult.Invalid(CategoryInputError.DuplicateName)
        }
        val now = clock.now()
        if (existing == null) {
            val category = Category(
                id = idGenerator.newId(),
                name = name,
                type = type,
                isActive = true,
                sortOrder = (all.filter { it.type == type }.maxOfOrNull { it.sortOrder } ?: -1) + 1,
                createdAt = now,
                updatedAt = now,
                icon = input.icon,
            )
            categories.insert(category)
            SaveCategoryResult.Saved(category.id)
        } else {
            if (existing.name != name || existing.icon != input.icon) {
                categories.update(existing.copy(name = name, icon = input.icon, updatedAt = now))
            }
            SaveCategoryResult.Saved(existing.id)
        }
    }

    companion object {
        const val MAX_NAME_LENGTH = 20
    }
}

sealed interface SetCategoryActiveResult {
    data object Updated : SetCategoryActiveResult
    data object NotFound : SetCategoryActiveResult

    /** 그 유형의 마지막 활성 카테고리는 비활성화할 수 없다(거래를 입력할 수 없게 되므로). */
    data object LastActive : SetCategoryActiveResult
}

/** 카테고리를 비활성화하거나 다시 쓴다. 삭제는 없다. 과거 거래는 그대로 남는다. */
class SetCategoryActiveUseCase(
    private val categories: CategoryRepository,
    private val clock: Clock,
    private val runner: TransactionRunner,
) {
    suspend operator fun invoke(id: String, active: Boolean): SetCategoryActiveResult = runner.inTransaction {
        val all = categories.getCategories()
        val target = all.firstOrNull { it.id == id } ?: return@inTransaction SetCategoryActiveResult.NotFound
        if (target.isActive == active) return@inTransaction SetCategoryActiveResult.Updated
        if (!active && all.none { it.type == target.type && it.isActive && it.id != id }) {
            return@inTransaction SetCategoryActiveResult.LastActive
        }
        categories.update(target.copy(isActive = active, updatedAt = clock.now()))
        SetCategoryActiveResult.Updated
    }
}

enum class MoveDirection { UP, DOWN }

/**
 * 같은 유형 안에서 카테고리를 한 칸 옮긴다. 그 유형의 정렬 순서를 0부터 다시 매기고
 * 바뀐 행만 한 DB 트랜잭션으로 저장한다.
 *
 * @return 옮겼으면 true. 맨 위·맨 아래이거나 없는 카테고리면 false.
 */
class MoveCategoryUseCase(
    private val categories: CategoryRepository,
    private val clock: Clock,
    private val runner: TransactionRunner,
) {
    suspend operator fun invoke(id: String, direction: MoveDirection): Boolean = runner.inTransaction {
        val all = categories.getCategories()
        val target = all.firstOrNull { it.id == id } ?: return@inTransaction false
        val ordered = all.filter { it.type == target.type }.sortedWith(categoryOrder).toMutableList()
        val from = ordered.indexOf(target)
        val to = if (direction == MoveDirection.UP) from - 1 else from + 1
        if (to !in ordered.indices) return@inTransaction false
        ordered[from] = ordered[to].also { ordered[to] = ordered[from] }
        val now = clock.now()
        ordered.forEachIndexed { index, category ->
            if (category.sortOrder != index) categories.update(category.copy(sortOrder = index, updatedAt = now))
        }
        true
    }
}
