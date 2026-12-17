package io.github.chsssssss.moneybook.feature.card.presentation.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.AmountKind
import io.github.chsssssss.moneybook.core.designsystem.component.AmountText
import io.github.chsssssss.moneybook.core.designsystem.component.ErrorContent
import io.github.chsssssss.moneybook.core.designsystem.component.monthDayLabel
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformance
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformancePolicy
import io.github.chsssssss.moneybook.feature.card.domain.usecase.CardDetail
import io.github.chsssssss.moneybook.feature.card.presentation.component.label
import kotlinx.datetime.number
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_cancel
import moneybook.shared.generated.resources.action_save
import moneybook.shared.generated.resources.card_adjustment_add
import moneybook.shared.generated.resources.card_adjustment_amount
import moneybook.shared.generated.resources.card_adjustment_delete
import moneybook.shared.generated.resources.card_adjustment_error
import moneybook.shared.generated.resources.card_adjustment_memo
import moneybook.shared.generated.resources.card_adjustment_negative
import moneybook.shared.generated.resources.card_adjustments
import moneybook.shared.generated.resources.card_edit
import moneybook.shared.generated.resources.card_error_not_found
import moneybook.shared.generated.resources.card_estimate_notice
import moneybook.shared.generated.resources.card_exclusions
import moneybook.shared.generated.resources.card_exclusions_none
import moneybook.shared.generated.resources.card_month
import moneybook.shared.generated.resources.card_next_month
import moneybook.shared.generated.resources.card_performance_unknown
import moneybook.shared.generated.resources.card_planned
import moneybook.shared.generated.resources.card_policy_edit
import moneybook.shared.generated.resources.card_prev_month
import moneybook.shared.generated.resources.card_stat_adjustment
import moneybook.shared.generated.resources.card_stat_current
import moneybook.shared.generated.resources.card_stat_eligible
import moneybook.shared.generated.resources.card_stat_excluded
import moneybook.shared.generated.resources.card_stat_expected
import moneybook.shared.generated.resources.card_stat_scheduled
import moneybook.shared.generated.resources.card_stat_total
import moneybook.shared.generated.resources.card_stat_unknown
import moneybook.shared.generated.resources.card_tier_achieved
import moneybook.shared.generated.resources.card_tier_not_achieved
import moneybook.shared.generated.resources.card_tier_row
import moneybook.shared.generated.resources.card_tiers
import moneybook.shared.generated.resources.card_transactions
import moneybook.shared.generated.resources.card_transactions_empty
import moneybook.shared.generated.resources.card_tx_payment
import moneybook.shared.generated.resources.card_tx_refund
import moneybook.shared.generated.resources.card_tx_spend
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** 카드 상세(명세 8.4): 월별 실적, 구간 달성, 제외 항목, 수동 보정, 카드 거래·예정 결제. */
@Composable
fun CardDetailScreen(
    cardId: String,
    onEdit: () -> Unit,
    onEditPolicy: () -> Unit,
    onTransactionClick: (transactionId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CardDetailViewModel = koinViewModel { parametersOf(CardDetailArgs(cardId)) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val detail = state.detail
    Box(modifier.fillMaxSize()) {
        when {
            state.isError -> ErrorContent(Modifier.align(Alignment.Center))
            state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            state.notFound || detail == null -> Text(
                stringResource(Res.string.card_error_not_found),
                modifier = Modifier.padding(MoneybookTheme.spacing.lg),
            )
            else -> DetailContent(state, detail, viewModel::onEvent, onEdit, onEditPolicy, onTransactionClick)
        }
    }
    state.adjustmentDraft?.let { AdjustmentDialog(it, viewModel::onEvent) }
}

@Composable
private fun DetailContent(
    state: CardDetailUiState,
    detail: CardDetail,
    onEvent: (CardDetailUiEvent) -> Unit,
    onEdit: () -> Unit,
    onEditPolicy: () -> Unit,
    onTransactionClick: (String) -> Unit,
) {
    val spacing = MoneybookTheme.spacing
    val policy = CardPerformancePolicy.effectiveAt(detail.settings.policies, state.month)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = spacing.xxl)) {
        item(key = "header") {
            Column(Modifier.padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(detail.status.card.name, style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(Res.string.card_estimate_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    OutlinedButton(onClick = onEdit) { Text(stringResource(Res.string.card_edit)) }
                    OutlinedButton(onClick = onEditPolicy) { Text(stringResource(Res.string.card_policy_edit)) }
                }
            }
        }
        item(key = "month") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = spacing.lg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { onEvent(CardDetailUiEvent.PreviousMonth) }) { Text(stringResource(Res.string.card_prev_month)) }
                Text(
                    stringResource(Res.string.card_month, state.month.year, state.month.month.number),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onEvent(CardDetailUiEvent.NextMonth) }) { Text(stringResource(Res.string.card_next_month)) }
            }
        }
        item(key = "stats") { PerformanceStats(detail.selected) }
        item(key = "tiers") { TierSection(detail.selected, policy) }
        item(key = "adjust-header") {
            SectionHeader(stringResource(Res.string.card_adjustments)) {
                TextButton(onClick = { onEvent(CardDetailUiEvent.AddAdjustment) }) {
                    Text(stringResource(Res.string.card_adjustment_add))
                }
            }
        }
        items(detail.settings.adjustments.filter { it.month == state.month }, key = { "adj-${it.id}" }) { adjustment ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = spacing.lg, vertical = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(adjustment.memo, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                AmountText(adjustment.amount, AmountKind.NEUTRAL, signStyle = MoneyFormatter.SignStyle.ALWAYS)
                TextButton(onClick = { onEvent(CardDetailUiEvent.DeleteAdjustment(adjustment.id)) }) {
                    Text(stringResource(Res.string.card_adjustment_delete))
                }
            }
        }
        if (detail.planned.isNotEmpty()) {
            item(key = "planned-header") { SectionHeader(stringResource(Res.string.card_planned)) }
            items(detail.planned, key = { "plan-${it.schedule.id}" }) { planned ->
                TxLine(
                    date = monthDayLabel(planned.schedule.date),
                    title = planned.rule.name,
                    amount = planned.schedule.amount,
                    kind = AmountKind.EXPENSE,
                    scheduled = true,
                )
            }
        }
        item(key = "tx-header") { SectionHeader(stringResource(Res.string.card_transactions)) }
        if (detail.transactions.isEmpty()) {
            item(key = "tx-empty") {
                Text(
                    stringResource(Res.string.card_transactions_empty),
                    modifier = Modifier.padding(horizontal = spacing.lg),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(detail.transactions, key = { "tx-${it.id}" }) { transaction ->
            val (label, kind) = when (transaction) {
                is Transaction.Refund -> stringResource(Res.string.card_tx_refund) to AmountKind.INCOME
                is Transaction.CardPayment -> stringResource(Res.string.card_tx_payment) to AmountKind.NEUTRAL
                else -> stringResource(Res.string.card_tx_spend) to AmountKind.EXPENSE
            }
            TxLine(
                date = monthDayLabel(transaction.date),
                title = transaction.description.ifBlank { label },
                amount = transaction.amount,
                kind = kind,
                modifier = Modifier.clickable { onTransactionClick(transaction.id) },
            )
        }
    }
}

@Composable
private fun PerformanceStats(performance: CardPerformance) {
    val spacing = MoneybookTheme.spacing
    Card(Modifier.fillMaxWidth().padding(horizontal = spacing.lg, vertical = spacing.sm)) {
        Column(Modifier.padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            StatLine(stringResource(Res.string.card_stat_total), performance.totalAmount)
            StatLine(stringResource(Res.string.card_stat_eligible), performance.eligibleAmount)
            StatLine(stringResource(Res.string.card_stat_excluded), performance.excludedAmount)
            StatLine(stringResource(Res.string.card_stat_unknown), performance.unknownAmount)
            StatLine(stringResource(Res.string.card_stat_adjustment), performance.adjustmentAmount)
            StatLine(stringResource(Res.string.card_stat_current), performance.currentAmount)
            StatLine(stringResource(Res.string.card_stat_scheduled), performance.scheduledEligibleAmount)
            StatLine(stringResource(Res.string.card_stat_expected), performance.expectedAmount)
            if (performance.isPolicyUnknown) {
                Text(
                    stringResource(Res.string.card_performance_unknown),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TierSection(performance: CardPerformance, policy: CardPerformancePolicy?) {
    val spacing = MoneybookTheme.spacing
    if (policy == null) return
    Column(Modifier.padding(horizontal = spacing.lg, vertical = spacing.sm), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        SectionLabel(stringResource(Res.string.card_tiers))
        policy.tiers.forEach { tier ->
            val achieved = performance.achievedTier?.let { tier.amount <= it.amount } ?: false
            Text(
                stringResource(Res.string.card_tier_row, MoneyFormatter.format(tier.amount), tier.name) + " · " +
                    stringResource(if (achieved) Res.string.card_tier_achieved else Res.string.card_tier_not_achieved),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        SectionLabel(stringResource(Res.string.card_exclusions))
        Text(
            if (policy.excludedTypes.isEmpty()) {
                stringResource(Res.string.card_exclusions_none)
            } else {
                policy.excludedTypes.sortedBy { it.ordinal }.map { stringResource(it.label) }.joinToString(", ")
            },
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun StatLine(label: String, amount: Long) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        AmountText(amount, AmountKind.NEUTRAL)
    }
}

@Composable
private fun TxLine(
    date: String,
    title: String,
    amount: Long,
    kind: AmountKind,
    modifier: Modifier = Modifier,
    scheduled: Boolean = false,
) {
    val spacing = MoneybookTheme.spacing
    Row(
        modifier.fillMaxWidth().padding(horizontal = spacing.lg, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AmountText(amount, kind, scheduled = scheduled)
    }
}

@Composable
private fun SectionHeader(text: String, action: @Composable () -> Unit = {}) {
    val spacing = MoneybookTheme.spacing
    Row(
        Modifier.fillMaxWidth().padding(start = spacing.lg, end = spacing.sm, top = spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) { SectionLabel(text) }
        action()
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun AdjustmentDialog(draft: AdjustmentDraft, onEvent: (CardDetailUiEvent) -> Unit) {
    AlertDialog(
        onDismissRequest = { onEvent(CardDetailUiEvent.AdjustmentDismissed) },
        title = { Text(stringResource(Res.string.card_adjustment_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm)) {
                OutlinedTextField(
                    value = draft.amountText,
                    onValueChange = { onEvent(CardDetailUiEvent.AdjustmentAmountChanged(it)) },
                    label = { Text(stringResource(Res.string.card_adjustment_amount)) },
                    singleLine = true,
                    isError = draft.isInvalid,
                    supportingText = if (draft.isInvalid) {
                        { Text(stringResource(Res.string.card_adjustment_error)) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Row(
                    Modifier.toggleable(
                        value = draft.isNegative,
                        role = Role.Checkbox,
                        onValueChange = { onEvent(CardDetailUiEvent.AdjustmentNegativeChanged(it)) },
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = draft.isNegative, onCheckedChange = null)
                    Text(stringResource(Res.string.card_adjustment_negative))
                }
                OutlinedTextField(
                    value = draft.memo,
                    onValueChange = { onEvent(CardDetailUiEvent.AdjustmentMemoChanged(it)) },
                    label = { Text(stringResource(Res.string.card_adjustment_memo)) },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onEvent(CardDetailUiEvent.AdjustmentConfirmed) }) { Text(stringResource(Res.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(CardDetailUiEvent.AdjustmentDismissed) }) { Text(stringResource(Res.string.action_cancel)) }
        },
    )
}
