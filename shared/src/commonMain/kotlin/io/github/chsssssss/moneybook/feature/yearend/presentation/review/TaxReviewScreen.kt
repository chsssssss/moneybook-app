package io.github.chsssssss.moneybook.feature.yearend.presentation.review

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.ErrorContent
import io.github.chsssssss.moneybook.core.designsystem.component.StepButton
import io.github.chsssssss.moneybook.core.designsystem.component.monthDayLabel
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.ledger.presentation.component.CategoryBadge
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeGuess
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxReviewGroup
import io.github.chsssssss.moneybook.feature.yearend.presentation.component.purposeLabel
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.tax_review_dates
import moneybook.shared.generated.resources.tax_review_empty
import moneybook.shared.generated.resources.tax_review_gym
import moneybook.shared.generated.resources.tax_review_help
import moneybook.shared.generated.resources.tax_review_history
import moneybook.shared.generated.resources.tax_review_market
import moneybook.shared.generated.resources.tax_review_save
import moneybook.shared.generated.resources.tax_review_skip
import moneybook.shared.generated.resources.tx_tax_by_word
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** 내용만으로 정하지 못한 카드 지출을 모아 연말정산 종류를 한 번에 고른다. */
@Composable
fun TaxReviewScreen(
    year: Int,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TaxReviewViewModel = koinViewModel { parametersOf(TaxReviewArgs(year)) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    TaxReviewContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun TaxReviewContent(state: TaxReviewUiState, onEvent: (TaxReviewUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val spacing = MoneybookTheme.spacing
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
        if (state.isError || state.isLoading || state.rows.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when {
                    state.isError -> ErrorContent()
                    state.isLoading -> CircularProgressIndicator()
                    else -> SmallText(stringResource(Res.string.tax_review_empty))
                }
            }
            return@Column
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = spacing.lg, vertical = spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            item { SmallText(stringResource(Res.string.tax_review_help)) }
            itemsIndexed(state.rows) { index, row ->
                ReviewCard(row, onSelect = { onEvent(TaxReviewUiEvent.Selected(index, it)) })
            }
        }
        StepButton(
            stringResource(Res.string.tax_review_save, state.savableCount),
            onClick = { onEvent(TaxReviewUiEvent.Save) },
            enabled = state.savableCount > 0 && !state.isSaving,
        )
    }
}

@Composable
private fun ReviewCard(row: TaxReviewRow, onSelect: (TaxTreatment?) -> Unit) {
    val spacing = MoneybookTheme.spacing
    val group = row.group
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(Modifier.padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                row.category?.let { CategoryBadge(it.name, it.icon, size = BADGE_SIZE) }
                Column(Modifier.weight(1f)) {
                    Text(group.description, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                    SmallText(dateLabel(group))
                }
                Text(
                    MoneyFormatter.format(group.totalAmount),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                )
            }
            SmallText(reason(group.guess))
            FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                row.options.forEach { option ->
                    FilterChip(
                        selected = option == row.selected,
                        onClick = { onSelect(option) },
                        label = { Text(stringResource(option.purposeLabel)) },
                    )
                }
                FilterChip(
                    selected = row.selected == null,
                    onClick = { onSelect(null) },
                    label = { Text(stringResource(Res.string.tax_review_skip)) },
                )
            }
        }
    }
}

@Composable
private fun dateLabel(group: TaxReviewGroup): String {
    val latest = monthDayLabel(group.latestDate)
    val others = group.transactionIds.size - 1
    return if (others == 0) latest else stringResource(Res.string.tax_review_dates, latest, others)
}

@Composable
private fun reason(guess: TaxPurposeGuess): String = when (guess) {
    is TaxPurposeGuess.ByWord -> stringResource(Res.string.tx_tax_by_word, guess.word.uppercase())
    is TaxPurposeGuess.Remembered -> stringResource(Res.string.tax_review_history)
    is TaxPurposeGuess.Unsure ->
        stringResource(if (guess.treatment == TaxTreatment.TRADITIONAL_MARKET) Res.string.tax_review_market else Res.string.tax_review_gym)
}

@Composable
private fun SmallText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private val BADGE_SIZE = 36.dp
