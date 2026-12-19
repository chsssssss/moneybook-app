package io.github.chsssssss.moneybook.feature.ledger.presentation.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.CategoryIcon
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.CategoryInputError
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveCategoryUseCase
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_cancel
import moneybook.shared.generated.resources.action_save
import moneybook.shared.generated.resources.category_add
import moneybook.shared.generated.resources.category_edit
import moneybook.shared.generated.resources.category_error_blank
import moneybook.shared.generated.resources.category_error_duplicate
import moneybook.shared.generated.resources.category_error_too_long
import moneybook.shared.generated.resources.category_icon
import moneybook.shared.generated.resources.category_name
import moneybook.shared.generated.resources.ic_cat_celebration
import moneybook.shared.generated.resources.ic_cat_checkroom
import moneybook.shared.generated.resources.ic_cat_child_care
import moneybook.shared.generated.resources.ic_cat_directions_bus
import moneybook.shared.generated.resources.ic_cat_favorite
import moneybook.shared.generated.resources.ic_cat_fitness_center
import moneybook.shared.generated.resources.ic_cat_flight
import moneybook.shared.generated.resources.ic_cat_home
import moneybook.shared.generated.resources.ic_cat_local_bar
import moneybook.shared.generated.resources.ic_cat_local_cafe
import moneybook.shared.generated.resources.ic_cat_local_gas_station
import moneybook.shared.generated.resources.ic_cat_local_hospital
import moneybook.shared.generated.resources.ic_cat_local_taxi
import moneybook.shared.generated.resources.ic_cat_menu_book
import moneybook.shared.generated.resources.ic_cat_more_horiz
import moneybook.shared.generated.resources.ic_cat_movie
import moneybook.shared.generated.resources.ic_cat_music_note
import moneybook.shared.generated.resources.ic_cat_payments
import moneybook.shared.generated.resources.ic_cat_pets
import moneybook.shared.generated.resources.ic_cat_receipt_long
import moneybook.shared.generated.resources.ic_cat_redeem
import moneybook.shared.generated.resources.ic_cat_restaurant
import moneybook.shared.generated.resources.ic_cat_savings
import moneybook.shared.generated.resources.ic_cat_school
import moneybook.shared.generated.resources.ic_cat_shield
import moneybook.shared.generated.resources.ic_cat_shopping_bag
import moneybook.shared.generated.resources.ic_cat_shopping_basket
import moneybook.shared.generated.resources.ic_cat_smartphone
import moneybook.shared.generated.resources.ic_cat_spa
import moneybook.shared.generated.resources.ic_cat_sports_esports
import moneybook.shared.generated.resources.ic_cat_wallet
import moneybook.shared.generated.resources.ic_cat_work
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** 아이콘 그림(Material Symbols Outlined, Apache 2.0). 키와 그림의 짝은 여기서만 정한다. */
val CategoryIcon.drawable: DrawableResource
    get() = when (this) {
        CategoryIcon.RESTAURANT -> Res.drawable.ic_cat_restaurant
        CategoryIcon.CAFE -> Res.drawable.ic_cat_local_cafe
        CategoryIcon.BUS -> Res.drawable.ic_cat_directions_bus
        CategoryIcon.TAXI -> Res.drawable.ic_cat_local_taxi
        CategoryIcon.GAS -> Res.drawable.ic_cat_local_gas_station
        CategoryIcon.HOME -> Res.drawable.ic_cat_home
        CategoryIcon.PHONE -> Res.drawable.ic_cat_smartphone
        CategoryIcon.BASKET -> Res.drawable.ic_cat_shopping_basket
        CategoryIcon.SHOPPING -> Res.drawable.ic_cat_shopping_bag
        CategoryIcon.CLOTHES -> Res.drawable.ic_cat_checkroom
        CategoryIcon.BEAUTY -> Res.drawable.ic_cat_spa
        CategoryIcon.HOSPITAL -> Res.drawable.ic_cat_local_hospital
        CategoryIcon.FITNESS -> Res.drawable.ic_cat_fitness_center
        CategoryIcon.MOVIE -> Res.drawable.ic_cat_movie
        CategoryIcon.GAME -> Res.drawable.ic_cat_sports_esports
        CategoryIcon.MUSIC -> Res.drawable.ic_cat_music_note
        CategoryIcon.BOOK -> Res.drawable.ic_cat_menu_book
        CategoryIcon.SCHOOL -> Res.drawable.ic_cat_school
        CategoryIcon.TRAVEL -> Res.drawable.ic_cat_flight
        CategoryIcon.BAR -> Res.drawable.ic_cat_local_bar
        CategoryIcon.GIFT -> Res.drawable.ic_cat_redeem
        CategoryIcon.CELEBRATION -> Res.drawable.ic_cat_celebration
        CategoryIcon.HEART -> Res.drawable.ic_cat_favorite
        CategoryIcon.PET -> Res.drawable.ic_cat_pets
        CategoryIcon.CHILD -> Res.drawable.ic_cat_child_care
        CategoryIcon.SHIELD -> Res.drawable.ic_cat_shield
        CategoryIcon.RECEIPT -> Res.drawable.ic_cat_receipt_long
        CategoryIcon.SALARY -> Res.drawable.ic_cat_payments
        CategoryIcon.WORK -> Res.drawable.ic_cat_work
        CategoryIcon.WALLET -> Res.drawable.ic_cat_wallet
        CategoryIcon.SAVINGS -> Res.drawable.ic_cat_savings
        CategoryIcon.MORE -> Res.drawable.ic_cat_more_horiz
    }

/**
 * 카테고리 표시: 아이콘이 있으면 아이콘, 없으면 이름 첫 글자. 장식이라 접근성 읽기는 옆의 이름이 대신한다.
 */
@Composable
fun CategoryBadge(
    name: String,
    icon: CategoryIcon?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    shape: Shape = CircleShape,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Box(modifier.size(size).background(containerColor, shape), contentAlignment = Alignment.Center) {
        if (icon != null) {
            Icon(painterResource(icon.drawable), contentDescription = null, tint = contentColor, modifier = Modifier.size(size * ICON_RATIO))
        } else {
            Text(
                name.take(1),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
            )
        }
    }
}

/**
 * 카테고리 추가·수정 대화상자: 이름 칸과 아이콘 고르기. 저장 결과 처리는 부른 쪽이 한다.
 *
 * @param isNew 새 카테고리면 제목이 '카테고리 추가', 아니면 '카테고리 수정'
 */
@Composable
fun CategoryEditorDialog(
    isNew: Boolean,
    name: String,
    icon: CategoryIcon?,
    error: CategoryInputError?,
    isSaving: Boolean,
    onNameChange: (String) -> Unit,
    onIconChange: (CategoryIcon) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = MoneybookTheme.spacing
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (isNew) Res.string.category_add else Res.string.category_edit)) },
        text = {
            // 키보드가 올라와 높이가 줄면 아이콘 격자가 겹치지 않고 스크롤되게 한다.
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    label = { Text(stringResource(Res.string.category_name)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    isError = error != null,
                    supportingText = error?.let { e -> { Text(e.message()) } },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(Res.string.category_icon),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CategoryIconGrid(selected = icon, onSelect = onIconChange)
            }
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = !isSaving) { Text(stringResource(Res.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        },
    )
}

/** 아이콘 고르기 격자. 고른 아이콘은 연한 포인트 색과 테두리. */
@Composable
private fun CategoryIconGrid(selected: CategoryIcon?, onSelect: (CategoryIcon) -> Unit) {
    val spacing = MoneybookTheme.spacing
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        CategoryIcon.entries.chunked(ICON_COLUMNS).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                row.forEach { icon ->
                    val isSelected = icon == selected
                    val shape = MaterialTheme.shapes.small
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(shape)
                            .background(if (isSelected) colors.primaryContainer else colors.surfaceContainer, shape)
                            .then(if (isSelected) Modifier.border(SELECTED_BORDER, colors.primary, shape) else Modifier)
                            .clickable(role = Role.RadioButton) { onSelect(icon) }
                            .semantics { this.selected = isSelected },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(icon.drawable),
                            contentDescription = null,
                            tint = if (isSelected) colors.primary else colors.onSurfaceVariant,
                        )
                    }
                }
                repeat(ICON_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun CategoryInputError.message(): String = when (this) {
    CategoryInputError.NameBlank -> stringResource(Res.string.category_error_blank)
    CategoryInputError.NameTooLong -> stringResource(Res.string.category_error_too_long, SaveCategoryUseCase.MAX_NAME_LENGTH)
    CategoryInputError.DuplicateName -> stringResource(Res.string.category_error_duplicate)
}

private const val ICON_RATIO = 0.55f
private const val ICON_COLUMNS = 6
private val SELECTED_BORDER = 1.5.dp
