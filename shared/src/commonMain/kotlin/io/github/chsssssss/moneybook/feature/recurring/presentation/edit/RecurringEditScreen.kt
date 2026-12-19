package io.github.chsssssss.moneybook.feature.recurring.presentation.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.datetime.UtcDateMillis
import io.github.chsssssss.moneybook.core.designsystem.component.AmountVisualTransformation
import io.github.chsssssss.moneybook.core.designsystem.component.FormSectionLabel
import io.github.chsssssss.moneybook.core.designsystem.component.NoticeBox
import io.github.chsssssss.moneybook.core.designsystem.component.PrimaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.SecondaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.clearFocusOnTap
import io.github.chsssssss.moneybook.core.designsystem.component.fullDateLabel
import io.github.chsssssss.moneybook.core.designsystem.component.label
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrencePatternError
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RuleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.RecurringRuleError
import io.github.chsssssss.moneybook.feature.recurring.presentation.component.label
import kotlinx.datetime.LocalDate
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_cancel
import moneybook.shared.generated.resources.action_ok
import moneybook.shared.generated.resources.action_save
import moneybook.shared.generated.resources.entry_type_expense
import moneybook.shared.generated.resources.entry_type_income
import moneybook.shared.generated.resources.entry_type_transfer
import moneybook.shared.generated.resources.recurring_amount
import moneybook.shared.generated.resources.recurring_amount_expected
import moneybook.shared.generated.resources.recurring_anchor_help
import moneybook.shared.generated.resources.recurring_auto_confirm
import moneybook.shared.generated.resources.recurring_auto_confirm_help
import moneybook.shared.generated.resources.recurring_clear
import moneybook.shared.generated.resources.recurring_end
import moneybook.shared.generated.resources.recurring_end_confirm_body
import moneybook.shared.generated.resources.recurring_end_confirm_title
import moneybook.shared.generated.resources.recurring_end_date
import moneybook.shared.generated.resources.recurring_ended_notice
import moneybook.shared.generated.resources.recurring_error_change_before_settled
import moneybook.shared.generated.resources.recurring_error_end_before_start
import moneybook.shared.generated.resources.recurring_error_interval
import moneybook.shared.generated.resources.recurring_error_name_blank
import moneybook.shared.generated.resources.recurring_error_name_too_long
import moneybook.shared.generated.resources.recurring_error_rule_ended
import moneybook.shared.generated.resources.recurring_frequency
import moneybook.shared.generated.resources.recurring_interval
import moneybook.shared.generated.resources.recurring_kind
import moneybook.shared.generated.resources.recurring_name
import moneybook.shared.generated.resources.recurring_no_end
import moneybook.shared.generated.resources.recurring_not_found
import moneybook.shared.generated.resources.recurring_pause
import moneybook.shared.generated.resources.recurring_paused_notice
import moneybook.shared.generated.resources.recurring_resume
import moneybook.shared.generated.resources.recurring_split_notice
import moneybook.shared.generated.resources.recurring_start_date
import moneybook.shared.generated.resources.recurring_trial_end
import moneybook.shared.generated.resources.recurring_type
import moneybook.shared.generated.resources.recurring_variable_amount
import moneybook.shared.generated.resources.recurring_variable_amount_help
import moneybook.shared.generated.resources.tx_account_expense
import moneybook.shared.generated.resources.tx_account_from
import moneybook.shared.generated.resources.tx_account_income
import moneybook.shared.generated.resources.tx_account_to
import moneybook.shared.generated.resources.tx_card_chip
import moneybook.shared.generated.resources.tx_category
import moneybook.shared.generated.resources.tx_error_account
import moneybook.shared.generated.resources.tx_error_amount
import moneybook.shared.generated.resources.tx_error_card
import moneybook.shared.generated.resources.tx_error_category
import moneybook.shared.generated.resources.tx_error_same_accounts
import moneybook.shared.generated.resources.tx_memo
import moneybook.shared.generated.resources.tx_missing_account
import moneybook.shared.generated.resources.tx_missing_amount
import moneybook.shared.generated.resources.tx_missing_category
import moneybook.shared.generated.resources.tx_missing_to_account
import moneybook.shared.generated.resources.tx_no_accounts
import moneybook.shared.generated.resources.tx_payment_cards
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private enum class DateTarget { START, END, TRIAL }

/** 정기 거래 등록·수정 화면. 수정에서는 일시정지·재개·종료도 한다. */
@Composable
fun RecurringEditScreen(
    ruleId: String?,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RecurringEditViewModel = koinViewModel { parametersOf(RecurringEditArgs(ruleId)) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    RecurringEditContent(state, viewModel::onEvent, modifier)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecurringEditContent(
    state: RecurringEditUiState,
    onEvent: (RecurringEditUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    if (state.notFound) {
        Text(stringResource(Res.string.recurring_not_found), modifier = modifier.padding(spacing.lg))
        return
    }
    if (state.isLoading) return
    var dateTarget by rememberSaveable { mutableStateOf<DateTarget?>(null) }
    val enabled = !state.isReadOnly

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .clearFocusOnTap()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg, vertical = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        when (state.status) {
            RuleStatus.ENDED -> Notice(stringResource(Res.string.recurring_ended_notice))
            RuleStatus.PAUSED -> Notice(stringResource(Res.string.recurring_paused_notice))
            RuleStatus.ACTIVE, null -> Unit
        }

        SectionLabel(stringResource(Res.string.recurring_type))
        ChipRow(RecurringType.entries, state.type, { stringResource(it.label) }, enabled) {
            onEvent(RecurringEditUiEvent.TypeSelected(it))
        }
        SectionLabel(stringResource(Res.string.recurring_kind))
        ChipRow(state.kinds, state.kind, { stringResource(it.label) }, enabled) { onEvent(RecurringEditUiEvent.KindSelected(it)) }

        OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            value = state.name,
            onValueChange = { onEvent(RecurringEditUiEvent.NameChanged(it)) },
            label = { Text(stringResource(Res.string.recurring_name)) },
            singleLine = true,
            readOnly = !enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            value = state.amountText,
            onValueChange = { onEvent(RecurringEditUiEvent.AmountChanged(it)) },
            label = {
                Text(stringResource(if (state.isVariableAmount) Res.string.recurring_amount_expected else Res.string.recurring_amount))
            },
            singleLine = true,
            readOnly = !enabled,
            isError = RecurringField.AMOUNT in state.missing,
            supportingText = if (RecurringField.AMOUNT in state.missing) {
                { Text(stringResource(Res.string.tx_missing_amount)) }
            } else {
                null
            },
            visualTransformation = AmountVisualTransformation,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        SwitchRow(
            label = stringResource(Res.string.recurring_variable_amount),
            help = stringResource(Res.string.recurring_variable_amount_help),
            checked = state.isVariableAmount,
            enabled = enabled,
        ) { onEvent(RecurringEditUiEvent.VariableAmountChanged(it)) }

        AccountChooser(
            label = stringResource(
                when (state.type) {
                    RecurringType.EXPENSE -> Res.string.tx_account_expense
                    RecurringType.INCOME -> Res.string.tx_account_income
                    RecurringType.TRANSFER -> Res.string.tx_account_from
                },
            ),
            accounts = state.accounts,
            selectedId = state.accountId,
            enabled = enabled,
            error = (RecurringField.ACCOUNT in state.missing).then(Res.string.tx_missing_account),
        ) { onEvent(RecurringEditUiEvent.AccountSelected(it)) }
        if (state.cards.isNotEmpty()) {
            // 지출은 카드로도 결제할 수 있다. 카드를 고르면 계좌 선택은 풀린다.
            Hint(stringResource(Res.string.tx_payment_cards))
            ChipRow(
                state.cards,
                state.cards.firstOrNull { it.id == state.cardId },
                { stringResource(Res.string.tx_card_chip, it.name, stringResource(it.kind.label)) },
                enabled,
            ) { onEvent(RecurringEditUiEvent.CardSelected(it.id)) }
        }
        if (state.type == RecurringType.TRANSFER) {
            AccountChooser(
                label = stringResource(Res.string.tx_account_to),
                accounts = state.accounts,
                selectedId = state.toAccountId,
                enabled = enabled,
                error = (RecurringField.TO_ACCOUNT in state.missing).then(Res.string.tx_missing_to_account),
            ) { onEvent(RecurringEditUiEvent.ToAccountSelected(it)) }
        }
        if (state.needsCategory) {
            SectionLabel(stringResource(Res.string.tx_category))
            ChipRow(state.categories, state.categories.firstOrNull { it.id == state.categoryId }, { it.name }, enabled) {
                onEvent(RecurringEditUiEvent.CategorySelected(it.id))
            }
            if (RecurringField.CATEGORY in state.missing) ErrorText(stringResource(Res.string.tx_missing_category))
        }

        SectionLabel(stringResource(Res.string.recurring_frequency))
        ChipRow(RecurrenceFrequency.entries, state.frequency, { stringResource(it.label) }, enabled) {
            onEvent(RecurringEditUiEvent.FrequencySelected(it))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                shape = MaterialTheme.shapes.medium,
                value = state.intervalText,
                onValueChange = { onEvent(RecurringEditUiEvent.IntervalChanged(it)) },
                label = { Text(stringResource(Res.string.recurring_interval)) },
                singleLine = true,
                readOnly = !enabled,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(INTERVAL_FIELD_WIDTH),
            )
        }
        DateRow(stringResource(Res.string.recurring_start_date), state.startDate, enabled, onClick = { dateTarget = DateTarget.START })
        Hint(stringResource(Res.string.recurring_anchor_help))
        DateRow(
            stringResource(Res.string.recurring_end_date),
            state.endDate,
            enabled,
            onClick = { dateTarget = DateTarget.END },
            onClear = { onEvent(RecurringEditUiEvent.EndDateSelected(null)) },
        )
        if (state.kind == RecurringKind.SUBSCRIPTION) {
            DateRow(
                stringResource(Res.string.recurring_trial_end),
                state.trialEndDate,
                enabled,
                onClick = { dateTarget = DateTarget.TRIAL },
                onClear = { onEvent(RecurringEditUiEvent.TrialEndDateSelected(null)) },
            )
        }
        SwitchRow(
            label = stringResource(Res.string.recurring_auto_confirm),
            help = stringResource(Res.string.recurring_auto_confirm_help),
            checked = state.autoConfirm,
            enabled = enabled && state.canAutoConfirm,
        ) { onEvent(RecurringEditUiEvent.AutoConfirmChanged(it)) }

        OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            value = state.memo,
            onValueChange = { onEvent(RecurringEditUiEvent.MemoChanged(it)) },
            label = { Text(stringResource(Res.string.tx_memo)) },
            readOnly = !enabled,
            modifier = Modifier.fillMaxWidth(),
        )

        if (state.willSplit) Notice(stringResource(Res.string.recurring_split_notice))
        state.errors.map { it.message() }.distinct().forEach { ErrorText(it) }

        if (enabled) {
            Spacer(Modifier.height(spacing.sm))
            PrimaryActionButton(
                text = stringResource(Res.string.action_save),
                onClick = { onEvent(RecurringEditUiEvent.Save) },
                enabled = !state.isSaving,
            )
        }
        if (!state.isNew && enabled) {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                when (state.status) {
                    RuleStatus.ACTIVE -> SecondaryActionButton(
                        text = stringResource(Res.string.recurring_pause),
                        onClick = { onEvent(RecurringEditUiEvent.Pause) },
                        modifier = Modifier.weight(1f),
                    )
                    RuleStatus.PAUSED -> SecondaryActionButton(
                        text = stringResource(Res.string.recurring_resume),
                        onClick = { onEvent(RecurringEditUiEvent.Resume) },
                        modifier = Modifier.weight(1f),
                    )
                    RuleStatus.ENDED, null -> Unit
                }
                SecondaryActionButton(
                    text = stringResource(Res.string.recurring_end),
                    onClick = { onEvent(RecurringEditUiEvent.End) },
                    modifier = Modifier.weight(1f),
                    destructive = true,
                )
            }
        }
    }

    dateTarget?.let { target ->
        DateDialog(
            initial = when (target) {
                DateTarget.START -> state.startDate
                DateTarget.END -> state.endDate ?: state.startDate
                DateTarget.TRIAL -> state.trialEndDate ?: state.startDate
            },
            onDismiss = { dateTarget = null },
            onConfirm = { date ->
                dateTarget = null
                onEvent(
                    when (target) {
                        DateTarget.START -> RecurringEditUiEvent.StartDateSelected(date)
                        DateTarget.END -> RecurringEditUiEvent.EndDateSelected(date)
                        DateTarget.TRIAL -> RecurringEditUiEvent.TrialEndDateSelected(date)
                    },
                )
            },
        )
    }
    if (state.confirmEnd) {
        AlertDialog(
            onDismissRequest = { onEvent(RecurringEditUiEvent.EndDismissed) },
            title = { Text(stringResource(Res.string.recurring_end_confirm_title)) },
            text = { Text(stringResource(Res.string.recurring_end_confirm_body)) },
            confirmButton = {
                TextButton(onClick = { onEvent(RecurringEditUiEvent.EndConfirmed) }) { Text(stringResource(Res.string.recurring_end)) }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(RecurringEditUiEvent.EndDismissed) }) { Text(stringResource(Res.string.action_cancel)) }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChipRow(
    options: List<T>,
    selected: T?,
    label: @Composable (T) -> String,
    enabled: Boolean,
    onSelect: (T) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.xs),
    ) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                enabled = enabled,
                label = { Text(label(option)) },
            )
        }
    }
}

@Composable
private fun AccountChooser(
    label: String,
    accounts: List<Account>,
    selectedId: String?,
    enabled: Boolean,
    error: StringResource?,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.xs)) {
        SectionLabel(label)
        if (accounts.isEmpty()) {
            Hint(stringResource(Res.string.tx_no_accounts))
        } else {
            ChipRow(accounts, accounts.firstOrNull { it.id == selectedId }, { it.name }, enabled) { onSelect(it.id) }
        }
        error?.let { ErrorText(stringResource(it)) }
    }
}

@Composable
private fun SwitchRow(label: String, help: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = MoneybookTheme.spacing.md)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Hint(help)
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun DateRow(label: String, date: LocalDate?, enabled: Boolean, onClick: () -> Unit, onClear: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium)
            .padding(start = MoneybookTheme.spacing.lg, end = MoneybookTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionLabel(label, Modifier.weight(1f))
        TextButton(onClick = onClick, enabled = enabled) {
            Text(date?.let { fullDateLabel(it) } ?: stringResource(Res.string.recurring_no_end))
        }
        if (onClear != null && date != null && enabled) {
            TextButton(onClick = onClear) { Text(stringResource(Res.string.recurring_clear)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(initial: LocalDate?, onDismiss: () -> Unit, onConfirm: (LocalDate) -> Unit) {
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
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    FormSectionLabel(text, modifier)
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Notice(text: String) {
    NoticeBox(text)
}

@Composable
private fun ErrorText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

private fun Boolean.then(res: StringResource): StringResource? = if (this) res else null

private val INTERVAL_FIELD_WIDTH = 120.dp

private val RecurringType.label: StringResource
    get() = when (this) {
        RecurringType.EXPENSE -> Res.string.entry_type_expense
        RecurringType.INCOME -> Res.string.entry_type_income
        RecurringType.TRANSFER -> Res.string.entry_type_transfer
    }

@Composable
private fun RecurringRuleError.message(): String = when (this) {
    RecurringRuleError.NameBlank -> stringResource(Res.string.recurring_error_name_blank)
    RecurringRuleError.NameTooLong -> stringResource(Res.string.recurring_error_name_too_long)
    is RecurringRuleError.Pattern -> when (error) {
        RecurrencePatternError.IntervalOutOfRange -> stringResource(Res.string.recurring_error_interval)
        RecurrencePatternError.EndBeforeStart -> stringResource(Res.string.recurring_error_end_before_start)
    }
    RecurringRuleError.RuleEnded -> stringResource(Res.string.recurring_error_rule_ended)
    is RecurringRuleError.ChangeBeforeSettled ->
        stringResource(Res.string.recurring_error_change_before_settled, fullDateLabel(lastSettledDate))
    is RecurringRuleError.Target -> when (error) {
        TransactionValidationError.AmountNotPositive -> stringResource(Res.string.tx_error_amount)
        TransactionValidationError.SameTransferAccounts -> stringResource(Res.string.tx_error_same_accounts)
        is TransactionValidationError.AccountNotFound, is TransactionValidationError.AccountInactive ->
            stringResource(Res.string.tx_error_account)
        is TransactionValidationError.CategoryNotFound,
        is TransactionValidationError.CategoryInactive,
        is TransactionValidationError.CategoryTypeMismatch,
        -> stringResource(Res.string.tx_error_category)
        // 카드 오류(없음·비활성·종류 불일치). 환불 관련 오류는 정기 거래에 생기지 않는다.
        else -> stringResource(Res.string.tx_error_card)
    }
}
