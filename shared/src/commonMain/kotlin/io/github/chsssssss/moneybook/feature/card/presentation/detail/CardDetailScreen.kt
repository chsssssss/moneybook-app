package io.github.chsssssss.moneybook.feature.card.presentation.detail

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import moneybook.shared.generated.resources.card_stat_spent
import org.jetbrains.compose.resources.painterResource
import io.github.chsssssss.moneybook.core.navigation.TopBarActions
import io.github.chsssssss.moneybook.core.designsystem.component.ConfirmDialog
import moneybook.shared.generated.resources.ic_delete
import moneybook.shared.generated.resources.action_delete
import moneybook.shared.generated.resources.card_delete_confirm_title
import moneybook.shared.generated.resources.card_delete_confirm_body
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.ActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.ActionButtonRow
import io.github.chsssssss.moneybook.core.designsystem.component.AmountKind
import io.github.chsssssss.moneybook.core.designsystem.component.AmountText
import io.github.chsssssss.moneybook.core.designsystem.component.AmountVisualTransformation
import io.github.chsssssss.moneybook.core.designsystem.component.DetailHeader
import io.github.chsssssss.moneybook.core.designsystem.component.DetailListRow
import io.github.chsssssss.moneybook.core.designsystem.component.EmptyListText
import io.github.chsssssss.moneybook.core.designsystem.component.ErrorContent
import io.github.chsssssss.moneybook.core.designsystem.component.PeriodNavigator
import io.github.chsssssss.moneybook.core.designsystem.component.SectionBand
import io.github.chsssssss.moneybook.core.designsystem.component.SectionTitle
import io.github.chsssssss.moneybook.core.designsystem.component.label
import io.github.chsssssss.moneybook.core.designsystem.component.isAmountBelowText
import io.github.chsssssss.moneybook.core.designsystem.component.monthDayLabel
import io.github.chsssssss.moneybook.core.designsystem.theme.AmountTextStyles
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformance
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformancePolicy
import io.github.chsssssss.moneybook.feature.card.domain.usecase.CardDetail
import io.github.chsssssss.moneybook.feature.card.presentation.component.CardAutoPaymentLine
import io.github.chsssssss.moneybook.feature.card.presentation.component.CardBillingLines
import io.github.chsssssss.moneybook.feature.card.presentation.component.CardUnpaidLine
import io.github.chsssssss.moneybook.feature.card.presentation.component.LockedPerformanceCard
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
import moneybook.shared.generated.resources.card_adjustments_empty
import moneybook.shared.generated.resources.card_edit
import moneybook.shared.generated.resources.card_error_not_found
import moneybook.shared.generated.resources.card_estimate_notice
import moneybook.shared.generated.resources.card_exclusions
import moneybook.shared.generated.resources.card_exclusions_none
import moneybook.shared.generated.resources.card_month
import moneybook.shared.generated.resources.card_next_month
import moneybook.shared.generated.resources.card_pay
import moneybook.shared.generated.resources.card_performance_unknown
import moneybook.shared.generated.resources.card_planned
import moneybook.shared.generated.resources.card_policy_change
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
import moneybook.shared.generated.resources.card_tier_reached
import moneybook.shared.generated.resources.card_tier_row
import moneybook.shared.generated.resources.card_tiers
import moneybook.shared.generated.resources.card_transactions
import moneybook.shared.generated.resources.card_transactions_empty
import moneybook.shared.generated.resources.card_tx_payment
import moneybook.shared.generated.resources.card_tx_refund
import moneybook.shared.generated.resources.card_tx_spend
import moneybook.shared.generated.resources.ledger_excluded_tag
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** 카드 상세(명세 8.4): 월별 실적, 구간 달성, 제외 항목, 수동 보정, 카드 거래·예정 결제. */
@Composable
fun CardDetailScreen(
    cardId: String,
    onEdit: () -> Unit,
    onEditPolicy: () -> Unit,
    onPay: () -> Unit,
    onTransactionClick: (transactionId: String) -> Unit,
    onDone: () -> Unit = {},
    modifier: Modifier = Modifier,
    /** 탑바에 삭제 버튼을 올릴 때 쓰는 화면 키(내비게이션 키). null이면 탑바 버튼 없음. */
    topBarKey: Any? = null,
    /** 실적이 잠겨 있으면 실적·보정 대신 예시를 보인다. 카드 거래와 대금 상환은 그대로다. */
    isPaidLocked: Boolean = false,
    onOpenUnlock: () -> Unit = {},
    viewModel: CardDetailViewModel = koinViewModel { parametersOf(CardDetailArgs(cardId)) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val detail = state.detail
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    var confirmDeactivate by rememberSaveable { mutableStateOf(false) }
    // 삭제는 탑바 휴지통으로. 카드는 지우지 않고 '사용 안 함'으로 바꾼다(과거 거래 보존).
    if (topBarKey != null && detail != null && detail.status.card.isActive) {
        TopBarActions(owner = topBarKey) {
            IconButton(onClick = { confirmDeactivate = true }) {
                Icon(painterResource(Res.drawable.ic_delete), contentDescription = stringResource(Res.string.action_delete))
            }
        }
    }
    if (confirmDeactivate) {
        ConfirmDialog(
            title = stringResource(Res.string.card_delete_confirm_title),
            body = stringResource(Res.string.card_delete_confirm_body),
            confirmLabel = stringResource(Res.string.action_delete),
            dismissLabel = stringResource(Res.string.action_cancel),
            destructive = true,
            onConfirm = {
                confirmDeactivate = false
                viewModel.onEvent(CardDetailUiEvent.Deactivate)
            },
            onDismiss = { confirmDeactivate = false },
        )
    }
    Box(modifier.fillMaxSize()) {
        when {
            state.isError -> ErrorContent(Modifier.align(Alignment.Center))
            state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            state.notFound || detail == null -> Text(
                stringResource(Res.string.card_error_not_found),
                modifier = Modifier.padding(MoneybookTheme.spacing.lg),
            )
            else -> DetailContent(
                state = state,
                detail = detail,
                isPaidLocked = isPaidLocked,
                onEvent = viewModel::onEvent,
                onEdit = onEdit,
                onEditPolicy = onEditPolicy,
                onPay = onPay,
                onTransactionClick = onTransactionClick,
                onOpenUnlock = onOpenUnlock,
            )
        }
    }
    state.adjustmentDraft?.let { AdjustmentDialog(it, viewModel::onEvent) }
}

@Composable
private fun DetailContent(
    state: CardDetailUiState,
    detail: CardDetail,
    isPaidLocked: Boolean,
    onEvent: (CardDetailUiEvent) -> Unit,
    onEdit: () -> Unit,
    onEditPolicy: () -> Unit,
    onPay: () -> Unit,
    onTransactionClick: (String) -> Unit,
    onOpenUnlock: () -> Unit,
) {
    val spacing = MoneybookTheme.spacing
    val policy = CardPerformancePolicy.effectiveAt(detail.settings.policies, state.month)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = spacing.xxl)) {
        item(key = "header") {
            DetailHeader(title = detail.status.card.name) {
                if (isPaidLocked) {
                    CardUnpaidLine(detail.status)
                } else {
                    CardBillingLines(detail.status)
                    Text(
                        stringResource(Res.string.card_estimate_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                CardAutoPaymentLine(detail.status.card)
            }
        }
        item(key = "actions") {
            ActionButtonRow {
                ActionButton(stringResource(Res.string.card_edit), onEdit)
                // 정책이 이미 있으면(직접 입력 또는 카탈로그) '수정', 없으면 '입력'.
                if (!isPaidLocked) {
                    ActionButton(
                        stringResource(if (detail.settings.policies.isEmpty()) Res.string.card_policy_edit else Res.string.card_policy_change),
                        onEditPolicy,
                    )
                }
            }
        }
        if (detail.status.card.kind == CardKind.CREDIT && detail.status.card.isActive) {
            item(key = "pay") {
                ActionButtonRow { ActionButton(stringResource(Res.string.card_pay), onPay) }
            }
        }
        item(key = "month") {
            Column {
                SectionBand(Modifier.padding(top = spacing.sm))
                PeriodNavigator(
                    title = stringResource(Res.string.card_month, state.month.year, state.month.month.number),
                    previousLabel = stringResource(Res.string.card_prev_month),
                    nextLabel = stringResource(Res.string.card_next_month),
                    onPrevious = { onEvent(CardDetailUiEvent.PreviousMonth) },
                    onNext = { onEvent(CardDetailUiEvent.NextMonth) },
                    modifier = Modifier.padding(vertical = spacing.xs),
                )
            }
        }
        if (isPaidLocked) {
            item(key = "locked-example") {
                LockedPerformanceCard(onOpenUnlock, Modifier.padding(horizontal = spacing.lg, vertical = spacing.sm))
            }
        } else {
            performanceSection(state, detail, policy, onEvent)
        }
        if (detail.planned.isNotEmpty()) {
            item(key = "planned-header") {
                Column {
                    SectionBand(Modifier.padding(top = spacing.sm))
                    SectionTitle(stringResource(Res.string.card_planned))
                }
            }
            items(detail.planned, key = { "plan-${it.schedule.id}" }) { planned ->
                DetailListRow(title = planned.rule.name, subtitle = monthDayLabel(planned.schedule.date)) {
                    AmountText(planned.schedule.amount, AmountKind.EXPENSE, scheduled = true)
                }
            }
        }
        item(key = "tx-header") {
            Column {
                SectionBand(Modifier.padding(top = spacing.sm))
                SectionTitle(stringResource(Res.string.card_transactions))
            }
        }
        if (detail.transactions.isEmpty()) {
            item(key = "tx-empty") { EmptyListText(stringResource(Res.string.card_transactions_empty)) }
        }
        items(detail.transactions, key = { "tx-${it.id}" }) { transaction ->
            CardTransactionRow(transaction, state.categoryNames, onTransactionClick)
        }
    }
}

/** 이번 달 실적, 구간, 수동 보정. */
private fun LazyListScope.performanceSection(
    state: CardDetailUiState,
    detail: CardDetail,
    policy: CardPerformancePolicy?,
    onEvent: (CardDetailUiEvent) -> Unit,
) {
    item(key = "stats") { PerformanceStats(detail.selected) }
    if (policy != null) {
        item(key = "tiers") { TierSection(detail.selected, policy) }
    }
    item(key = "adjust-header") {
        Column {
            SectionBand(Modifier.padding(top = MoneybookTheme.spacing.sm))
            SectionTitle(stringResource(Res.string.card_adjustments)) {
                TextButton(onClick = { onEvent(CardDetailUiEvent.AddAdjustment) }) {
                    Text(stringResource(Res.string.card_adjustment_add))
                }
            }
        }
    }
    val adjustments = detail.settings.adjustments.filter { it.month == state.month }
    if (adjustments.isEmpty()) {
        item(key = "adj-empty") { EmptyListText(stringResource(Res.string.card_adjustments_empty)) }
    }
    items(adjustments, key = { "adj-${it.id}" }) { adjustment ->
        val spacing = MoneybookTheme.spacing
        Row(
            Modifier.fillMaxWidth().padding(start = spacing.lg, end = spacing.sm, top = spacing.xxs, bottom = spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val amountBelow = isAmountBelowText()
            Column(Modifier.weight(1f)) {
                Text(adjustment.memo, style = MaterialTheme.typography.bodyLarge)
                if (amountBelow) AmountText(adjustment.amount, AmountKind.NEUTRAL, signStyle = MoneyFormatter.SignStyle.ALWAYS)
            }
            if (!amountBelow) AmountText(adjustment.amount, AmountKind.NEUTRAL, signStyle = MoneyFormatter.SignStyle.ALWAYS)
            TextButton(onClick = { onEvent(CardDetailUiEvent.DeleteAdjustment(adjustment.id)) }) {
                Text(stringResource(Res.string.card_adjustment_delete))
            }
        }
    }
}

/** 이번 달 실적: 현재 실적을 크게, 나머지 내역은 회색 묶음 안에. */
@Composable
private fun PerformanceStats(performance: CardPerformance) {
    val spacing = MoneybookTheme.spacing
    Column(
        Modifier.fillMaxWidth().padding(horizontal = spacing.lg, vertical = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            Text(
                stringResource(if (performance.isSpendingOnly) Res.string.card_stat_spent else Res.string.card_stat_current),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AmountText(if (performance.isSpendingOnly) performance.totalAmount else performance.currentAmount, AmountKind.NEUTRAL, style = AmountTextStyles.large)
            performance.achievedTier?.let {
                Text(
                    stringResource(Res.string.card_tier_reached, it.name),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (performance.isSpendingOnly) return@Column
        Column(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large)
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            StatLine(stringResource(Res.string.card_stat_total), performance.totalAmount)
            StatLine(stringResource(Res.string.card_stat_eligible), performance.eligibleAmount)
            StatLine(stringResource(Res.string.card_stat_excluded), performance.excludedAmount)
            StatLine(stringResource(Res.string.card_stat_unknown), performance.unknownAmount)
            StatLine(stringResource(Res.string.card_stat_adjustment), performance.adjustmentAmount)
            StatLine(stringResource(Res.string.card_stat_scheduled), performance.scheduledEligibleAmount)
            StatLine(stringResource(Res.string.card_stat_expected), performance.expectedAmount)
        }
        if (performance.isPolicyUnknown) {
            Text(
                stringResource(Res.string.card_performance_unknown),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 실적 구간(달성 여부 표시)과 제외 항목. */
@Composable
private fun TierSection(performance: CardPerformance, policy: CardPerformancePolicy) {
    val spacing = MoneybookTheme.spacing
    Column {
        SectionTitle(stringResource(Res.string.card_tiers))
        policy.tiers.forEach { tier ->
            val achieved = performance.achievedTier?.let { tier.amount <= it.amount } ?: false
            Row(
                Modifier.fillMaxWidth().padding(horizontal = spacing.lg, vertical = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(Res.string.card_tier_row, MoneyFormatter.format(tier.amount), tier.name),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                StatusPill(
                    stringResource(if (achieved) Res.string.card_tier_achieved else Res.string.card_tier_not_achieved),
                    highlighted = achieved,
                )
            }
        }
        SectionTitle(stringResource(Res.string.card_exclusions))
        Text(
            if (policy.excludedTypes.isEmpty()) {
                stringResource(Res.string.card_exclusions_none)
            } else {
                policy.excludedTypes.sortedBy { it.ordinal }.map { stringResource(it.label) }.joinToString(", ")
            },
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.xs),
        )
    }
}

@Composable
private fun StatusPill(text: String, highlighted: Boolean) {
    val colors = MaterialTheme.colorScheme
    Text(
        text,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = if (highlighted) colors.primary else colors.onSurfaceVariant,
        modifier = Modifier
            .background(if (highlighted) colors.primaryContainer else colors.surfaceContainer, CircleShape)
            .padding(horizontal = MoneybookTheme.spacing.sm, vertical = MoneybookTheme.spacing.xxs),
    )
}

@Composable
private fun StatLine(label: String, amount: Long) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AmountText(amount, AmountKind.NEUTRAL)
    }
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
                    visualTransformation = AmountVisualTransformation,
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

/**
 * 카드 거래 한 줄. 제목은 내용, 없으면 카테고리 이름(대금 상환은 고정 문구).
 * 금액 부호는 가계부 목록과 같게: 사용 −, 환불 +, 대금 상환은 부호 없음.
 */
@Composable
private fun CardTransactionRow(transaction: Transaction, categoryNames: Map<String, String>, onClick: (String) -> Unit) {
    val categoryName = when (transaction) {
        is Transaction.Expense -> categoryNames[transaction.categoryId]
        is Transaction.Refund -> categoryNames[transaction.categoryId]
        else -> null
    }
    val label = when (transaction) {
        is Transaction.Refund -> stringResource(Res.string.card_tx_refund)
        is Transaction.CardPayment -> stringResource(Res.string.card_tx_payment)
        else -> categoryName ?: stringResource(Res.string.card_tx_spend)
    }
    val title = transaction.description.ifBlank { label }
    val subtitle = listOfNotNull(
        monthDayLabel(transaction.date),
        stringResource(Res.string.ledger_excluded_tag).takeIf { transaction.excludedFromStats },
        categoryName.takeIf { transaction.description.isNotBlank() },
    ).joinToString(" · ")
    DetailListRow(title = title, subtitle = subtitle, badge = label, onClick = { onClick(transaction.id) }) {
        when (transaction) {
            is Transaction.Refund -> AmountText(transaction.amount, AmountKind.INCOME, signStyle = MoneyFormatter.SignStyle.ALWAYS)
            is Transaction.CardPayment -> AmountText(transaction.amount, AmountKind.NEUTRAL)
            else -> AmountText(-transaction.amount, AmountKind.EXPENSE, signStyle = MoneyFormatter.SignStyle.ALWAYS)
        }
    }
}
