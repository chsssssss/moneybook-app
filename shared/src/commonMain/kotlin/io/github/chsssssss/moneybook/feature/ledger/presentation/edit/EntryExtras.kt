package io.github.chsssssss.moneybook.feature.ledger.presentation.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.chsssssss.moneybook.core.designsystem.component.expandable
import io.github.chsssssss.moneybook.core.designsystem.component.label
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.ExclusionType
import io.github.chsssssss.moneybook.core.model.PerformanceOverride
import io.github.chsssssss.moneybook.feature.yearend.presentation.component.label
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.ic_expand_more
import moneybook.shared.generated.resources.tx_exclude_from_stats
import moneybook.shared.generated.resources.tx_exclude_from_stats_help
import moneybook.shared.generated.resources.tx_extras_card_only
import moneybook.shared.generated.resources.tx_extras_default
import moneybook.shared.generated.resources.tx_extras_excluded
import moneybook.shared.generated.resources.tx_extras_exclusions
import moneybook.shared.generated.resources.tx_extras_reset
import moneybook.shared.generated.resources.tx_memo
import moneybook.shared.generated.resources.tx_performance
import moneybook.shared.generated.resources.tx_performance_auto
import moneybook.shared.generated.resources.tx_performance_exclude
import moneybook.shared.generated.resources.tx_performance_exclusions
import moneybook.shared.generated.resources.tx_performance_exclusions_hint
import moneybook.shared.generated.resources.tx_performance_include
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * 기타 설정 줄을 펼친 내용: 카드 실적(지출만), 수입·지출에서 제외, 메모.
 * 열지 않아도 모두 기본값으로 저장된다. 고른 값은 바로 입력에 반영한다.
 */
@Composable
internal fun EntryExtras(state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    var performanceOpened by rememberSaveable { mutableStateOf(false) }
    if (state.showsPerformance) {
        ExpandableRow(
            label = stringResource(Res.string.tx_performance),
            value = performanceSummary(state) ?: stringResource(PerformanceOverride.AUTO.label),
            isDefault = performanceSummary(state) == null,
            expanded = performanceOpened,
            onToggle = { performanceOpened = !performanceOpened },
        ) { PerformanceOptions(state, onEvent) }
    }
    SwitchRow(
        label = stringResource(Res.string.tx_exclude_from_stats),
        help = stringResource(Res.string.tx_exclude_from_stats_help),
        checked = state.excludedFromStats,
        onCheckedChange = { onEvent(TransactionEditUiEvent.ExcludedFromStatsChanged(it)) },
    )
    OutlinedTextField(
        value = state.memo,
        onValueChange = { onEvent(TransactionEditUiEvent.MemoChanged(it)) },
        label = { Text(stringResource(Res.string.tx_memo)) },
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(top = spacing.sm),
    )
    if (state.hasExtras) {
        TextButton(onClick = { onEvent(TransactionEditUiEvent.ExtrasReset) }) { Text(stringResource(Res.string.tx_extras_reset)) }
    }
}

/** 이름과 지금 값을 보여 주고, 누르면 아래에 선택지를 펼치는 줄. */
@Composable
private fun ExpandableRow(
    label: String,
    value: String,
    isDefault: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = MoneybookTheme.spacing
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().expandable(expanded, onToggle).heightIn(min = ROW_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (isDefault) colors.onSurfaceVariant else colors.primary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
        Icon(
            painterResource(Res.drawable.ic_expand_more),
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.rotate(if (expanded) 180f else 0f),
        )
    }
    if (expanded) {
        Column(Modifier.padding(bottom = spacing.md), verticalArrangement = Arrangement.spacedBy(spacing.xs), content = content)
    }
    HorizontalDivider(color = colors.outlineVariant)
}

/** 카드 지출의 실적 인정 설정(명세 9.4). 제외 항목은 카드 정책이 그 항목을 제외할 때만 효과가 있다. */
@Composable
private fun PerformanceOptions(state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
        PerformanceOverride.entries.forEach { override ->
            FilterChip(
                selected = override == state.performanceOverride,
                onClick = { onEvent(TransactionEditUiEvent.OverrideSelected(override)) },
                label = { Text(stringResource(override.label)) },
            )
        }
    }
    if (state.performanceOverride == PerformanceOverride.AUTO) {
        SectionLabel(stringResource(Res.string.tx_performance_exclusions))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            ExclusionType.entries.forEach { type ->
                FilterChip(
                    selected = type in state.exclusions,
                    onClick = { onEvent(TransactionEditUiEvent.ExclusionToggled(type)) },
                    label = { Text(stringResource(type.label)) },
                )
            }
        }
        Hint(stringResource(Res.string.tx_performance_exclusions_hint))
    }
    if (!state.isPaymentDecided) Hint(stringResource(Res.string.tx_extras_card_only))
}

/** 이름과 설명이 있는 스위치 줄. */
@Composable
internal fun SwitchRow(label: String, help: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val spacing = MoneybookTheme.spacing
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            Text(help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** 카드 실적은 카드 지출에만 쓰인다. 결제수단을 고르기 전에는 미리 정해 둘 수 있게 보여 준다. */
private val TransactionEditUiState.showsPerformance: Boolean
    get() = type == EntryType.EXPENSE && (paidByCard || !isPaymentDecided)

/** 기본값에서 바꾼 기타 설정이 있는지(연말정산은 따로 보여 준다). */
internal val TransactionEditUiState.hasExtras: Boolean
    get() = excludedFromStats || memo.isNotBlank() ||
        (showsPerformance && (performanceOverride != PerformanceOverride.AUTO || exclusions.isNotEmpty()))

/** 바꾼 기타 설정을 " · "로 이은 한 줄. 없으면 '기본값'. */
@Composable
internal fun extrasSummary(state: TransactionEditUiState): String =
    listOfNotNull(
        if (state.showsPerformance) performanceSummary(state) else null,
        if (state.excludedFromStats) stringResource(Res.string.tx_extras_excluded) else null,
        if (state.memo.isNotBlank()) stringResource(Res.string.tx_memo) else null,
    ).joinToString(" · ").ifEmpty { stringResource(Res.string.tx_extras_default) }

/** 카드 실적에서 바꾼 것. 카드 정책대로면 null. */
@Composable
private fun performanceSummary(state: TransactionEditUiState): String? = when {
    state.performanceOverride != PerformanceOverride.AUTO -> stringResource(state.performanceOverride.label)
    state.exclusions.isNotEmpty() -> stringResource(Res.string.tx_extras_exclusions, state.exclusions.size)
    else -> null
}

private val PerformanceOverride.label: StringResource
    get() = when (this) {
        PerformanceOverride.AUTO -> Res.string.tx_performance_auto
        PerformanceOverride.INCLUDE -> Res.string.tx_performance_include
        PerformanceOverride.EXCLUDE -> Res.string.tx_performance_exclude
    }

private val ROW_HEIGHT = 56.dp
