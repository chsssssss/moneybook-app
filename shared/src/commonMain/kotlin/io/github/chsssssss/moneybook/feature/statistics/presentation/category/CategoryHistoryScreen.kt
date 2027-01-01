package io.github.chsssssss.moneybook.feature.statistics.presentation.category

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.AmountKind
import io.github.chsssssss.moneybook.core.designsystem.component.AmountText
import io.github.chsssssss.moneybook.core.designsystem.component.DetailHeader
import io.github.chsssssss.moneybook.core.designsystem.component.EmptyListText
import io.github.chsssssss.moneybook.core.designsystem.component.ErrorContent
import io.github.chsssssss.moneybook.core.designsystem.component.SectionBand
import io.github.chsssssss.moneybook.core.designsystem.component.SectionTitle
import io.github.chsssssss.moneybook.core.designsystem.component.monthDayLabel
import io.github.chsssssss.moneybook.core.designsystem.theme.AmountTextStyles
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.feature.ledger.presentation.component.TransactionRow
import kotlinx.datetime.number
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.category_history_empty
import moneybook.shared.generated.resources.category_history_range
import moneybook.shared.generated.resources.ledger_unknown
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** 통계에서 카테고리를 누르면 여는 내역: 같은 기간의 그 카테고리 지출과 환불. */
@Composable
fun CategoryHistoryScreen(
    args: CategoryHistoryArgs,
    onTransactionClick: (transactionId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CategoryHistoryViewModel = koinViewModel { parametersOf(args) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Box(modifier.fillMaxSize()) {
        when {
            state.isError -> ErrorContent(Modifier.align(Alignment.Center))
            state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = MoneybookTheme.spacing.xl)) {
                item(key = "summary") {
                    DetailHeader(title = state.categoryName ?: stringResource(Res.string.ledger_unknown), label = rangeLabel(state)) {
                        AmountText(state.total, AmountKind.NEUTRAL, style = AmountTextStyles.large)
                    }
                    SectionBand()
                }
                if (state.days.isEmpty()) item(key = "empty") { EmptyListText(stringResource(Res.string.category_history_empty)) }
                state.days.forEach { (date, items) ->
                    item(key = "day-$date") { SectionTitle(monthDayLabel(date)) }
                    items(items, key = { it.transaction.id }) { item ->
                        TransactionRow(item, onClick = { onTransactionClick(item.transaction.id) })
                    }
                }
            }
        }
    }
}

/** "2026.12.1 ~ 2026.12.31" */
@Composable
private fun rangeLabel(state: CategoryHistoryUiState): String = stringResource(
    Res.string.category_history_range,
    state.from.year, state.from.month.number, state.from.day,
    state.to.year, state.to.month.number, state.to.day,
)
