package io.github.chsssssss.moneybook.feature.asset.presentation.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.util.AmountInput
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.AccountInputError
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.AccountInputValidator
import io.github.chsssssss.moneybook.feature.asset.presentation.component.label
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.account_activate
import moneybook.shared.generated.resources.account_current_balance
import moneybook.shared.generated.resources.account_deactivate
import moneybook.shared.generated.resources.account_deactivate_confirm_body
import moneybook.shared.generated.resources.account_deactivate_confirm_title
import moneybook.shared.generated.resources.account_error_balance
import moneybook.shared.generated.resources.account_error_name_blank
import moneybook.shared.generated.resources.account_error_name_too_long
import moneybook.shared.generated.resources.account_error_not_found
import moneybook.shared.generated.resources.account_inactive_notice
import moneybook.shared.generated.resources.account_initial_balance
import moneybook.shared.generated.resources.account_initial_balance_help
import moneybook.shared.generated.resources.account_name
import moneybook.shared.generated.resources.account_name_hint
import moneybook.shared.generated.resources.account_negative_balance
import moneybook.shared.generated.resources.account_type
import moneybook.shared.generated.resources.action_cancel
import moneybook.shared.generated.resources.action_save
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * 계좌 등록·수정. [accountId]가 null이면 새 계좌. 저장하면 [onDone]을 부른다.
 */
@Composable
fun AccountEditScreen(
    accountId: String?,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AccountEditViewModel = koinViewModel { parametersOf(AccountEditArgs(accountId)) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    AccountEditContent(state, viewModel::onEvent, modifier)
}

/** Koin 파라미터로 null을 넘기지 않으려고 감싼다. */
data class AccountEditArgs(val accountId: String?)

@Composable
private fun AccountEditContent(
    state: AccountEditUiState,
    onEvent: (AccountEditUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    if (state.notFound) {
        Text(
            stringResource(Res.string.account_error_not_found),
            modifier = modifier.padding(spacing.lg),
            style = MaterialTheme.typography.bodyLarge,
        )
        return
    }
    if (state.isLoading) return

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        if (!state.isActive) {
            Text(
                stringResource(Res.string.account_inactive_notice),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        state.currentBalance?.let {
            Text(
                stringResource(Res.string.account_current_balance, MoneyFormatter.format(it)),
                style = MaterialTheme.typography.titleMedium,
            )
        }

        val nameError = state.errors.firstOrNull()
        OutlinedTextField(
            value = state.name,
            onValueChange = { onEvent(AccountEditUiEvent.NameChanged(it)) },
            label = { Text(stringResource(Res.string.account_name)) },
            placeholder = { Text(stringResource(Res.string.account_name_hint)) },
            singleLine = true,
            isError = nameError != null,
            supportingText = nameError?.let { { Text(it.message()) } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )

        SectionLabel(stringResource(Res.string.account_type))
        Column(Modifier.selectableGroup()) {
            AccountType.entries.forEach { type ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = state.type == type,
                            role = Role.RadioButton,
                            onClick = { onEvent(AccountEditUiEvent.TypeSelected(type)) },
                        )
                        .padding(vertical = spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = state.type == type, onClick = null)
                    Text(stringResource(type.label), modifier = Modifier.padding(start = spacing.md))
                }
            }
        }

        val magnitude = AmountInput.parse(state.balanceText) ?: 0L
        OutlinedTextField(
            value = state.balanceText,
            onValueChange = { onEvent(AccountEditUiEvent.BalanceChanged(it)) },
            label = { Text(stringResource(Res.string.account_initial_balance)) },
            singleLine = true,
            isError = state.balanceInvalid,
            supportingText = {
                Text(
                    if (state.balanceInvalid) {
                        stringResource(Res.string.account_error_balance)
                    } else {
                        stringResource(
                            Res.string.account_initial_balance_help,
                            MoneyFormatter.format(if (state.isNegative) -magnitude else magnitude),
                        )
                    },
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = state.isNegative,
                    role = Role.Checkbox,
                    onValueChange = { onEvent(AccountEditUiEvent.NegativeChanged(it)) },
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = state.isNegative, onCheckedChange = null)
            Text(stringResource(Res.string.account_negative_balance), modifier = Modifier.padding(start = spacing.md))
        }

        Button(
            onClick = { onEvent(AccountEditUiEvent.Save) },
            enabled = !state.isSaving,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(Res.string.action_save)) }

        if (!state.isNew) {
            OutlinedButton(
                onClick = {
                    onEvent(if (state.isActive) AccountEditUiEvent.Deactivate else AccountEditUiEvent.Activate)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(if (state.isActive) Res.string.account_deactivate else Res.string.account_activate))
            }
        }
    }

    if (state.confirmDeactivate) {
        AlertDialog(
            onDismissRequest = { onEvent(AccountEditUiEvent.DeactivateDismissed) },
            title = { Text(stringResource(Res.string.account_deactivate_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        Res.string.account_deactivate_confirm_body,
                        MoneyFormatter.format(state.currentBalance ?: 0L),
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = { onEvent(AccountEditUiEvent.DeactivateConfirmed) }) {
                    Text(stringResource(Res.string.account_deactivate))
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(AccountEditUiEvent.DeactivateDismissed) }) {
                    Text(stringResource(Res.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun AccountInputError.message(): String = when (this) {
    AccountInputError.NameBlank -> stringResource(Res.string.account_error_name_blank)
    AccountInputError.NameTooLong ->
        stringResource(Res.string.account_error_name_too_long, AccountInputValidator.MAX_NAME_LENGTH)
}
