package io.github.chsssssss.moneybook.feature.ledger.presentation.category

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.CategoryInputError
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.MoveDirection
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveCategoryUseCase
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_cancel
import moneybook.shared.generated.resources.action_ok
import moneybook.shared.generated.resources.action_save
import moneybook.shared.generated.resources.category_add
import moneybook.shared.generated.resources.category_edit
import moneybook.shared.generated.resources.category_error_blank
import moneybook.shared.generated.resources.category_error_duplicate
import moneybook.shared.generated.resources.category_error_too_long
import moneybook.shared.generated.resources.category_last_active_body
import moneybook.shared.generated.resources.category_last_active_title
import moneybook.shared.generated.resources.category_move_down
import moneybook.shared.generated.resources.category_move_up
import moneybook.shared.generated.resources.category_name
import moneybook.shared.generated.resources.entry_type_expense
import moneybook.shared.generated.resources.entry_type_income
import moneybook.shared.generated.resources.ic_add
import moneybook.shared.generated.resources.ic_chevron_left
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** 카테고리 관리: 지출·수입별 목록, 추가·이름 변경, 사용 여부(비활성화), 순서 변경. */
@Composable
fun CategoryManageScreen(
    modifier: Modifier = Modifier,
    viewModel: CategoryManageViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CategoryManageContent(state, viewModel::onEvent, modifier)
}

@Composable
private fun CategoryManageContent(
    state: CategoryManageUiState,
    onEvent: (CategoryManageUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    Box(modifier.fillMaxSize()) {
        if (state.isLoading) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
            return@Box
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = spacing.xxl + spacing.xxl + spacing.xl),
        ) {
            item(key = "types") {
                Row(
                    Modifier.padding(horizontal = spacing.lg, vertical = spacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    listOf(CategoryType.EXPENSE to Res.string.entry_type_expense, CategoryType.INCOME to Res.string.entry_type_income)
                        .forEach { (type, label) ->
                            FilterChip(
                                selected = state.type == type,
                                onClick = { onEvent(CategoryManageUiEvent.TypeSelected(type)) },
                                label = { Text(stringResource(label)) },
                            )
                        }
                }
            }
            itemsIndexed(state.categories, key = { _, it -> it.id }) { index, category ->
                CategoryRow(
                    category = category,
                    canMoveUp = index > 0,
                    canMoveDown = index < state.categories.lastIndex,
                    onEvent = onEvent,
                )
            }
        }
        ExtendedFloatingActionButton(
            onClick = { onEvent(CategoryManageUiEvent.AddClicked) },
            icon = { Icon(painterResource(Res.drawable.ic_add), contentDescription = null) },
            text = { Text(stringResource(Res.string.category_add)) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(spacing.lg),
        )
    }

    state.editor?.let { EditorDialog(it, onEvent) }
    if (state.showLastActiveMessage) {
        AlertDialog(
            onDismissRequest = { onEvent(CategoryManageUiEvent.MessageDismissed) },
            title = { Text(stringResource(Res.string.category_last_active_title)) },
            text = { Text(stringResource(Res.string.category_last_active_body)) },
            confirmButton = {
                TextButton(onClick = { onEvent(CategoryManageUiEvent.MessageDismissed) }) {
                    Text(stringResource(Res.string.action_ok))
                }
            },
        )
    }
}

@Composable
private fun CategoryRow(
    category: Category,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEvent: (CategoryManageUiEvent) -> Unit,
) {
    val spacing = MoneybookTheme.spacing
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onEvent(CategoryManageUiEvent.EditClicked(category.id)) }
            .padding(start = spacing.lg, end = spacing.sm, top = spacing.xs, bottom = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            category.name,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f).alpha(if (category.isActive) 1f else INACTIVE_ALPHA),
        )
        IconButton(onClick = { onEvent(CategoryManageUiEvent.Moved(category.id, MoveDirection.UP)) }, enabled = canMoveUp) {
            Icon(
                painterResource(Res.drawable.ic_chevron_left),
                stringResource(Res.string.category_move_up),
                modifier = Modifier.rotate(90f),
            )
        }
        IconButton(onClick = { onEvent(CategoryManageUiEvent.Moved(category.id, MoveDirection.DOWN)) }, enabled = canMoveDown) {
            Icon(
                painterResource(Res.drawable.ic_chevron_left),
                stringResource(Res.string.category_move_down),
                modifier = Modifier.rotate(-90f),
            )
        }
        Switch(
            checked = category.isActive,
            onCheckedChange = { onEvent(CategoryManageUiEvent.ActiveToggled(category.id, it)) },
        )
    }
}

@Composable
private fun EditorDialog(editor: CategoryEditor, onEvent: (CategoryManageUiEvent) -> Unit) {
    AlertDialog(
        onDismissRequest = { onEvent(CategoryManageUiEvent.EditorDismissed) },
        title = { Text(stringResource(if (editor.categoryId == null) Res.string.category_add else Res.string.category_edit)) },
        text = {
            OutlinedTextField(
                value = editor.name,
                onValueChange = { onEvent(CategoryManageUiEvent.NameChanged(it)) },
                label = { Text(stringResource(Res.string.category_name)) },
                singleLine = true,
                isError = editor.error != null,
                supportingText = editor.error?.let { error -> { Text(error.message()) } },
            )
        },
        confirmButton = {
            TextButton(onClick = { onEvent(CategoryManageUiEvent.EditorSave) }, enabled = !editor.isSaving) {
                Text(stringResource(Res.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(CategoryManageUiEvent.EditorDismissed) }) {
                Text(stringResource(Res.string.action_cancel))
            }
        },
    )
}

@Composable
private fun CategoryInputError.message(): String = when (this) {
    CategoryInputError.NameBlank -> stringResource(Res.string.category_error_blank)
    CategoryInputError.NameTooLong -> stringResource(Res.string.category_error_too_long, SaveCategoryUseCase.MAX_NAME_LENGTH)
    CategoryInputError.DuplicateName -> stringResource(Res.string.category_error_duplicate)
}

private const val INACTIVE_ALPHA = 0.5f
