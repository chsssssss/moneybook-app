package io.github.chsssssss.moneybook.feature.card.presentation.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import io.github.chsssssss.moneybook.core.designsystem.component.monthDayLabel
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.feature.card.domain.model.UserCard
import io.github.chsssssss.moneybook.feature.card.domain.usecase.CardStatus
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.card_auto_payment_hint
import moneybook.shared.generated.resources.card_auto_payment_on
import moneybook.shared.generated.resources.card_next_bill
import moneybook.shared.generated.resources.card_next_bill_paid
import moneybook.shared.generated.resources.card_next_bill_scheduled
import moneybook.shared.generated.resources.card_overpaid
import moneybook.shared.generated.resources.card_unpaid
import org.jetbrains.compose.resources.stringResource

/** 신용카드의 미상환 총액. 체크카드는 아무것도 보여주지 않는다. */
@Composable
fun CardUnpaidLine(status: CardStatus) {
    status.unpaidAmount?.let { unpaid ->
        Text(
            // 미상환이 음수면 더 갚은 금액이다(ACCOUNTING_RULES 3.2).
            if (unpaid < 0) {
                stringResource(Res.string.card_overpaid, MoneyFormatter.format(-unpaid))
            } else {
                stringResource(Res.string.card_unpaid, MoneyFormatter.format(unpaid))
            },
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** 신용카드의 미상환 총액과 다음 결제 예상 금액. 체크카드는 아무것도 보여주지 않는다. */
@Composable
fun CardBillingLines(status: CardStatus) {
    CardUnpaidLine(status)
    status.nextStatement?.let { statement ->
        Text(
            stringResource(
                Res.string.card_next_bill,
                monthDayLabel(statement.period.paymentDate),
                MoneyFormatter.format(statement.expectedAmount),
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (statement.paidAmount != 0L) {
            Text(
                stringResource(Res.string.card_next_bill_paid, MoneyFormatter.format(statement.paidAmount)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (statement.scheduledAmount != 0L) {
            Text(
                stringResource(Res.string.card_next_bill_scheduled, MoneyFormatter.format(statement.scheduledAmount)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 자동 상환이 켜져 있는지, 켜려면 무엇이 필요한지 한 줄. 사용자가 끈 카드와 체크카드는 아무것도 보여주지 않는다. */
@Composable
fun CardAutoPaymentLine(card: UserCard) {
    if (card.kind != CardKind.CREDIT || !card.isActive || !card.autoPayment) return
    Text(
        stringResource(if (card.canAutoPay) Res.string.card_auto_payment_on else Res.string.card_auto_payment_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
