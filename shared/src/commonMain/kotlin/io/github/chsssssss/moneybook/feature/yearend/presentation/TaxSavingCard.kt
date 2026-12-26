package io.github.chsssssss.moneybook.feature.yearend.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.chsssssss.moneybook.core.designsystem.component.AmountVisualTransformation
import io.github.chsssssss.moneybook.core.designsystem.component.FitText
import io.github.chsssssss.moneybook.core.designsystem.component.NoticeBox
import io.github.chsssssss.moneybook.core.designsystem.component.PrimaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.SecondaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.expandable
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.yearend.domain.model.TaxSavingResult
import io.github.chsssssss.moneybook.feature.yearend.domain.model.YearEndTaxSummary
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxSavingEngine
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_save
import moneybook.shared.generated.resources.ic_expand_more
import moneybook.shared.generated.resources.yet_card_deduction
import moneybook.shared.generated.resources.yet_lease_loan
import moneybook.shared.generated.resources.yet_rent
import moneybook.shared.generated.resources.yet_saving_about
import moneybook.shared.generated.resources.yet_saving_capped
import moneybook.shared.generated.resources.yet_saving_edit
import moneybook.shared.generated.resources.yet_saving_field_base
import moneybook.shared.generated.resources.yet_saving_field_rent
import moneybook.shared.generated.resources.yet_saving_field_tax
import moneybook.shared.generated.resources.yet_saving_form_help
import moneybook.shared.generated.resources.yet_saving_housing_both
import moneybook.shared.generated.resources.yet_saving_local
import moneybook.shared.generated.resources.yet_saving_need_setting
import moneybook.shared.generated.resources.yet_saving_no_deduction
import moneybook.shared.generated.resources.yet_saving_no_tax
import moneybook.shared.generated.resources.yet_saving_note
import moneybook.shared.generated.resources.yet_saving_open
import moneybook.shared.generated.resources.yet_saving_open_body
import moneybook.shared.generated.resources.yet_saving_rate_year
import moneybook.shared.generated.resources.yet_saving_title
import moneybook.shared.generated.resources.yet_saving_where
import moneybook.shared.generated.resources.yet_saving_where_body
import moneybook.shared.generated.resources.yet_subscription
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** 맨 위 '줄어드는 세금 보기' 줄. 누르면 그 자리에서 입력 칸이나 항목별 금액을 펼친다. */
@Composable
internal fun TaxSavingCard(summary: YearEndTaxSummary, state: TaxSavingUiState, onEvent: (YearEndTaxUiEvent) -> Unit) {
    val result = summary.taxSaving
    if (result == TaxSavingResult.UnsupportedYear) return
    val form = state.form
    WhiteCard(border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)) {
        Header(state.isExpanded, onToggle = { onEvent(YearEndTaxUiEvent.SavingToggled) }) {
            if (result is TaxSavingResult.Ready && form == null) {
                NoteText(stringResource(Res.string.yet_saving_title))
                FitText(aboutAmount(result.total), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            } else {
                CardTitle(stringResource(Res.string.yet_saving_open))
                if (!state.isExpanded) NoteText(stringResource(Res.string.yet_saving_open_body))
            }
        }
        if (state.isExpanded) {
            when {
                form != null -> ReceiptInputs(summary.year - 1, form, onEvent)
                result is TaxSavingResult.Ready -> Breakdown(summary, result, onEvent)
                result == TaxSavingResult.DeductionMissing -> NoteText(stringResource(Res.string.yet_saving_need_setting))
            }
        }
    }
}

@Composable
private fun Header(expanded: Boolean, onToggle: () -> Unit, content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().expandable(expanded, onToggle),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm),
    ) {
        Column(Modifier.weight(1f)) { content() }
        Icon(
            painterResource(Res.drawable.ic_expand_more),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.rotate(if (expanded) 180f else 0f),
        )
    }
}

@Composable
private fun Breakdown(summary: YearEndTaxSummary, saving: TaxSavingResult.Ready, onEvent: (YearEndTaxUiEvent) -> Unit) {
    if (saving.card > 0) AmountRow(stringResource(Res.string.yet_card_deduction), saving.card)
    if (saving.housing > 0) AmountRow(stringResource(housingLabel(summary)), saving.housing)
    if (saving.rent > 0) AmountRow(stringResource(Res.string.yet_rent), saving.rent)
    when {
        saving.total == 0L && saving.isCapped -> NoticeBox(stringResource(Res.string.yet_saving_no_tax))
        saving.total == 0L -> NoticeBox(stringResource(Res.string.yet_saving_no_deduction))
        else -> {
            if (saving.isCapped) NoticeBox(stringResource(Res.string.yet_saving_capped))
            NoteText(stringResource(Res.string.yet_saving_local))
        }
    }
    if (summary.year > TaxSavingEngine.CHECKED_YEAR) {
        NoteText(stringResource(Res.string.yet_saving_rate_year, TaxSavingEngine.CHECKED_YEAR))
    }
    NoteText(stringResource(Res.string.yet_saving_note))
    SecondaryActionButton(
        stringResource(Res.string.yet_saving_edit),
        onClick = { onEvent(YearEndTaxUiEvent.ReceiptEditStarted) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ReceiptInputs(receiptYear: Int, form: ReceiptForm, onEvent: (YearEndTaxUiEvent) -> Unit) {
    NoteText(stringResource(Res.string.yet_saving_form_help, receiptYear))
    ReceiptField.entries.forEach { field ->
        OutlinedTextField(
            value = form.values[field].orEmpty(),
            onValueChange = { onEvent(YearEndTaxUiEvent.ReceiptChanged(field, it)) },
            label = { Text(stringResource(field.label)) },
            singleLine = true,
            visualTransformation = AmountVisualTransformation,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    var whereOpened by rememberSaveable { mutableStateOf(false) }
    Header(whereOpened, onToggle = { whereOpened = !whereOpened }) {
        Text(
            stringResource(Res.string.yet_saving_where),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
        )
    }
    if (whereOpened) NoticeBox(stringResource(Res.string.yet_saving_where_body, receiptYear), Modifier.fillMaxWidth())
    PrimaryActionButton(
        stringResource(Res.string.action_save),
        onClick = { onEvent(YearEndTaxUiEvent.ReceiptSaved) },
        enabled = form.canSave,
    )
}

/** 참고용 금액이라 1만원 이상이면 만원 아래를 버리고 "약"을 붙인다. */
@Composable
private fun aboutAmount(amount: Long): String =
    if (amount < TEN_THOUSAND) {
        MoneyFormatter.format(amount)
    } else {
        stringResource(Res.string.yet_saving_about, MoneyFormatter.formatKorean(amount - amount % TEN_THOUSAND))
    }

private fun housingLabel(summary: YearEndTaxSummary): StringResource = when {
    (summary.leaseLoanDeduction ?: 0L) == 0L -> Res.string.yet_subscription
    (summary.subscriptionDeduction ?: 0L) == 0L -> Res.string.yet_lease_loan
    else -> Res.string.yet_saving_housing_both
}

private val ReceiptField.label: StringResource
    get() = when (this) {
        ReceiptField.TAXABLE_BASE -> Res.string.yet_saving_field_base
        ReceiptField.DETERMINED_TAX -> Res.string.yet_saving_field_tax
        ReceiptField.RENT_CREDIT -> Res.string.yet_saving_field_rent
    }

private const val TEN_THOUSAND = 10_000L
