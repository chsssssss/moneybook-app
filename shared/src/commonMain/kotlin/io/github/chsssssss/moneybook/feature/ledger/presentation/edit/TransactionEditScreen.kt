package io.github.chsssssss.moneybook.feature.ledger.presentation.edit


import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.AppDatePickerDialog
import io.github.chsssssss.moneybook.core.designsystem.component.ConfirmDialog
import io.github.chsssssss.moneybook.core.designsystem.component.NumberKeypad
import io.github.chsssssss.moneybook.core.designsystem.component.PrimaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.QuickAddRow
import io.github.chsssssss.moneybook.core.designsystem.component.fullDateLabel
import io.github.chsssssss.moneybook.core.designsystem.component.label
import io.github.chsssssss.moneybook.core.designsystem.component.monthDayLabel
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.navigation.BackGuard
import io.github.chsssssss.moneybook.core.navigation.TopBarActions
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionFormField
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_cancel
import moneybook.shared.generated.resources.action_delete
import moneybook.shared.generated.resources.action_ok
import moneybook.shared.generated.resources.action_save
import moneybook.shared.generated.resources.asset_add_account
import moneybook.shared.generated.resources.ic_delete
import moneybook.shared.generated.resources.tx_account_to
import moneybook.shared.generated.resources.tx_card_payment_card
import moneybook.shared.generated.resources.tx_card_payment_fill_unpaid
import moneybook.shared.generated.resources.tx_card_payment_help
import moneybook.shared.generated.resources.tx_card_payment_suggested
import moneybook.shared.generated.resources.tx_copy_action
import moneybook.shared.generated.resources.tx_date
import moneybook.shared.generated.resources.tx_delete_blocked_body
import moneybook.shared.generated.resources.tx_delete_blocked_title
import moneybook.shared.generated.resources.tx_delete_confirm_body
import moneybook.shared.generated.resources.tx_delete_confirm_title
import moneybook.shared.generated.resources.tx_description
import moneybook.shared.generated.resources.tx_discard_body
import moneybook.shared.generated.resources.tx_discard_confirm
import moneybook.shared.generated.resources.tx_discard_edit_title
import moneybook.shared.generated.resources.tx_discard_keep
import moneybook.shared.generated.resources.tx_discard_new_title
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
import moneybook.shared.generated.resources.tx_missing_to_account
import moneybook.shared.generated.resources.tx_not_found
import moneybook.shared.generated.resources.tx_refund_original
import moneybook.shared.generated.resources.tx_refundable
import moneybook.shared.generated.resources.tx_transfer_one_account
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * 거래 입력·수정·복사·환불 등록 화면.
 *
 * 지출·수입은 단계로 나눠 입력하고([EntryStep], ADR-0024), 나머지 유형은 한 화면에서 입력한다.
 */
@Composable
fun TransactionEditScreen(
    args: TransactionEditArgs,
    onDone: () -> Unit,
    onCopy: (transactionId: String) -> Unit,
    onRefund: (transactionId: String) -> Unit,
    onAddAccount: () -> Unit,
    onAddCard: () -> Unit,
    modifier: Modifier = Modifier,
    /** 탑바에 삭제 버튼을 올릴 때 쓰는 화면 키(내비게이션 키). null이면 탑바 버튼 없음. */
    topBarKey: Any? = null,
    viewModel: TransactionEditViewModel = koinViewModel { parametersOf(args) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    TransactionEditContent(
        state = state,
        onEvent = viewModel::onEvent,
        onCopy = { args.transactionId?.let(onCopy) },
        onRefund = { args.transactionId?.let(onRefund) },
        onAddAccount = onAddAccount,
        onAddCard = onAddCard,
        onDiscard = onDone,
        topBarKey = topBarKey,
        modifier = modifier,
    )
}

@Composable
internal fun TransactionEditContent(
    state: TransactionEditUiState,
    onEvent: (TransactionEditUiEvent) -> Unit,
    onCopy: () -> Unit,
    onRefund: () -> Unit,
    onAddAccount: () -> Unit,
    onAddCard: () -> Unit,
    onDiscard: () -> Unit,
    topBarKey: Any?,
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
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    // 앞 단계가 있으면 그리로 돌아가고, 첫 화면에서 입력한 내용이 있으면 나가기 전에 버릴지 묻는다.
    if (topBarKey != null) {
        BackGuard(owner = topBarKey, enabled = state.canStepBack || state.hasUnsavedChanges) {
            if (state.canStepBack) onEvent(TransactionEditUiEvent.StepBack) else confirmDiscard = true
        }
    }

    // 삭제는 탑바 오른쪽 휴지통 아이콘으로(저장 버튼과 멀리 두어 잘못 누르지 않게).
    if (state.isEdit && !state.canStepBack && topBarKey != null) {
        TopBarActions(owner = topBarKey) {
            IconButton(onClick = { confirmDelete = true }) {
                Icon(painterResource(Res.drawable.ic_delete), contentDescription = stringResource(Res.string.action_delete))
            }
        }
    }

    val stepModifier = modifier.fillMaxSize().imePadding()
    val pickDate = { showDatePicker = true }
    when (state.step) {
        EntryStep.AMOUNT -> AmountStep(state, onEvent, pickDate, stepModifier)
        EntryStep.DETAIL -> DetailStep(state, onEvent, onAddAccount, stepModifier)
        EntryStep.PAYMENT -> PaymentStep(state, onEvent, onAddAccount, onAddCard, stepModifier)
        EntryStep.SUMMARY -> SummaryStep(state, onEvent, pickDate, onCopy, onRefund, stepModifier)
        EntryStep.FORM -> SingleForm(state, onEvent, pickDate, onCopy, onAddAccount, stepModifier)
    }

    if (showDatePicker) {
        AppDatePickerDialog(
            initial = state.date,
            onDismiss = { showDatePicker = false },
            onConfirm = {
                showDatePicker = false
                onEvent(TransactionEditUiEvent.DateSelected(it))
            },
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(Res.string.tx_delete_confirm_title),
            body = stringResource(Res.string.tx_delete_confirm_body),
            confirmLabel = stringResource(Res.string.action_delete),
            dismissLabel = stringResource(Res.string.action_cancel),
            destructive = true,
            onConfirm = {
                confirmDelete = false
                onEvent(TransactionEditUiEvent.Delete)
            },
            onDismiss = { confirmDelete = false },
        )
    }
    if (confirmDiscard) {
        ConfirmDialog(
            title = stringResource(if (state.isEdit) Res.string.tx_discard_edit_title else Res.string.tx_discard_new_title),
            body = stringResource(Res.string.tx_discard_body),
            confirmLabel = stringResource(Res.string.tx_discard_confirm),
            dismissLabel = stringResource(Res.string.tx_discard_keep),
            destructive = true,
            onConfirm = {
                confirmDiscard = false
                onDiscard()
            },
            onDismiss = { confirmDiscard = false },
        )
    }
    state.deleteBlockedByRefunds?.let { refunded ->
        ConfirmDialog(
            title = stringResource(Res.string.tx_delete_blocked_title),
            body = stringResource(Res.string.tx_delete_blocked_body, MoneyFormatter.format(refunded)),
            confirmLabel = stringResource(Res.string.action_ok),
            onConfirm = { onEvent(TransactionEditUiEvent.DeleteBlockedDismissed) },
            onDismiss = { onEvent(TransactionEditUiEvent.DeleteBlockedDismissed) },
        )
    }
}

/** 이체·환불·카드 대금 상환·잔액 보정(보기 전용)을 한 화면에서 입력한다. */
@Composable
private fun SingleForm(
    state: TransactionEditUiState,
    onEvent: (TransactionEditUiEvent) -> Unit,
    onPickDate: () -> Unit,
    onCopy: () -> Unit,
    onAddAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    Column(modifier) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.lg, vertical = spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Text(stringResource(state.type.label), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            AmountField(
                state = state,
                question = amountQuestion(state.type),
                active = state.keypadVisible && !state.isReadOnly,
                onClick = { onEvent(TransactionEditUiEvent.AmountClicked) }.takeUnless { state.isReadOnly },
            )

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

            if (state.type == EntryType.CARD_PAYMENT) CardPaymentSection(state, onEvent)

            LabeledRow(stringResource(Res.string.tx_date)) {
                TextButton(onClick = onPickDate, enabled = !state.isReadOnly) {
                    Text(state.date?.let { fullDateLabel(it) }.orEmpty())
                }
            }

            if (state.type != EntryType.REFUND) {
                AccountChooser(
                    label = stringResource(accountLabel(state.type)),
                    state = state,
                    selectedId = state.accountId,
                    enabled = !state.isReadOnly,
                    error = (TransactionFormField.ACCOUNT in state.missing).thenRes(Res.string.tx_missing_account),
                    onSelect = { onEvent(TransactionEditUiEvent.AccountSelected(it)) },
                    onAddAccount = onAddAccount,
                )
            }
            if (state.type == EntryType.TRANSFER) {
                AccountChooser(
                    label = stringResource(Res.string.tx_account_to),
                    state = state,
                    selectedId = state.toAccountId,
                    enabled = true,
                    error = (TransactionFormField.TO_ACCOUNT in state.missing).thenRes(Res.string.tx_missing_to_account),
                    onSelect = { onEvent(TransactionEditUiEvent.ToAccountSelected(it)) },
                    onAddAccount = onAddAccount,
                )
                if (state.accounts.size == 1) {
                    Hint(stringResource(Res.string.tx_transfer_one_account))
                    OutlinedButton(onClick = onAddAccount) { Text(stringResource(Res.string.asset_add_account)) }
                }
            }

            OutlinedTextField(
                value = state.description,
                onValueChange = { onEvent(TransactionEditUiEvent.DescriptionChanged(it)) },
                label = { Text(stringResource(Res.string.tx_description)) },
                singleLine = true,
                readOnly = state.isReadOnly,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().hideKeypadOnFocus(onEvent),
            )
            OutlinedTextField(
                value = state.memo,
                onValueChange = { onEvent(TransactionEditUiEvent.MemoChanged(it)) },
                label = { Text(stringResource(Res.string.tx_memo)) },
                readOnly = state.isReadOnly,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().hideKeypadOnFocus(onEvent),
            )
            EntryErrors(state)

            // 키패드가 열려 있으면 저장 버튼은 키패드 아래에 있다.
            if (!state.isReadOnly && !state.keypadVisible) {
                PrimaryActionButton(
                    stringResource(Res.string.action_save),
                    onClick = { onEvent(TransactionEditUiEvent.StepConfirmed) },
                    enabled = !state.isSaving,
                )
            }

            if (state.isEdit && !state.isReadOnly) {
                OutlinedButton(onClick = onCopy) { Text(stringResource(Res.string.tx_copy_action)) }
            }
        }

        if (state.keypadVisible && !state.isReadOnly) {
            // 키패드 영역은 배경을 깔고 위에 선을 그어 폼과 구분한다.
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    QuickAddRow { onEvent(TransactionEditUiEvent.QuickAdd(it)) }
                    NumberKeypad(
                        onDigits = { onEvent(TransactionEditUiEvent.Digits(it)) },
                        onBackspace = { onEvent(TransactionEditUiEvent.Backspace) },
                        onDone = { onEvent(TransactionEditUiEvent.StepConfirmed) },
                        doneLabel = stringResource(Res.string.action_save),
                        doneEnabled = !state.isSaving,
                    )
                }
            }
        }
    }
}

/** 카드 대금 상환: 갚는 카드(고정), 제안 금액의 근거, '미상환 전액' 버튼. */
@Composable
private fun CardPaymentSection(state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit) {
    val suggestion = state.cardPaymentSuggestion
    Column(verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm)) {
        suggestion?.billedPeriod?.let { period ->
            Hint(
                stringResource(
                    Res.string.tx_card_payment_suggested,
                    monthDayLabel(period.start),
                    monthDayLabel(period.endInclusive),
                    MoneyFormatter.format(suggestion.amount ?: 0L),
                ),
            )
        }
        if (suggestion != null && suggestion.unpaidAmount > 0) {
            OutlinedButton(onClick = { onEvent(TransactionEditUiEvent.FillUnpaidAmount) }) {
                Text(stringResource(Res.string.tx_card_payment_fill_unpaid, MoneyFormatter.format(suggestion.unpaidAmount)))
            }
        }
        LabeledRow(stringResource(Res.string.tx_card_payment_card)) {
            Text(
                state.cards.firstOrNull { it.id == state.cardId }?.name.orEmpty(),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        Hint(stringResource(Res.string.tx_card_payment_help))
    }
}

@Composable
internal fun TransactionValidationError.message(): String = when (this) {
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

/** 저장할 때 걸린 문제를 화면에 알린다. */
@Composable
internal fun EntryErrors(state: TransactionEditUiState) {
    state.errors.map { it.message() }.distinct().forEach { ErrorText(it) }
}

private fun Modifier.hideKeypadOnFocus(onEvent: (TransactionEditUiEvent) -> Unit): Modifier =
    onFocusChanged { if (it.isFocused) onEvent(TransactionEditUiEvent.KeypadDone) }

private fun Boolean.thenRes(res: StringResource): StringResource? = if (this) res else null
