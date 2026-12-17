package io.github.chsssssss.moneybook.feature.savings.presentation.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.AmountKind
import io.github.chsssssss.moneybook.core.designsystem.component.AmountText
import io.github.chsssssss.moneybook.core.designsystem.component.ErrorContent
import io.github.chsssssss.moneybook.core.designsystem.component.fullDateLabel
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsStatus
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.SavingsSummary
import io.github.chsssssss.moneybook.feature.savings.presentation.component.closedLabel
import io.github.chsssssss.moneybook.feature.savings.presentation.component.label
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.savings_add
import moneybook.shared.generated.resources.savings_empty_body
import moneybook.shared.generated.resources.savings_empty_title
import moneybook.shared.generated.resources.savings_row_maturity
import moneybook.shared.generated.resources.savings_row_progress
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** 예적금 목록: 상품별 현재 잔액, 만기일, 계획 회차. 처리가 끝난 상품은 흐리게. */
@Composable
fun SavingsListScreen(
    onSavingsClick: (productId: String) -> Unit,
    onAddSavings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SavingsListViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val spacing = MoneybookTheme.spacing
    Box(modifier.fillMaxSize()) {
        when {
            state.isError -> ErrorContent(Modifier.align(Alignment.Center))
            state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            state.items.isEmpty() -> Column(
                modifier = Modifier.align(Alignment.Center).padding(spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Text(stringResource(Res.string.savings_empty_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(Res.string.savings_empty_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(spacing.sm))
                Button(onClick = onAddSavings) { Text(stringResource(Res.string.savings_add)) }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = spacing.sm, bottom = spacing.xxl + spacing.xxl + spacing.xl),
                ) {
                    items(state.items, key = { it.product.id }) { SavingsRow(it, onSavingsClick) }
                }
                ExtendedFloatingActionButton(
                    onClick = onAddSavings,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(spacing.lg),
                ) { Text(stringResource(Res.string.savings_add)) }
            }
        }
    }
}

@Composable
private fun SavingsRow(item: SavingsSummary, onClick: (String) -> Unit) {
    val spacing = MoneybookTheme.spacing
    val product = item.product
    val closed = product.status.closedLabel
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick(product.id) }
            .alpha(if (product.status == SavingsStatus.ACTIVE) 1f else 0.6f)
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Text(item.accountName, style = MaterialTheme.typography.bodyLarge)
            val detail = listOfNotNull(
                stringResource(product.terms.type.label),
                product.institution.ifBlank { null },
                closed?.let { stringResource(it) }
                    ?: stringResource(Res.string.savings_row_maturity, fullDateLabel(product.terms.maturityDate)),
                if (closed == null && item.progress.totalCount > 0) {
                    stringResource(Res.string.savings_row_progress, item.progress.paidCount, item.progress.totalCount)
                } else {
                    null
                },
            ).joinToString(" · ")
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AmountText(item.balance, AmountKind.SAVING)
    }
}
