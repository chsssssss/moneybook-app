package io.github.chsssssss.moneybook.core.util

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CardLabelTest {
    @Test
    fun nameEqualToKindDoesNotAppendKind() {
        assertFalse(shouldAppendCardKind("체크카드", "체크카드"))
        assertFalse(shouldAppendCardKind(" 신용카드 ", "신용카드"))
    }

    @Test
    fun nameEndingWithKindDoesNotAppendKind() {
        assertFalse(shouldAppendCardKind("샘플 체크카드", "체크카드"))
    }

    @Test
    fun otherNameAppendsKind() {
        assertTrue(shouldAppendCardKind("샘플 생활카드", "신용카드"))
        assertTrue(shouldAppendCardKind("체크카드", "신용카드"))
    }

    @Test
    fun emptyKindLabelDoesNotAppend() {
        assertFalse(shouldAppendCardKind("내 카드", ""))
    }
}
