package io.github.chsssssss.moneybook.core.util

/** 금액 계산용 정수 연산. 중간값이 Long을 넘어도 정확한 결과를 낸다. */
object LongMath {

    /**
     * `floor(a × b ÷ c)`. 곱을 128비트로 계산하므로 `a × b`가 Long을 넘어도 된다.
     *
     * @param a 0 이상
     * @param b 0 이상
     * @param c 1 이상
     * @throws IllegalArgumentException 인자 범위가 틀렸을 때
     * @throws ArithmeticException 결과가 Long을 넘을 때
     */
    fun mulDiv(a: Long, b: Long, c: Long): Long {
        require(a >= 0 && b >= 0) { "음수는 쓸 수 없다: $a, $b" }
        require(c > 0) { "나누는 수는 1 이상: $c" }
        val aL = a.toULong() and MASK
        val aH = a.toULong() shr HALF
        val bL = b.toULong() and MASK
        val bH = b.toULong() shr HALF
        val p0 = aL * bL
        val p1 = aL * bH
        val p2 = aH * bL
        val p3 = aH * bH
        val mid = (p0 shr HALF) + (p1 and MASK) + (p2 and MASK)
        val lo = (p0 and MASK) or (mid shl HALF)
        val hi = p3 + (p1 shr HALF) + (p2 shr HALF) + (mid shr HALF)

        val divisor = c.toULong()
        if (hi >= divisor) throw ArithmeticException("결과가 Long 범위를 넘는다: $a × $b ÷ $c")
        var rem = hi
        var quotient = 0uL
        for (i in BITS - 1 downTo 0) {
            // rem < divisor < 2^63 이므로 한 칸 밀어도 넘치지 않는다.
            rem = (rem shl 1) or ((lo shr i) and 1uL)
            quotient = quotient shl 1
            if (rem >= divisor) {
                rem -= divisor
                quotient = quotient or 1uL
            }
        }
        if (quotient > Long.MAX_VALUE.toULong()) throw ArithmeticException("결과가 Long 범위를 넘는다: $a × $b ÷ $c")
        return quotient.toLong()
    }

    /** 넘침을 검사하는 덧셈. @throws ArithmeticException 결과가 Long을 넘을 때 */
    fun addExact(a: Long, b: Long): Long {
        val sum = a + b
        // 부호가 같은 두 수를 더했는데 결과 부호가 다르면 넘친 것이다.
        if ((a xor sum) and (b xor sum) < 0) throw ArithmeticException("덧셈이 Long 범위를 넘는다: $a + $b")
        return sum
    }

    private const val HALF = 32
    private const val BITS = 64
    private const val MASK = 0xFFFF_FFFFuL
}
