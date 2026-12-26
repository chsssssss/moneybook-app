package io.github.chsssssss.moneybook.feature.ledger.presentation.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.chsssssss.moneybook.core.designsystem.component.PrimaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.RowChevron
import io.github.chsssssss.moneybook.core.designsystem.component.SecondaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.label
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.ExclusionType
import io.github.chsssssss.moneybook.core.model.PerformanceOverride
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.feature.yearend.presentation.component.label
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_done
import moneybook.shared.generated.resources.ic_expand_more
import moneybook.shared.generated.resources.title_year_end_tax
import moneybook.shared.generated.resources.tx_exclude_from_stats
import moneybook.shared.generated.resources.tx_exclude_from_stats_help
import moneybook.shared.generated.resources.tx_extras
import moneybook.shared.generated.resources.tx_extras_card_only
import moneybook.shared.generated.resources.tx_extras_default
import moneybook.shared.generated.resources.tx_extras_excluded
import moneybook.shared.generated.resources.tx_extras_exclusions
import moneybook.shared.generated.resources.tx_extras_help
import moneybook.shared.generated.resources.tx_extras_reset
import moneybook.shared.generated.resources.tx_extras_tax
import moneybook.shared.generated.resources.tx_memo
import moneybook.shared.generated.resources.tx_performance
import moneybook.shared.generated.resources.tx_performance_auto
import moneybook.shared.generated.resources.tx_performance_exclude
import moneybook.shared.generated.resources.tx_performance_exclusions
import moneybook.shared.generated.resources.tx_performance_exclusions_hint
import moneybook.shared.generated.resources.tx_performance_include
import moneybook.shared.generated.resources.tx_tax_always
import moneybook.shared.generated.resources.tx_tax_always_help
import moneybook.shared.generated.resources.tx_tax_auto
import moneybook.shared.generated.resources.tx_tax_culture
import moneybook.shared.generated.resources.tx_tax_culture_help
import moneybook.shared.generated.resources.tx_tax_exclude_help
import moneybook.shared.generated.resources.tx_tax_general
import moneybook.shared.generated.resources.tx_tax_general_help
import moneybook.shared.generated.resources.tx_tax_help
import moneybook.shared.generated.resources.tx_tax_lease_loan_help
import moneybook.shared.generated.resources.tx_tax_market_help
import moneybook.shared.generated.resources.tx_tax_more
import moneybook.shared.generated.resources.tx_tax_question
import moneybook.shared.generated.resources.tx_tax_rent_help
import moneybook.shared.generated.resources.tx_tax_transport
import moneybook.shared.generated.resources.tx_tax_transport_help
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * 기타 설정 창: 연말정산, 카드 실적(지출만), 수입·지출에서 제외, 메모.
 * 열지 않아도 모두 기본값으로 저장된다. 연말정산은 누르면 창 안의 다음 화면에서 고르고, 카드 실적은 펼쳐서 고른다. 고른 값은 바로 입력에 반영한다.
 */
@Composable
internal fun EntryExtrasDialog(state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit, onDismiss: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    val isExpense = state.type == EntryType.EXPENSE
    var performanceOpened by rememberSaveable { mutableStateOf(false) }
    var showsTax by rememberSaveable { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceBright) {
            Column(Modifier.fillMaxWidth().padding(spacing.xl)) {
                if (showsTax) {
                    TaxPurposePage(state, onEvent, onDone = { showsTax = false })
                    return@Column
                }
                Text(stringResource(Res.string.tx_extras), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                Hint(stringResource(Res.string.tx_extras_help))
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    if (isExpense) {
                        TaxRow(taxSummary(state), isDefault = state.taxPurpose == state.defaultTaxPurpose) { showsTax = true }
                    }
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
                }
                Row(Modifier.padding(top = spacing.lg), horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    SecondaryActionButton(
                        stringResource(Res.string.tx_extras_reset),
                        onClick = { onEvent(TransactionEditUiEvent.ExtrasReset) },
                        enabled = state.hasExtras,
                        modifier = Modifier.weight(1f).heightIn(min = BUTTON_HEIGHT),
                    )
                    PrimaryActionButton(stringResource(Res.string.action_done), onClick = onDismiss, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** 연말정산 종류를 보여 주고, 누르면 고르는 화면으로 바꾸는 줄. */
@Composable
private fun TaxRow(value: String, isDefault: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = ROW_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm),
    ) {
        Text(stringResource(Res.string.title_year_end_tax), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (isDefault) colors.onSurfaceVariant else colors.primary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
        RowChevron()
    }
    HorizontalDivider(color = colors.outlineVariant)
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
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onToggle).heightIn(min = ROW_HEIGHT),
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

/**
 * 연말정산 화면: 카드 종류가 아니라 무엇에 쓴 돈인지만 묻는다. 신용·체크 구분은 결제수단으로 안다.
 * 드물게 쓰는 월세·전세대출·빼기는 접어 둔다.
 */
@Composable
private fun ColumnScope.TaxPurposePage(state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit, onDone: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    var showsMore by rememberSaveable { mutableStateOf(state.taxPurpose in MORE_PURPOSES) }
    SectionLabel(stringResource(Res.string.title_year_end_tax))
    Text(
        stringResource(Res.string.tx_tax_question),
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        modifier = Modifier.padding(bottom = spacing.md),
    )
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            (if (showsMore) MAIN_PURPOSES + MORE_PURPOSES else MAIN_PURPOSES).forEach { purpose ->
                PurposeRow(purpose, selected = purpose == state.taxPurpose) { onEvent(TransactionEditUiEvent.TaxTreatmentSelected(purpose)) }
            }
        }
        if (!showsMore) TextButton(onClick = { showsMore = true }) { Text(stringResource(Res.string.tx_tax_more)) }
        val category = state.categories.firstOrNull { it.id == state.categoryId }?.name
        if (state.canLinkTaxToCategory && category != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = state.linksTaxToCategory,
                        role = Role.Checkbox,
                        onValueChange = { onEvent(TransactionEditUiEvent.LinkTaxToCategoryChanged(it)) },
                    )
                    .padding(vertical = spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Checkbox(checked = state.linksTaxToCategory, onCheckedChange = null)
                Column {
                    Text(stringResource(Res.string.tx_tax_always, category), style = MaterialTheme.typography.bodyLarge)
                    Hint(stringResource(Res.string.tx_tax_always_help))
                }
            }
        } else {
            Hint(stringResource(Res.string.tx_tax_help))
        }
    }
    PrimaryActionButton(stringResource(Res.string.action_done), onClick = onDone, modifier = Modifier.padding(top = spacing.lg))
}

@Composable
private fun PurposeRow(purpose: TaxTreatment, selected: Boolean, onClick: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) colors.primaryContainer else Color.Transparent)
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = ROW_HEIGHT)
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        RadioButton(selected = selected, onClick = null)
        Column {
            Text(stringResource(purpose.purposeLabel), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            Hint(stringResource(purpose.purposeHelp))
        }
    }
}

private val MAIN_PURPOSES =
    listOf(TaxTreatment.GENERAL, TaxTreatment.PUBLIC_TRANSPORT, TaxTreatment.CULTURE, TaxTreatment.TRADITIONAL_MARKET)
private val MORE_PURPOSES = listOf(TaxTreatment.MONTHLY_RENT, TaxTreatment.LEASE_LOAN, TaxTreatment.EXCLUDE)

private val TaxTreatment.purposeLabel: StringResource
    get() = when (this) {
        TaxTreatment.AUTO, TaxTreatment.GENERAL -> Res.string.tx_tax_general
        TaxTreatment.PUBLIC_TRANSPORT -> Res.string.tx_tax_transport
        TaxTreatment.CULTURE -> Res.string.tx_tax_culture
        TaxTreatment.TRADITIONAL_MARKET, TaxTreatment.MONTHLY_RENT, TaxTreatment.LEASE_LOAN, TaxTreatment.EXCLUDE -> label()
    }

private val TaxTreatment.purposeHelp: StringResource
    get() = when (this) {
        TaxTreatment.AUTO, TaxTreatment.GENERAL -> Res.string.tx_tax_general_help
        TaxTreatment.PUBLIC_TRANSPORT -> Res.string.tx_tax_transport_help
        TaxTreatment.CULTURE -> Res.string.tx_tax_culture_help
        TaxTreatment.TRADITIONAL_MARKET -> Res.string.tx_tax_market_help
        TaxTreatment.MONTHLY_RENT -> Res.string.tx_tax_rent_help
        TaxTreatment.LEASE_LOAN -> Res.string.tx_tax_lease_loan_help
        TaxTreatment.EXCLUDE -> Res.string.tx_tax_exclude_help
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

/** 기본값에서 바꾼 기타 설정이 있는지. */
internal val TransactionEditUiState.hasExtras: Boolean
    get() = excludedFromStats || memo.isNotBlank() ||
        (type == EntryType.EXPENSE && taxPurpose != defaultTaxPurpose) ||
        (showsPerformance && (performanceOverride != PerformanceOverride.AUTO || exclusions.isNotEmpty()))

/** 바꾼 기타 설정을 " · "로 이은 한 줄. 없으면 '기본값'. */
@Composable
internal fun extrasSummary(state: TransactionEditUiState): String {
    val showsTax = state.type == EntryType.EXPENSE && (state.taxPurpose != TaxTreatment.GENERAL || state.taxPurpose != state.defaultTaxPurpose)
    return listOfNotNull(
        if (showsTax) stringResource(Res.string.tx_extras_tax, taxSummary(state)) else null,
        if (state.showsPerformance) performanceSummary(state) else null,
        if (state.excludedFromStats) stringResource(Res.string.tx_extras_excluded) else null,
        if (state.memo.isNotBlank()) stringResource(Res.string.tx_memo) else null,
    ).joinToString(" · ").ifEmpty { stringResource(Res.string.tx_extras_default) }
}

/** 무엇에 쓴 돈으로 보는지. 카테고리 연결로 정해졌으면 '자동'이라고 붙인다. */
@Composable
private fun taxSummary(state: TransactionEditUiState): String {
    val name = stringResource(state.taxPurpose.purposeLabel)
    val isLinked = state.taxPurpose == state.defaultTaxPurpose && state.taxPurpose != TaxTreatment.GENERAL
    return if (isLinked) stringResource(Res.string.tx_tax_auto, name) else name
}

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
private val BUTTON_HEIGHT = 56.dp
