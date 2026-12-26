package io.github.chsssssss.moneybook.feature.ledger.presentation.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeGuess
import io.github.chsssssss.moneybook.feature.yearend.presentation.component.purposeHelp
import io.github.chsssssss.moneybook.feature.yearend.presentation.component.purposeLabel
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.tx_tax_always
import moneybook.shared.generated.resources.tx_tax_always_help
import moneybook.shared.generated.resources.tx_tax_auto
import moneybook.shared.generated.resources.tx_tax_by_category
import moneybook.shared.generated.resources.tx_tax_by_history
import moneybook.shared.generated.resources.tx_tax_by_word
import moneybook.shared.generated.resources.tx_tax_more
import moneybook.shared.generated.resources.tx_tax_remembers
import moneybook.shared.generated.resources.tx_tax_to_auto
import moneybook.shared.generated.resources.tx_tax_unsure
import moneybook.shared.generated.resources.tx_tax_unsure_help
import org.jetbrains.compose.resources.stringResource

/**
 * 연말정산 줄을 펼친 내용. 카드 종류가 아니라 무엇에 쓴 돈인지만 묻는다. 신용·체크 구분은 결제수단으로 안다.
 * 드물게 쓰는 월세·전세대출·빼기는 접어 둔다. 고른 값은 바로 입력에 반영한다.
 */
@Composable
internal fun TaxPurposeOptions(state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    var opensMore by rememberSaveable { mutableStateOf(false) }
    val showsMore = opensMore || state.taxPurpose in MORE_PURPOSES
    if (state.isTaxUnsure) Hint(stringResource(Res.string.tx_tax_unsure_help))
    Column(Modifier.selectableGroup()) {
        (if (showsMore) MAIN_PURPOSES + MORE_PURPOSES else MAIN_PURPOSES).forEach { purpose ->
            val selected = purpose == state.taxPurpose
            PurposeRow(
                label = stringResource(purpose.purposeLabel),
                help = (if (selected) selectedNote(state) else null) ?: stringResource(purpose.purposeHelp),
                selected = selected,
            ) { onEvent(TransactionEditUiEvent.TaxTreatmentSelected(purpose)) }
        }
    }
    if (!showsMore) TextButton(onClick = { opensMore = true }) { Text(stringResource(Res.string.tx_tax_more)) }
    val category = state.categories.firstOrNull { it.id == state.categoryId }?.name
    if (state.canLinkTaxToCategory && category != null) {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(
                    value = state.linksTaxToCategory,
                    role = Role.Checkbox,
                    onValueChange = { onEvent(TransactionEditUiEvent.LinkTaxToCategoryChanged(it)) },
                )
                .padding(vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Checkbox(checked = state.linksTaxToCategory, onCheckedChange = null)
            Column {
                Text(stringResource(Res.string.tx_tax_always, category), style = MaterialTheme.typography.bodyLarge)
                Hint(stringResource(Res.string.tx_tax_always_help))
            }
        }
    }
    if (!state.isTaxAuto) {
        TextButton(onClick = { onEvent(TransactionEditUiEvent.TaxAutoSelected) }) { Text(stringResource(Res.string.tx_tax_to_auto)) }
    }
}

@Composable
private fun PurposeRow(label: String, help: String, selected: Boolean, onClick: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = PURPOSE_ROW_HEIGHT)
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        RadioButton(selected = selected, onClick = null)
        Column {
            Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            Hint(help)
        }
    }
}

/** 고른 줄의 설명: 앱이 정했으면 그 까닭, 사용자가 골랐으면 다음에도 따라간다는 안내. 둘 다 아니면 null. */
@Composable
private fun selectedNote(state: TransactionEditUiState): String? {
    if (state.remembersTaxPick) return stringResource(Res.string.tx_tax_remembers, state.description.trim())
    if (!state.isTaxAuto) return null
    val guess = state.taxGuess.takeIf { state.storedTax == null }
    val category = state.categories.firstOrNull { it.id == state.categoryId }?.name
    return when {
        guess is TaxPurposeGuess.ByWord -> stringResource(Res.string.tx_tax_by_word, guess.word.uppercase())
        guess is TaxPurposeGuess.Remembered -> stringResource(Res.string.tx_tax_by_history)
        category != null && state.taxPurpose != TaxTreatment.GENERAL -> stringResource(Res.string.tx_tax_by_category, category)
        else -> null
    }
}

/** 접힌 줄에 보일 글. 앱이 일반이 아닌 종류로 정했으면 '자동'이라고 붙인다. */
@Composable
internal fun taxSummary(state: TransactionEditUiState): String {
    val name = stringResource(state.taxPurpose.purposeLabel)
    return when {
        state.isTaxUnsure -> stringResource(Res.string.tx_tax_unsure, name)
        state.isTaxAuto && state.taxPurpose != TaxTreatment.GENERAL -> stringResource(Res.string.tx_tax_auto, name)
        else -> name
    }
}

private val MAIN_PURPOSES =
    listOf(TaxTreatment.GENERAL, TaxTreatment.PUBLIC_TRANSPORT, TaxTreatment.CULTURE, TaxTreatment.TRADITIONAL_MARKET)
private val MORE_PURPOSES = listOf(TaxTreatment.MONTHLY_RENT, TaxTreatment.LEASE_LOAN, TaxTreatment.EXCLUDE)
private val PURPOSE_ROW_HEIGHT = 56.dp
