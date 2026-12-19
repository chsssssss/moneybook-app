package io.github.chsssssss.moneybook.core.util

/**
 * 한국어 문장이 단어 중간에서 줄바꿈되지 않게 한다.
 *
 * 줄바꿈 규칙(UAX #14)은 한글 글자 사이 어디서나 줄을 바꿀 수 있게 해서, iOS에서는
 * "다 / 시 계산돼요"처럼 끊긴다. 띄어쓰기가 없는 글자 사이마다 WORD JOINER(U+2060, 폭 0)를 넣어
 * 띄어쓰기에서만 줄이 바뀌게 한다. 화면에는 보이지 않고, 한 단어가 한 줄보다 길면 렌더러가 알아서 자른다.
 */
fun String.keepWordsTogether(): String {
    if (length < 2) return this
    val out = StringBuilder(length * 2)
    for (i in indices) {
        val c = this[i]
        out.append(c)
        val next = getOrNull(i + 1) ?: continue
        if (!c.isWhitespace() && !next.isWhitespace() && !c.isHighSurrogate()) out.append(WORD_JOINER)
    }
    return out.toString()
}

const val WORD_JOINER = '\u2060'
