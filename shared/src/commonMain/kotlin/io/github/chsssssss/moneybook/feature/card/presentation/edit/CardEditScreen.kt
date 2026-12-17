package io.github.chsssssss.moneybook.feature.card.presentation.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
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
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.feature.card.domain.usecase.CardInputError
import io.github.chsssssss.moneybook.feature.card.presentation.component.label
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_save
import moneybook.shared.generated.resources.card_activate
import moneybook.shared.generated.resources.card_billing
import moneybook.shared.generated.resources.card_billing_help
import moneybook.shared.generated.resources.card_billing_start_day
import moneybook.shared.generated.resources.card_day_suffix
import moneybook.shared.generated.resources.card_deactivate
import moneybook.shared.generated.resources.card_error_account
import moneybook.shared.generated.resources.card_error_account_required
import moneybook.shared.generated.resources.card_error_billing_incomplete
import moneybook.shared.generated.resources.card_error_billing_range
import moneybook.shared.generated.resources.card_error_kind
import moneybook.shared.generated.resources.card_error_name_blank
import moneybook.shared.generated.resources.card_error_name_too_long
import moneybook.shared.generated.resources.card_error_not_found
import moneybook.shared.generated.resources.card_inactive_notice
import moneybook.shared.generated.resources.card_kind
import moneybook.shared.generated.resources.card_kind_locked
import moneybook.shared.generated.resources.card_linked_account_check
import moneybook.shared.generated.resources.card_linked_account_credit
import moneybook.shared.generated.resources.card_name
import moneybook.shared.generated.resources.card_name_hint
import moneybook.shared.generated.resources.card_no_account
import moneybook.shared.generated.resources.card_payment_day
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** 카드 직접 등록·수정(명세 8.1). [cardId]가 null이면 새 카드. 저장하면 [onDone]을 부른다. */
@Composable
fun CardEditScreen(
    cardId: String?,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CardEditViewModel = koinViewModel { parametersOf(CardEditArgs(cardId)) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    CardEditContent(state, viewModel::onEvent, modifier)
}

@Composable
private fun CardEditContent(
    state: CardEditUiState,
    onEvent: (CardEditUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    if (state.notFound) {
        Text(
            stringResource(Res.string.card_error_not_found),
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
                stringResource(Res.string.card_inactive_notice),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val nameError = state.errors.firstOrNull { it is CardInputError.NameBlank || it is CardInputError.NameTooLong }
        OutlinedTextField(
            value = state.name,
            onValueChange = { onEvent(CardEditUiEvent.NameChanged(it)) },
            label = { Text(stringResource(Res.string.card_name)) },
            placeholder = { Text(stringResource(Res.string.card_name_hint)) },
            singleLine = true,
            isError = nameError != null,
            supportingText = nameError?.let { { Text(it.message()) } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )

        SectionLabel(stringResource(Res.string.card_kind))
        Column(Modifier.selectableGroup()) {
            CardKind.entries.forEach { kind ->
                RadioRow(
                    text = stringResource(kind.label),
                    selected = state.kind == kind,
                    enabled = state.isNew,
                    onClick = { onEvent(CardEditUiEvent.KindSelected(kind)) },
                )
            }
        }
        if (!state.isNew) HelpText(stringResource(Res.string.card_kind_locked))

        val isCheck = state.kind == CardKind.CHECK
        SectionLabel(
            stringResource(if (isCheck) Res.string.card_linked_account_check else Res.string.card_linked_account_credit),
        )
        Column(Modifier.selectableGroup()) {
            if (!isCheck) {
                RadioRow(
                    text = stringResource(Res.string.card_no_account),
                    selected = state.linkedAccountId == null,
                    onClick = { onEvent(CardEditUiEvent.AccountSelected(null)) },
                )
            }
            state.accounts.forEach { account ->
                RadioRow(
                    text = account.name,
                    selected = state.linkedAccountId == account.id,
                    onClick = { onEvent(CardEditUiEvent.AccountSelected(account.id)) },
                )
            }
        }
        state.errors.firstOrNull { it.isAccountError() }?.let { ErrorText(it.message()) }

        if (state.showsBilling) {
            SectionLabel(stringResource(Res.string.card_billing))
            HelpText(stringResource(Res.string.card_billing_help))
            val billingError = state.errors.any {
                it is CardInputError.BillingIncomplete || it is CardInputError.BillingDayOutOfRange
            }
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                DayField(
                    value = state.billingStartText,
                    label = stringResource(Res.string.card_billing_start_day),
                    isError = billingError,
                    onValueChange = { onEvent(CardEditUiEvent.BillingStartChanged(it)) },
                    modifier = Modifier.weight(1f),
                )
                DayField(
                    value = state.paymentDayText,
                    label = stringResource(Res.string.card_payment_day),
                    isError = billingError,
                    onValueChange = { onEvent(CardEditUiEvent.PaymentDayChanged(it)) },
                    modifier = Modifier.weight(1f),
                )
            }
            state.errors.firstOrNull { it is CardInputError.BillingIncomplete || it is CardInputError.BillingDayOutOfRange }
                ?.let { ErrorText(it.message()) }
        }
        state.errors.firstOrNull { it is CardInputError.KindChangeNotAllowed || it is CardInputError.BillingNotForCheckCard }
            ?.let { ErrorText(it.message()) }

        Button(
            onClick = { onEvent(CardEditUiEvent.Save) },
            enabled = !state.isSaving,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(Res.string.action_save)) }

        if (!state.isNew) {
            OutlinedButton(
                onClick = { onEvent(if (state.isActive) CardEditUiEvent.Deactivate else CardEditUiEvent.Activate) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(if (state.isActive) Res.string.card_deactivate else Res.string.card_activate))
            }
        }
    }
}

@Composable
private fun RadioRow(text: String, selected: Boolean, onClick: () -> Unit, enabled: Boolean = true) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = MoneybookTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Text(text, modifier = Modifier.padding(start = MoneybookTheme.spacing.md))
    }
}

@Composable
private fun DayField(
    value: String,
    label: String,
    isError: Boolean,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        suffix = { Text(stringResource(Res.string.card_day_suffix)) },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        modifier = modifier,
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun HelpText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ErrorText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

private fun CardInputError.isAccountError(): Boolean =
    this is CardInputError.LinkedAccountRequired || this is CardInputError.AccountNotFound || this is CardInputError.AccountInactive

@Composable
private fun CardInputError.message(): String = when (this) {
    CardInputError.NameBlank -> stringResource(Res.string.card_error_name_blank)
    CardInputError.NameTooLong -> stringResource(Res.string.card_error_name_too_long)
    CardInputError.LinkedAccountRequired -> stringResource(Res.string.card_error_account_required)
    is CardInputError.AccountNotFound, is CardInputError.AccountInactive -> stringResource(Res.string.card_error_account)
    CardInputError.BillingIncomplete -> stringResource(Res.string.card_error_billing_incomplete)
    CardInputError.BillingDayOutOfRange -> stringResource(Res.string.card_error_billing_range)
    CardInputError.BillingNotForCheckCard, CardInputError.KindChangeNotAllowed -> stringResource(Res.string.card_error_kind)
}
