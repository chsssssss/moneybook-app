package io.github.chsssssss.moneybook.feature.statistics.presentation.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chsssssss.moneybook.core.util.LongMath

/** 차트 한 조각. [shareBp]는 도메인이 계산한 비중(basis point). */
data class DonutSlice(val shareBp: Int, val color: Color)

/**
 * 도넛 차트. 조각 비중은 도메인 값을 그대로 각도로 바꿀 뿐 금액 계산은 하지 않는다.
 * 비중 합이 10000bp보다 작으면(버림) 남는 틈은 배경 색으로 둔다.
 */
@Composable
fun DonutChart(
    slices: List<DonutSlice>,
    description: String,
    modifier: Modifier = Modifier,
    size: Dp = 160.dp,
    thickness: Dp = 28.dp,
) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier.size(size).semantics { contentDescription = description }) {
        val strokePx = thickness.toPx()
        val inset = strokePx / 2
        val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
        val topLeft = Offset(inset, inset)
        drawArc(track, 0f, 360f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(strokePx))
        var start = -90f
        for (slice in slices) {
            val sweep = slice.shareBp.coerceIn(0, FULL_BP) * 360f / FULL_BP
            if (sweep <= 0f) continue
            drawArc(slice.color, start, sweep, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(strokePx))
            start += sweep
        }
    }
}

/** 막대 묶음 하나(한 달). [values]는 0 이상 원 금액, 음수는 0으로 그린다. */
data class BarGroup(val values: List<Long>)

/**
 * 묶음 막대 차트(연간 월별 수입·지출·저축). 막대 높이는 가장 큰 값에 대한 비율로만 그린다.
 *
 * @param colors [BarGroup.values]와 같은 순서의 색.
 */
@Composable
fun GroupedBarChart(
    groups: List<BarGroup>,
    colors: List<Color>,
    description: String,
    modifier: Modifier = Modifier,
) {
    val baseline = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.semantics { contentDescription = description }) {
        val max = groups.maxOfOrNull { group -> group.values.maxOfOrNull { it.coerceAtLeast(0) } ?: 0L } ?: 0L
        val groupWidth = size.width / groups.size.coerceAtLeast(1)
        val barCount = colors.size.coerceAtLeast(1)
        val barWidth = groupWidth * 0.7f / barCount
        val corner = CornerRadius(barWidth / 4, barWidth / 4)
        groups.forEachIndexed { index, group ->
            val left = index * groupWidth + groupWidth * 0.15f
            group.values.forEachIndexed { bar, value ->
                if (max <= 0 || value <= 0 || bar >= colors.size) return@forEachIndexed
                // 그리기 전용 비율(0~10000). 금액은 정수 그대로 나눈다.
                val height = size.height * LongMath.mulDiv(value, HEIGHT_STEPS, max).toInt() / HEIGHT_STEPS
                drawRoundRect(
                    color = colors[bar],
                    topLeft = Offset(left + bar * barWidth, size.height - height),
                    size = Size(barWidth * 0.9f, height),
                    cornerRadius = corner,
                )
            }
        }
        drawLine(baseline, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
    }
}

/** 카테고리 조각 색. 순서대로 돌려 쓴다. */
@Composable
fun chartPalette(): List<Color> {
    val scheme = MaterialTheme.colorScheme
    return listOf(
        scheme.primary,
        scheme.tertiary,
        scheme.secondary,
        scheme.error,
        scheme.primaryContainer,
        scheme.tertiaryContainer,
        scheme.secondaryContainer,
        scheme.errorContainer,
        scheme.inversePrimary,
        scheme.outline,
    )
}

private const val FULL_BP = 10_000
private const val HEIGHT_STEPS = 10_000L
