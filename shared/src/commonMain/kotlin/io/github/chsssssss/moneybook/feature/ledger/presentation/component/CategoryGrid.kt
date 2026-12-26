package io.github.chsssssss.moneybook.feature.ledger.presentation.component


import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.core.model.CategoryIcon
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.ic_add
import moneybook.shared.generated.resources.tx_category_add
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** 카테고리를 네 칸씩 보여 주고 하나를 고른다. [onAdd]가 있으면 끝에 '+ 추가' 칸을 둔다. */
@Composable
fun CategoryGrid(
    categories: List<Category>,
    selectedId: String?,
    onSelect: (categoryId: String) -> Unit,
    modifier: Modifier = Modifier,
    onAdd: (() -> Unit)? = null,
) {
    val spacing = MoneybookTheme.spacing
    // FlowRow의 fillMaxWidth(비율)는 줄에 남은 폭 기준이라 열 수가 줄어든다. 줄마다 Row + weight로 같은 폭을 준다.
    Column(modifier, verticalArrangement = Arrangement.spacedBy(spacing.md)) {
        // 마지막 칸(null)은 '+ 추가'.
        val tiles: List<Category?> = categories + if (onAdd != null) listOf(null) else emptyList()
        tiles.chunked(CATEGORY_COLUMNS).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { category ->
                    if (category != null) {
                        CategoryTile(
                            name = category.name,
                            icon = category.icon,
                            selected = category.id == selectedId,
                            onClick = { onSelect(category.id) },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        AddCategoryTile(
                            onClick = { onAdd?.invoke() },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                repeat(CATEGORY_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** 카테고리 목록 끝의 '+ 추가' 칸. 누르면 이름·아이콘 입력 창을 연다. */
@Composable
private fun AddCategoryTile(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = MoneybookTheme.spacing
    val shape = MaterialTheme.shapes.medium
    val label = stringResource(Res.string.tx_category_add)
    Column(
        modifier
            .clip(shape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(vertical = spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Box(
            Modifier
                .size(CATEGORY_ICON_SIZE)
                .border(SELECTED_BORDER / 2, MaterialTheme.colorScheme.outlineVariant, shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(Res.drawable.ic_add), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** 카테고리 한 칸: 아이콘(없으면 첫 글자)을 담은 둥근 네모 + 이름. 고르면 연한 포인트 색과 테두리. */
@Composable
private fun CategoryTile(name: String, icon: CategoryIcon?, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = MoneybookTheme.spacing
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier
            .clip(shape)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        CategoryBadge(
            name = name,
            icon = icon,
            size = CATEGORY_ICON_SIZE,
            shape = shape,
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
            contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = if (selected) Modifier.border(SELECTED_BORDER, MaterialTheme.colorScheme.primary, shape) else Modifier,
        )
        Text(
            name,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val CATEGORY_ICON_SIZE = 48.dp
private val SELECTED_BORDER = 2.dp
private const val CATEGORY_COLUMNS = 4
