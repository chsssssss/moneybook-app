package io.github.chsssssss.moneybook.feature.search.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.AmountVisualTransformation
import io.github.chsssssss.moneybook.core.designsystem.component.ErrorContent
import io.github.chsssssss.moneybook.core.designsystem.component.FormSectionLabel
import io.github.chsssssss.moneybook.core.designsystem.component.SearchField
import io.github.chsssssss.moneybook.core.designsystem.component.SectionBand
import io.github.chsssssss.moneybook.core.designsystem.component.SectionTitle
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.TransactionType
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.ledger.presentation.component.TransactionRow
import io.github.chsssssss.moneybook.feature.search.domain.model.FilterError
import io.github.chsssssss.moneybook.feature.search.domain.model.SearchPeriod
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.entry_type_expense
import moneybook.shared.generated.resources.entry_type_income
import moneybook.shared.generated.resources.entry_type_refund
import moneybook.shared.generated.resources.entry_type_transfer
import moneybook.shared.generated.resources.ledger_balance_adjustment
import moneybook.shared.generated.resources.ledger_card_payment
import moneybook.shared.generated.resources.search_account
import moneybook.shared.generated.resources.search_amount
import moneybook.shared.generated.resources.search_any
import moneybook.shared.generated.resources.search_card
import moneybook.shared.generated.resources.search_category
import moneybook.shared.generated.resources.search_clear_filters
import moneybook.shared.generated.resources.search_empty
import moneybook.shared.generated.resources.search_error_amount
import moneybook.shared.generated.resources.search_error_date
import moneybook.shared.generated.resources.search_filters
import moneybook.shared.generated.resources.search_hint
import moneybook.shared.generated.resources.search_idle
import moneybook.shared.generated.resources.search_max_amount
import moneybook.shared.generated.resources.search_min_amount
import moneybook.shared.generated.resources.search_period
import moneybook.shared.generated.resources.search_period_all
import moneybook.shared.generated.resources.search_period_last_3_months
import moneybook.shared.generated.resources.search_period_this_month
import moneybook.shared.generated.resources.search_period_this_year
import moneybook.shared.generated.resources.search_result_summary
import moneybook.shared.generated.resources.search_type
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** 상단 검색: 확정 거래를 내용·메모와 기간·유형·카테고리·계좌·카드·금액으로 찾는다. */
@Composable
fun SearchScreen(
    onTransactionClick: (transactionId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val onEvent = viewModel::onEvent
    val spacing = MoneybookTheme.spacing
    if (state.isError) {
        Box(modifier.fillMaxSize()) { ErrorContent(Modifier.align(Alignment.Center)) }
        return
    }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = spacing.xxl)) {
        item(key = "query") {
            SearchField(
                value = state.input.query,
                onValueChange = { onEvent(SearchUiEvent.QueryChanged(it)) },
                placeholder = stringResource(Res.string.search_hint),
                modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.sm),
            )
        }
        item(key = "filter-toggle") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { onEvent(SearchUiEvent.ToggleFilters) }) { Text(stringResource(Res.string.search_filters)) }
                Box(Modifier.weight(1f))
                if (state.input.hasFilters) {
                    TextButton(onClick = { onEvent(SearchUiEvent.ClearFilters) }) { Text(stringResource(Res.string.search_clear_filters)) }
                }
            }
        }
        if (state.filtersExpanded) item(key = "filters") { Filters(state, onEvent) }
        item(key = "divider") { SectionBand(Modifier.padding(top = spacing.xs)) }
        when {
            state.isIdle -> item(key = "idle") { Message(stringResource(Res.string.search_idle)) }
            state.error != null -> item(key = "error") {
                Message(
                    stringResource(
                        when (state.error) {
                            FilterError.DateRangeReversed -> Res.string.search_error_date
                            FilterError.AmountRangeReversed, null -> Res.string.search_error_amount
                        },
                    ),
                    isError = true,
                )
            }
            state.results.isEmpty() -> item(key = "empty") { Message(stringResource(Res.string.search_empty)) }
            else -> {
                item(key = "summary") {
                    SectionTitle(
                        stringResource(
                            Res.string.search_result_summary,
                            state.results.size,
                            MoneyFormatter.format(state.totals.income),
                            MoneyFormatter.format(state.totals.expense),
                        ),
                    )
                }
                items(state.results, key = { it.transaction.id }) { item ->
                    TransactionRow(item, onClick = { onTransactionClick(item.transaction.id) })
                }
            }
        }
    }
}

@Composable
private fun Message(text: String, isError: Boolean = false) {
    val spacing = MoneybookTheme.spacing
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(spacing.xl),
    )
}

@Composable
private fun Filters(state: SearchUiState, onEvent: (SearchUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    val input = state.input
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.lg)
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large)
            .padding(start = spacing.lg, end = spacing.lg, bottom = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        FilterLabel(Res.string.search_period)
        Chips(SearchPeriod.entries, { it == input.period }, { stringResource(it.label) }) {
            onEvent(SearchUiEvent.PeriodSelected(it))
        }
        FilterLabel(Res.string.search_type)
        Chips(TransactionType.entries, { it in input.types }, { stringResource(it.label) }) {
            onEvent(SearchUiEvent.TypeToggled(it))
        }
        OptionChips(Res.string.search_category, state.categories, input.categoryId) { onEvent(SearchUiEvent.CategorySelected(it)) }
        OptionChips(Res.string.search_account, state.accounts, input.accountId) { onEvent(SearchUiEvent.AccountSelected(it)) }
        if (state.cards.isNotEmpty()) {
            OptionChips(Res.string.search_card, state.cards, input.cardId) { onEvent(SearchUiEvent.CardSelected(it)) }
        }
        FilterLabel(Res.string.search_amount)
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            OutlinedTextField(
                value = input.minText,
                shape = MaterialTheme.shapes.medium,
                onValueChange = { onEvent(SearchUiEvent.MinAmountChanged(it)) },
                label = { Text(stringResource(Res.string.search_min_amount)) },
                singleLine = true,
                visualTransformation = AmountVisualTransformation,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = input.maxText,
                shape = MaterialTheme.shapes.medium,
                onValueChange = { onEvent(SearchUiEvent.MaxAmountChanged(it)) },
                label = { Text(stringResource(Res.string.search_max_amount)) },
                singleLine = true,
                visualTransformation = AmountVisualTransformation,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun FilterLabel(text: StringResource) {
    FormSectionLabel(stringResource(text), Modifier.padding(top = MoneybookTheme.spacing.md))
}

@Composable
private fun <T> Chips(options: List<T>, isSelected: (T) -> Boolean, label: @Composable (T) -> String, onClick: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm),
    ) {
        options.forEach { option ->
            FilterChip(selected = isSelected(option), onClick = { onClick(option) }, label = { Text(label(option)) })
        }
    }
}

/** "전체" + 항목들. 고른 항목을 다시 누르면 "전체"로 돌아간다. */
@Composable
private fun OptionChips(title: StringResource, options: List<SearchOption>, selectedId: String?, onSelect: (String?) -> Unit) {
    FilterLabel(title)
    val any = stringResource(Res.string.search_any)
    Chips(listOf<SearchOption?>(null) + options, { it?.id == selectedId }, { it?.name ?: any }) { option ->
        onSelect(if (option == null || option.id == selectedId) null else option.id)
    }
}

private val SearchPeriod.label: StringResource
    get() = when (this) {
        SearchPeriod.ALL -> Res.string.search_period_all
        SearchPeriod.THIS_MONTH -> Res.string.search_period_this_month
        SearchPeriod.LAST_3_MONTHS -> Res.string.search_period_last_3_months
        SearchPeriod.THIS_YEAR -> Res.string.search_period_this_year
    }

private val TransactionType.label: StringResource
    get() = when (this) {
        TransactionType.INCOME -> Res.string.entry_type_income
        TransactionType.EXPENSE -> Res.string.entry_type_expense
        TransactionType.TRANSFER -> Res.string.entry_type_transfer
        TransactionType.REFUND -> Res.string.entry_type_refund
        TransactionType.CARD_PAYMENT -> Res.string.ledger_card_payment
        TransactionType.BALANCE_ADJUSTMENT -> Res.string.ledger_balance_adjustment
    }
