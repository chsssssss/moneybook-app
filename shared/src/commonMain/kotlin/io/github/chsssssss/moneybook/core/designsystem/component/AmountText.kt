package io.github.chsssssss.moneybook.core.designsystem.component

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import io.github.chsssssss.moneybook.core.designsystem.theme.AmountTextStyles
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneyColors
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.label_scheduled
import org.jetbrains.compose.resources.stringResource

/** 금액의 의미. 색상을 정한다. */
enum class AmountKind { INCOME, EXPENSE, SAVING, NEUTRAL }

/**
 * 원 단위 금액 표시. 색은 [kind]로, 예정 여부는 연한 색과 "예정" 라벨로 나타낸다.
 * 금액 문자열은 [MoneyFormatter]로만 만든다.
 */
@Composable
fun AmountText(
    amount: Long,
    kind: AmountKind,
    modifier: Modifier = Modifier,
    scheduled: Boolean = false,
    style: TextStyle = AmountTextStyles.medium,
    signStyle: MoneyFormatter.SignStyle = MoneyFormatter.SignStyle.NEGATIVE_ONLY,
) {
    val color = MoneybookTheme.moneyColors.colorFor(kind, scheduled)
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (scheduled) {
            Text(
                text = stringResource(Res.string.label_scheduled),
                style = AmountTextStyles.small,
                color = color,
            )
            Spacer(Modifier.width(MoneybookTheme.spacing.xs))
        }
        FitText(text = MoneyFormatter.format(amount, signStyle), style = style, color = color)
    }
}

internal fun MoneyColors.colorFor(kind: AmountKind, scheduled: Boolean): Color = when (kind) {
    AmountKind.INCOME -> if (scheduled) incomeScheduled else income
    AmountKind.EXPENSE -> if (scheduled) expenseScheduled else expense
    AmountKind.SAVING -> if (scheduled) savingScheduled else saving
    AmountKind.NEUTRAL -> if (scheduled) neutralScheduled else neutral
}
