package io.github.chsssssss.moneybook.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.ic_chevron_left
import moneybook.shared.generated.resources.ic_chevron_right
import org.jetbrains.compose.resources.painterResource

/**
 * 상세 화면 맨 위 요약. 카드 없이 흰 바탕에 [label](작은 회색) → [title](굵게) → [content](큰 금액 등) 순서.
 * 탭 화면(자산 순자산 머리글)과 같은 짜임이다.
 */
@Composable
fun DetailHeader(
    title: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val spacing = MoneybookTheme.spacing
    Column(
        modifier.fillMaxWidth().padding(start = spacing.lg, end = spacing.lg, top = spacing.lg, bottom = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        label?.let {
            Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        content()
    }
}

/** 요약 아래 동작 버튼 줄. 버튼은 같은 폭의 연회색 버튼([ActionButton])으로 채운다. */
@Composable
fun ActionButtonRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val spacing = MoneybookTheme.spacing
    Row(
        modifier.fillMaxWidth().padding(horizontal = spacing.lg, vertical = spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        content = content,
    )
}

@Composable
fun RowScope.ActionButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.weight(1f).heightIn(min = ACTION_BUTTON_HEIGHT),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        contentPadding = PaddingValues(horizontal = MoneybookTheme.spacing.xs),
    ) { Text(text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 1) }
}

/** "< 2026년 12월 >" 같은 기간 이동 줄. 가계부 머리글과 같은 꺾쇠 아이콘을 쓴다. */
@Composable
fun PeriodNavigator(
    title: String,
    previousLabel: String,
    nextLabel: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = MoneybookTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        IconButton(onClick = onPrevious) { Icon(painterResource(Res.drawable.ic_chevron_left), previousLabel) }
        Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        IconButton(onClick = onNext) { Icon(painterResource(Res.drawable.ic_chevron_right), nextLabel) }
    }
}

/**
 * 거래·항목 한 줄: 첫 글자 배지 + 제목(굵게)·보조 줄 + 오른쪽 내용(금액 등).
 * 가계부 `TransactionRow`와 같은 모양이라 상세 화면 목록도 같은 느낌을 낸다. 큰 글씨에서는 오른쪽 내용을 아래 줄에 둔다.
 */
@Composable
fun DetailListRow(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    badge: String = title,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val spacing = MoneybookTheme.spacing
    val trailingBelow = isAmountBelowText()
    Row(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        InitialBadge(badge)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            subtitle?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (trailingBelow) trailing()
        }
        if (!trailingBelow) trailing()
    }
}

/** 목록이 비었을 때의 안내 문구. */
@Composable
fun EmptyListText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.fillMaxWidth().padding(horizontal = MoneybookTheme.spacing.lg, vertical = MoneybookTheme.spacing.xl),
    )
}

private val ACTION_BUTTON_HEIGHT = 44.dp
