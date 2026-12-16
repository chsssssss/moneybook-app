package io.github.chsssssss.moneybook.feature.ledger.presentation

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.AmountKind
import io.github.chsssssss.moneybook.core.designsystem.component.AmountText
import io.github.chsssssss.moneybook.core.designsystem.component.fullDateLabel
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.ic_add
import moneybook.shared.generated.resources.ledger_add
import moneybook.shared.generated.resources.ledger_balance_adjustment
import moneybook.shared.generated.resources.ledger_card_payment
import moneybook.shared.generated.resources.ledger_empty_body
import moneybook.shared.generated.resources.ledger_empty_title
import moneybook.shared.generated.resources.ledger_refund_title
import moneybook.shared.generated.resources.ledger_transfer_title
import moneybook.shared.generated.resources.ledger_unknown
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** 가계부 탭(임시): 최신순 거래 목록과 입력 버튼. 달력은 다음 PR. */
@Composable
fun LedgerScreen(
    onAddTransaction: () -> Unit,
    onTransactionClick: (transactionId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LedgerViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val spacing = MoneybookTheme.spacing
    Box(modifier.fillMaxSize()) {
        when {
            state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            state.days.isEmpty() -> Column(
                Modifier.align(Alignment.Center).padding(spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Text(stringResource(Res.string.ledger_empty_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(Res.string.ledger_empty_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = spacing.xxl + spacing.xxl + spacing.xl),
            ) {
                state.days.forEach { day ->
                    item(key = "day-${day.date}") {
                        Text(
                            fullDateLabel(day.date),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = spacing.lg, end = spacing.lg, top = spacing.lg, bottom = spacing.xs),
                        )
                    }
                    items(day.items, key = { it.transaction.id }) { item ->
                        LedgerRow(item, onClick = { onTransactionClick(item.transaction.id) })
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = onAddTransaction,
            icon = { Icon(painterResource(Res.drawable.ic_add), contentDescription = null) },
            text = { Text(stringResource(Res.string.ledger_add)) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(spacing.lg),
        )
    }
}

@Composable
private fun LedgerRow(item: LedgerItem, onClick: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    val unknown = stringResource(Res.string.ledger_unknown)
    val transaction = item.transaction
    val title = when (transaction) {
        is Transaction.Transfer ->
            stringResource(Res.string.ledger_transfer_title, item.accountName ?: unknown, item.toAccountName ?: unknown)
        is Transaction.Refund -> stringResource(Res.string.ledger_refund_title, item.categoryName ?: unknown)
        is Transaction.CardPayment -> stringResource(Res.string.ledger_card_payment)
        is Transaction.BalanceAdjustment -> stringResource(Res.string.ledger_balance_adjustment)
        is Transaction.Expense, is Transaction.Income -> item.categoryName ?: unknown
    }
    val subtitle = listOfNotNull(
        transaction.description.takeIf { it.isNotBlank() },
        item.accountName.takeIf { transaction !is Transaction.Transfer },
    ).joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle.isNotEmpty()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val (amount, kind) = when (transaction) {
            is Transaction.Income -> transaction.amount to AmountKind.INCOME
            is Transaction.Expense -> -transaction.amount to AmountKind.EXPENSE
            is Transaction.Refund -> transaction.amount to AmountKind.NEUTRAL
            is Transaction.BalanceAdjustment ->
                (if (transaction.direction == AdjustmentDirection.INCREASE) transaction.amount else -transaction.amount) to AmountKind.NEUTRAL
            is Transaction.Transfer, is Transaction.CardPayment -> transaction.amount to AmountKind.NEUTRAL
        }
        AmountText(amount, kind)
    }
}
