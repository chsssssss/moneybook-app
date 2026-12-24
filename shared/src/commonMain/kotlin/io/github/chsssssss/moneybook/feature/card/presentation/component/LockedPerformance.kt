package io.github.chsssssss.moneybook.feature.card.presentation.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.chsssssss.moneybook.core.designsystem.component.PaidChip
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.ic_chevron_right
import moneybook.shared.generated.resources.title_unlock
import moneybook.shared.generated.resources.unlock_card_example
import moneybook.shared.generated.resources.unlock_card_row
import moneybook.shared.generated.resources.unlock_card_title
import moneybook.shared.generated.resources.unlock_example
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** 실적이 잠겨 있을 때 카드마다 실적 자리에 보이는 줄. */
@Composable
fun LockedPerformanceRow() {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(Res.string.unlock_card_row),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        PaidChip()
    }
}

/** 실적 기능을 보여 주는 예시. 실제 카드의 금액이 아니라서 '예시'라고 적고 점선으로 두른다. */
@Composable
fun LockedPerformanceCard(onOpenUnlock: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = MoneybookTheme.spacing
    val colors = MaterialTheme.colorScheme
    val outline = colors.outlineVariant
    Column(
        modifier
            .fillMaxWidth()
            .drawBehind {
                val dash = DASH.toPx()
                drawRoundRect(
                    color = outline,
                    cornerRadius = CornerRadius(CORNER.toPx()),
                    style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
                )
            }
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onOpenUnlock)
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Text(
                stringResource(Res.string.unlock_card_title),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.weight(1f),
            )
            Text(
                stringResource(Res.string.unlock_example),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.surface,
                maxLines = 1,
                modifier = Modifier
                    .background(colors.onSurfaceVariant, MaterialTheme.shapes.extraSmall)
                    .padding(horizontal = spacing.sm, vertical = spacing.xxs),
            )
        }
        LinearProgressIndicator(
            progress = { (EXAMPLE_CURRENT * 100 / EXAMPLE_TARGET) / 100f },
            modifier = Modifier.fillMaxWidth().height(PROGRESS_HEIGHT).clip(MaterialTheme.shapes.extraSmall),
            trackColor = colors.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
        )
        Text(
            stringResource(
                Res.string.unlock_card_example,
                MoneyFormatter.format(EXAMPLE_TARGET),
                MoneyFormatter.format(EXAMPLE_CURRENT),
                MoneyFormatter.format(EXAMPLE_TARGET - EXAMPLE_CURRENT),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
        HorizontalDivider(color = colors.outlineVariant)
        Row(Modifier.align(Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.title_unlock), style = MaterialTheme.typography.labelLarge, color = colors.primary)
            Icon(
                painterResource(Res.drawable.ic_chevron_right),
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(CHEVRON_SIZE),
            )
        }
    }
}

private const val EXAMPLE_TARGET = 300_000L
private const val EXAMPLE_CURRENT = 190_000L
private val DASH = 4.dp
private val PROGRESS_HEIGHT = 8.dp
private val CHEVRON_SIZE = 18.dp

/** 테마의 shapes.large와 같은 값. */
private val CORNER = 20.dp
