package io.github.chsssssss.moneybook.core.util

import kotlin.math.abs

/** 비율(basis point) 표시. 소수 첫째 자리까지, 0 쪽으로 버림. 3333 → "33.3%", -2500 → "-25.0%". */
object PercentFormatter {
    fun format(bp: Int, signStyle: MoneyFormatter.SignStyle = MoneyFormatter.SignStyle.NEGATIVE_ONLY): String {
        val magnitude = abs(bp.toLong())
        val sign = when {
            bp < 0 -> "-"
            bp > 0 && signStyle == MoneyFormatter.SignStyle.ALWAYS -> "+"
            else -> ""
        }
        return "$sign${magnitude / 100}.${magnitude % 100 / 10}%"
    }
}
