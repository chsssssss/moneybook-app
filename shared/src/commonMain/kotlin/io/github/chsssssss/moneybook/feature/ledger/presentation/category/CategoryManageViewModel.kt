package io.github.chsssssss.moneybook.feature.ledger.presentation.category

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.core.model.CategoryIcon
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.CategoryInput
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.CategoryInputError
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.MoveCategoryUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.MoveDirection
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveCategoriesUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveCategoryResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveCategoryUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SetCategoryActiveResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SetCategoryActiveUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 이름·아이콘 입력 대화상자. [categoryId]가 null이면 새 카테고리. */
data class CategoryEditor(
    val categoryId: String?,
    val name: String,
    val icon: CategoryIcon? = null,
    val error: CategoryInputError? = null,
    val isSaving: Boolean = false,
)

data class CategoryManageUiState(
    val isLoading: Boolean = true,
    val type: CategoryType = CategoryType.EXPENSE,
    /** 선택한 유형의 카테고리(정렬 순서, 비활성 포함). */
    val categories: List<Category> = emptyList(),
    val editor: CategoryEditor? = null,
    val showLastActiveMessage: Boolean = false,
)

sealed interface CategoryManageUiEvent {
    data class TypeSelected(val type: CategoryType) : CategoryManageUiEvent
    data object AddClicked : CategoryManageUiEvent
    data class EditClicked(val categoryId: String) : CategoryManageUiEvent
    data class NameChanged(val name: String) : CategoryManageUiEvent
    data class IconChanged(val icon: CategoryIcon) : CategoryManageUiEvent
    data object EditorSave : CategoryManageUiEvent
    data object EditorDismissed : CategoryManageUiEvent
    data class ActiveToggled(val categoryId: String, val active: Boolean) : CategoryManageUiEvent
    data class Moved(val categoryId: String, val direction: MoveDirection) : CategoryManageUiEvent
    data object MessageDismissed : CategoryManageUiEvent
}

private data class LocalState(
    val type: CategoryType = CategoryType.EXPENSE,
    val editor: CategoryEditor? = null,
    val showLastActiveMessage: Boolean = false,
)

class CategoryManageViewModel(
    observeCategories: ObserveCategoriesUseCase,
    private val saveCategory: SaveCategoryUseCase,
    private val setCategoryActive: SetCategoryActiveUseCase,
    private val moveCategory: MoveCategoryUseCase,
) : ViewModel() {

    private val local = MutableStateFlow(LocalState())

    val uiState: StateFlow<CategoryManageUiState> =
        combine(observeCategories(), local) { all, local ->
            CategoryManageUiState(
                isLoading = false,
                type = local.type,
                categories = all.filter { it.type == local.type },
                editor = local.editor,
                showLastActiveMessage = local.showLastActiveMessage,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoryManageUiState())

    fun onEvent(event: CategoryManageUiEvent) {
        when (event) {
            is CategoryManageUiEvent.TypeSelected -> local.update { it.copy(type = event.type) }
            CategoryManageUiEvent.AddClicked -> local.update { it.copy(editor = CategoryEditor(categoryId = null, name = "")) }
            is CategoryManageUiEvent.EditClicked -> {
                val category = uiState.value.categories.firstOrNull { it.id == event.categoryId } ?: return
                local.update { it.copy(editor = CategoryEditor(category.id, category.name, category.icon)) }
            }
            is CategoryManageUiEvent.NameChanged ->
                local.update { it.copy(editor = it.editor?.copy(name = event.name, error = null)) }
            is CategoryManageUiEvent.IconChanged -> local.update { it.copy(editor = it.editor?.copy(icon = event.icon)) }
            CategoryManageUiEvent.EditorSave -> save()
            CategoryManageUiEvent.EditorDismissed -> local.update { it.copy(editor = null) }
            is CategoryManageUiEvent.ActiveToggled -> viewModelScope.launch {
                if (setCategoryActive(event.categoryId, event.active) == SetCategoryActiveResult.LastActive) {
                    local.update { it.copy(showLastActiveMessage = true) }
                }
            }
            is CategoryManageUiEvent.Moved -> viewModelScope.launch { moveCategory(event.categoryId, event.direction) }
            CategoryManageUiEvent.MessageDismissed -> local.update { it.copy(showLastActiveMessage = false) }
        }
    }

    private fun save() {
        val state = local.value
        val editor = state.editor ?: return
        if (editor.isSaving) return
        local.update { it.copy(editor = editor.copy(isSaving = true)) }
        viewModelScope.launch {
            val result = saveCategory(CategoryInput(editor.categoryId, editor.name, state.type, editor.icon))
            local.update {
                when (result) {
                    is SaveCategoryResult.Saved, SaveCategoryResult.NotFound -> it.copy(editor = null)
                    is SaveCategoryResult.Invalid -> it.copy(editor = editor.copy(error = result.error, isSaving = false))
                }
            }
        }
    }
}
