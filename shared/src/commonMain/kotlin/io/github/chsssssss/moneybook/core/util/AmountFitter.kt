package io.github.chsssssss.moneybook.core.util

/** @property sizeSp 글자 크기(sp). 화면 표시용 값이고 금액 계산과는 관계없다. */
data class FittedAmount(val text: String, val sizeSp: Float)

/**
 * 글자 크기를 자동으로 줄일 수 없는 곳(홈 화면 위젯)에서 금액이 잘리지 않을 크기를 고른다.
 *
 * - 입력: 쓸 수 있는 너비(dp), 가장 큰·작은 글자 크기(sp), 시스템 글씨 배율.
 * - 출력: [MoneyFormatter.format] 결과와 크기. [minSp]로도 안 들어가면 만 단위로 줄여 쓴다
 *   ([MoneyFormatter.formatCompact] + "원"). 줄여 써도 안 들어가면 [minSp]보다 작아질 수 있다.
 * - 글자 너비는 굵은 글꼴 기준으로 넉넉히 잡은 어림값이다.
 */
fun fitAmount(amount: Long, widthDp: Float, maxSp: Float, minSp: Float, fontScale: Float): FittedAmount {
    fun sizeOf(text: String): Float = minOf(maxSp, widthDp / (text.widthInEm() * fontScale)).coerceAtLeast(1f)

    val full = MoneyFormatter.format(amount)
    val fullSize = sizeOf(full)
    if (fullSize >= minSp) return FittedAmount(full, fullSize)
    val compact = MoneyFormatter.formatCompact(amount) + "원"
    return FittedAmount(compact, sizeOf(compact))
}

private fun String.widthInEm(): Float = fold(0f) { width, char ->
    width + when (char) {
        in '0'..'9' -> 0.62f
        ',' -> 0.3f
        '-' -> 0.5f
        else -> 1f
    }
}
