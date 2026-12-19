package io.github.chsssssss.moneybook.core.designsystem.component

import androidx.compose.ui.text.AnnotatedString
import kotlin.test.Test
import kotlin.test.assertEquals

class AmountVisualTransformationTest {
    private fun transform(text: String) = AmountVisualTransformation.filter(AnnotatedString(text))

    @Test
    fun insertsCommasEveryThreeDigits() {
        assertEquals("190,000", transform("190000").text.text)
        assertEquals("1,234,567", transform("1234567").text.text)
        assertEquals("999", transform("999").text.text)
        assertEquals("0", transform("0").text.text)
        assertEquals("", transform("").text.text)
    }

    @Test
    fun leavesNonDigitTextUnchanged() {
        assertEquals("-1200", transform("-1200").text.text)
        assertEquals("12a", transform("12a").text.text)
    }

    @Test
    fun cursorSkipsCommas() {
        val mapping = transform("1234567").offsetMapping // "1,234,567"
        assertEquals(0, mapping.originalToTransformed(0))
        assertEquals(1, mapping.originalToTransformed(1))
        assertEquals(3, mapping.originalToTransformed(2))
        assertEquals(9, mapping.originalToTransformed(7))
        assertEquals(0, mapping.transformedToOriginal(0))
        assertEquals(1, mapping.transformedToOriginal(2))
        assertEquals(4, mapping.transformedToOriginal(5))
        assertEquals(7, mapping.transformedToOriginal(9))
    }
}
