package io.github.chsssssss.moneybook.feature.asset.presentation.detail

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
import androidx.compose.material3.FilledTonalButton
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
import io.github.chsssssss.moneybook.core.designsystem.theme.AmountTextStyles
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.AccountEntry
import io.github.chsssssss.moneybook.feature.asset.presentation.component.label
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.account_adjust
import moneybook.shared.generated.resources.account_adjust_actual
import moneybook.shared.generated.resources.account_adjust_delta
import moneybook.shared.generated.resources.account_adjust_error
import moneybook.shared.generated.resources.account_adjust_help
import moneybook.shared.generated.resources.account_adjust_no_change
import moneybook.shared.generated.resources.account_balance_as_of
import moneybook.shared.generated.resources.account_edit
import moneybook.shared.generated.resources.account_entries_empty
import moneybook.shared.generated.resources.account_error_not_found
import moneybook.shared.generated.resources.account_inactive_notice
import moneybook.shared.generated.resources.account_negative_balance
import moneybook.shared.generated.resources.account_open_savings_detail
import moneybook.shared.generated.resources.account_transfer
import moneybook.shared.generated.resources.action_cancel
import moneybook.shared.generated.resources.action_ok
import moneybook.shared.generated.resources.ledger_balance_adjustment
import moneybook.shared.generated.resources.ledger_card_payment
import moneybook.shared.generated.resources.ledger_refund_title
import moneybook.shared.generated.resources.ledger_transfer_title
import moneybook.shared.generated.resources.ledger_unknown
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** 계좌 상세: 오늘 잔액, 이체·잔액 보정·수정, 계좌별 거래 내역. */
@Composable
fun AccountDetailScreen(
    accountId: String,
    onEdit: () -> Unit,
    onTransfer: () -> Unit,
    onTransactionClick: (transactionId: String) -> Unit,
    onOpenSavings: (productId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AccountDetailViewModel = koinViewModel { parametersOf(AccountDetailArgs(accountId)) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AccountDetailContent(state, viewModel::onEvent, onEdit, onTransfer, onTransactionClick, onOpenSavings, modifier)
}

data class AccountDetailArgs(val accountId: String)

@Composable
private fun AccountDetailContent(
    state: AccountDetailUiState,
    onEvent: (AccountDetailUiEvent) -> Unit,
    onEdit: () -> Unit,
    onTransfer: () -> Unit,
    onTransactionClick: (String) -> Unit,
    onOpenSavings: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    val detail = state.detail
    Box(modifier.fillMaxSize()) {
        when {
            state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            state.isError -> ErrorContent(Modifier.align(Alignment.Center))
            state.notFound || detail == null -> Text(
                stringResource(Res.string.account_error_not_found),
                modifier = Modifier.padding(spacing.lg),
            )
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = spacing.xl)) {
                item(key = "summary") {
                    Card(Modifier.fillMaxWidth().padding(spacing.lg)) {
                        Column(Modifier.padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            Text(
                                stringResource(detail.account.type.label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(detail.account.name, style = MaterialTheme.typography.titleMedium)
                            AmountText(detail.balance, AmountKind.NEUTRAL, style = AmountTextStyles.large)
                            Text(
                                stringResource(Res.string.account_balance_as_of, monthDayLabel(detail.asOf)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (!detail.account.isActive) {
                                Text(
                                    stringResource(Res.string.account_inactive_notice),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                state.savingsProductId?.let { productId ->
                    item(key = "savings") {
                        FilledTonalButton(
                            onClick = { onOpenSavings(productId) },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.lg).padding(bottom = spacing.sm),
                        ) { Text(stringResource(Res.string.account_open_savings_detail)) }
                    }
                }
                item(key = "actions") {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = spacing.lg),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        // 비활성 계좌는 새 거래에 쓸 수 없으므로 이체·보정을 숨긴다.
                        if (detail.account.isActive) {
                            OutlinedButton(onClick = onTransfer) { Text(stringResource(Res.string.account_transfer)) }
                            OutlinedButton(onClick = { onEvent(AccountDetailUiEvent.AdjustClicked) }) {
                                Text(stringResource(Res.string.account_adjust))
                            }
                        }
                        OutlinedButton(onClick = onEdit) { Text(stringResource(Res.string.account_edit)) }
                    }
                }
                if (detail.entries.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            stringResource(Res.string.account_entries_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(spacing.lg),
                        )
                    }
                } else {
                    items(detail.entries, key = { it.transaction.id }) { entry ->
                        EntryRow(entry, state, onClick = { onTransactionClick(entry.transaction.id) })
                    }
                }
            }
        }
    }

    state.editor?.let { AdjustDialog(it, onEvent) }
    if (state.showNoChange) {
        AlertDialog(
            onDismissRequest = { onEvent(AccountDetailUiEvent.NoChangeDismissed) },
            text = { Text(stringResource(Res.string.account_adjust_no_change)) },
            confirmButton = {
                TextButton(onClick = { onEvent(AccountDetailUiEvent.NoChangeDismissed) }) { Text(stringResource(Res.string.action_ok)) }
            },
        )
    }
}

@Composable
private fun EntryRow(entry: AccountEntry, state: AccountDetailUiState, onClick: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    val unknown = stringResource(Res.string.ledger_unknown)
    val transaction = entry.transaction
    val title = when (transaction) {
        is Transaction.Income -> state.categoryNames[transaction.categoryId] ?: unknown
        is Transaction.Expense -> state.categoryNames[transaction.categoryId] ?: unknown
        is Transaction.Refund ->
            stringResource(Res.string.ledger_refund_title, state.categoryNames[transaction.categoryId] ?: unknown)
        is Transaction.Transfer -> stringResource(
            Res.string.ledger_transfer_title,
            state.accountNames[transaction.fromAccountId] ?: unknown,
            state.accountNames[transaction.toAccountId] ?: unknown,
        )
        is Transaction.CardPayment -> stringResource(Res.string.ledger_card_payment)
        is Transaction.BalanceAdjustment -> stringResource(Res.string.ledger_balance_adjustment)
    }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                listOfNotNull(monthDayLabel(transaction.date), transaction.description.takeIf { it.isNotBlank() })
                    .joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AmountText(
            entry.delta,
            if (entry.delta >= 0) AmountKind.INCOME else AmountKind.EXPENSE,
            signStyle = MoneyFormatter.SignStyle.ALWAYS,
        )
    }
}

@Composable
private fun AdjustDialog(editor: AdjustmentEditor, onEvent: (AccountDetailUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    AlertDialog(
        onDismissRequest = { onEvent(AccountDetailUiEvent.AdjustDismissed) },
        title = { Text(stringResource(Res.string.account_adjust)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(stringResource(Res.string.account_adjust_help), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = editor.actualText,
                    onValueChange = { onEvent(AccountDetailUiEvent.ActualChanged(it)) },
                    label = { Text(stringResource(Res.string.account_adjust_actual)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = editor.errors.isNotEmpty(),
                    supportingText = {
                        when {
                            editor.errors.isNotEmpty() -> Text(stringResource(Res.string.account_adjust_error))
                            editor.delta != null -> Text(
                                stringResource(
                                    Res.string.account_adjust_delta,
                                    MoneyFormatter.format(editor.delta, MoneyFormatter.SignStyle.ALWAYS),
                                ),
                            )
                        }
                    },
                )
                Row(
                    Modifier.fillMaxWidth().toggleable(
                        value = editor.isNegative,
                        role = Role.Checkbox,
                        onValueChange = { onEvent(AccountDetailUiEvent.NegativeChanged(it)) },
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = editor.isNegative, onCheckedChange = null)
                    Text(stringResource(Res.string.account_negative_balance), modifier = Modifier.padding(start = spacing.sm))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onEvent(AccountDetailUiEvent.AdjustConfirmed) },
                enabled = editor.delta != null && !editor.isSaving,
            ) { Text(stringResource(Res.string.action_ok)) }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(AccountDetailUiEvent.AdjustDismissed) }) { Text(stringResource(Res.string.action_cancel)) }
        },
    )
}
