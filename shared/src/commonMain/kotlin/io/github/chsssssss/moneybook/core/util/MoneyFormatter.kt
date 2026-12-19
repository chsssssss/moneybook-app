package io.github.chsssssss.moneybook.core.util

/**
 * 원 단위 금액을 화면 표시용 문자열로 바꾼다. 금액 표시는 이 객체만 사용한다(플랫폼 NumberFormat 금지).
 *
 * - 입력: 원 단위 [Long]. `Long.MIN_VALUE`를 포함한 모든 값을 처리한다.
 * - 출력: 세 자리마다 쉼표, 끝에 "원". 음수는 앞에 "-".
 *   예) 1234567 → "1,234,567원", -1500 → "-1,500원", 0 → "0원"
 * - [SignStyle.ALWAYS]이면 양수에 "+"를 붙인다(0에는 붙이지 않는다).
 */
object MoneyFormatter {
    enum class SignStyle {
        /** 음수에만 "-"를 붙인다. */
        NEGATIVE_ONLY,

        /** 양수에 "+", 음수에 "-"를 붙인다. */
        ALWAYS,
    }

    private const val UNIT = "원"

    fun format(amount: Long, signStyle: SignStyle = SignStyle.NEGATIVE_ONLY): String {
        val sign = when {
            amount < 0 -> "-"
            amount > 0 && signStyle == SignStyle.ALWAYS -> "+"
            else -> ""
        }
        return sign + groupDigits(absoluteDigits(amount)) + UNIT
    }

    /** 쉼표만 넣은 숫자 문자열(단위 없음). 금액 입력 화면 등에서 쓴다. 예) -1234 → "-1,234" */
    fun formatNumber(amount: Long): String {
        val sign = if (amount < 0) "-" else ""
        return sign + groupDigits(absoluteDigits(amount))
    }

    /**
     * 좁은 칸(달력 날짜 칸)용 짧은 숫자. 단위 "원"은 붙이지 않는다.
     *
     * - |금액| < 1,000,000: [formatNumber]와 같다. 예) 980000 → "980,000"
     * - 그 이상: 만 단위로 내림하고 "만"을 붙인다. 만 아래 자리는 버린다. 예) 3000000 → "300만", 12345678 → "1,234만"
     * - 음수는 앞에 "-".
     */
    fun formatCompact(amount: Long): String {
        val digits = absoluteDigits(amount)
        if (digits.length < COMPACT_MIN_DIGITS) return formatNumber(amount)
        val sign = if (amount < 0) "-" else ""
        return sign + groupDigits(digits.dropLast(4)) + KOREAN_UNITS[1]
    }

    private const val COMPACT_MIN_DIGITS = 7

    /**
     * 금액을 만·억·조 단위로 읽기 쉽게 쓴다. 금액 입력 중 큰 숫자를 확인하는 보조 표시용이다.
     *
     * - 네 자리씩 끊어 단위를 붙이고, 0인 묶음은 뺀다. 각 묶음 안에는 쉼표를 넣는다. 끝에 "원".
     *   예) 12000 → "1만 2,000원", 3200000 → "320만원", 123456789 → "1억 2,345만 6,789원", 0 → "0원"
     * - 음수는 앞에 "-". `Long.MIN_VALUE`도 처리한다(1경 이상은 "경" 단위).
     */
    fun formatKorean(amount: Long): String {
        val digits = absoluteDigits(amount)
        if (digits == "0") return "0" + UNIT
        val parts = mutableListOf<String>()
        var end = digits.length
        var unitIndex = 0
        while (end > 0) {
            val start = maxOf(0, end - 4)
            val group = digits.substring(start, end).trimStart('0')
            if (group.isNotEmpty()) parts.add(0, groupDigits(group) + KOREAN_UNITS[unitIndex])
            end = start
            unitIndex++
        }
        val sign = if (amount < 0) "-" else ""
        return sign + parts.joinToString(" ") + UNIT
    }

    private val KOREAN_UNITS = listOf("", "만", "억", "조", "경")

    // Long.MIN_VALUE는 절댓값이 Long 범위를 넘으므로 문자열에서 부호만 떼어낸다.
    private fun absoluteDigits(amount: Long): String = amount.toString().removePrefix("-")

    private fun groupDigits(digits: String): String {
        val firstGroup = digits.length % 3
        val builder = StringBuilder(digits.length + digits.length / 3)
        digits.forEachIndexed { index, char ->
            if (index != 0 && (index - firstGroup) % 3 == 0) builder.append(',')
            builder.append(char)
        }
        return builder.toString()
    }
}
