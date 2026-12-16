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
