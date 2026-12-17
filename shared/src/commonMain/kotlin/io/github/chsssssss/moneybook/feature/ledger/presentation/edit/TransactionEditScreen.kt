package io.github.chsssssss.moneybook.feature.ledger.presentation.edit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.datetime.UtcDateMillis
import io.github.chsssssss.moneybook.core.designsystem.component.NumberKeypad
import io.github.chsssssss.moneybook.core.designsystem.component.fullDateLabel
import io.github.chsssssss.moneybook.core.designsystem.component.label
import io.github.chsssssss.moneybook.core.designsystem.theme.AmountTextStyles
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.model.ExclusionType
import io.github.chsssssss.moneybook.core.model.PerformanceOverride
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionFormField
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_cancel
import moneybook.shared.generated.resources.action_copy
import moneybook.shared.generated.resources.action_delete
import moneybook.shared.generated.resources.action_ok
import moneybook.shared.generated.resources.action_save
import moneybook.shared.generated.resources.entry_type_expense
import moneybook.shared.generated.resources.entry_type_income
import moneybook.shared.generated.resources.entry_type_refund
import moneybook.shared.generated.resources.entry_type_transfer
import moneybook.shared.generated.resources.ledger_balance_adjustment
import moneybook.shared.generated.resources.tx_account
import moneybook.shared.generated.resources.tx_account_expense
import moneybook.shared.generated.resources.tx_account_from
import moneybook.shared.generated.resources.tx_account_income
import moneybook.shared.generated.resources.tx_account_to
import moneybook.shared.generated.resources.tx_amount
import moneybook.shared.generated.resources.tx_category
import moneybook.shared.generated.resources.tx_date
import moneybook.shared.generated.resources.tx_delete_blocked_body
import moneybook.shared.generated.resources.tx_delete_blocked_title
import moneybook.shared.generated.resources.tx_delete_confirm_body
import moneybook.shared.generated.resources.tx_delete_confirm_title
import moneybook.shared.generated.resources.tx_description
import moneybook.shared.generated.resources.tx_error_account
import moneybook.shared.generated.resources.tx_error_amount
import moneybook.shared.generated.resources.tx_error_below_refunds
import moneybook.shared.generated.resources.tx_error_blocked_by_refunds
import moneybook.shared.generated.resources.tx_error_card
import moneybook.shared.generated.resources.tx_error_category
import moneybook.shared.generated.resources.tx_error_refund_before_original
import moneybook.shared.generated.resources.tx_error_refund_exceeds
import moneybook.shared.generated.resources.tx_error_refund_mismatch
import moneybook.shared.generated.resources.tx_error_refund_not_expense
import moneybook.shared.generated.resources.tx_error_refund_original
import moneybook.shared.generated.resources.tx_error_same_accounts
import moneybook.shared.generated.resources.tx_memo
import moneybook.shared.generated.resources.tx_missing_account
import moneybook.shared.generated.resources.tx_missing_amount
import moneybook.shared.generated.resources.tx_missing_category
import moneybook.shared.generated.resources.tx_missing_to_account
import moneybook.shared.generated.resources.tx_no_accounts
import moneybook.shared.generated.resources.tx_not_found
import moneybook.shared.generated.resources.tx_card_chip
import moneybook.shared.generated.resources.tx_payment_cards
import moneybook.shared.generated.resources.tx_performance
import moneybook.shared.generated.resources.tx_performance_auto
import moneybook.shared.generated.resources.tx_performance_exclude
import moneybook.shared.generated.resources.tx_performance_exclusions
import moneybook.shared.generated.resources.tx_performance_exclusions_hint
import moneybook.shared.generated.resources.tx_performance_include
import moneybook.shared.generated.resources.tx_recent
import moneybook.shared.generated.resources.tx_refund_action
import moneybook.shared.generated.resources.tx_refund_original
import moneybook.shared.generated.resources.tx_refundable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * 거래 입력·수정·복사·환불 등록 화면.
 *
 * 지출 기본 흐름: 키패드로 금액 → 카테고리 → 저장(계좌는 최근 사용 계좌가 미리 선택됨).
 */
@Composable
fun TransactionEditScreen(
    args: TransactionEditArgs,
    onDone: () -> Unit,
    onCopy: (transactionId: String) -> Unit,
    onRefund: (transactionId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TransactionEditViewModel = koinViewModel { parametersOf(args) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    TransactionEditContent(
        state = state,
        onEvent = viewModel::onEvent,
        onCopy = { args.transactionId?.let(onCopy) },
        onRefund = { args.transactionId?.let(onRefund) },
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransactionEditContent(
    state: TransactionEditUiState,
    onEvent: (TransactionEditUiEvent) -> Unit,
    onCopy: () -> Unit,
    onRefund: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    if (state.notFound) {
        Text(stringResource(Res.string.tx_not_found), modifier = modifier.padding(spacing.lg))
        return
    }
    if (state.isLoading) return

    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    Column(modifier.fillMaxSize().imePadding()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.lg, vertical = spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            TypeTabs(state, onEvent)
            AmountField(state, onEvent)

            state.refundOriginal?.let { original ->
                Text(
                    stringResource(
                        Res.string.tx_refund_original,
                        fullDateLabel(original.date),
                        MoneyFormatter.format(original.amount),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            state.refundableAmount?.let {
                Text(
                    stringResource(Res.string.tx_refundable, MoneyFormatter.format(it)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            LabeledRow(stringResource(Res.string.tx_date)) {
                TextButton(onClick = { showDatePicker = true }, enabled = !state.isReadOnly) {
                    Text(state.date?.let { fullDateLabel(it) }.orEmpty())
                }
            }

            if (state.type != EntryType.REFUND) {
                AccountChooser(
                    label = stringResource(accountLabel(state.type)),
                    state = state,
                    selectedId = state.accountId.takeUnless { state.paidByCard },
                    enabled = !state.isReadOnly,
                    error = (TransactionFormField.ACCOUNT in state.missing).thenRes(Res.string.tx_missing_account),
                    onSelect = { onEvent(TransactionEditUiEvent.AccountSelected(it)) },
                )
                if (state.type == EntryType.EXPENSE && state.cards.isNotEmpty()) {
                    CardChooser(state, onEvent)
                }
                if (state.paidByCard) PerformanceSection(state, onEvent)
            }
            if (state.type == EntryType.TRANSFER) {
                AccountChooser(
                    label = stringResource(Res.string.tx_account_to),
                    state = state,
                    selectedId = state.toAccountId,
                    enabled = true,
                    error = (TransactionFormField.TO_ACCOUNT in state.missing).thenRes(Res.string.tx_missing_to_account),
                    onSelect = { onEvent(TransactionEditUiEvent.ToAccountSelected(it)) },
                )
            }
            if (state.type == EntryType.EXPENSE || state.type == EntryType.INCOME) {
                CategoryChooser(state, onEvent)
            }

            OutlinedTextField(
                value = state.description,
                onValueChange = { onEvent(TransactionEditUiEvent.DescriptionChanged(it)) },
                label = { Text(stringResource(Res.string.tx_description)) },
                singleLine = true,
                readOnly = state.isReadOnly,
                modifier = Modifier.fillMaxWidth().hideKeypadOnFocus(onEvent),
            )
            OutlinedTextField(
                value = state.memo,
                onValueChange = { onEvent(TransactionEditUiEvent.MemoChanged(it)) },
                label = { Text(stringResource(Res.string.tx_memo)) },
                readOnly = state.isReadOnly,
                modifier = Modifier.fillMaxWidth().hideKeypadOnFocus(onEvent),
            )

            state.errors.map { it.message() }.distinct().forEach { ErrorText(it) }

            if (!state.isReadOnly) {
                Button(
                    onClick = { onEvent(TransactionEditUiEvent.Save) },
                    enabled = !state.isSaving,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(Res.string.action_save)) }
            }

            if (state.isEdit) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    if (!state.isReadOnly) {
                        OutlinedButton(onClick = onCopy) { Text(stringResource(Res.string.action_copy)) }
                    }
                    if (state.type == EntryType.EXPENSE) {
                        OutlinedButton(onClick = onRefund) { Text(stringResource(Res.string.tx_refund_action)) }
                    }
                    OutlinedButton(onClick = { confirmDelete = true }) { Text(stringResource(Res.string.action_delete)) }
                }
            }
        }

        if (state.keypadVisible && !state.isReadOnly) {
            NumberKeypad(
                onDigits = { onEvent(TransactionEditUiEvent.Digits(it)) },
                onBackspace = { onEvent(TransactionEditUiEvent.Backspace) },
                onDone = { onEvent(TransactionEditUiEvent.KeypadDone) },
            )
        }
    }

    if (showDatePicker) {
        DateDialog(
            initial = state.date,
            onDismiss = { showDatePicker = false },
            onConfirm = {
                showDatePicker = false
                onEvent(TransactionEditUiEvent.DateSelected(it))
            },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(Res.string.tx_delete_confirm_title)) },
            text = { Text(stringResource(Res.string.tx_delete_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onEvent(TransactionEditUiEvent.Delete)
                }) { Text(stringResource(Res.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(Res.string.action_cancel)) }
            },
        )
    }
    state.deleteBlockedByRefunds?.let { refunded ->
        AlertDialog(
            onDismissRequest = { onEvent(TransactionEditUiEvent.DeleteBlockedDismissed) },
            title = { Text(stringResource(Res.string.tx_delete_blocked_title)) },
            text = { Text(stringResource(Res.string.tx_delete_blocked_body, MoneyFormatter.format(refunded))) },
            confirmButton = {
                TextButton(onClick = { onEvent(TransactionEditUiEvent.DeleteBlockedDismissed) }) {
                    Text(stringResource(Res.string.action_ok))
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypeTabs(state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit) {
    val types = if (state.type in TransactionEditUiState.TAB_TYPES) TransactionEditUiState.TAB_TYPES else listOf(state.type)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm)) {
        types.forEach { type ->
            FilterChip(
                selected = state.type == type,
                onClick = { onEvent(TransactionEditUiEvent.TypeSelected(type)) },
                enabled = state.canChangeType || state.type == type,
                label = { Text(stringResource(type.label)) },
            )
        }
    }
}

@Composable
private fun AmountField(state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit) {
    val missing = TransactionFormField.AMOUNT in state.missing
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = !state.isReadOnly) { onEvent(TransactionEditUiEvent.AmountClicked) }
            .padding(vertical = MoneybookTheme.spacing.sm),
    ) {
        Text(
            stringResource(Res.string.tx_amount),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // 잔액 보정은 방향을 부호로 보여 준다(금액 자체는 양수로 저장).
        val shown = if (state.adjustmentDirection == AdjustmentDirection.DECREASE) -state.amount else state.amount
        Text(
            MoneyFormatter.format(
                shown,
                if (state.adjustmentDirection != null) MoneyFormatter.SignStyle.ALWAYS else MoneyFormatter.SignStyle.NEGATIVE_ONLY,
            ),
            style = AmountTextStyles.large,
            color = if (state.keypadVisible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        HorizontalDivider(
            color = if (missing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
        )
        if (missing) ErrorText(stringResource(Res.string.tx_missing_amount))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountChooser(
    label: String,
    state: TransactionEditUiState,
    selectedId: String?,
    enabled: Boolean,
    error: StringResource?,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.xs)) {
        SectionLabel(label)
        if (state.accounts.isEmpty()) {
            Hint(stringResource(Res.string.tx_no_accounts))
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm)) {
                state.accounts.forEach { account ->
                    FilterChip(
                        selected = account.id == selectedId,
                        onClick = { onSelect(account.id) },
                        enabled = enabled,
                        label = { Text(account.name) },
                    )
                }
            }
        }
        error?.let { ErrorText(stringResource(it)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardChooser(state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.xs)) {
        Hint(stringResource(Res.string.tx_payment_cards))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm)) {
            state.cards.forEach { card ->
                FilterChip(
                    selected = card.id == state.cardId,
                    onClick = { onEvent(TransactionEditUiEvent.CardSelected(card.id)) },
                    label = { Text(stringResource(Res.string.tx_card_chip, card.name, stringResource(card.kind.label))) },
                )
            }
        }
    }
}

/** 카드 지출의 실적 인정 설정(명세 9.4). 제외 항목은 카드 정책이 그 항목을 제외할 때만 효과가 있다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PerformanceSection(state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        SectionLabel(stringResource(Res.string.tx_performance))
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
            Hint(stringResource(Res.string.tx_performance_exclusions))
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
    }
}

private val PerformanceOverride.label: StringResource
    get() = when (this) {
        PerformanceOverride.AUTO -> Res.string.tx_performance_auto
        PerformanceOverride.INCLUDE -> Res.string.tx_performance_include
        PerformanceOverride.EXCLUDE -> Res.string.tx_performance_exclude
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryChooser(state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    val recent = state.recentCategoryIds.mapNotNull { id -> state.categories.firstOrNull { it.id == id } }
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        SectionLabel(stringResource(Res.string.tx_category))
        if (recent.isNotEmpty()) {
            Hint(stringResource(Res.string.tx_recent))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                recent.forEach { category ->
                    FilterChip(
                        selected = category.id == state.categoryId,
                        onClick = { onEvent(TransactionEditUiEvent.CategorySelected(category.id)) },
                        label = { Text(category.name) },
                    )
                }
            }
            HorizontalDivider(Modifier.padding(vertical = spacing.xs))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            state.categories.forEach { category ->
                FilterChip(
                    selected = category.id == state.categoryId,
                    onClick = { onEvent(TransactionEditUiEvent.CategorySelected(category.id)) },
                    label = { Text(category.name) },
                )
            }
        }
        if (TransactionFormField.CATEGORY in state.missing) ErrorText(stringResource(Res.string.tx_missing_category))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(
    initial: kotlinx.datetime.LocalDate?,
    onDismiss: () -> Unit,
    onConfirm: (kotlinx.datetime.LocalDate) -> Unit,
) {
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initial?.let(UtcDateMillis::fromDate))
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                pickerState.selectedDateMillis?.let { onConfirm(UtcDateMillis.toDate(it)) } ?: onDismiss()
            }) { Text(stringResource(Res.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
    ) {
        DatePicker(state = pickerState)
    }
}

@Composable
private fun LabeledRow(label: String, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SectionLabel(label, Modifier.weight(1f))
        content()
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = modifier)
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ErrorText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

private fun Modifier.hideKeypadOnFocus(onEvent: (TransactionEditUiEvent) -> Unit): Modifier =
    onFocusChanged { if (it.isFocused) onEvent(TransactionEditUiEvent.KeypadDone) }

private fun Boolean.thenRes(res: StringResource): StringResource? = if (this) res else null

private fun accountLabel(type: EntryType): StringResource = when (type) {
    EntryType.EXPENSE -> Res.string.tx_account_expense
    EntryType.INCOME -> Res.string.tx_account_income
    EntryType.TRANSFER -> Res.string.tx_account_from
    EntryType.REFUND -> Res.string.tx_account_expense
    EntryType.ADJUSTMENT -> Res.string.tx_account
}

val EntryType.label: StringResource
    get() = when (this) {
        EntryType.EXPENSE -> Res.string.entry_type_expense
        EntryType.INCOME -> Res.string.entry_type_income
        EntryType.TRANSFER -> Res.string.entry_type_transfer
        EntryType.REFUND -> Res.string.entry_type_refund
        EntryType.ADJUSTMENT -> Res.string.ledger_balance_adjustment
    }

@Composable
private fun TransactionValidationError.message(): String = when (this) {
    TransactionValidationError.AmountNotPositive -> stringResource(Res.string.tx_error_amount)
    is TransactionValidationError.AccountNotFound,
    is TransactionValidationError.AccountInactive,
    -> stringResource(Res.string.tx_error_account)
    TransactionValidationError.SameTransferAccounts -> stringResource(Res.string.tx_error_same_accounts)
    is TransactionValidationError.CategoryNotFound,
    is TransactionValidationError.CategoryInactive,
    is TransactionValidationError.CategoryTypeMismatch,
    -> stringResource(Res.string.tx_error_category)
    is TransactionValidationError.CardNotFound,
    is TransactionValidationError.CardInactive,
    is TransactionValidationError.CardKindMismatch,
    -> stringResource(Res.string.tx_error_card)
    TransactionValidationError.RefundOriginalNotFound -> stringResource(Res.string.tx_error_refund_original)
    TransactionValidationError.RefundTargetNotExpense -> stringResource(Res.string.tx_error_refund_not_expense)
    TransactionValidationError.RefundBeforeOriginal -> stringResource(Res.string.tx_error_refund_before_original)
    TransactionValidationError.RefundMismatchWithOriginal -> stringResource(Res.string.tx_error_refund_mismatch)
    is TransactionValidationError.RefundExceedsOriginal ->
        stringResource(Res.string.tx_error_refund_exceeds, MoneyFormatter.format(refundableAmount))
    is TransactionValidationError.AmountBelowRefunds ->
        stringResource(Res.string.tx_error_below_refunds, MoneyFormatter.format(refundedAmount))
    TransactionValidationError.ChangeBlockedByRefunds -> stringResource(Res.string.tx_error_blocked_by_refunds)
}
