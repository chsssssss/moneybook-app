package io.github.chsssssss.moneybook.core.util

import kotlin.test.Test
import kotlin.test.assertEquals

class WordWrapTest {
    private val j = WORD_JOINER

    @Test
    fun joinsLettersInsideWordsOnly() {
        assertEquals("다${j}시 계${j}산", "다시 계산".keepWordsTogether())
    }

    @Test
    fun keepsSpacesNewlinesAndShortText() {
        assertEquals("가 나\n다", "가 나\n다".keepWordsTogether())
        assertEquals("", "".keepWordsTogether())
        assertEquals("가", "가".keepWordsTogether())
    }

    @Test
    fun removingJoinersRestoresOriginal() {
        val text = "삭제하면 되돌릴 수 없어요. 계좌 잔액도 다시 계산돼요."
        assertEquals(text, text.keepWordsTogether().replace(j.toString(), ""))
    }

    @Test
    fun doesNotSplitSurrogatePairs() {
        val emoji = "\uD83D\uDCB0"
        assertEquals("$emoji${j}가", "${emoji}가".keepWordsTogether())
    }
}
