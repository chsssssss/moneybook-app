package io.github.chsssssss.moneybook.feature.ledger.presentation.edit


import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.chsssssss.moneybook.core.designsystem.component.AmountInputField
import io.github.chsssssss.moneybook.core.designsystem.component.FormSectionLabel
import io.github.chsssssss.moneybook.core.designsystem.component.label
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionFormField
import io.github.chsssssss.moneybook.feature.ledger.presentation.component.CategoryEditorDialog
import io.github.chsssssss.moneybook.feature.ledger.presentation.component.CategoryGrid
import io.github.chsssssss.moneybook.feature.yearend.presentation.component.label
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.asset_add_account
import moneybook.shared.generated.resources.entry_type_expense
import moneybook.shared.generated.resources.entry_type_income
import moneybook.shared.generated.resources.entry_type_refund
import moneybook.shared.generated.resources.entry_type_transfer
import moneybook.shared.generated.resources.ledger_balance_adjustment
import moneybook.shared.generated.resources.ledger_card_payment
import moneybook.shared.generated.resources.tx_account
import moneybook.shared.generated.resources.tx_account_expense
import moneybook.shared.generated.resources.tx_account_from
import moneybook.shared.generated.resources.tx_account_income
import moneybook.shared.generated.resources.tx_amount_question_adjustment
import moneybook.shared.generated.resources.tx_amount_question_card_payment
import moneybook.shared.generated.resources.tx_amount_question_expense
import moneybook.shared.generated.resources.tx_amount_question_income
import moneybook.shared.generated.resources.tx_amount_question_refund
import moneybook.shared.generated.resources.tx_amount_question_transfer
import moneybook.shared.generated.resources.tx_missing_amount
import moneybook.shared.generated.resources.tx_missing_category
import moneybook.shared.generated.resources.tx_no_accounts
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** [state]의 금액 칸. 잔액 보정은 방향을 부호로 보여 준다(금액 자체는 양수로 저장). */
@Composable
internal fun AmountField(state: TransactionEditUiState, question: StringResource, active: Boolean, onClick: (() -> Unit)? = null) {
    AmountInputField(
        amount = if (state.adjustmentDirection == AdjustmentDirection.DECREASE) -state.amount else state.amount,
        question = stringResource(question),
        active = active,
        error = if (TransactionFormField.AMOUNT in state.missing) stringResource(Res.string.tx_missing_amount) else null,
        signStyle = if (state.adjustmentDirection != null) MoneyFormatter.SignStyle.ALWAYS else MoneyFormatter.SignStyle.NEGATIVE_ONLY,
        onClick = onClick,
    )
}

internal fun amountQuestion(type: EntryType): StringResource = when (type) {
    EntryType.EXPENSE -> Res.string.tx_amount_question_expense
    EntryType.INCOME -> Res.string.tx_amount_question_income
    EntryType.TRANSFER -> Res.string.tx_amount_question_transfer
    EntryType.REFUND -> Res.string.tx_amount_question_refund
    EntryType.CARD_PAYMENT -> Res.string.tx_amount_question_card_payment
    EntryType.ADJUSTMENT -> Res.string.tx_amount_question_adjustment
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccountChooser(
    label: String,
    state: TransactionEditUiState,
    selectedId: String?,
    enabled: Boolean,
    error: StringResource?,
    onSelect: (String) -> Unit,
    onAddAccount: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.xs)) {
        SectionLabel(label)
        if (state.accounts.isEmpty()) {
            // 첫 사용: 계좌가 없으면 저장할 수 없으니 여기서 바로 추가하게 한다(추가 후 돌아오면 자동 선택).
            Hint(stringResource(Res.string.tx_no_accounts))
            OutlinedButton(onClick = onAddAccount, enabled = enabled) { Text(stringResource(Res.string.asset_add_account)) }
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

@Composable
internal fun CategoryChooser(state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        CategoryGrid(
            categories = state.categories,
            selectedId = state.categoryId,
            onSelect = { onEvent(TransactionEditUiEvent.CategorySelected(it)) },
            onAdd = { onEvent(TransactionEditUiEvent.AddCategoryClicked) }.takeIf { state.canAddCategory },
        )
        if (TransactionFormField.CATEGORY in state.missing) ErrorText(stringResource(Res.string.tx_missing_category))
    }
    state.newCategory?.let { editor ->
        CategoryEditorDialog(
            isNew = true,
            name = editor.name,
            icon = editor.icon,
            error = editor.error,
            isSaving = editor.isSaving,
            onNameChange = { onEvent(TransactionEditUiEvent.NewCategoryNameChanged(it)) },
            onIconChange = { onEvent(TransactionEditUiEvent.NewCategoryIconChanged(it)) },
            onSave = { onEvent(TransactionEditUiEvent.NewCategorySave) },
            onDismiss = { onEvent(TransactionEditUiEvent.NewCategoryDismissed) },
        )
    }
}

@Composable
internal fun LabeledRow(label: String, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SectionLabel(label, Modifier.weight(1f))
        content()
    }
}

@Composable
internal fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    FormSectionLabel(text, modifier)
}

@Composable
internal fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun ErrorText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

internal fun accountLabel(type: EntryType): StringResource = when (type) {
    EntryType.EXPENSE -> Res.string.tx_account_expense
    EntryType.INCOME -> Res.string.tx_account_income
    EntryType.TRANSFER -> Res.string.tx_account_from
    EntryType.REFUND -> Res.string.tx_account_expense
    EntryType.CARD_PAYMENT -> Res.string.tx_account_from
    EntryType.ADJUSTMENT -> Res.string.tx_account
}

val EntryType.label: StringResource
    get() = when (this) {
        EntryType.EXPENSE -> Res.string.entry_type_expense
        EntryType.INCOME -> Res.string.entry_type_income
        EntryType.TRANSFER -> Res.string.entry_type_transfer
        EntryType.REFUND -> Res.string.entry_type_refund
        EntryType.CARD_PAYMENT -> Res.string.ledger_card_payment
        EntryType.ADJUSTMENT -> Res.string.ledger_balance_adjustment
    }
