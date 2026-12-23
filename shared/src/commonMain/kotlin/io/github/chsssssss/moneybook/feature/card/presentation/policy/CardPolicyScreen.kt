package io.github.chsssssss.moneybook.feature.card.presentation.policy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.AmountVisualTransformation
import io.github.chsssssss.moneybook.core.designsystem.component.ChoiceRow
import io.github.chsssssss.moneybook.core.designsystem.component.FormSectionLabel
import io.github.chsssssss.moneybook.core.designsystem.component.PeriodNavigator
import io.github.chsssssss.moneybook.core.designsystem.component.PrimaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.clearFocusOnTap
import io.github.chsssssss.moneybook.core.designsystem.component.label
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.ExclusionType
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceBasis
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformancePolicyError
import io.github.chsssssss.moneybook.feature.card.domain.model.RefundMonthRule
import io.github.chsssssss.moneybook.feature.card.presentation.component.label
import kotlinx.datetime.number
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_save
import moneybook.shared.generated.resources.card_error_not_found
import moneybook.shared.generated.resources.card_exclusions
import moneybook.shared.generated.resources.card_month
import moneybook.shared.generated.resources.card_next_month
import moneybook.shared.generated.resources.card_policy_basis
import moneybook.shared.generated.resources.card_policy_effective_from
import moneybook.shared.generated.resources.card_policy_error_amount
import moneybook.shared.generated.resources.card_policy_error_no_tiers
import moneybook.shared.generated.resources.card_policy_error_order
import moneybook.shared.generated.resources.card_policy_help
import moneybook.shared.generated.resources.card_policy_refund
import moneybook.shared.generated.resources.card_policy_tier_add
import moneybook.shared.generated.resources.card_policy_tier_amount
import moneybook.shared.generated.resources.card_policy_tier_default_name
import moneybook.shared.generated.resources.card_policy_tier_name
import moneybook.shared.generated.resources.card_policy_tier_remove
import moneybook.shared.generated.resources.card_policy_tiers
import moneybook.shared.generated.resources.card_prev_month
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** 카드 실적 정책 입력(ACCOUNTING_RULES 5.4). 사용자가 카드사 안내를 보고 직접 넣는다. */
@Composable
fun CardPolicyScreen(
    cardId: String,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CardPolicyViewModel = koinViewModel { parametersOf(CardPolicyArgs(cardId)) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    val defaultNames = (1..state.tiers.size).associateWith { stringResource(Res.string.card_policy_tier_default_name, it) }
    CardPolicyContent(
        state = state,
        onEvent = viewModel::onEvent,
        onSave = { viewModel.onEvent(CardPolicyUiEvent.Save { index -> defaultNames[index] ?: index.toString() }) },
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardPolicyContent(
    state: CardPolicyUiState,
    onEvent: (CardPolicyUiEvent) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    if (state.notFound) {
        Text(stringResource(Res.string.card_error_not_found), modifier = modifier.padding(spacing.lg))
        return
    }
    if (state.isLoading) return
    Column(
        modifier = modifier.fillMaxSize().imePadding().clearFocusOnTap().verticalScroll(rememberScrollState()).padding(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Text(
            stringResource(Res.string.card_policy_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SectionLabel(stringResource(Res.string.card_policy_effective_from))
        PeriodNavigator(
            title = stringResource(Res.string.card_month, state.effectiveFrom.year, state.effectiveFrom.month.number),
            previousLabel = stringResource(Res.string.card_prev_month),
            nextLabel = stringResource(Res.string.card_next_month),
            onPrevious = { onEvent(CardPolicyUiEvent.PreviousMonth) },
            onNext = { onEvent(CardPolicyUiEvent.NextMonth) },
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium),
        )

        SectionLabel(stringResource(Res.string.card_policy_basis))
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            PerformanceBasis.entries.forEach { basis ->
                RadioRow(stringResource(basis.label), state.basis == basis) { onEvent(CardPolicyUiEvent.BasisSelected(basis)) }
            }
        }

        SectionLabel(stringResource(Res.string.card_policy_tiers))
        state.tiers.forEachIndexed { index, tier ->
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    shape = MaterialTheme.shapes.medium,
                    value = tier.amountText,
                    onValueChange = { onEvent(CardPolicyUiEvent.TierAmountChanged(index, it)) },
                    label = { Text(stringResource(Res.string.card_policy_tier_amount, index + 1)) },
                    singleLine = true,
                    visualTransformation = AmountVisualTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    shape = MaterialTheme.shapes.medium,
                    value = tier.name,
                    onValueChange = { onEvent(CardPolicyUiEvent.TierNameChanged(index, it)) },
                    label = { Text(stringResource(Res.string.card_policy_tier_name)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            if (state.tiers.size > 1) {
                TextButton(onClick = { onEvent(CardPolicyUiEvent.RemoveTier(index)) }) {
                    Text(stringResource(Res.string.card_policy_tier_remove))
                }
            }
        }
        TextButton(onClick = { onEvent(CardPolicyUiEvent.AddTier) }) { Text(stringResource(Res.string.card_policy_tier_add)) }
        state.error?.let {
            Text(it.message(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        SectionLabel(stringResource(Res.string.card_exclusions))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            ExclusionType.entries.forEach { type ->
                FilterChip(
                    selected = type in state.excluded,
                    onClick = { onEvent(CardPolicyUiEvent.ExclusionToggled(type)) },
                    label = { Text(stringResource(type.label)) },
                )
            }
        }

        SectionLabel(stringResource(Res.string.card_policy_refund))
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            RefundMonthRule.entries.forEach { rule ->
                RadioRow(stringResource(rule.label), state.refundMonthRule == rule) { onEvent(CardPolicyUiEvent.RefundRuleSelected(rule)) }
            }
        }

        Spacer(Modifier.height(spacing.sm))
        PrimaryActionButton(text = stringResource(Res.string.action_save), onClick = onSave, enabled = !state.isSaving)
    }
}

@Composable
private fun RadioRow(text: String, selected: Boolean, onClick: () -> Unit) {
    ChoiceRow(text = text, selected = selected, onClick = onClick)
}

@Composable
private fun SectionLabel(text: String) {
    FormSectionLabel(text)
}

@Composable
private fun PerformancePolicyError.message(): String = when (this) {
    PerformancePolicyError.NoTiers -> stringResource(Res.string.card_policy_error_no_tiers)
    PerformancePolicyError.TierAmountNotPositive -> stringResource(Res.string.card_policy_error_amount)
    PerformancePolicyError.TierAmountsNotAscending -> stringResource(Res.string.card_policy_error_order)
}
