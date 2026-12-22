package io.github.chsssssss.moneybook.feature.yearend.presentation.setting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.AmountVisualTransformation
import io.github.chsssssss.moneybook.core.designsystem.component.ConfirmDialog
import io.github.chsssssss.moneybook.core.designsystem.component.FormSectionLabel
import io.github.chsssssss.moneybook.core.designsystem.component.PrimaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.SecondaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.clearFocusOnTap
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.navigation.BackGuard
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_save
import moneybook.shared.generated.resources.statistics_year_title
import moneybook.shared.generated.resources.tx_discard_body
import moneybook.shared.generated.resources.tx_discard_confirm
import moneybook.shared.generated.resources.tx_discard_edit_title
import moneybook.shared.generated.resources.tx_discard_keep
import moneybook.shared.generated.resources.yet_copy_previous
import moneybook.shared.generated.resources.yet_error_rate
import moneybook.shared.generated.resources.yet_field_base_limit
import moneybook.shared.generated.resources.yet_field_credit_rate
import moneybook.shared.generated.resources.yet_field_culture_rate
import moneybook.shared.generated.resources.yet_field_debit_rate
import moneybook.shared.generated.resources.yet_field_extra_limit
import moneybook.shared.generated.resources.yet_field_housing_limit
import moneybook.shared.generated.resources.yet_field_lease_loan_rate
import moneybook.shared.generated.resources.yet_field_market_rate
import moneybook.shared.generated.resources.yet_field_minimum_rate
import moneybook.shared.generated.resources.yet_field_rent_limit
import moneybook.shared.generated.resources.yet_field_rent_rate
import moneybook.shared.generated.resources.yet_field_salary
import moneybook.shared.generated.resources.yet_field_subscription_limit
import moneybook.shared.generated.resources.yet_field_subscription_rate
import moneybook.shared.generated.resources.yet_field_transport_rate
import moneybook.shared.generated.resources.yet_section_basic
import moneybook.shared.generated.resources.yet_section_card
import moneybook.shared.generated.resources.yet_section_card_help
import moneybook.shared.generated.resources.yet_section_housing
import moneybook.shared.generated.resources.yet_setting_help
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** 연도별 연말정산 기준 입력. 공제율·한도는 앱이 채우지 않고 사용자가 넣는다. */
@Composable
fun YearEndTaxSettingScreen(
    year: Int,
    onDone: () -> Unit,
    topBarKey: Any,
    modifier: Modifier = Modifier,
    viewModel: YearEndTaxSettingViewModel = koinViewModel { parametersOf(YearEndTaxSettingArgs(year)) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    if (state.isLoading) return

    val spacing = MoneybookTheme.spacing
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    BackGuard(owner = topBarKey, enabled = state.hasUnsavedChanges) { confirmDiscard = true }

    Column(
        modifier.fillMaxSize().imePadding().clearFocusOnTap().verticalScroll(rememberScrollState()).padding(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Text(stringResource(Res.string.statistics_year_title, state.year), style = MaterialTheme.typography.titleLarge)
        HelpText(stringResource(Res.string.yet_setting_help))
        if (state.canCopyPrevious) {
            SecondaryActionButton(
                stringResource(Res.string.yet_copy_previous, state.year - 1),
                onClick = { viewModel.onEvent(YearEndTaxSettingUiEvent.CopyPrevious) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        FormSectionLabel(stringResource(Res.string.yet_section_basic))
        BASIC_FIELDS.forEach { ValueField(it, state, viewModel::onEvent) }
        FormSectionLabel(stringResource(Res.string.yet_section_card))
        HelpText(stringResource(Res.string.yet_section_card_help))
        CARD_FIELDS.forEach { ValueField(it, state, viewModel::onEvent) }
        FormSectionLabel(stringResource(Res.string.yet_section_housing))
        HOUSING_FIELDS.forEach { ValueField(it, state, viewModel::onEvent) }
        PrimaryActionButton(
            text = stringResource(Res.string.action_save),
            onClick = { viewModel.onEvent(YearEndTaxSettingUiEvent.Save) },
            enabled = !state.isSaving,
        )
    }

    if (confirmDiscard) {
        ConfirmDialog(
            title = stringResource(Res.string.tx_discard_edit_title),
            body = stringResource(Res.string.tx_discard_body),
            confirmLabel = stringResource(Res.string.tx_discard_confirm),
            dismissLabel = stringResource(Res.string.tx_discard_keep),
            destructive = true,
            onConfirm = {
                confirmDiscard = false
                onDone()
            },
            onDismiss = { confirmDiscard = false },
        )
    }
}

@Composable
private fun ValueField(field: TaxField, state: YearEndTaxSettingUiState, onEvent: (YearEndTaxSettingUiEvent) -> Unit) {
    val isError = field in state.errors
    OutlinedTextField(
        value = state.values[field].orEmpty(),
        onValueChange = { onEvent(YearEndTaxSettingUiEvent.ValueChanged(field, it)) },
        label = { Text(stringResource(field.label)) },
        singleLine = true,
        isError = isError,
        supportingText = if (isError && field.isRate) ({ Text(stringResource(Res.string.yet_error_rate)) }) else null,
        visualTransformation = if (field.isRate) VisualTransformation.None else AmountVisualTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = if (field.isRate) KeyboardType.Decimal else KeyboardType.Number),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun HelpText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private val BASIC_FIELDS = listOf(TaxField.TOTAL_SALARY, TaxField.MINIMUM_RATE)
private val CARD_FIELDS = listOf(
    TaxField.CREDIT_RATE, TaxField.DEBIT_RATE, TaxField.TRANSPORT_RATE, TaxField.CULTURE_RATE, TaxField.MARKET_RATE,
    TaxField.BASE_LIMIT, TaxField.EXTRA_LIMIT,
)
private val HOUSING_FIELDS = listOf(
    TaxField.SUBSCRIPTION_RATE, TaxField.SUBSCRIPTION_LIMIT, TaxField.RENT_RATE, TaxField.RENT_LIMIT,
    TaxField.LEASE_LOAN_RATE, TaxField.HOUSING_LIMIT,
)

private val TaxField.label: StringResource
    get() = when (this) {
        TaxField.TOTAL_SALARY -> Res.string.yet_field_salary
        TaxField.MINIMUM_RATE -> Res.string.yet_field_minimum_rate
        TaxField.CREDIT_RATE -> Res.string.yet_field_credit_rate
        TaxField.DEBIT_RATE -> Res.string.yet_field_debit_rate
        TaxField.TRANSPORT_RATE -> Res.string.yet_field_transport_rate
        TaxField.CULTURE_RATE -> Res.string.yet_field_culture_rate
        TaxField.MARKET_RATE -> Res.string.yet_field_market_rate
        TaxField.BASE_LIMIT -> Res.string.yet_field_base_limit
        TaxField.EXTRA_LIMIT -> Res.string.yet_field_extra_limit
        TaxField.SUBSCRIPTION_RATE -> Res.string.yet_field_subscription_rate
        TaxField.SUBSCRIPTION_LIMIT -> Res.string.yet_field_subscription_limit
        TaxField.RENT_RATE -> Res.string.yet_field_rent_rate
        TaxField.RENT_LIMIT -> Res.string.yet_field_rent_limit
        TaxField.LEASE_LOAN_RATE -> Res.string.yet_field_lease_loan_rate
        TaxField.HOUSING_LIMIT -> Res.string.yet_field_housing_limit
    }
