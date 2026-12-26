package io.github.chsssssss.moneybook.feature.ledger.presentation.multi

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.chsssssss.moneybook.core.designsystem.component.AmountVisualTransformation
import io.github.chsssssss.moneybook.core.designsystem.component.AppDatePickerDialog
import io.github.chsssssss.moneybook.core.designsystem.component.PrimaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.fullDateLabel
import io.github.chsssssss.moneybook.core.designsystem.component.label
import io.github.chsssssss.moneybook.core.designsystem.component.monthDayLabel
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.util.AmountInput
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.core.util.shouldAppendCardKind
import io.github.chsssssss.moneybook.feature.ledger.domain.model.EntryDraft
import io.github.chsssssss.moneybook.feature.ledger.domain.model.EntryPayment
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionFormField
import io.github.chsssssss.moneybook.feature.ledger.domain.model.UnsupportedEntry
import io.github.chsssssss.moneybook.feature.yearend.presentation.component.purposeLabel
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.PaymentCard
import kotlinx.datetime.LocalDate
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_cancel
import moneybook.shared.generated.resources.action_ok
import moneybook.shared.generated.resources.entry_type_expense
import moneybook.shared.generated.resources.entry_type_income
import moneybook.shared.generated.resources.ic_delete
import moneybook.shared.generated.resources.multi_entry_amount
import moneybook.shared.generated.resources.multi_entry_amount_missing
import moneybook.shared.generated.resources.multi_entry_amount_not_found
import moneybook.shared.generated.resources.multi_entry_capture
import moneybook.shared.generated.resources.multi_entry_capture_added
import moneybook.shared.generated.resources.multi_entry_capture_cancelled
import moneybook.shared.generated.resources.multi_entry_capture_failed
import moneybook.shared.generated.resources.multi_entry_capture_help
import moneybook.shared.generated.resources.multi_entry_capture_nothing
import moneybook.shared.generated.resources.multi_entry_capture_reading
import moneybook.shared.generated.resources.multi_entry_capture_undated
import moneybook.shared.generated.resources.multi_entry_card_payment
import moneybook.shared.generated.resources.multi_entry_count
import moneybook.shared.generated.resources.multi_entry_count_incomplete
import moneybook.shared.generated.resources.multi_entry_edit
import moneybook.shared.generated.resources.multi_entry_failed
import moneybook.shared.generated.resources.multi_entry_fill_payments
import moneybook.shared.generated.resources.multi_entry_help
import moneybook.shared.generated.resources.multi_entry_no_name
import moneybook.shared.generated.resources.multi_entry_pick
import moneybook.shared.generated.resources.multi_entry_placeholder
import moneybook.shared.generated.resources.multi_entry_refund
import moneybook.shared.generated.resources.multi_entry_remove
import moneybook.shared.generated.resources.multi_entry_save
import moneybook.shared.generated.resources.multi_entry_several_amounts
import moneybook.shared.generated.resources.multi_entry_tax
import moneybook.shared.generated.resources.multi_entry_title
import moneybook.shared.generated.resources.multi_entry_transfer
import moneybook.shared.generated.resources.tx_account_expense
import moneybook.shared.generated.resources.tx_account_income
import moneybook.shared.generated.resources.tx_card_chip
import moneybook.shared.generated.resources.tx_category
import moneybook.shared.generated.resources.tx_description
import moneybook.shared.generated.resources.tx_missing_amount
import moneybook.shared.generated.resources.tx_no_accounts
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** 줄 하나에서 고치는 항목. */
private enum class EditTarget { CONTENT, DATE, CATEGORY, PAYMENT }

private data class Editing(val index: Int, val target: EditTarget)

/**
 * 여러 줄 입력 바텀시트. 위에는 읽어 낸 거래 후보, 아래에는 글 입력 칸과 저장 버튼을 둔다.
 * 칩·이름·금액을 누르면 그 줄의 값을 고친다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiEntrySheet(state: MultiEntryUiState, onEvent: (MultiEntryUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    var editing by remember { mutableStateOf<Editing?>(null) }
    var fillingPayments by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    // 새 줄을 적으면 그 줄의 결과가 보이게 맨 아래로 내린다.
    LaunchedEffect(state.drafts.size) {
        if (state.drafts.isNotEmpty()) listState.animateScrollToItem(state.drafts.lastIndex)
    }

    ModalBottomSheet(
        onDismissRequest = { onEvent(MultiEntryUiEvent.Dismissed) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceBright,
    ) {
        // 고르는 창을 닫은 뒤 키보드가 다시 올라와 목록을 가리지 않게 한다.
        val focusManager = LocalFocusManager.current
        Column(
            Modifier.fillMaxWidth().imePadding().padding(start = spacing.lg, end = spacing.lg, bottom = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Header(state)
            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), state = listState) {
                itemsIndexed(state.drafts) { index, draft ->
                    DraftRow(
                        draft = draft,
                        state = state,
                        taxPurpose = state.taxPurposes.getOrNull(index),
                        failed = index == state.failedIndex,
                        onEdit = {
                            focusManager.clearFocus()
                            editing = Editing(index, it)
                        },
                        onToggleType = { onEvent(MultiEntryUiEvent.TypeToggled(index)) },
                        onRemove = { onEvent(MultiEntryUiEvent.Removed(index)) },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            if (state.hasMissingPayment) {
                TextButton(
                    onClick = {
                        focusManager.clearFocus()
                        fillingPayments = true
                    },
                ) { Text(stringResource(Res.string.multi_entry_fill_payments)) }
            }
            if (state.drafts.isEmpty()) HintText(stringResource(Res.string.multi_entry_help))
            CaptureSection(
                state,
                onClick = {
                    focusManager.clearFocus()
                    onEvent(MultiEntryUiEvent.CaptureRequested)
                },
            )
            OutlinedTextField(
                value = state.text,
                onValueChange = { onEvent(MultiEntryUiEvent.TextChanged(it)) },
                placeholder = { Text(stringResource(Res.string.multi_entry_placeholder)) },
                enabled = !state.isSaving,
                minLines = TEXT_MIN_LINES,
                maxLines = TEXT_MAX_LINES,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            )
            PrimaryActionButton(
                text = stringResource(Res.string.multi_entry_save, state.savableCount),
                onClick = { onEvent(MultiEntryUiEvent.Save) },
                enabled = state.canSave,
            )
        }
    }

    editing?.let { current ->
        val draft = state.drafts.getOrNull(current.index)
        if (draft != null) {
            EditDialog(current, draft, state, onEvent, onClose = { editing = null })
        }
    }
    if (fillingPayments) {
        PaymentDialog(
            title = stringResource(Res.string.multi_entry_fill_payments),
            state = state,
            // 비어 있는 줄이 모두 수입이면 카드는 고를 수 없다.
            showCards = state.drafts.any { TransactionFormField.ACCOUNT in it.missing && it.type == CategoryType.EXPENSE },
            selected = null,
            onSelect = {
                fillingPayments = false
                onEvent(MultiEntryUiEvent.MissingPaymentsFilled(it))
            },
            onDismiss = { fillingPayments = false },
        )
    }
}

/** 결제 내역 캡처 가져오기 버튼과 결과 안내. */
@Composable
private fun CaptureSection(state: MultiEntryUiState, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = !state.isReadingCapture && !state.isSaving,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(if (state.isReadingCapture) Res.string.multi_entry_capture_reading else Res.string.multi_entry_capture))
    }
    when (val capture = state.capture) {
        null -> if (state.drafts.isEmpty()) HintText(stringResource(Res.string.multi_entry_capture_help))
        CaptureStatus.Reading -> Unit
        CaptureStatus.Failed -> HintText(stringResource(Res.string.multi_entry_capture_failed), MaterialTheme.colorScheme.error)
        is CaptureStatus.Added -> {
            HintText(stringResource(Res.string.multi_entry_capture_added, capture.count))
            if (capture.undatedCount > 0) {
                HintText(stringResource(Res.string.multi_entry_capture_undated, capture.undatedCount), MaterialTheme.colorScheme.error)
            }
            CancelledHint(capture.cancelledCount)
        }
        is CaptureStatus.NothingFound -> {
            HintText(stringResource(Res.string.multi_entry_capture_nothing), MaterialTheme.colorScheme.error)
            CancelledHint(capture.cancelledCount)
        }
    }
}

@Composable
private fun CancelledHint(count: Int) {
    if (count > 0) HintText(stringResource(Res.string.multi_entry_capture_cancelled, count))
}

@Composable
private fun Header(state: MultiEntryUiState) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(Res.string.multi_entry_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        if (state.drafts.isNotEmpty()) {
            HintText(
                if (state.incompleteCount > 0) {
                    stringResource(Res.string.multi_entry_count_incomplete, state.drafts.size, state.incompleteCount)
                } else {
                    stringResource(Res.string.multi_entry_count, state.drafts.size)
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DraftRow(
    draft: EntryDraft,
    state: MultiEntryUiState,
    taxPurpose: TaxTreatment?,
    failed: Boolean,
    onEdit: (EditTarget) -> Unit,
    onToggleType: () -> Unit,
    onRemove: () -> Unit,
) {
    val spacing = MoneybookTheme.spacing
    val colors = MaterialTheme.colorScheme
    val money = MoneybookTheme.moneyColors
    val editLabel = stringResource(Res.string.multi_entry_edit)
    Column(Modifier.fillMaxWidth().padding(vertical = spacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .weight(1f)
                    .clickable(enabled = draft.isSavable, onClickLabel = editLabel) { onEdit(EditTarget.CONTENT) }
                    .padding(vertical = spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    draft.name.ifEmpty { stringResource(Res.string.multi_entry_no_name) },
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (draft.name.isEmpty() || !draft.isSavable) colors.onSurfaceVariant else colors.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (draft.isSavable) {
                    val amount = draft.amount
                    Text(
                        if (amount == null) stringResource(Res.string.multi_entry_amount_missing) else MoneyFormatter.format(amount),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                        color = when {
                            amount == null -> colors.error
                            draft.type == CategoryType.INCOME -> money.income
                            else -> money.expense
                        },
                    )
                }
            }
            IconButton(onClick = onRemove, enabled = !state.isSaving) {
                Icon(
                    painterResource(Res.drawable.ic_delete),
                    contentDescription = stringResource(Res.string.multi_entry_remove),
                    tint = colors.onSurfaceVariant,
                )
            }
        }
        val unsupported = draft.unsupported
        if (unsupported != null) {
            HintText(stringResource(unsupported.message))
            return@Column
        }
        if (draft.amount == null) HintText(stringResource(Res.string.multi_entry_amount_not_found), colors.error)
        if (draft.suggestion.hasSeveralAmounts && draft.edits.amount == null) {
            HintText(stringResource(Res.string.multi_entry_several_amounts), colors.error)
        }
        if (failed) HintText(stringResource(Res.string.multi_entry_failed), colors.error)
        FlowRow(
            Modifier.padding(top = spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            ValueChip(monthDayLabel(draft.date)) { onEdit(EditTarget.DATE) }
            ValueChip(
                stringResource(if (draft.type == CategoryType.INCOME) Res.string.entry_type_income else Res.string.entry_type_expense),
                onClick = onToggleType,
            )
            val category = state.categories.firstOrNull { it.id == draft.categoryId }?.name
            ValueChip(category ?: pickLabel(Res.string.tx_category), missing = category == null) { onEdit(EditTarget.CATEGORY) }
            val payment = paymentName(draft.payment, state)
            ValueChip(payment ?: pickLabel(paymentTitle(draft.type)), missing = payment == null) { onEdit(EditTarget.PAYMENT) }
        }
        // 저장한 뒤에 놀라지 않도록 일반이 아닌 종류로 정한 줄에만 알린다.
        if (taxPurpose != null && taxPurpose != TaxTreatment.GENERAL) {
            HintText(stringResource(Res.string.multi_entry_tax, stringResource(taxPurpose.purposeLabel)))
        }
    }
}

/** 값을 보여 주고 누르면 고치는 칩. 비어 있으면 빨간 테두리로 골라야 함을 알린다. */
@Composable
private fun ValueChip(text: String, missing: Boolean = false, onClick: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (missing) Color.Transparent else colors.secondaryContainer,
        contentColor = if (missing) colors.error else colors.onSecondaryContainer,
        border = if (missing) BorderStroke(1.dp, colors.error) else null,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
        )
    }
}

@Composable
private fun EditDialog(
    editing: Editing,
    draft: EntryDraft,
    state: MultiEntryUiState,
    onEvent: (MultiEntryUiEvent) -> Unit,
    onClose: () -> Unit,
) {
    val index = editing.index
    fun send(event: MultiEntryUiEvent) {
        onClose()
        onEvent(event)
    }
    when (editing.target) {
        EditTarget.CONTENT -> ContentDialog(draft, onConfirm = { name, amount -> send(MultiEntryUiEvent.ContentChanged(index, name, amount)) }, onClose)
        EditTarget.DATE -> AppDatePickerDialog(
            initial = draft.date,
            onDismiss = onClose,
            onConfirm = { date: LocalDate -> send(MultiEntryUiEvent.DateChanged(index, date)) },
        )
        EditTarget.CATEGORY -> ChoiceDialog(stringResource(Res.string.tx_category), onClose) {
            state.categories.filter { it.type == draft.type }.forEach { category ->
                FilterChip(
                    selected = category.id == draft.categoryId,
                    onClick = { send(MultiEntryUiEvent.CategorySelected(index, category.id)) },
                    label = { Text(category.name) },
                )
            }
        }
        EditTarget.PAYMENT -> PaymentDialog(
            title = stringResource(paymentTitle(draft.type)),
            state = state,
            showCards = draft.type == CategoryType.EXPENSE,
            selected = draft.payment,
            onSelect = { send(MultiEntryUiEvent.PaymentSelected(index, it)) },
            onDismiss = onClose,
        )
    }
}

@Composable
private fun ContentDialog(draft: EntryDraft, onConfirm: (name: String, amount: Long) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(draft.name) }
    var amountText by rememberSaveable { mutableStateOf(draft.amount?.toString().orEmpty()) }
    val amount = AmountInput.parse(amountText)?.takeIf { it > 0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(fullDateLabel(draft.date)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.tx_description)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = AmountInput.sanitize(it) },
                    label = { Text(stringResource(Res.string.multi_entry_amount)) },
                    singleLine = true,
                    visualTransformation = AmountVisualTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                if (amount == null) HintText(stringResource(Res.string.tx_missing_amount), MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = { amount?.let { onConfirm(name, it) } }, enabled = amount != null) {
                Text(stringResource(Res.string.action_ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
    )
}

@Composable
private fun PaymentDialog(
    title: String,
    state: MultiEntryUiState,
    showCards: Boolean,
    selected: EntryPayment?,
    onSelect: (EntryPayment) -> Unit,
    onDismiss: () -> Unit,
) {
    ChoiceDialog(title, onDismiss) {
        val cards = if (showCards) state.cards else emptyList()
        if (cards.isEmpty() && state.accounts.isEmpty()) HintText(stringResource(Res.string.tx_no_accounts))
        cards.forEach { card ->
            val payment = EntryPayment.Card(card.id)
            FilterChip(selected = payment == selected, onClick = { onSelect(payment) }, label = { Text(cardName(card)) })
        }
        state.accounts.forEach { account ->
            val payment = EntryPayment.Account(account.id)
            FilterChip(selected = payment == selected, onClick = { onSelect(payment) }, label = { Text(account.name) })
        }
    }
}

/** 하나를 누르면 바로 고르고 닫는 창. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceDialog(title: String, onDismiss: () -> Unit, options: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            FlowRow(
                Modifier.verticalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm),
            ) { options() }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
    )
}

@Composable
private fun HintText(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color)
}

@Composable
private fun pickLabel(what: StringResource): String = stringResource(Res.string.multi_entry_pick, stringResource(what))

private fun paymentTitle(type: CategoryType): StringResource =
    if (type == CategoryType.INCOME) Res.string.tx_account_income else Res.string.tx_account_expense

@Composable
private fun paymentName(payment: EntryPayment?, state: MultiEntryUiState): String? = when (payment) {
    null -> null
    is EntryPayment.Account -> state.accounts.firstOrNull { it.id == payment.accountId }?.name
    is EntryPayment.Card -> state.cards.firstOrNull { it.id == payment.cardId }?.let { cardName(it) }
}

@Composable
private fun cardName(card: PaymentCard): String {
    val kind = stringResource(card.kind.label)
    return if (shouldAppendCardKind(card.name, kind)) stringResource(Res.string.tx_card_chip, card.name, kind) else card.name
}

private val UnsupportedEntry.message: StringResource
    get() = when (this) {
        UnsupportedEntry.REFUND -> Res.string.multi_entry_refund
        UnsupportedEntry.TRANSFER -> Res.string.multi_entry_transfer
        UnsupportedEntry.CARD_PAYMENT -> Res.string.multi_entry_card_payment
    }

private const val TEXT_MIN_LINES = 3
private const val TEXT_MAX_LINES = 5
