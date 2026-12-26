package io.github.chsssssss.moneybook.feature.yearend.domain

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.model.TaxTreatment.CULTURE
import io.github.chsssssss.moneybook.core.model.TaxTreatment.EXCLUDE
import io.github.chsssssss.moneybook.core.model.TaxTreatment.GENERAL
import io.github.chsssssss.moneybook.core.model.TaxTreatment.MONTHLY_RENT
import io.github.chsssssss.moneybook.core.model.TaxTreatment.PUBLIC_TRANSPORT
import io.github.chsssssss.moneybook.core.model.TaxTreatment.TRADITIONAL_MARKET
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeGuess.ByWord
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeGuess.Remembered
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeGuess.Unsure
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeHistory
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeSuggester
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

class TaxPurposeSuggesterTest {
    private val card = PaymentMethod.CreditCard("visa")
    private val cash = PaymentMethod.Account("cash")

    private fun suggest(description: String, rule: TaxTreatment? = null, vararg past: Transaction) =
        TaxPurposeSuggester.suggest(description, rule, TaxPurposeHistory.from(past.toList()))

    /** 입력 시각만 [at]으로 다르고 거래 날짜는 같다. */
    private fun past(description: String, treatment: TaxTreatment, at: Long = 0, payment: PaymentMethod = card) =
        Transaction.Expense(
            id = "$description-$at",
            amount = 1_000,
            date = LocalDate(2026, 12, 1),
            payment = payment,
            categoryId = "etc",
            description = description,
            createdAt = Instant.fromEpochMilliseconds(at),
            updatedAt = Instant.fromEpochMilliseconds(at),
            taxTreatment = treatment,
        )

    @Test
    fun wordsDecideTransportAndCulture() {
        assertEquals(ByWord(PUBLIC_TRANSPORT, "버스"), suggest("버스 예매"))
        assertEquals(ByWord(PUBLIC_TRANSPORT, "ktx"), suggest("KTX 부산"))
        assertEquals(ByWord(CULTURE, "교보문고"), suggest("교보문고 강남점"))
        assertEquals(ByWord(CULTURE, "책"), suggest("쿠팡 책"))
    }

    @Test
    fun lookAlikesStayGeneral() {
        listOf("버스 택시", "영화 팝콘", "교보문고 볼펜", "영화 저녁").forEach {
            assertEquals(GENERAL, suggest(it)?.treatment, it)
        }
        listOf("책상", "메타버스", "전기차 충전", "관광버스", "쿠팡이츠", "이마트 강서점", "도서관", "서울시장님").forEach { assertNull(suggest(it), it) }
        assertNull(suggest("시장조사"))
    }

    @Test
    fun unknownOrEmptyDescriptionHasNoGuess() {
        assertNull(suggest(""))
        assertNull(suggest("   "))
        assertNull(suggest("점심"))
    }

    @Test
    fun ambiguousDescriptionIsAsked() {
        assertEquals(Unsure(GENERAL), suggest("헬스장 12월"))
        assertEquals(Unsure(TRADITIONAL_MARKET), suggest("중앙시장"))
    }

    @Test
    fun categoryRuleSilencesQuestionsButNotWords() {
        assertNull(suggest("헬스장", CULTURE))
        assertEquals(ByWord(GENERAL, "택시"), suggest("택시", PUBLIC_TRANSPORT))
        assertEquals(Unsure(GENERAL), suggest("헬스장", TaxTreatment.AUTO))
    }

    @Test
    fun mallIsPlainGeneralSpending() {
        assertNull(suggest("쿠팡"))
        assertNull(suggest("네이버페이"))
    }

    @Test
    fun linkedCategoryStillLeavesOutKnownExceptions() {
        assertEquals(ByWord(GENERAL, "노래방"), suggest("코인노래방", CULTURE))
        assertEquals(ByWord(GENERAL, "주유"), suggest("주유소", PUBLIC_TRANSPORT))
        assertNull(suggest("노래방"))
    }

    @Test
    fun nonUsageCategoryRuleBeatsWords() {
        assertNull(suggest("영화", EXCLUDE))
        assertNull(suggest("버스", MONTHLY_RENT))
    }

    @Test
    fun rememberedChoiceBeatsWordsAndIgnoresSpacing() {
        assertEquals(Remembered(GENERAL), suggest("교보 문고", null, past("교보문고", GENERAL)))
        assertEquals(Remembered(TRADITIONAL_MARKET), suggest("중앙시장", null, past("중앙시장", TRADITIONAL_MARKET)))
    }

    @Test
    fun latestEntryWinsRegardlessOfListOrder() {
        assertEquals(Remembered(CULTURE), suggest("모임", null, past("모임", CULTURE, at = 2), past("모임", GENERAL, at = 1)))
    }

    @Test
    fun correctingAnOlderRecordWins() {
        val corrected = past("모임", GENERAL, at = 1).copy(updatedAt = Instant.fromEpochMilliseconds(9))
        assertEquals(Remembered(GENERAL), suggest("모임", null, corrected, past("모임", CULTURE, at = 2)))
    }

    @Test
    fun varyingShopRemembersOnlyGeneral() {
        assertEquals(Remembered(GENERAL), suggest("쿠팡", null, past("쿠팡", GENERAL)))
        assertNull(suggest("쿠팡", null, past("쿠팡", CULTURE)))
        assertEquals(Remembered(CULTURE), suggest("쿠팡 책", null, past("쿠팡 책", CULTURE)))
    }

    @Test
    fun monthNamesAreIgnoredWhenRemembering() {
        val forms = listOf("집세 12월", "1월 집세", "집세 1월", "2027년 1월 집세", "27년 1월 집세", "1월집세", "집세 1월분", "집세1월", "2027년1월 집세")
        forms.forEach { assertEquals(Remembered(MONTHLY_RENT), suggest(it, null, past("12월 집세", MONTHLY_RENT)), it) }
        assertEquals(Remembered(EXCLUDE), suggest("관리비 1월", null, past("관리비 12월", EXCLUDE)))
        assertEquals(Remembered(CULTURE), suggest("모임", null, past("3월 모임", CULTURE)))
    }

    @Test
    fun otherNumbersAndWordsStillMatter() {
        assertNull(suggest("집세 2호", null, past("집세 1호", MONTHLY_RENT)))
        assertNull(suggest("관리비 1월", null, past("집세 12월", MONTHLY_RENT)))
        assertNull(suggest("3월드컵 모임", null, past("모임", CULTURE)))
        assertNull(suggest("13월 모임", null, past("모임", CULTURE)))
        assertNull(suggest("1월", null, past("2월", CULTURE)))
        assertEquals(Remembered(CULTURE), suggest("1월", null, past("1월", CULTURE)))
    }

    @Test
    fun rentWordIsPickedButCorrectionWins() {
        assertEquals(ByWord(MONTHLY_RENT, "월세"), suggest("12월 월세"))
        assertEquals(ByWord(GENERAL, "월세"), suggest("월세 버스"))
        assertNull(suggest("월세", EXCLUDE))
        assertEquals(Remembered(GENERAL), suggest("1월 월세", null, past("12월 월세", GENERAL)))
        // 월세나 월세로 고른 적이 있는 내용은 현금영수증과 관계없으므로 계좌로 낸 것을 뺐어도 따른다.
        assertEquals(Remembered(EXCLUDE), suggest("1월 월세", null, past("12월 월세", EXCLUDE, payment = cash)))
        assertEquals(
            Remembered(EXCLUDE),
            suggest("집세", null, past("집세", MONTHLY_RENT, at = 1, payment = cash), past("집세", EXCLUDE, at = 2, payment = cash)),
        )
    }

    @Test
    fun autoAndCashExclusionAreNotRemembered() {
        assertNull(suggest("모임", null, past("모임", TaxTreatment.AUTO)))
        assertNull(suggest("모임", null, past("모임", EXCLUDE, payment = cash)))
        assertEquals(Remembered(EXCLUDE), suggest("모임", null, past("모임", EXCLUDE)))
    }
}
