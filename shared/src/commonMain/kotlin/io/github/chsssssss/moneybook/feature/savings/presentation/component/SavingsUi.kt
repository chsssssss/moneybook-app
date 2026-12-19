package io.github.chsssssss.moneybook.feature.savings.presentation.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import io.github.chsssssss.moneybook.core.datetime.UtcDateMillis
import io.github.chsssssss.moneybook.core.designsystem.component.AmountKind
import io.github.chsssssss.moneybook.core.designsystem.component.AmountText
import io.github.chsssssss.moneybook.core.designsystem.component.FormSectionLabel
import io.github.chsssssss.moneybook.core.designsystem.component.NoticeBox
import io.github.chsssssss.moneybook.core.designsystem.component.fullDateLabel
import io.github.chsssssss.moneybook.core.designsystem.theme.AmountTextStyles
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.feature.savings.domain.model.InterestEstimate
import io.github.chsssssss.moneybook.feature.savings.domain.model.InterestMethod
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsStatus
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsType
import io.github.chsssssss.moneybook.feature.savings.domain.model.TaxType
import kotlinx.datetime.LocalDate
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_cancel
import moneybook.shared.generated.resources.action_ok
import moneybook.shared.generated.resources.savings_error_number
import moneybook.shared.generated.resources.savings_estimate_net
import moneybook.shared.generated.resources.savings_estimate_notice
import moneybook.shared.generated.resources.savings_estimate_pre_tax
import moneybook.shared.generated.resources.savings_estimate_principal
import moneybook.shared.generated.resources.savings_estimate_tax
import moneybook.shared.generated.resources.savings_estimate_title
import moneybook.shared.generated.resources.savings_estimate_total
import moneybook.shared.generated.resources.savings_estimate_unavailable
import moneybook.shared.generated.resources.savings_method_compound
import moneybook.shared.generated.resources.savings_method_simple
import moneybook.shared.generated.resources.savings_no_accounts
import moneybook.shared.generated.resources.savings_status_matured
import moneybook.shared.generated.resources.savings_status_terminated
import moneybook.shared.generated.resources.savings_tax_free
import moneybook.shared.generated.resources.savings_tax_general
import moneybook.shared.generated.resources.savings_type_fixed
import moneybook.shared.generated.resources.savings_type_flexible
import moneybook.shared.generated.resources.savings_type_installment
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal val SavingsType.label: StringResource
    get() = when (this) {
        SavingsType.FIXED_DEPOSIT -> Res.string.savings_type_fixed
        SavingsType.INSTALLMENT_SAVINGS -> Res.string.savings_type_installment
        SavingsType.FLEXIBLE_SAVINGS -> Res.string.savings_type_flexible
    }

internal val InterestMethod.label: StringResource
    get() = when (this) {
        InterestMethod.SIMPLE -> Res.string.savings_method_simple
        InterestMethod.MONTHLY_COMPOUND -> Res.string.savings_method_compound
    }

internal val TaxType.label: StringResource
    get() = when (this) {
        TaxType.GENERAL -> Res.string.savings_tax_general
        TaxType.TAX_FREE -> Res.string.savings_tax_free
    }

/** 진행 중이면 null. */
internal val SavingsStatus.closedLabel: StringResource?
    get() = when (this) {
        SavingsStatus.ACTIVE -> null
        SavingsStatus.MATURED -> Res.string.savings_status_matured
        SavingsStatus.TERMINATED -> Res.string.savings_status_terminated
    }

/** 만기 예상 카드. 항상 "참고용" 안내를 함께 보여 준다. */
@Composable
internal fun EstimateCard(estimate: InterestEstimate?, modifier: Modifier = Modifier) {
    val spacing = MoneybookTheme.spacing
    Card(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(Modifier.padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            FormSectionLabel(stringResource(Res.string.savings_estimate_title))
            if (estimate == null) {
                Hint(stringResource(Res.string.savings_estimate_unavailable))
            } else {
                LabeledAmount(stringResource(Res.string.savings_estimate_principal), estimate.principal)
                LabeledAmount(stringResource(Res.string.savings_estimate_pre_tax), estimate.preTaxInterest)
                LabeledAmount(stringResource(Res.string.savings_estimate_tax), estimate.totalTax)
                LabeledAmount(stringResource(Res.string.savings_estimate_net), estimate.netInterest)
                HorizontalDivider(Modifier.padding(vertical = spacing.xs))
                LabeledAmount(stringResource(Res.string.savings_estimate_total), estimate.maturityAmount, emphasized = true)
            }
            Hint(stringResource(Res.string.savings_estimate_notice))
        }
    }
}

@Composable
internal fun LabeledAmount(label: String, amount: Long, emphasized: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (emphasized) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        AmountText(amount, AmountKind.NEUTRAL, style = if (emphasized) AmountTextStyles.medium else AmountTextStyles.small)
    }
}

@Composable
internal fun LabeledText(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ChipRow(options: List<T>, selected: T?, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.xs),
    ) {
        options.forEach { option ->
            FilterChip(selected = option == selected, onClick = { onSelect(option) }, label = { Text(label(option)) })
        }
    }
}

@Composable
internal fun AccountChooser(label: String, accounts: List<Account>, selectedId: String?, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.xs)) {
        SectionLabel(label)
        if (accounts.isEmpty()) {
            Hint(stringResource(Res.string.savings_no_accounts))
        } else {
            ChipRow(accounts, accounts.firstOrNull { it.id == selectedId }, { it.name }) { onSelect(it.id) }
        }
    }
}

@Composable
internal fun NumberField(
    value: String,
    label: String,
    onChange: (String) -> Unit,
    isError: Boolean = false,
    decimal: Boolean = false,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    OutlinedTextField(
        value = value,
        shape = MaterialTheme.shapes.medium,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        isError = isError,
        supportingText = if (isError) {
            { Text(stringResource(Res.string.savings_error_number)) }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
internal fun DateRow(label: String, date: LocalDate?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium)
            .padding(start = MoneybookTheme.spacing.lg, end = MoneybookTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionLabel(label, Modifier.weight(1f))
        TextButton(onClick = onClick) { Text(date?.let { fullDateLabel(it) }.orEmpty()) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateDialog(initial: LocalDate?, onDismiss: () -> Unit, onConfirm: (LocalDate) -> Unit) {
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
internal fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    FormSectionLabel(text, modifier)
}

@Composable
internal fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun Notice(text: String) {
    NoticeBox(text)
}

@Composable
internal fun ErrorText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}
