package io.github.chsssssss.moneybook.core.util

/**
 * 연이율 입력(퍼센트, 소수점 둘째 자리까지)을 basis point로 바꾼다. 예: "3.5" → 350, "12" → 1200.
 * 부동소수점을 쓰지 않고 문자열에서 바로 계산한다.
 */
object RateInput {
    private const val MAX_INTEGER_DIGITS = 3
    private const val MAX_FRACTION_DIGITS = 2
    private const val BP_PER_PERCENT = 100

    /** 빈 문자열, 숫자·점 이외 문자, 점 두 개, 소수 셋째 자리 이상, 정수부 4자리 이상은 null. */
    fun parseBp(text: String): Int? {
        if (text.isEmpty() || text.count { it == '.' } > 1 || !text.all { it == '.' || it in '0'..'9' }) return null
        val integer = text.substringBefore('.')
        val fraction = text.substringAfter('.', "")
        if (integer.length > MAX_INTEGER_DIGITS || fraction.length > MAX_FRACTION_DIGITS) return null
        if (integer.isEmpty() && fraction.isEmpty()) return null
        val whole = integer.ifEmpty { "0" }.toInt()
        val cents = fraction.padEnd(MAX_FRACTION_DIGITS, '0').toInt()
        return whole * BP_PER_PERCENT + cents
    }

    /** 입력 중 문자열 정리: 숫자와 첫 번째 점만 남기고 자릿수를 넘으면 자른다. */
    fun sanitize(text: String): String {
        val kept = StringBuilder()
        var seenDot = false
        for (c in text) {
            when {
                c in '0'..'9' -> kept.append(c)
                c == '.' && !seenDot -> { kept.append(c); seenDot = true }
            }
        }
        val raw = kept.toString()
        val integer = raw.substringBefore('.').take(MAX_INTEGER_DIGITS)
        return if (seenDot) integer + "." + raw.substringAfter('.').take(MAX_FRACTION_DIGITS) else integer
    }

    /** bp를 입력 문자열로. 350 → "3.5", 1200 → "12". */
    fun format(bp: Int): String {
        val whole = bp / BP_PER_PERCENT
        val cents = bp % BP_PER_PERCENT
        return when {
            cents == 0 -> "$whole"
            cents % 10 == 0 -> "$whole.${cents / 10}"
            else -> "$whole.${cents.toString().padStart(MAX_FRACTION_DIGITS, '0')}"
        }
    }
}
