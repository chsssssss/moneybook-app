package io.github.chsssssss.moneybook.core.designsystem.component

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import io.github.chsssssss.moneybook.core.util.MoneyFormatter

/**
 * 숫자만 든 금액 입력값을 세 자리 쉼표로 보여 준다(저장 값은 그대로 숫자만). 예) "190000" → "190,000"
 * 숫자가 아닌 글자가 섞여 있으면 바꾸지 않는다.
 */
object AmountVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty() || raw.any { it !in '0'..'9' } || raw.length > MAX_DIGITS) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        // 앞자리 0이 있는 값("007")은 숫자 수가 달라지므로 그대로 둔다(입력값 정리는 AmountInput.sanitize가 한다).
        val formatted = MoneyFormatter.formatNumber(raw.toLong()).takeIf { grouped -> grouped.count { it != ',' } == raw.length }
            ?: return TransformedText(text, OffsetMapping.Identity)
        return TransformedText(AnnotatedString(formatted), CommaOffsetMapping(raw.length, formatted))
    }

    private const val MAX_DIGITS = 18
}

/** [digits]자리 숫자와 쉼표를 넣은 [formatted] 사이 커서 위치를 옮긴다. */
internal class CommaOffsetMapping(private val digits: Int, private val formatted: String) : OffsetMapping {
    override fun originalToTransformed(offset: Int): Int {
        if (offset <= 0) return 0
        var seen = 0
        formatted.forEachIndexed { index, c ->
            if (c != ',') {
                seen++
                if (seen == offset) return index + 1
            }
        }
        return formatted.length
    }

    override fun transformedToOriginal(offset: Int): Int =
        formatted.take(offset.coerceIn(0, formatted.length)).count { it != ',' }.coerceAtMost(digits)
}

/** 빈 곳을 누르면 입력 포커스를 풀어 키보드를 닫는다(iOS 숫자 키보드에는 완료 키가 없다). */
fun Modifier.clearFocusOnTap(): Modifier = composed {
    val focusManager = LocalFocusManager.current
    pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
}
