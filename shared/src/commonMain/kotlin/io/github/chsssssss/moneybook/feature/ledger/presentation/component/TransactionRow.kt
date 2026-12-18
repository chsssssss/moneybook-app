package io.github.chsssssss.moneybook.feature.ledger.presentation.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.chsssssss.moneybook.core.designsystem.component.AmountKind
import io.github.chsssssss.moneybook.core.designsystem.component.AmountText
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.ledger.presentation.LedgerItem
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.ledger_balance_adjustment
import moneybook.shared.generated.resources.ledger_card_payment
import moneybook.shared.generated.resources.ledger_excluded_tag
import moneybook.shared.generated.resources.ledger_refund_title
import moneybook.shared.generated.resources.ledger_transfer_title
import moneybook.shared.generated.resources.ledger_unknown
import org.jetbrains.compose.resources.stringResource

/** 거래 한 줄: 카테고리(또는 이체 계좌)·내용·계좌와 금액. */
@Composable
fun TransactionRow(item: LedgerItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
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
    val excludedTag = stringResource(Res.string.ledger_excluded_tag)
    val subtitle = listOfNotNull(
        excludedTag.takeIf { transaction.excludedFromStats },
        transaction.description.takeIf { it.isNotBlank() },
        item.accountName.takeIf { transaction !is Transaction.Transfer },
    ).joinToString(" · ")
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        // 카테고리 첫 글자를 담은 원. 카테고리 아이콘이 생기기 전까지의 표시.
        Box(
            Modifier.size(LEADING_SIZE).background(MaterialTheme.colorScheme.surfaceContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                title.take(1),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            if (subtitle.isNotEmpty()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // 표시용 부호: 지출은 −, 수입·환불은 그대로. 금액 자체는 항상 양수로 저장된다.
        val (amount, rawKind) = when (transaction) {
            is Transaction.Income -> transaction.amount to AmountKind.INCOME
            is Transaction.Expense -> -transaction.amount to AmountKind.EXPENSE
            is Transaction.Refund -> transaction.amount to AmountKind.NEUTRAL
            is Transaction.BalanceAdjustment ->
                (if (transaction.direction == AdjustmentDirection.INCREASE) transaction.amount else -transaction.amount) to
                    AmountKind.NEUTRAL
            is Transaction.Transfer, is Transaction.CardPayment -> transaction.amount to AmountKind.NEUTRAL
        }
        // 통계에서 뺀 거래는 수입·지출 색 대신 중립 색으로 보여 준다.
        val kind = if (transaction.excludedFromStats) AmountKind.NEUTRAL else rawKind
        val signStyle = if (rawKind == AmountKind.INCOME) MoneyFormatter.SignStyle.ALWAYS else MoneyFormatter.SignStyle.NEGATIVE_ONLY
        AmountText(amount, kind, signStyle = signStyle)
    }
}

private val LEADING_SIZE = 40.dp
