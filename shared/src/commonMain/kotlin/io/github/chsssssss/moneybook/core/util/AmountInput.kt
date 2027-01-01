package io.github.chsssssss.moneybook.core.util

/**
 * 금액 입력 문자열을 원 단위 [Long]으로 바꾼다.
 *
 * - 숫자와 쉼표만 허용한다. 쉼표는 무시한다. 부호는 입력받지 않는다(방향은 화면이 따로 정한다).
 * - 빈 문자열, 숫자가 아닌 문자, [MAX_DIGITS]자리를 넘는 값은 null.
 *   자릿수 제한은 여러 금액을 더해도 Long 범위를 넘지 않게 하기 위한 것이다.
 */
object AmountInput {
    const val MAX_DIGITS = 15

    fun parse(text: String): Long? {
        val digits = text.replace(",", "")
        if (digits.isEmpty() || digits.length > MAX_DIGITS || !digits.all { it in '0'..'9' }) return null
        return digits.toLong()
    }

    /**
     * 입력 중인 문자열에서 숫자만 남기고 앞의 0을 지운다. [MAX_DIGITS]자리를 넘으면 자른다.
     * [keepZero]가 true면 0만 입력했을 때 "0"을 남긴다(잔액처럼 0원이 뜻이 있는 입력).
     */
    fun sanitize(text: String, keepZero: Boolean = false): String {
        val digits = text.filter { it in '0'..'9' }
        val trimmed = digits.trimStart('0').take(MAX_DIGITS)
        return if (keepZero && trimmed.isEmpty() && digits.isNotEmpty()) "0" else trimmed
    }

    /**
     * 키패드 입력: [text] 뒤에 [digits]("0"~"9", "00")를 붙인다. 앞의 0은 지우고 [MAX_DIGITS]자리를 넘으면 무시한다.
     * [replaces]가 true면 [text]를 지우고 새로 쓴다(이미 적힌 금액을 고칠 때의 첫 숫자).
     * 0으로 시작하는 금액은 없으므로 이때도 0은 뒤에 붙인다(1,200 → 12,000).
     */
    fun append(text: String, digits: String, replaces: Boolean = false): String {
        if (replaces && digits.any { it != '0' }) return append("", digits)
        val next = sanitize(text + digits)
        return if ((text + digits).trimStart('0').length > MAX_DIGITS) text else next
    }

    /** 키패드 지우기: 마지막 한 자리를 지운다. */
    fun backspace(text: String): String = text.dropLast(1)

    /**
     * 빠른 입력 버튼: [text]의 금액에 [delta]원을 더한다.
     * [delta]가 0 이하이거나 결과가 [MAX_DIGITS]자리를 넘으면 [text]를 그대로 돌려준다.
     */
    fun add(text: String, delta: Long): String {
        if (delta <= 0) return text
        val current = if (text.isEmpty()) 0L else parse(text) ?: return text
        val limit = MAX_VALUE - delta
        if (current > limit) return text
        return (current + delta).toString()
    }

    /** [MAX_DIGITS]자리로 쓸 수 있는 가장 큰 금액. */
    private val MAX_VALUE: Long = "9".repeat(MAX_DIGITS).toLong()
}
