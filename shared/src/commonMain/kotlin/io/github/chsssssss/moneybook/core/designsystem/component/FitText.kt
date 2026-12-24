package io.github.chsssssss.moneybook.core.designsystem.component

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp

/**
 * 한 줄 글자. 자리가 모자라면 글자 크기를 [minFontSize]까지 줄여 잘리지도 말줄임(…)도 없이 다 보이게 한다.
 * 금액처럼 일부만 보이면 안 되는 값에 쓴다. 기본 크기는 [style]의 fontSize.
 * [minFontSize]는 시스템 글씨 100% 기준이다. 글씨를 키워도 최소 크기는 커지지 않아 좁은 칸에서도 잘리지 않는다.
 */
@Composable
fun FitText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    minFontSize: TextUnit = MIN_FONT_SIZE,
) {
    val max = if (style.fontSize.isSpecified) style.fontSize else DEFAULT_MAX_FONT_SIZE
    val min = with(LocalDensity.current) { minOf(minFontSize.value, minFontSize.value.dp.toSp().value).sp }
    BasicText(
        text = text,
        modifier = modifier,
        style = style.copy(color = color),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Visible,
        autoSize = TextAutoSize.StepBased(minFontSize = min, maxFontSize = max, stepSize = STEP),
    )
}

private val MIN_FONT_SIZE = 8.sp
private val DEFAULT_MAX_FONT_SIZE = 16.sp
private val STEP = 0.5.sp
