package io.github.chsssssss.moneybook.feature.savings.presentation.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.PrimaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.clearFocusOnTap
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.feature.savings.domain.model.InterestMethod
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsTermsError
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsType
import io.github.chsssssss.moneybook.feature.savings.domain.model.TaxType
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.SavingsInputError
import io.github.chsssssss.moneybook.feature.savings.presentation.component.AccountChooser
import io.github.chsssssss.moneybook.feature.savings.presentation.component.ChipRow
import io.github.chsssssss.moneybook.feature.savings.presentation.component.DateDialog
import io.github.chsssssss.moneybook.feature.savings.presentation.component.DateRow
import io.github.chsssssss.moneybook.feature.savings.presentation.component.ErrorText
import io.github.chsssssss.moneybook.feature.savings.presentation.component.EstimateCard
import io.github.chsssssss.moneybook.feature.savings.presentation.component.Hint
import io.github.chsssssss.moneybook.feature.savings.presentation.component.NumberField
import io.github.chsssssss.moneybook.feature.savings.presentation.component.SectionLabel
import io.github.chsssssss.moneybook.feature.savings.presentation.component.label
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_save
import moneybook.shared.generated.resources.savings_error_account
import moneybook.shared.generated.resources.savings_error_amount_negative
import moneybook.shared.generated.resources.savings_error_amount_too_large
import moneybook.shared.generated.resources.savings_error_initial_future
import moneybook.shared.generated.resources.savings_error_initial_required
import moneybook.shared.generated.resources.savings_error_initial_without_amount
import moneybook.shared.generated.resources.savings_error_institution_too_long
import moneybook.shared.generated.resources.savings_error_maturity
import moneybook.shared.generated.resources.savings_error_monthly_not_allowed
import moneybook.shared.generated.resources.savings_error_monthly_required
import moneybook.shared.generated.resources.savings_error_name_blank
import moneybook.shared.generated.resources.savings_error_name_too_long
import moneybook.shared.generated.resources.savings_error_payment_day
import moneybook.shared.generated.resources.savings_error_rate
import moneybook.shared.generated.resources.savings_error_term_too_long
import moneybook.shared.generated.resources.savings_error_withdrawal_required
import moneybook.shared.generated.resources.savings_initial_amount
import moneybook.shared.generated.resources.savings_institution
import moneybook.shared.generated.resources.savings_first_payment_help
import moneybook.shared.generated.resources.savings_interest_method
import moneybook.shared.generated.resources.savings_maturity_date
import moneybook.shared.generated.resources.savings_monthly_amount
import moneybook.shared.generated.resources.savings_name
import moneybook.shared.generated.resources.savings_opening_balance
import moneybook.shared.generated.resources.savings_opening_balance_help
import moneybook.shared.generated.resources.savings_payment_day
import moneybook.shared.generated.resources.savings_payment_rule_help
import moneybook.shared.generated.resources.savings_rate
import moneybook.shared.generated.resources.savings_record_initial
import moneybook.shared.generated.resources.savings_record_initial_help
import moneybook.shared.generated.resources.savings_start_date
import moneybook.shared.generated.resources.savings_tax_type
import moneybook.shared.generated.resources.savings_term_months
import moneybook.shared.generated.resources.savings_type
import moneybook.shared.generated.resources.savings_withdrawal_account
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private enum class DateTarget { START, MATURITY }

/** 예적금 등록. 조건을 바꿀 때마다 만기 예상(참고용)을 다시 보여 준다. */
@Composable
fun SavingsEditScreen(
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SavingsEditViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    if (state.isLoading) return
    SavingsEditContent(state, viewModel::onEvent, modifier)
}

@Composable
private fun SavingsEditContent(
    state: SavingsEditUiState,
    onEvent: (SavingsEditUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    var dateTarget by rememberSaveable { mutableStateOf<DateTarget?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .clearFocusOnTap()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg, vertical = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        SectionLabel(stringResource(Res.string.savings_type))
        ChipRow(SavingsType.entries, state.type, { stringResource(it.label) }) { onEvent(SavingsEditUiEvent.TypeSelected(it)) }

        OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            value = state.name,
            onValueChange = { onEvent(SavingsEditUiEvent.NameChanged(it)) },
            label = { Text(stringResource(Res.string.savings_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            value = state.institution,
            onValueChange = { onEvent(SavingsEditUiEvent.InstitutionChanged(it)) },
            label = { Text(stringResource(Res.string.savings_institution)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        DateRow(stringResource(Res.string.savings_start_date), state.startDate) { dateTarget = DateTarget.START }
        DateRow(stringResource(Res.string.savings_maturity_date), state.maturityDate) { dateTarget = DateTarget.MATURITY }
        ChipRow(SavingsEditViewModel.TERM_CHOICES, null, { stringResource(Res.string.savings_term_months, it) }) {
            onEvent(SavingsEditUiEvent.TermSelected(it))
        }

        if (state.hasInitialAmountField) {
            NumberField(
                state.initialAmountText,
                stringResource(Res.string.savings_initial_amount),
                { onEvent(SavingsEditUiEvent.InitialAmountChanged(it)) },
                isError = SavingsField.INITIAL_AMOUNT in state.invalidFields,
                amount = true,
            )
        }
        if (state.hasMonthlyPayment) {
            NumberField(
                state.monthlyAmountText,
                stringResource(Res.string.savings_monthly_amount),
                { onEvent(SavingsEditUiEvent.MonthlyAmountChanged(it)) },
                isError = SavingsField.MONTHLY_AMOUNT in state.invalidFields,
                amount = true,
            )
            Hint(stringResource(Res.string.savings_first_payment_help))
            NumberField(
                state.paymentDayText,
                stringResource(Res.string.savings_payment_day),
                { onEvent(SavingsEditUiEvent.PaymentDayChanged(it)) },
                isError = SavingsField.PAYMENT_DAY in state.invalidFields,
            )
            Hint(stringResource(Res.string.savings_payment_rule_help))
        }

        NumberField(
            state.rateText,
            stringResource(Res.string.savings_rate),
            { onEvent(SavingsEditUiEvent.RateChanged(it)) },
            isError = SavingsField.RATE in state.invalidFields,
            decimal = true,
        )
        SectionLabel(stringResource(Res.string.savings_interest_method))
        ChipRow(InterestMethod.entries, state.interestMethod, { stringResource(it.label) }) {
            onEvent(SavingsEditUiEvent.InterestMethodSelected(it))
        }
        SectionLabel(stringResource(Res.string.savings_tax_type))
        ChipRow(TaxType.entries, state.taxType, { stringResource(it.label) }) { onEvent(SavingsEditUiEvent.TaxTypeSelected(it)) }

        NumberField(
            state.openingBalanceText,
            stringResource(Res.string.savings_opening_balance),
            { onEvent(SavingsEditUiEvent.OpeningBalanceChanged(it)) },
            isError = SavingsField.OPENING_BALANCE in state.invalidFields,
            amount = true,
        )
        Hint(stringResource(Res.string.savings_opening_balance_help))

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.savings_record_initial), style = MaterialTheme.typography.bodyLarge)
                Hint(stringResource(Res.string.savings_record_initial_help))
            }
            Switch(
                checked = state.recordInitialTransfer,
                onCheckedChange = { onEvent(SavingsEditUiEvent.RecordInitialTransferChanged(it)) },
            )
        }
        if (state.needsPaymentAccount) {
            AccountChooser(stringResource(Res.string.savings_withdrawal_account), state.accounts, state.withdrawalAccountId) {
                onEvent(SavingsEditUiEvent.WithdrawalAccountSelected(it))
            }
        }

        EstimateCard(state.estimate)
        state.errors.map { it.message() }.distinct().forEach { ErrorText(it) }
        PrimaryActionButton(
            text = stringResource(Res.string.action_save),
            onClick = { onEvent(SavingsEditUiEvent.Save) },
            enabled = !state.isSaving,
        )
    }

    dateTarget?.let { target ->
        DateDialog(
            initial = if (target == DateTarget.START) state.startDate else state.maturityDate,
            onDismiss = { dateTarget = null },
            onConfirm = { date ->
                dateTarget = null
                onEvent(
                    when (target) {
                        DateTarget.START -> SavingsEditUiEvent.StartDateSelected(date)
                        DateTarget.MATURITY -> SavingsEditUiEvent.MaturityDateSelected(date)
                    },
                )
            },
        )
    }
}

@Composable
private fun SavingsInputError.message(): String = when (this) {
    SavingsInputError.NameBlank -> stringResource(Res.string.savings_error_name_blank)
    SavingsInputError.NameTooLong -> stringResource(Res.string.savings_error_name_too_long)
    SavingsInputError.InstitutionTooLong -> stringResource(Res.string.savings_error_institution_too_long)
    SavingsInputError.OpeningBalanceNegative -> stringResource(Res.string.savings_error_amount_negative)
    SavingsInputError.WithdrawalAccountRequired -> stringResource(Res.string.savings_error_withdrawal_required)
    is SavingsInputError.AccountNotFound, is SavingsInputError.AccountInactive -> stringResource(Res.string.savings_error_account)
    SavingsInputError.InitialTransferInFuture -> stringResource(Res.string.savings_error_initial_future)
    SavingsInputError.InitialTransferWithoutAmount -> stringResource(Res.string.savings_error_initial_without_amount)
    is SavingsInputError.Terms -> when (error) {
        SavingsTermsError.NegativeAmount -> stringResource(Res.string.savings_error_amount_negative)
        SavingsTermsError.AmountTooLarge -> stringResource(Res.string.savings_error_amount_too_large)
        SavingsTermsError.InitialAmountRequired -> stringResource(Res.string.savings_error_initial_required)
        SavingsTermsError.MonthlyAmountRequired -> stringResource(Res.string.savings_error_monthly_required)
        SavingsTermsError.MonthlyAmountNotAllowed -> stringResource(Res.string.savings_error_monthly_not_allowed)
        SavingsTermsError.PaymentDayOutOfRange -> stringResource(Res.string.savings_error_payment_day)
        SavingsTermsError.MaturityNotAfterStart -> stringResource(Res.string.savings_error_maturity)
        SavingsTermsError.TermTooLong -> stringResource(Res.string.savings_error_term_too_long)
        SavingsTermsError.RateOutOfRange -> stringResource(Res.string.savings_error_rate)
    }
}
